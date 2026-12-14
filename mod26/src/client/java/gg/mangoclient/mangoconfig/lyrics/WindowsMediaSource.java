package gg.mangoclient.mangoconfig.lyrics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.function.BooleanSupplier;

/**
 * What Windows itself knows is playing: the media overlay that appears when
 * you press a media key (System Media Transport Controls). The Spotify app
 * reports title, artist, album, length and position there, so this needs no
 * Spotify login at all - and works for any other player too, if allowed.
 *
 * Java cannot reach WinRT, so one long-running PowerShell process (part of
 * every Windows since 10) asks once a second and prints a JSON line. No DLLs
 * are shipped and nothing is installed.
 */
public final class WindowsMediaSource implements MusicSource {
	public static boolean supported() {
		return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
	}

	/**
	 * The watcher. The Await helper turns WinRT's IAsyncOperation into a .NET
	 * Task, the standard trick for WinRT from Windows PowerShell 5.1.
	 */
	private static final String SCRIPT = String.join("\n",
		"$ErrorActionPreference = 'Stop'",
		"[Console]::OutputEncoding = [System.Text.Encoding]::UTF8",
		"Add-Type -AssemblyName System.Runtime.WindowsRuntime",
		"$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]",
		"function Await($op, $type) { $t = $asTask.MakeGenericMethod($type).Invoke($null, @($op)); $null = $t.Wait(-1); $t.Result }",
		"$null = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]",
		"$mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])",
		"$propsType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]",
		"while ($true) {",
		"  $out = @{ ok = $true; now = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds() }",
		"  try {",
		"    $s = $mgr.GetSessions() | Where-Object { $_.SourceAppUserModelId -like '*Spotify*' } | Select-Object -First 1",
		"    if (-not $s -and $env:MANGO_ANY_PLAYER -eq '1') { $s = $mgr.GetCurrentSession() }",
		"    if ($s) {",
		"      $p = Await ($s.TryGetMediaPropertiesAsync()) $propsType",
		"      $tl = $s.GetTimelineProperties()",
		"      $pb = $s.GetPlaybackInfo()",
		"      $out.app = $s.SourceAppUserModelId",
		"      $out.title = $p.Title",
		"      $out.artist = $p.Artist",
		"      $out.album = $p.AlbumTitle",
		"      $out.pos = [long]$tl.Position.TotalMilliseconds",
		"      $out.end = [long]$tl.EndTime.TotalMilliseconds",
		"      $out.updated = $tl.LastUpdatedTime.ToUnixTimeMilliseconds()",
		"      $out.status = $pb.PlaybackStatus.ToString()",
		"    }",
		"  } catch { $out.ok = $false; $out.error = $_.Exception.Message }",
		"  [Console]::Out.WriteLine(($out | ConvertTo-Json -Compress))",
		"  [Console]::Out.Flush()",
		"  Start-Sleep -Milliseconds 700",
		"}");

	private final BooleanSupplier anyPlayer;
	private volatile Process process;
	private volatile Thread reader;
	private volatile Track current;
	private volatile String status = "Not started";
	private volatile boolean wanted;
	private long nextRestart;
	private int failures;

	public WindowsMediaSource(BooleanSupplier anyPlayer) {
		this.anyPlayer = anyPlayer;
	}

	@Override
	public synchronized void start() {
		wanted = true;
		if (running() || !supported()) {
			if (!supported()) status = "Windows only - use the Spotify account source";
			return;
		}
		long now = System.currentTimeMillis();
		if (now < nextRestart) return;
		try {
			String encoded = Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE));
			ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoLogo", "-NoProfile", "-NonInteractive",
				"-ExecutionPolicy", "Bypass", "-EncodedCommand", encoded);
			pb.environment().put("MANGO_ANY_PLAYER", anyPlayer.getAsBoolean() ? "1" : "0");
			pb.redirectErrorStream(false);
			pb.redirectError(ProcessBuilder.Redirect.DISCARD);
			Process p = pb.start();
			process = p;
			status = "Starting...";
			Thread t = new Thread(() -> read(p), "MangoConfig Windows media");
			t.setDaemon(true);
			reader = t;
			t.start();
		} catch (Exception e) {
			status = "Could not start PowerShell: " + e.getMessage();
			backoff();
		}
	}

	/** The any-player switch is passed in at launch, so changing it restarts the watcher. */
	@Override
	public void restart() {
		stop();
		nextRestart = 0;
		start();
	}

	private void read(Process p) {
		try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
			String line;
			while ((line = in.readLine()) != null) {
				line = line.strip();
				if (!line.startsWith("{")) continue;
				try {
					handle(JsonParser.parseString(line).getAsJsonObject());
					failures = 0;
				} catch (Exception ignored) {
				}
			}
		} catch (Exception ignored) {
		}
		// The process ended. If we still want it, try again in a moment.
		if (process == p) {
			process = null;
			current = null;
			if (wanted) {
				status = "Watcher stopped, retrying...";
				backoff();
			}
		}
	}

	private void handle(JsonObject o) {
		if (o.has("ok") && !o.get("ok").getAsBoolean()) {
			status = "Windows media error: " + str(o, "error");
			current = null;
			return;
		}
		String title = str(o, "title");
		if (title.isEmpty()) {
			current = null;
			status = anyPlayer.getAsBoolean() ? "Connected - nothing playing" : "Connected - open Spotify and play something";
			return;
		}
		String artist = str(o, "artist");
		String album = str(o, "album");
		long pos = num(o, "pos");
		long end = num(o, "end");
		long updated = num(o, "updated");
		long psNow = num(o, "now");
		boolean playing = "Playing".equalsIgnoreCase(str(o, "status"));
		// Players report where they were at their last update; carry that on
		// to now. A nonsense update time (some players send year 1601) is ignored.
		if (playing && updated > 0 && psNow >= updated && psNow - updated < Math.max(end, 600_000)) {
			pos += psNow - updated;
		}
		if (end > 0) pos = Math.min(pos, end);
		String app = str(o, "app");
		current = new Track("win:" + Lyric.key(artist, title), title, artist, album, end, Math.max(0, pos),
			System.currentTimeMillis(), playing, null, app.toLowerCase(Locale.ROOT).contains("spotify") ? "Spotify" : app);
		status = "Connected - " + (playing ? "playing" : "paused");
	}

	private static String str(JsonObject o, String k) {
		return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "";
	}

	private static long num(JsonObject o, String k) {
		try {
			return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsLong() : 0L;
		} catch (Exception e) {
			return 0L;
		}
	}

	private void backoff() {
		failures++;
		nextRestart = System.currentTimeMillis() + Math.min(60_000L, 2_000L * failures);
	}

	@Override
	public synchronized void stop() {
		wanted = false;
		Process p = process;
		process = null;
		current = null;
		if (p != null) {
			p.destroy();
			p.descendants().forEach(ProcessHandle::destroy);
		}
		status = "Stopped";
	}

	@Override
	public boolean running() {
		Process p = process;
		return p != null && p.isAlive();
	}

	/** Called every frame: restarts a watcher that died, after its back-off. */
	@Override
	public void keepAlive() {
		if (wanted && !running()) start();
	}

	@Override
	public Track current() {
		return current;
	}

	@Override
	public String status() {
		return status;
	}
}
