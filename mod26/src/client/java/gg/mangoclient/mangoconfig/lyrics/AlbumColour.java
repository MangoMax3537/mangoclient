package gg.mangoclient.mangoconfig.lyrics;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * The colour of the album cover: the most vivid of the common colours, not a
 * muddy average, so a mostly-black cover with a red title gives red.
 */
public final class AlbumColour {
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
		.followRedirects(HttpClient.Redirect.NORMAL).build();

	private static volatile String forUrl;
	private static volatile int colour = 0xFF1BD96A;
	private static volatile boolean known;

	private AlbumColour() {
	}

	/** RGB with full alpha; Spotify green until a cover has been read. */
	public static int get() {
		return colour;
	}

	public static boolean known() {
		return known;
	}

	public static void update(String url) {
		if (url == null || url.equals(forUrl)) return;
		forUrl = url;
		CompletableFuture.runAsync(() -> {
			try {
				HttpResponse<byte[]> res = HTTP.send(HttpRequest.newBuilder(URI.create(url))
					.timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
				if (res.statusCode() != 200) return;
				BufferedImage img = javax.imageio.ImageIO.read(new ByteArrayInputStream(res.body()));
				if (img == null || !url.equals(forUrl)) return;
				colour = 0xFF000000 | dominant(img);
				known = true;
			} catch (Throwable ignored) {
				// No java.desktop on this runtime, a bad image, no network: keep the last colour.
			}
		});
	}

	/** Buckets the pixels by hue and returns the average of the bucket that wins on count times vividness. */
	static int dominant(BufferedImage img) {
		int buckets = 24;
		double[] weight = new double[buckets];
		double[] r = new double[buckets];
		double[] g = new double[buckets];
		double[] b = new double[buckets];
		int stepX = Math.max(1, img.getWidth() / 48);
		int stepY = Math.max(1, img.getHeight() / 48);
		float[] hsb = new float[3];
		for (int y = 0; y < img.getHeight(); y += stepY) {
			for (int x = 0; x < img.getWidth(); x += stepX) {
				int rgb = img.getRGB(x, y);
				int cr = (rgb >> 16) & 0xFF, cg = (rgb >> 8) & 0xFF, cb = rgb & 0xFF;
				java.awt.Color.RGBtoHSB(cr, cg, cb, hsb);
				if (hsb[2] < 0.15f) continue;
				double w = 0.05 + hsb[1] * hsb[2];
				int i = Math.min(buckets - 1, (int) (hsb[0] * buckets));
				weight[i] += w;
				r[i] += cr * w;
				g[i] += cg * w;
				b[i] += cb * w;
			}
		}
		int best = -1;
		for (int i = 0; i < buckets; i++) if (best < 0 || weight[i] > weight[best]) best = i;
		if (best < 0 || weight[best] <= 0) return 0x1BD96A;
		int cr = (int) (r[best] / weight[best]), cg = (int) (g[best] / weight[best]), cb = (int) (b[best] / weight[best]);
		// Lift dark covers so the colour reads in the sky and as text.
		java.awt.Color.RGBtoHSB(cr, cg, cb, hsb);
		return java.awt.Color.HSBtoRGB(hsb[0], Math.min(1f, hsb[1] * 1.1f), Math.max(0.75f, hsb[2])) & 0xFFFFFF;
	}
}
