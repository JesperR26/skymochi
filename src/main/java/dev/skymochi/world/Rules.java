package dev.skymochi.world;

import dev.skymochi.config.Config;
import dev.skymochi.config.Sizes;
import dev.skymochi.config.Sizes.Rule;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

/** Finds the rule for someone or something. The most exact one counts, so their order does not matter. */
public final class Rules {
	private static final Map<String, Optional<Pattern>> PATTERNS = new HashMap<>();

	private Rules() {
	}

	/**
	 * @param player the name of a real player, or null for anything else
	 * @param kind the id of the kind of mob, such as minecraft:zombie
	 * @param names every name it goes by, also the ones that float above it
	 */
	static Rule pick(List<Rule> rules, String player, boolean party, String kind, String names) {
		Rule best = null;
		int bestRank = Integer.MAX_VALUE;
		for (Rule r : rules) {
			if (!r.on) continue;
			int rank = rank(r, player, party, kind, names);
			if (rank < bestRank) {
				best = r;
				bestRank = rank;
			}
		}
		return best;
	}

	private static int rank(Rule r, String player, boolean party, String kind, String names) {
		return switch (r.by) {
			case Rule.PLAYER -> player == null ? Integer.MAX_VALUE : r.who.equalsIgnoreCase(player) ? 0 : party && r.who.equals(Rule.PARTY) ? 1 : Integer.MAX_VALUE;
			case Rule.NAME -> matches(r.who, names) ? 2 : Integer.MAX_VALUE;
			default -> r.who.equals(kind) ? 3 : Integer.MAX_VALUE;
		};
	}

	/** Text anywhere in the name, or a regular expression between slashes. */
	static boolean matches(String text, String names) {
		if (names.isEmpty()) return false;
		if (!isPattern(text)) return names.toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT));
		Optional<Pattern> p = pattern(text);
		if (p.isEmpty()) return false;
		try {
			return p.get().matcher(new Limited(names, new int[1])).find();
		} catch (IllegalStateException tooSlow) {
			PATTERNS.put(text, Optional.empty());
			return false;
		}
	}

	/** A few regular expressions take forever. One from a stranger's code must not freeze the game. */
	private record Limited(CharSequence text, int[] looks) implements CharSequence {
		private static final int MOST = 50_000;

		@Override
		public char charAt(int i) {
			if (++looks[0] > MOST) throw new IllegalStateException();
			return text.charAt(i);
		}

		@Override
		public int length() {
			return text.length();
		}

		@Override
		public CharSequence subSequence(int from, int to) {
			return new Limited(text.subSequence(from, to), looks);
		}

		@Override
		public String toString() {
			return text.toString();
		}
	}

	/** The name of a SkyBlock mob without its level, health and icons: "[Lv15] ❤ Zombie 100/100❤" is "Zombie". */
	static String bare(String names) {
		String s = names.replaceAll("\\[Lv\\d+]", " ").replaceAll("[\\d.,]+[kMB]?(?:/[\\d.,]+[kMB]?)? ?❤", " ");
		String longest = "";
		for (String part : s.split("[^\\p{L}\\p{N} '_-]+| {2,}")) {
			String t = part.strip();
			if (t.length() > longest.length()) longest = t;
		}
		return longest;
	}

	public static boolean isPattern(String text) {
		return text.length() > 2 && text.startsWith("/") && text.endsWith("/");
	}

	/** Whether the game can make sense of it. */
	public static boolean works(String text) {
		return !isPattern(text) || pattern(text).isPresent();
	}

	private static Optional<Pattern> pattern(String text) {
		if (PATTERNS.size() > 500) PATTERNS.clear();
		return PATTERNS.computeIfAbsent(text, t -> {
			try {
				return Optional.of(Pattern.compile(t.substring(1, t.length() - 1), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
			} catch (PatternSyntaxException e) {
				return Optional.empty();
			}
		});
	}

	/** Puts a rule on top. One for the same player or mob stays the only one. */
	public static void add(Rule r) {
		Sizes s = Config.get().sizes;
		s.on = true;
		for (Rule old : s.rules) {
			if (old.by == r.by && old.who.equalsIgnoreCase(r.who)) {
				s.rules.remove(old);
				s.rules.addFirst(old);
				return;
			}
		}
		s.rules.addFirst(r);
	}

	/** Whether any rule needs to know the names of things. */
	static boolean needNames(Sizes s) {
		return s.rules.stream().anyMatch(r -> r.on && r.by == Rule.NAME);
	}
}
