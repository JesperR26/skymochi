package dev.skymochi.cosmetics;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skymochi.gui.Pictures;
import dev.skymochi.gui.Pictures.Picture;
import java.io.IOException;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class OwnCapesTest {
	private static final int RED = 0xFFFF0000;
	private static final int BLUE = 0xFF0000FF;

	/** Red on the left and blue on the right. */
	private static Picture halves(int w, int h) {
		int[] p = new int[w * h];
		for (int i = 0; i < p.length; i++) p[i] = i % w < w / 2 ? RED : BLUE;
		return new Picture(w, h, p);
	}

	private static int at(Picture p, int x, int y) {
		return p.argb()[y * p.w() + x];
	}

	@Test
	void fillsTheCapeFromTheMiddle() {
		Picture cape = OwnCapes.lay(halves(400, 200), new OwnCapes.Fit());
		assertEquals(OwnCapes.W, cape.w());
		assertEquals(OwnCapes.H, cape.h());
		assertEquals(RED, at(cape, 2, 100));
		assertEquals(BLUE, at(cape, OwnCapes.W - 3, 100));
	}

	@Test
	void movesAndZooms() {
		OwnCapes.Fit f = new OwnCapes.Fit();
		f.x = 0;
		assertEquals(RED, at(OwnCapes.lay(halves(400, 200), f), OwnCapes.W - 3, 100));
		f.x = 100;
		assertEquals(BLUE, at(OwnCapes.lay(halves(400, 200), f), 2, 100));
	}

	@Test
	void showsTheWholePictureOnItsBackground() {
		OwnCapes.Fit f = new OwnCapes.Fit();
		f.mode = 1;
		f.around = 0x123456;
		Picture cape = OwnCapes.lay(halves(400, 200), f);
		assertEquals(0xFF123456, at(cape, 80, 2));
		assertEquals(0xFF123456, at(cape, 80, OwnCapes.H - 3));
		assertEquals(RED, at(cape, 2, 128));
		assertEquals(BLUE, at(cape, OwnCapes.W - 3, 128));
	}

	@Test
	void takesTheBackOutOfACapeFile() {
		int[] p = new int[64 * 32];
		for (int y = 1; y < 17; y++) Arrays.fill(p, y * 64 + 1, y * 64 + 11, RED);
		Picture file = new Picture(64, 32, p);
		assertTrue(OwnCapes.looksLikeCape(file));
		assertFalse(OwnCapes.looksLikeCape(new Picture(1920, 1080, new int[0])));
		for (int c : OwnCapes.lay(file, new OwnCapes.Fit()).argb()) assertEquals(RED, c);
	}

	@Test
	void travelsAsASmallFile() throws IOException {
		int[] noise = new int[OwnCapes.W * OwnCapes.H];
		for (int i = 0; i < noise.length; i++) noise[i] = 0xFF000000 | (int) (CapeArt.hash(i, 1, 2) * 0xFFFFFF);
		byte[] data = OwnCapes.pack(new Picture(OwnCapes.W, OwnCapes.H, noise));
		assertTrue(data.length <= OwnCapes.MAX_BYTES, "even the worst picture fits: " + data.length);
		assertEquals(OwnCapes.W, OwnCapes.unpack(data, OwnCapes.print(data)).w());
		assertThrows(IOException.class, () -> OwnCapes.unpack(data, "0".repeat(64)));
		byte[] wrong = Pictures.jpeg(halves(100, 100), 0.8F);
		assertThrows(IOException.class, () -> OwnCapes.unpack(wrong, OwnCapes.print(wrong)));
		byte[] junk = {1, 2, 3};
		assertThrows(IOException.class, () -> OwnCapes.unpack(junk, OwnCapes.print(junk)));
	}

	@Test
	void theBundledPicturesAreThere() throws IOException {
		Picture cape = Pictures.bundled("wasbever_cape.png");
		assertArrayEquals(new int[]{OwnCapes.W, OwnCapes.H}, new int[]{cape.w(), cape.h()});
		assertTrue(Pictures.bundled("wasbever.jpg").w() > 400);
	}
}
