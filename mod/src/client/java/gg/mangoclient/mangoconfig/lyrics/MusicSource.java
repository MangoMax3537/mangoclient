package gg.mangoclient.mangoconfig.lyrics;

/** Somewhere to find out what is playing. Implementations poll on their own thread. */
public interface MusicSource {
	/** Starts watching; called again after {@link #stop()} is fine. */
	void start();

	void stop();

	boolean running();

	/** The latest report, or null when nothing is playing (or nothing is known yet). */
	Track current();

	/** One short line for the settings screen: connected, waiting, the error, ... */
	String status();

	/** Starts again (a setting it was started with changed). */
	default void restart() {
		stop();
		start();
	}

	/** Called every frame while wanted: starts it again when it stopped by itself. */
	default void keepAlive() {
		if (!running()) start();
	}
}
