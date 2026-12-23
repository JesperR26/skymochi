package dev.skymochi.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

class ClothTest {
	private static final int HEM = Cloth.POINTS - Cloth.COLS / 2 - 1;

	/** Facing south, so the back is towards negative z in the world. */
	private static Matrix4f standing() {
		return Cloth.frame(0, 0, 0, false);
	}

	private static float[] walk(Cloth c, int ticks, double speed, double fall) {
		for (int i = 1; i <= ticks; i++) c.tick(standing(), false, 0, 100 + i * fall, i * speed, 1, false, false);
		return c.shape(standing(), false, 1);
	}

	private static float back(float[] shape, int i) {
		return shape[i * 3 + 2] * 16;
	}

	private static void checkSound(float[] shape) {
		for (int i = 0; i < Cloth.POINTS; i++) {
			assertTrue(Float.isFinite(shape[i * 3 + 1]));
			assertTrue(back(shape, i) > 2.3F, "point " + i + " is inside the body: " + back(shape, i));
			if (i < Cloth.COLS) continue;
			double d = Math.sqrt(Math.pow(shape[i * 3] - shape[(i - Cloth.COLS) * 3], 2) + Math.pow(shape[i * 3 + 1] - shape[(i - Cloth.COLS) * 3 + 1], 2)
				+ Math.pow(shape[i * 3 + 2] - shape[(i - Cloth.COLS) * 3 + 2], 2)) * 16;
			assertTrue(d < 1.7 && d > 0.3, "row " + i / Cloth.COLS + " is stretched to " + d);
		}
	}

	@Test
	void hangsDownWhenStill() {
		float[] s = walk(new Cloth(), 100, 0, 0);
		checkSound(s);
		assertTrue(back(s, HEM) < 7, "hem " + back(s, HEM));
		assertEquals(16, s[HEM * 3 + 1] * 16, 2);
	}

	@Test
	void trailsBehindWhenRunning() {
		float still = back(walk(new Cloth(), 60, 0, 0), HEM);
		float[] walk = walk(new Cloth(), 60, 0.216, 0);
		float[] run = walk(new Cloth(), 60, 0.4, 0);
		checkSound(walk);
		checkSound(run);
		assertTrue(back(walk, HEM) > still + 3, "walk " + back(walk, HEM) + " still " + still);
		assertTrue(back(run, HEM) > back(walk, HEM) + 1, "run " + back(run, HEM) + " walk " + back(walk, HEM));
	}

	@Test
	void fliesUpWhenFalling() {
		float[] s = walk(new Cloth(), 40, 0, -1.2);
		assertTrue(s[HEM * 3 + 1] < 0.2F, "hem at " + s[HEM * 3 + 1]);
	}

	@Test
	void survivesTeleportsAndSpins() {
		Cloth c = new Cloth();
		for (int i = 0; i < 200; i++) {
			c.tick(Cloth.frame(i * 97 % 360, 0, 0, false), i % 7 < 3, i % 50 == 0 ? 1000 : 0, 70, i % 2 * 3, 1, i % 40 < 5, i % 3 == 0);
			for (float f : c.points()) assertTrue(Math.abs(f) < 20);
		}
		for (int i = 0; i < 80; i++) c.tick(standing(), false, 0, 70, 0, 1, false, true);
		checkSound(c.shape(standing(), false, 1));
	}
}
