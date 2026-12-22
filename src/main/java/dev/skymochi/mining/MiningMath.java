package dev.skymochi.mining;

import java.util.ArrayList;
import java.util.List;

/** Hypixel's mining speed formula: ticks = round(30 * strength / speed), never below 4 except for an instant break. */
public final class MiningMath {
	public static final int SOFT_CAP = 4;
	private static final int SHOWN_TICKS = 30;

	/** Lowest speed that breaks the block in this many ticks. */
	public record Threshold(int ticks, int speed) {
	}

	private MiningMath() {
	}

	/** Speed above which the block breaks at once. Ores, gemstones and metals need twice as much as plain blocks. */
	public static int instantSpeed(int strength, boolean ore) {
		return strength * (ore ? 60 : 30) + 1;
	}

	/** Ticks to break, or 0 for an instant break. */
	public static int ticks(int strength, double speed, boolean ore) {
		if (speed <= 0) return Integer.MAX_VALUE;
		if (speed >= instantSpeed(strength, ore)) return 0;
		return Math.max(SOFT_CAP, (int) Math.round(30.0 * strength / speed));
	}

	/** Lowest whole speed that rounds to at most {@code ticks}. */
	public static int speedFor(int strength, int ticks) {
		// round(x) <= t means x < t + 0.5, so speed must be above 30 * strength / (t + 0.5).
		return (int) Math.floor(30.0 * strength / (ticks + 0.5)) + 1;
	}

	/** Every threshold from slow to fast, ending with the instant break. */
	public static List<Threshold> thresholds(int strength, boolean ore) {
		List<Threshold> out = new ArrayList<>();
		for (int t = SHOWN_TICKS; t >= SOFT_CAP; t--) out.add(new Threshold(t, speedFor(strength, t)));
		out.add(new Threshold(0, instantSpeed(strength, ore)));
		return out;
	}

	/** The next threshold above this speed, or null when nothing faster exists. */
	public static Threshold next(int strength, double speed, boolean ore) {
		int now = ticks(strength, speed, ore);
		if (now == 0) return null;
		if (now <= SOFT_CAP) return new Threshold(0, instantSpeed(strength, ore));
		return new Threshold(now - 1, speedFor(strength, now - 1));
	}
}
