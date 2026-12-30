package dev.skymochi.music;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The words of one song, or why there are none. */
public record Lyrics(State state, List<Line> lines) {
	public enum State {
		LOADING, READY, NOT_TIMED, INSTRUMENTAL, NONE, FAILED
	}

	/** @param text empty for a part without singing */
	public record Line(long ms, String text) {
	}

	private static final Pattern STAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
	private static final Pattern OFFSET = Pattern.compile("\\[offset:\\s*([+-]?\\d{1,6})\\s*]", Pattern.CASE_INSENSITIVE);
	/** Some files also time every word. */
	private static final Pattern WORD_STAMP = Pattern.compile("<\\d{1,3}:\\d{1,2}(?:[.:]\\d{1,3})?>\\s?");

	public static Lyrics of(State state) {
		return new Lyrics(state, List.of());
	}

	/** Reads the LRC format: lines that start with one or more times in square brackets. */
	public static Lyrics timed(String lrc) {
		List<Line> out = new ArrayList<>();
		long offset = 0;
		for (String raw : lrc.split("\\R")) {
			String s = raw.strip();
			Matcher o = OFFSET.matcher(s);
			if (o.matches()) {
				offset = Long.parseLong(o.group(1));
				continue;
			}
			Matcher m = STAMP.matcher(s);
			List<Long> times = new ArrayList<>();
			int end = 0;
			while (m.find(end) && m.start() == end) {
				times.add(ms(m));
				end = m.end();
				while (end < s.length() && s.charAt(end) == ' ') end++;
			}
			String text = WORD_STAMP.matcher(s.substring(end)).replaceAll("").strip();
			for (long t : times) out.add(new Line(t, text));
		}
		if (out.stream().allMatch(l -> l.text.isEmpty())) return of(State.NONE);
		// A positive offset means the words come sooner.
		long shift = offset;
		return new Lyrics(State.READY, out.stream().map(l -> new Line(Math.max(0, l.ms - shift), l.text)).sorted(Comparator.comparingLong(Line::ms)).toList());
	}

	private static long ms(Matcher m) {
		String fraction = m.group(3) == null ? "0" : m.group(3);
		// ".5", ".50" and ".500" are the same.
		long part = Math.round(Double.parseDouble("0." + fraction) * 1000);
		return (Long.parseLong(m.group(1)) * 60 + Long.parseLong(m.group(2))) * 1000 + part;
	}

	/** Which line is sung, or -1 before the first one. */
	public int at(long ms) {
		int lo = 0;
		int hi = lines.size();
		while (lo < hi) {
			int mid = (lo + hi) / 2;
			if (lines.get(mid).ms <= ms) lo = mid + 1;
			else hi = mid;
		}
		return lo - 1;
	}
}
