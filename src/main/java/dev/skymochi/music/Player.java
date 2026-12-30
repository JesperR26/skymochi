package dev.skymochi.music;

/** Music apps that can be read and steered. Everything here may wait for the app, so it never runs on the game thread. */
public interface Player {
	enum Button {
		PREVIOUS, PLAY_PAUSE, NEXT
	}

	/**
	 * What to follow.
	 *
	 * @param app goes first
	 * @param others allows any other app when that one is not there
	 */
	record Source(App app, boolean others) {
	}

	/**
	 * What the app reports.
	 *
	 * @param positionMs where the song was at {@code measuredAt}, a time of the system clock
	 * @param lengthMs 0 when the app does not say
	 */
	record Now(String title, String artist, String album, boolean playing, long positionMs, long measuredAt, long lengthMs) {
	}

	/** What is on now, or null without a music app. */
	Now now(Source from) throws Exception;

	/** The cover of the current song as a picture file, or null when there is none (yet). */
	byte[] cover(Source from) throws Exception;

	/** Returns false when there was no app to press it on. */
	boolean press(Button button, Source from) throws Exception;
}
