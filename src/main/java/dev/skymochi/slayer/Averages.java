package dev.skymochi.slayer;

import java.util.ArrayDeque;
import java.util.Deque;

/** Mean of the last few timings. */
public final class Averages {
	private final Deque<Double> last = new ArrayDeque<>();

	public void add(double seconds, int keep) {
		last.addLast(seconds);
		while (last.size() > keep) last.removeFirst();
	}

	public double mean() {
		return last.stream().mapToDouble(Double::doubleValue).average().orElse(0);
	}

	/** The mean without the odd one that took more than three times as long as usual, such as a break in between. */
	public double typical() {
		if (last.size() < 3) return mean();
		double most = 3 * last.stream().sorted().skip(last.size() / 2).findFirst().orElse(0.0);
		return last.stream().mapToDouble(Double::doubleValue).filter(v -> v <= most).average().orElse(0);
	}

	public double latest() {
		return last.isEmpty() ? 0 : last.peekLast();
	}

	public int size() {
		return last.size();
	}

	public void clear() {
		last.clear();
	}
}
