package dev.skymochi.skills;

import dev.skymochi.config.Config;
import dev.skymochi.core.Menus;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.session.SessionEngine;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Follows skill XP from the action bar and works out the time until the next level. */
public final class Skills {
	public static final List<String> NAMES = List.of("Combat", "Mining", "Farming", "Foraging", "Fishing", "Enchanting", "Alchemy", "Taming", "Carpentry", "Hunting");
	private static final Pattern BAR = Pattern.compile("\\+([\\d,.]+[kKmM]?) (Combat|Mining|Farming|Foraging|Fishing|Enchanting|Alchemy|Taming|Carpentry|Hunting) "
		+ "\\((?:([\\d,.]+[kKmM]?)/([\\d,.]+[kKmM]?)|([\\d.]+)%)\\)");
	private static final Pattern TAB = Pattern.compile("^(" + String.join("|", NAMES) + ") (\\d+): (?:([\\d.]+)%|(MAX)|([\\d,.]+[kKmM]?)/([\\d,.]+[kKmM]?))");
	private static final Pattern MENU = Pattern.compile("^(" + String.join("|", NAMES) + ") (\\d+|[IVXL]+)$");
	private static final Pattern PROGRESS = Pattern.compile("([\\d,.]+[kKmM]?)/([\\d,.]+[kKmM]?)");
	private static final double WINDOW_MS = 10 * 60_000;

	public static class Progress {
		public int level = -1;
		public double current;
		public double next;
		public int target;
	}

	private record Sample(long at, double xp) {
	}

	private static class Data {
		Map<String, Progress> skills = new LinkedHashMap<>();
	}

	private static Data data = new Data();
	private static final Map<String, java.util.ArrayDeque<Sample>> RECENT = new LinkedHashMap<>();
	private static String lastBar = "";
	private static String lastSkill = "";
	private static long lastGain;

	private Skills() {
	}

	public static void load() {
		Data d = Config.readData("skills.json", Data.class);
		if (d != null && d.skills != null) data = d;
	}

	public static void save() {
		Config.write(Config.dir().resolve("skills.json"), data);
	}

	public static Map<String, Progress> all() {
		return data.skills;
	}

	public static Progress progress(String skill) {
		return data.skills.computeIfAbsent(skill, k -> new Progress());
	}

	public static String lastSkill() {
		return lastSkill;
	}

	/** Action bar text without colour codes. */
	public static void onActionBar(String text) {
		Matcher m = BAR.matcher(text);
		if (!m.find()) return;
		// The bar is sent again and again while it fades; only a change means new XP.
		if (m.group().equals(lastBar)) return;
		lastBar = m.group();
		String skill = m.group(2);
		Progress p = progress(skill);
		double gained;
		if (m.group(3) != null) {
			double cur = Txt.num(m.group(3));
			double next = Txt.num(m.group(4));
			gained = gained(p.current, p.next, cur, next, Txt.num(m.group(1)));
			p.current = cur;
			p.next = next;
			int level = next <= 0 ? SkillTable.maxLevel() : SkillTable.levelFromNext(next);
			if (level >= 0) p.level = level;
		} else {
			gained = Txt.num(m.group(1));
			if (p.level >= 0 && p.next <= 0) p.next = SkillTable.need(p.level);
			if (p.next > 0) p.current = p.next * Txt.num(m.group(5)) / 100;
		}
		if (gained <= 0) return;
		lastSkill = skill;
		add(skill, gained);
	}

	/**
	 * XP between two readings of the bar. Falls back to the shown "+x" for the first reading, after a level-up over more than one level, or
	 * after a different profile was loaded.
	 */
	static double gained(double oldCur, double oldNext, double cur, double next, double shown) {
		if (oldNext == next && cur >= oldCur && oldCur > 0) {
			double d = cur - oldCur;
			// Something else added XP while the bar was hidden. Trust the bar for sane jumps only.
			return d > Math.max(shown * 200, 1_000_000) ? shown : d;
		}
		if (oldNext > 0 && next > oldNext && SkillTable.levelFromNext(next) == SkillTable.levelFromNext(oldNext) + 1) return oldNext - oldCur + cur;
		return shown;
	}

	private static void add(String skill, double xp) {
		long now = System.currentTimeMillis();
		lastGain = now;
		RECENT.computeIfAbsent(skill, k -> new java.util.ArrayDeque<>()).add(new Sample(now, xp));
		if (skill.equals("Combat")) SessionEngine.noteCombat();
		SessionEngine.addXp(skill, xp);
	}

	/** XP per hour over the last ten minutes, which reacts faster than the whole session. */
	public static double perHour(String skill) {
		java.util.ArrayDeque<Sample> q = RECENT.get(skill);
		if (q == null) return 0;
		long now = System.currentTimeMillis();
		while (!q.isEmpty() && now - q.peekFirst().at > WINDOW_MS) q.pollFirst();
		if (q.isEmpty()) return 0;
		double sum = 0;
		for (Sample s : q) sum += s.xp;
		double span = Math.max(60_000, Math.min(now, lastGain + 15_000) - q.peekFirst().at);
		return sum * 3_600_000 / span;
	}

	/** Hours until the next level, or infinity without a rate. */
	public static double hoursToNext(String skill) {
		Progress p = progress(skill);
		double rate = perHour(skill);
		return p.next <= 0 || rate <= 0 ? Double.POSITIVE_INFINITY : (p.next - p.current) / rate;
	}

	public static double hoursToTarget(String skill) {
		Progress p = progress(skill);
		double rate = perHour(skill);
		if (p.level < 0 || rate <= 0 || p.target <= p.level) return Double.POSITIVE_INFINITY;
		return SkillTable.remaining(p.level, p.current, p.target) / rate;
	}

	/** Fills in levels from the tab list, for skills that have not been trained yet this session. */
	public static void tick() {
		for (String line : Sky.tab()) {
			Matcher m = TAB.matcher(line);
			if (!m.find()) continue;
			Progress p = progress(m.group(1));
			int level = Integer.parseInt(m.group(2));
			if (level != p.level) {
				p.level = level;
				p.next = SkillTable.need(level);
				p.current = 0;
			}
			if (m.group(4) != null) {
				p.next = 0;
			} else if (m.group(5) != null) {
				p.current = Math.max(p.current, Txt.num(m.group(5)));
			} else if (p.current == 0 && p.next > 0) {
				p.current = p.next * Txt.num(m.group(3)) / 100;
			}
		}
	}

	public static void onMenu(Menus.View v) {
		if (!v.title().equals("Your Skills")) return;
		for (Menus.Entry e : v.items()) {
			Matcher m = MENU.matcher(e.name());
			if (!m.matches()) continue;
			Progress p = progress(m.group(1));
			int level = m.group(2).matches("\\d+") ? Integer.parseInt(m.group(2)) : roman(m.group(2));
			p.level = level;
			p.next = SkillTable.need(level);
			for (String l : e.lore()) {
				Matcher x = PROGRESS.matcher(l);
				if (x.find()) {
					p.current = Txt.num(x.group(1));
					break;
				}
			}
		}
		save();
	}

	static int roman(String s) {
		int total = 0;
		int prev = 0;
		for (int i = s.length() - 1; i >= 0; i--) {
			int v = switch (s.charAt(i)) {
				case 'I' -> 1;
				case 'V' -> 5;
				case 'X' -> 10;
				case 'L' -> 50;
				default -> 0;
			};
			total += v < prev ? -v : v;
			prev = Math.max(prev, v);
		}
		return total;
	}
}
