package dev.skymochi.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skymochi.gui.Pictures.Picture;
import dev.skymochi.gui.Theme;
import java.awt.Color;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

class PaletteTest {
	private static Picture halves(int left, int right) {
		int[] p = new int[100 * 100];
		for (int i = 0; i < p.length; i++) p[i] = 0xFF000000 | (i % 100 < 65 ? left : right);
		return new Picture(100, 100, p);
	}

	private static float hue(int c) {
		return Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null)[0];
	}

	@Test
	void takesBothColorsOfACover() {
		Palette p = Palette.of(halves(0x203FD0, 0xE08020));
		assertEquals(hue(0x203FD0), hue(p.main()), 0.03);
		assertEquals(hue(0xE08020), hue(p.second()), 0.03);
	}

	@Test
	void staysReadable() {
		for (int c : new int[]{0x0000FF, 0xFF0000, 0x100010, 0x002200, 0xFFFF00, 0x808080, 0, 0xFFFFFF}) {
			Palette p = Palette.of(halves(c, c));
			assertTrue(Theme.luminance(p.main()) >= 0.5, Integer.toHexString(c) + " gives " + Integer.toHexString(p.main()));
			assertTrue(Theme.luminance(p.dark()) < 0.35, Integer.toHexString(c) + " gives " + Integer.toHexString(p.dark()));
			assertTrue(Theme.luminance(p.darker()) < 0.15);
		}
	}

	@Test
	void grayStaysGray() {
		int main = Palette.of(halves(0x303030, 0xC0C0C0)).main();
		assertTrue(Color.RGBtoHSB(main >> 16 & 255, main >> 8 & 255, main & 255, null)[1] < 0.1);
	}

	@Test
	void coversAreCutSquare() {
		int[] wide = new int[400 * 100];
		Arrays.fill(wide, 0xFF112233);
		Art a = Art.of(new Picture(400, 100, wide));
		assertEquals(100, a.picture.w());
		assertEquals(100, a.picture.h());
		assertEquals(64 * 64, a.blurred.argb().length);
	}
}
