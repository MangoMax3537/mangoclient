package gg.mangoclient.mangoconfig.lyrics;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * A system media source that asks the operating system's own tools what is playing, a little under once a second, on its own
 * daemon thread (see LinuxMediaSource, MacMediaSource). Nothing is installed or shipped: the tools are part of the system.
 */
abstract class PollingMediaSource implements MusicSource {
	protected final BooleanSupplier anyPlayer;
	private volatile Thread thread;
	private volatile boolean wanted;
	protected volatile Track current;
	protected volatile String status = "Not started";

	PollingMediaSource(BooleanSupplier anyPlayer) {
		this.anyPlayer = anyPlayer;
	}

	/** One look: the track playing now (null when none), setting {@link #status}. */
	protected abstract Track poll() throws Exception;

	protected abstract String threadName();

	@Override
	public synchronized void start() {
		wanted = true;
		if (running()) return;
		status = "Starting...";
		Thread t = new Thread(this::loop, threadName());
		t.setDaemon(true);
		thread = t;
		t.start();
	}

	private void loop() {
		Thread me = Thread.currentThread();
		while (wanted && thread == me) {
			try {
				current = poll();
			} catch (Exception e) {
				current = null;
				status = "Error: " + e.getMessage();
			}
			try {
				Thread.sleep(800);
			} catch (InterruptedException e) {
				return;
			}
		}
	}

	@Override
	public synchronized void stop() {
		wanted = false;
		Thread t = thread;
		thread = null;
		current = null;
		if (t != null) t.interrupt();
		status = "Stopped";
	}

	@Override
	public boolean running() {
		Thread t = thread;
		return t != null && t.isAlive();
	}

	@Override
	public Track current() {
		return current;
	}

	@Override
	public String status() {
		return status;
	}

	/** Runs a system tool and returns its output (null when it is missing, fails or takes longer than two seconds). */
	protected static String run(List<String> command) {
		try {
			Process p = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.DISCARD).start();
			byte[] out;
			try (InputStream in = p.getInputStream()) {
				out = in.readAllBytes();
			}
			if (!p.waitFor(2, TimeUnit.SECONDS)) {
				p.destroyForcibly();
				return null;
			}
			return p.exitValue() == 0 ? new String(out, StandardCharsets.UTF_8) : null;
		} catch (IOException e) {
			return null;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return null;
		}
	}
}
