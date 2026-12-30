package dev.skymochi.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import dev.skymochi.gui.Pictures.Picture;
import org.junit.jupiter.api.Test;

class CoversTest {
	private static Picture picture(int frame) {
		int[] p = new int[300 * 300];
		for (int y = 0; y < 300; y++) {
			for (int x = 0; x < 300; x++) {
				boolean cover = x >= 33 && x < 267 && y < 234;
				p[y * 300 + x] = cover ? 0xFF000000 | x * 7919 + y * 104729 & 0xFFFFFF : frame;
			}
		}
		return new Picture(300, 300, p);
	}

	@Test
	void takesTheSpotifyFrameOff() {
		for (int frame : new int[]{0, 0xFF000000, 0xFF181818}) {
			Picture framed = picture(frame);
			Picture p = Covers.trim(framed);
			assertEquals(234, p.w());
			assertEquals(234, p.h());
			assertEquals(framed.argb()[33], p.argb()[0]);
		}
	}

	@Test
	void leavesOtherCoversAlone() {
		int[] full = new int[300 * 300];
		for (int i = 0; i < full.length; i++) full[i] = 0xFF000000 | i * 7919 & 0xFFFFFF;
		Picture p = new Picture(300, 300, full);
		assertSame(p, Covers.trim(p));
		Picture other = new Picture(2, 1, new int[]{-1, -1});
		assertSame(other, Covers.trim(other));
	}
}
