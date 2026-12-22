package dev.skymochi.pets;

import dev.skymochi.config.Config;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.hud.AlertHud;
import dev.skymochi.session.Activity;
import dev.skymochi.session.SessionEngine;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Knows which pet is out and warns when it is not one your Autopet rules use for what you are doing. */
public final class PetWatch {
	private static final Pattern AUTOPET = Pattern.compile("^Autopet equipped your \\[Lvl (\\d+)] (?:\\[[^]]*] )?(.+?)! VIEW RULE");
	private static final Pattern SUMMONED = Pattern.compile("^You summoned your (.+?)!$");
	private static final Pattern DESPAWNED = Pattern.compile("^You despawned your (.+?)!$");
	private static final Pattern LEVEL_UP = Pattern.compile("^Your (.+?) leveled up to level (\\d+)!$");
	private static final long GRACE_MS = 5000;

	private static String chatPet = "";
	private static int chatLevel;
	private static long wrongSince;
	private static String warnedFor = "";

	private PetWatch() {
	}

	/** Name without the skin star. */
	private static String name(String s) {
		return Txt.clean(s).replace("✦", "").trim();
	}

	public static void onChat(String text) {
		String plain = Txt.clean(text);
		Matcher m = AUTOPET.matcher(plain);
		if (m.find()) {
			chatLevel = Integer.parseInt(m.group(1));
			chatPet = name(m.group(2));
			if (Config.get().pets.learnFromAutopet && SessionEngine.activity() != Activity.OTHER) learn(SessionEngine.activity(), chatPet);
			return;
		}
		m = SUMMONED.matcher(plain);
		if (m.matches()) {
			chatPet = name(m.group(1));
			chatLevel = 0;
			return;
		}
		if (DESPAWNED.matcher(plain).matches()) {
			chatPet = "";
			chatLevel = 0;
			return;
		}
		m = LEVEL_UP.matcher(plain);
		if (m.matches() && name(m.group(1)).equals(chatPet)) chatLevel = Integer.parseInt(m.group(2));
	}

	/** The active pet. The tab list is the best source, chat the backup when that widget is off. */
	public static String active() {
		return Sky.petName().isEmpty() ? chatPet : Sky.petName();
	}

	public static int level() {
		return Sky.petName().isEmpty() ? chatLevel : Sky.petLevel();
	}

	public static List<String> expected(Activity a) {
		List<String> out = new ArrayList<>();
		for (String s : Config.get().pets.expected.getOrDefault(a.name(), "").split(",")) {
			if (!s.isBlank()) out.add(s.trim());
		}
		return out;
	}

	public static void learn(Activity a, String pet) {
		if (pet.isEmpty()) return;
		List<String> have = expected(a);
		if (have.stream().anyMatch(p -> p.equalsIgnoreCase(pet))) return;
		have.add(pet);
		Config.get().pets.expected.put(a.name(), String.join(", ", have));
		Config.save();
	}

	public static boolean wrong() {
		List<String> want = expected(SessionEngine.activity());
		String now = active();
		return !want.isEmpty() && !now.isEmpty() && want.stream().noneMatch(p -> p.equalsIgnoreCase(now));
	}

	public static void tick() {
		if (!Config.get().pets.ruleCheck || !Sky.onSkyblock() || SessionEngine.paused() || !wrong()) {
			wrongSince = 0;
			if (!wrong()) warnedFor = "";
			return;
		}
		long now = System.currentTimeMillis();
		if (wrongSince == 0) wrongSince = now;
		String key = SessionEngine.activity() + active();
		if (now - wrongSince < GRACE_MS || key.equals(warnedFor)) return;
		warnedFor = key;
		AlertHud.warn("Wrong pet", active() + " is out, " + SessionEngine.activity().label + " uses " + String.join(" or ", expected(SessionEngine.activity())));
	}

	/** Pet Growth for this skill: from the tab list, or added up from the settings. */
	public static double growth(String skill) {
		Config.Pets c = Config.get().pets;
		double own = c.taming + c.crest / 100.0 + c.expBoost + (c.diana ? 25 : 0) + c.otherGrowth + (skill.equals("Combat") ? c.falcon : 0);
		return c.autoGrowth ? Sky.stat("Pet Growth", own) : own;
	}
}
