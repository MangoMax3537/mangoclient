package gg.mangoclient.mangoconfig.lyrics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Finds lyrics on LRCLIB (lrclib.net): a free, open database of synced LRC
 * lyrics with no key and no login. Spotify's own lyrics are licensed from
 * Musixmatch and are not available to third-party apps.
 */
public final class LyricsProvider {
	private static final String UA = "MangoClient MangoConfig (https://github.com/MangoMax3537/mangoclient)";

	private final HttpClient http = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(8))
		.followRedirects(HttpClient.Redirect.NORMAL)
		.build();
	private final ExecutorService pool = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "MangoConfig lyrics");
		t.setDaemon(true);
		return t;
	});

	/** The last songs looked up, so skipping back and forth asks once. */
	private final Map<String, Result> cache = new LinkedHashMap<>(64, 0.75f, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Result> e) {
			return size() > 64;
		}
	};

	/** What came back: synced lyrics, plain lyrics, or neither. */
	public record Result(String synced, String plain, boolean instrumental, String error) {
		public boolean found() {
			return (synced != null && !synced.isBlank()) || (plain != null && !plain.isBlank()) || instrumental;
		}
	}

	public CompletableFuture<Result> find(Track track) {
		String key = Lyric.key(track.mainArtist(), track.title());
		synchronized (cache) {
			Result hit = cache.get(key);
			if (hit != null) return CompletableFuture.completedFuture(hit);
		}
		return CompletableFuture.supplyAsync(() -> {
			Result r = lookup(track);
			if (r.error == null) {
				synchronized (cache) {
					cache.put(key, r);
				}
			}
			return r;
		}, pool);
	}

	private Result lookup(Track track) {
		try {
			List<String> titles = titleVariants(track.title());
			String artist = track.mainArtist();
			long seconds = Math.round(track.durationMs() / 1000.0);

			// The exact match first: LRCLIB matches duration within a couple of seconds.
			if (seconds > 0) {
				for (String title : titles) {
					Result r = get(artist, title, track.album(), seconds);
					if (r != null && r.found()) return r;
					r = get(artist, title, null, seconds);
					if (r != null && r.found()) return r;
				}
			}
			// Then a search, preferring synced lyrics of about the same length.
			for (String title : titles) {
				Result r = search(artist, title, seconds);
				if (r != null && r.found()) return r;
			}
			return new Result(null, null, false, null);
		} catch (Exception e) {
			return new Result(null, null, false, e.getClass().getSimpleName() + ": " + e.getMessage());
		}
	}

	private Result get(String artist, String title, String album, long seconds) throws Exception {
		StringBuilder url = new StringBuilder("https://lrclib.net/api/get?artist_name=").append(enc(artist))
			.append("&track_name=").append(enc(title)).append("&duration=").append(seconds);
		if (album != null && !album.isBlank()) url.append("&album_name=").append(enc(album));
		HttpResponse<String> res = send(url.toString());
		if (res.statusCode() == 404) return null;
		if (res.statusCode() != 200) throw new IllegalStateException("LRCLIB answered " + res.statusCode());
		return read(JsonParser.parseString(res.body()).getAsJsonObject());
	}

	private Result search(String artist, String title, long seconds) throws Exception {
		String url = "https://lrclib.net/api/search?track_name=" + enc(title)
			+ (artist.isBlank() ? "" : "&artist_name=" + enc(artist));
		HttpResponse<String> res = send(url);
		if (res.statusCode() != 200) return null;
		JsonArray arr = JsonParser.parseString(res.body()).getAsJsonArray();
		JsonObject best = null;
		double bestScore = Double.MAX_VALUE;
		for (JsonElement e : arr) {
			JsonObject o = e.getAsJsonObject();
			boolean synced = o.has("syncedLyrics") && !o.get("syncedLyrics").isJsonNull();
			double dur = o.has("duration") && !o.get("duration").isJsonNull() ? o.get("duration").getAsDouble() : 0;
			double score = (seconds > 0 ? Math.abs(dur - seconds) : 0) + (synced ? 0 : 1000);
			if (score < bestScore) {
				bestScore = score;
				best = o;
			}
		}
		// A song more than 15 s longer or shorter is a different version.
		if (best == null || (seconds > 0 && bestScore % 1000 > 15)) return null;
		return read(best);
	}

	private HttpResponse<String> send(String url) throws Exception {
		HttpRequest req = HttpRequest.newBuilder(URI.create(url))
			.header("User-Agent", UA)
			.timeout(Duration.ofSeconds(12))
			.GET().build();
		return http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
	}

	private static Result read(JsonObject o) {
		String synced = o.has("syncedLyrics") && !o.get("syncedLyrics").isJsonNull() ? o.get("syncedLyrics").getAsString() : null;
		String plain = o.has("plainLyrics") && !o.get("plainLyrics").isJsonNull() ? o.get("plainLyrics").getAsString() : null;
		boolean instrumental = o.has("instrumental") && o.get("instrumental").getAsBoolean();
		return new Result(synced, plain, instrumental, null);
	}

	/** The title as given, then without "(feat. ...)", " - Remastered 2011" and friends. */
	static List<String> titleVariants(String title) {
		List<String> out = new ArrayList<>();
		out.add(title);
		String t = title
			.replaceAll("(?i)\\s*[(\\[](feat|ft|with)\\.?\\s[^)\\]]*[)\\]]", "")
			.replaceAll("(?i)\\s+-\\s+.*(remaster|version|edit|mix|live|mono|stereo|radio|acoustic|from).*$", "")
			.replaceAll("(?i)\\s*[(\\[][^)\\]]*(remaster|version|edit|live|mono|stereo)[^)\\]]*[)\\]]", "")
			.strip();
		if (!t.isEmpty() && !t.equalsIgnoreCase(title)) out.add(t);
		return out;
	}

	private static String enc(String s) {
		return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
	}
}
