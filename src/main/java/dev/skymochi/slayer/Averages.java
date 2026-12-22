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
