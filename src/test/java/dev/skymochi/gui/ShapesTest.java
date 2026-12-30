package dev.skymochi.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skymochi.gui.Pictures.Picture;
import dev.skymochi.gui.Shapes.Ramp;
import org.junit.jupiter.api.Test;

class ShapesTest {
	private static int alpha(Picture p, int x, int y) {
		return p.argb()[y * p.w() + x] >>> 24;
	}

	@Test
	void boxesHaveRoundCorners() {
		Picture p = Shapes.box(60, 40, 12, Ramp.FLAT);
		assertEquals(0, alpha(p, 0, 0));
		assertEquals(0, alpha(p, 59, 39));
		assertEquals(255, alpha(p, 30, 0));
		assertEquals(255, alpha(p, 0, 20));
		assertEquals(255, alpha(p, 30, 20));
		assertEquals(255, alpha(Shapes.box(60, 40, 0, Ramp.FLAT), 0, 0));
		// More than fits is the same as half of the short side.
		assertEquals(0, alpha(Shapes.box(60, 40, 500, Ramp.FLAT), 2, 2));
	}

	@Test
	void rampsGoFromNothingToSolid() {
		Picture p = Shapes.box(100, 100, 0, Ramp.RIGHT);
		assertTrue(alpha(p, 1, 50) < 8 && alpha(p, 98, 50) > 247);
		assertEquals(alpha(p, 50, 3), alpha(p, 50, 90));
	}

	@Test
	void ringsAndGlowsAreEmptyInside() {
		Picture ring = Shapes.ring(60, 40, 8, 2, Ramp.FLAT);
		assertEquals(255, alpha(ring, 30, 1));
		assertEquals(0, alpha(ring, 30, 4));
		Picture glow = Shapes.glow(60, 40, 8, 10);
		assertEquals(80, glow.w());
		assertEquals(0, alpha(glow, 40, 30));
		assertEquals(0, alpha(glow, 0, 0));
		assertTrue(alpha(glow, 40, 9) > alpha(glow, 40, 5) && alpha(glow, 40, 5) > 0);
	}

	@Test
	void wavesRepeat() {
		Picture p = Shapes.wave(90, 12, 30, 3);
		for (int y = 0; y < 12; y++) assertEquals(alpha(p, 7, y), alpha(p, 37, y), 1);
	}
}
