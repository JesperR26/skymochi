package dev.skymochi.mining;

/** How many hits and shots Bal takes. Every hit does exactly one damage, and Bal has 200 health. */
public final class BalMath {
	public static final int HEALTH = 200;
	/** Without a Wither Cloak only one hit counts per 0.3 seconds, no matter how fast you attack. */
	public static final double HIT_LIMIT = 0.3;
	private static final double STACK_SECONDS = 0.2;
	private static final int FULL_STACKS = 10;

	/**
	 * @param terminator   three arrows per shot instead of one hit
	 * @param terrorPieces Terror armor pieces worn; two or more shoot two extra arrows at ten stacks
	 * @param cloak        attacking with a Wither Cloak active, which removes the hit limit
	 * @param perSecond    clicks or shots per second
	 */
	public record Setup(boolean terminator, int terrorPieces, boolean cloak, double perSecond) {
	}

	/** @param uses clicks or shots, not hits */
	public record Result(int hits, int uses, double seconds, double hitsPerUse) {
	}

	private BalMath() {
	}

	public static Result solve(double health, Setup s) {
		int hits = (int) Math.ceil(Math.max(0, health));
		double rate = Math.max(0.1, s.perSecond);
		int base = s.terminator ? 3 : 1;
		boolean hydra = s.terminator && s.terrorPieces >= 2;
		double full = base + (hydra ? 2 : 0);
		if (!s.cloak) {
			// Extra arrows land inside the same 0.3 s window and do nothing.
			double perUse = Math.min(1, 1 / (rate * HIT_LIMIT));
			double seconds = hits * Math.max(HIT_LIMIT, 1 / rate);
			return new Result(hits, (int) Math.ceil(seconds * rate), seconds, perUse);
		}
		double left = hits;
		double uses = 0;
		if (hydra) {
			// Stacks build at most one per 0.2 s, and no faster than arrows land.
			double stacksPerUse = Math.min(base, 1 / (rate * STACK_SECONDS));
			double ramp = Math.ceil(FULL_STACKS / stacksPerUse);
			double rampHits = ramp * base;
			if (rampHits >= left) return new Result(hits, (int) Math.ceil(left / base), Math.ceil(left / base) / rate, base);
			left -= rampHits;
			uses += ramp;
		}
		uses += Math.ceil(left / full);
		return new Result(hits, (int) uses, uses / rate, full);
	}
}
