package dev.skymochi.skills;

import com.google.gson.reflect.TypeToken;
import dev.skymochi.core.Resources;
import java.util.Map;

/** XP needed per skill level. */
public final class SkillTable {
	private static double[] skill;
	private static double[] catacombs;

	private SkillTable() {
	}

	private static void load() {
		if (skill != null) return;
		Map<String, Object> raw = Resources.load("leveling.json", new TypeToken<Map<String, Object>>() {
		});
		catacombs = array(raw.get("catacombs"));
		skill = array(raw.get("skill"));
	}

	private static double[] array(Object o) {
		return ((java.util.List<?>) o).stream().mapToDouble(x -> ((java.lang.Number) x).doubleValue()).toArray();
	}

	public static int maxLevel() {
		load();
		return skill.length;
	}

	/** XP to go from {@code level} to the next one. */
	public static double need(int level) {
		load();
		return level < 0 || level >= skill.length ? 0 : skill[level];
	}

	/** Finds the level from the "next" number in "(1,234/5,000)", which is different for every level. */
	public static int levelFromNext(double next) {
		load();
		for (int i = 0; i < skill.length; i++) {
			if (Math.abs(skill[i] - next) <= skill[i] * 0.004) return i;
		}
		return -1;
	}

	/** XP still needed to reach {@code target}, given the progress inside the current level. */
	public static double remaining(int level, double progress, int target) {
		load();
		double sum = -progress;
		for (int i = level; i < Math.min(target, skill.length); i++) sum += skill[i];
		return Math.max(0, sum);
	}

	public static double catacombsNeed(int level) {
		load();
		return level < 0 || level >= catacombs.length ? 0 : catacombs[level];
	}
}
