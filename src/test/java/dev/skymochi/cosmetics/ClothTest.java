package dev.skymochi.cosmetics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.IntToDoubleFunction;
import org.junit.jupiter.api.Test;

class ClothTest {
	private static final int HEM = Cloth.POINTS - Cloth.COLS / 2 - 1;
	private static final int RUN = 60;

	/** Moves a player who faces south, with the distance from the start and the height for every tick. */
	private static float[] play(Cloth c, int from, int ticks, IntToDoubleFunction distance, IntToDoubleFunction height, IntToDoubleFunction yaw) {
		for (int i = from; i < from + ticks; i++) {
			float turn = (float) yaw.applyAsDouble(i);
			c.tick(Cloth.frame(turn, 0, 0, false), turn, false, 0, height.applyAsDouble(i), distance.applyAsDouble(i), 1, false);
			checkSound(c.shape(false, 1));
		}
		return c.shape(false, 1);
	}

	private static float[] walk(Cloth c, int ticks, double speed) {
		return play(c, 0, ticks, i -> i * speed, i -> 70, i -> 0);
	}

	/** Jumps over and over, the way people move in SkyBlock. */
	private static double hop(int tick) {
		double t = tick % 12;
		return 70 + 0.42 * t - 0.035 * t * t;
	}

	private static float back(float[] shape) {
		return shape[HEM * 3 + 2] * 16;
	}

	private static float down(float[] shape) {
		return shape[HEM * 3 + 1] * 16;
	}

	private static void checkSound(float[] shape) {
		for (int i = Cloth.COLS; i < Cloth.POINTS; i++) {
			float back = shape[i * 3 + 2] * 16;
			assertTrue(Float.isFinite(back) && back > 2.3F, "point " + i + " is inside the body: " + back);
			assertTrue(shape[i * 3 + 1] * 16 > -1.5F, "point " + i + " is above the shoulders");
			int up = i - Cloth.COLS;
			double d = 16 * Math.sqrt(Math.pow(shape[i * 3] - shape[up * 3], 2) + Math.pow(shape[i * 3 + 1] - shape[up * 3 + 1], 2) + Math.pow(shape[i * 3 + 2] - shape[up * 3 + 2], 2));
			assertTrue(d < 1.7 && d > 0.3, "row " + i / Cloth.COLS + " is stretched to " + d);
		}
	}

	@Test
	void hangsDownWhenStill() {
		float[] s = walk(new Cloth(), 100, 0);
		assertTrue(back(s) < 6, "hem " + back(s));
		assertEquals(16, down(s), 1);
	}

	@Test
	void leansMoreWhenFasterButNeverFliesUp() {
		float still = back(walk(new Cloth(), RUN, 0));
		float walk = back(walk(new Cloth(), RUN, 0.216));
		float sprint = back(walk(new Cloth(), RUN, 0.28));
		// 500 speed in SkyBlock.
		float[] fast = walk(new Cloth(), RUN, 1.4);
		assertTrue(walk > still + 3 && sprint > walk, still + " " + walk + " " + sprint);
		assertTrue(back(fast) > sprint && down(fast) > 6.5F, "hem at " + back(fast) + ", " + down(fast));
	}

	@Test
	void staysCalmWhileHoppingAtFullSpeed() {
		Cloth c = new Cloth();
		play(c, 0, RUN, i -> i * 1.2, ClothTest::hop, i -> 0);
		float[] old = c.shape(false, 1);
		for (int i = RUN; i < RUN * 3; i++) {
			float[] s = play(c, i, 1, t -> t * 1.2, ClothTest::hop, t -> 0);
			double moved = Math.hypot(back(s) - back(old), down(s) - down(old));
			assertTrue(moved < 1.6, "the hem jumped " + moved + " pixels in a tick");
			assertTrue(down(s) > 3, "the hem is at " + down(s));
			old = s;
		}
	}

	@Test
	void comesToRestWithinASecond() {
		Cloth c = new Cloth();
		play(c, 0, RUN, i -> i * 1.2, ClothTest::hop, i -> 0);
		float[] s = play(c, RUN, 25, i -> RUN * 1.2, i -> 70, i -> 0);
		assertTrue(back(s) < 6.5F, "hem " + back(s));
	}

	@Test
	void aTeleportDoesNotMoveIt() {
		Cloth c = new Cloth();
		float before = back(walk(c, RUN, 0));
		float[] s = play(c, RUN, 1, i -> 8, i -> 70, i -> 0);
		assertEquals(before, back(s), 0.5);
		s = play(c, RUN + 1, 10, i -> 8 + (i - RUN) * 12, i -> 70, i -> 0);
		assertEquals(before, back(s), 1);
	}

	@Test
	void survivesFallingAndSpinning() {
		float[] fall = play(new Cloth(), 0, 80, i -> 0, i -> 300 - i * 2, i -> 0);
		assertTrue(down(fall) > 0, "hem at " + down(fall));
		play(new Cloth(), 0, 200, i -> i % 2 * 2, i -> 70 + i % 3, i -> i * 97);
	}
}
