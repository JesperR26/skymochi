package dev.skymochi.music;

import dev.skymochi.gui.Pictures;
import dev.skymochi.gui.Pictures.Picture;

/** Spotify gives Windows its covers inside a frame with its logo under them. */
final class Covers {
	/** The frame is 300 pixels, with the cover 33 from the left and right and 66 from the bottom. */
	private static final int FRAME = 300;
	private static final int SIDE = 33;
	private static final int COVER = 234;

	private Covers() {
	}

	/** Takes the frame off, when there is one. */
	static Picture trim(Picture p) {
		if (p.w() != FRAME || p.h() != FRAME) return p;
		int c = at(p, 2, 2);
		// Both sides and the corners below are one even color in a frame. A real cover hardly ever is.
		for (int y = 2; y < FRAME; y += 4) {
			for (int x = 2; x < SIDE - 2; x += 6) {
				if (off(c, at(p, x, y)) || off(c, at(p, FRAME - 1 - x, y))) return p;
			}
		}
		for (int x = 2; x < FRAME; x += 4) {
			if (off(c, at(p, x, FRAME - 3))) return p;
		}
		return Pictures.cut(p, SIDE, 0, COVER, COVER, COVER, COVER, 0xFF000000);
	}

	private static int at(Picture p, int x, int y) {
		return p.argb()[y * p.w() + x];
	}

	private static boolean off(int a, int b) {
		if (a >>> 24 < 8 && b >>> 24 < 8) return false;
		for (int shift = 0; shift < 32; shift += 8) {
			if (Math.abs((a >>> shift & 255) - (b >>> shift & 255)) > 10) return true;
		}
		return false;
	}
}
