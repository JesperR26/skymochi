package dev.skymochi.safari;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One safari run: throws, failed tries and catches with their times. No Minecraft classes. */
public final class SafariLog {
	private static final Pattern CAUGHT = Pattern.compile("^CAPTURE! You (?:caught an?|found the) (SPARKLING )?(.+?)(?: and |, and |!)");
	private static final Pattern ESCAPED = Pattern.compile("^(?:The |Oh no! The )?(.+?) (?:escaped|broke free|broke out|got away)\\b");
	/** A capsule that misses comes back in about five seconds, so after this a missing capsule was a failed try. */
	static final long RESOLVE_MS = 8000;

	public record Catch(String critter, boolean sparkling, long at, double afterThrow, int tries) {
	}

	private record Throw(String critter, long at, boolean masterful) {
	}

	private final Map<String, Integer> failed = new HashMap<>();
	private final Map<String, Integer> counts = new LinkedHashMap<>();
	private final List<Catch> catches = new ArrayList<>();
	private final Deque<Throw> pending = new ArrayDeque<>();
	private long start;
	private String lastResult = "";
	private long lastResultAt;

	public void start(long now) {
		failed.clear();
		counts.clear();
		catches.clear();
		pending.clear();
		start = now;
		lastResult = "";
	}

	public long started() {
		return start;
	}

	public void thrown(String critter, boolean masterful, long now) {
		pending.addLast(new Throw(critter, now, masterful));
	}

	/** A capsule came back without a catch: the throw missed and does not count as a try. */
	public void returned(long now) {
		if (pending.isEmpty()) return;
		pending.pollFirst();
		result("Missed, the capsule came back", now);
	}

	/** Returns the catch when this message announces one. */
	public Catch onChat(String text, long now) {
		Matcher m = CAUGHT.matcher(text);
		if (m.find()) {
			Critters.Critter c = Critters.find(m.group(2));
			String name = c == null ? m.group(2).trim() : c.name();
			double after = 0;
			// Prefer the throw aimed at this critter, else the oldest one.
			Throw hit = null;
			for (Throw t : pending) {
				if (name.equals(t.critter)) {
					hit = t;
					break;
				}
			}
			if (hit == null) hit = pending.peekFirst();
			if (hit != null) {
				after = (now - hit.at) / 1000.0;
				pending.remove(hit);
			}
			int tries = failed.getOrDefault(name, 0) + 1;
			failed.remove(name);
			counts.merge(name, 1, Integer::sum);
			Catch done = new Catch(name, m.group(1) != null, now, after, tries);
			catches.add(done);
			result("Caught " + name, now);
			return done;
		}
		m = ESCAPED.matcher(text);
		if (m.find()) {
			Critters.Critter c = Critters.find(m.group(1));
			if (c != null) {
				pending.pollFirst();
				fail(c.name(), now);
			}
		}
		return null;
	}

	/** Turns throws that never came back into failed tries. */
	public void tick(long now) {
		for (Iterator<Throw> i = pending.iterator(); i.hasNext(); ) {
			Throw t = i.next();
			if (now - t.at < RESOLVE_MS) continue;
			i.remove();
			if (t.critter != null && !t.masterful) fail(t.critter, now);
		}
	}

	private void fail(String critter, long now) {
		failed.merge(critter, 1, Integer::sum);
		result(critter + " got away", now);
	}

	private void result(String s, long now) {
		lastResult = s;
		lastResultAt = now;
	}

	public String lastResult(long now) {
		return now - lastResultAt < 6000 ? lastResult : "";
	}

	/** Seconds since the oldest throw still in the air, or -1. */
	public double inAir(long now) {
		return pending.isEmpty() ? -1 : (now - pending.peekFirst().at) / 1000.0;
	}

	public int failed(String critter) {
		return failed.getOrDefault(critter, 0);
	}

	public int count(String critter) {
		return counts.getOrDefault(critter, 0);
	}

	public int kinds() {
		return counts.size();
	}

	public List<Catch> catches() {
		return catches;
	}

	/** Time into the run of the first catch of this critter, or -1. */
	public double caughtAt(String critter) {
		for (Catch c : catches) {
			if (c.critter.equals(critter)) return (c.at - start) / 1000.0;
		}
		return -1;
	}
}
