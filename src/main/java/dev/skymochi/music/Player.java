package dev.skymochi.music;

/** A music app that can be read and steered. Everything here may wait for the app, so it never runs on the game thread. */
public interface Player {
	enum Button {
		PREVIOUS, PLAY_PAUSE, NEXT
	}

	/**
	 * What the app reports.
	 *
	 * @param positionMs where the song was at {@code measuredAt}, a time of the system clock
	 * @param lengthMs 0 when the app does not say
	 */
	record Now(String title, String artist, String album, boolean playing, long positionMs, long measuredAt, long lengthMs) {
	}

	/** What is on now, or null without a music app. Spotify goes first, {@code others} allows any other app when it is not there. */
	Now now(boolean others) throws Exception;

	/** The cover of the current song as a picture file, or null when there is none (yet). */
	byte[] cover(boolean others) throws Exception;

	/** Returns false when there was no app to press it on. */
	boolean press(Button button, boolean others) throws Exception;
}
