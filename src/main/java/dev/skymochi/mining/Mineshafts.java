package dev.skymochi.mining;

import dev.skymochi.config.Config;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.hud.AlertHud;
import dev.skymochi.session.Activity;
import dev.skymochi.session.SessionEngine;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Judges each Glacite Mineshaft on entry, counts them, and calls out campfires. */
public final class Mineshafts {
	private static final Pattern LOOT_START = Pattern.compile("^(LAPIS|UMBER|TUNGSTEN|VANGUARD) CORPSE LOOT!$");
	private static final Pattern LOOT_LINE = Pattern.compile("^(.+?)(?: x([\\d,]+))?$");

	private static class Data {
		int found;
		int entered;
		Map<String, Integer> types = new LinkedHashMap<>();
		Map<String, Integer> corpses = new LinkedHashMap<>();
		double corpseValue;
	}

	private static Data data = new Data();
	private static Shaft.Type type;
	private static List<Shaft.Corpse> corpses = List.of();
	private static Shaft.Verdict verdict;
	private static long enteredAt;
	private static int campfires;
	private static int alertedFor = -1;
	private static String lootOf;
	private static double lootValue;

	private Mineshafts() {
	}

	public static void load() {
		Data d = Config.readData("mineshafts.json", Data.class);
		if (d != null && d.types != null && d.corpses != null) data = d;
	}

	private static void save() {
		Config.write(Config.dir().resolve("mineshafts.json"), data);
	}

	public static void resetStats() {
		data = new Data();
		save();
	}

	public static boolean inside() {
		return type != null;
	}

	public static Shaft.Type type() {
		return type;
	}

	public static List<Shaft.Corpse> corpses() {
		return corpses;
	}

	public static Shaft.Verdict verdict() {
		return verdict;
	}

	public static int campfiresUsed() {
		return campfires;
	}

	public static int found() {
		return data.found;
	}

	public static int entered() {
		return data.entered;
	}

	public static Map<String, Integer> typeCounts() {
		return data.types;
	}

	public static Map<String, Integer> corpseCounts() {
		return data.corpses;
	}

	public static double corpseValue() {
		return data.corpseValue;
	}

	public static void tick() {
		boolean in = Sky.inArea("Mineshaft") || Sky.location().equals("Glacite Mineshafts");
		if (!in) {
			type = null;
			verdict = null;
			corpses = List.of();
			campfires = 0;
			alertedFor = -1;
			return;
		}
		long now = System.currentTimeMillis();
		if (type == null) {
			type = Shaft.type(Sky.sidebar());
			if (type == null) return;
			enteredAt = now;
			data.entered++;
			data.types.merge(type.label(), 1, Integer::sum);
			save();
		}
		corpses = Shaft.corpses(Sky.tab());
		Config.Mining c = Config.get().mining;
		// The corpse list reaches the tab list a moment after the sidebar changes.
		boolean ready = !corpses.isEmpty() ? now - enteredAt > 700 : now - enteredAt > 4000;
		if (verdict == null && ready) {
			verdict = Shaft.judge(type, corpses, c.shaftTypes, c.shaftCorpses, c.minCorpses, c.crystalAlwaysWorth, c.shaftRule == 1);
			if (c.shaftAlert) {
				String detail = type.label() + ": " + (verdict.worth() ? verdict.reason() : Shaft.describe(corpses) + ", " + verdict.reason());
				if (verdict.worth()) {
					AlertHud.good("Worth it", detail);
				} else {
					AlertHud.bad("Not worth it", detail);
				}
			}
		}
		campfire(c);
	}

	/** Corpses that count towards the campfire plan. */
	public static int planCorpses() {
		if (Config.get().mining.campfireCount == 1) return corpses.size();
		return (int) corpses.stream().filter(Shaft.Corpse::looted).count();
	}

	public static boolean campfiresHere() {
		return type != null && Config.get().mining.campfire && (Config.get().mining.campfireScope == 1 || type.crystal() || type.name().equals("Jasper"));
	}

	public static List<Integer> plan() {
		Config.Mining c = Config.get().mining;
		return CampfirePlan.plan(planCorpses(), c.campfire12, c.campfire3, c.campfire4);
	}

	private static void campfire(Config.Mining c) {
		int cold = Sky.cold();
		if (!campfiresHere()) return;
		List<Integer> plan = plan();
		if (CampfirePlan.due(plan, campfires, cold) && alertedFor < campfires) {
			alertedFor = campfires;
			AlertHud.warn("Campfire now", "Number " + (campfires + 1) + " of " + plan.size() + ", you are at " + cold + " cold");
		}
	}

	public static void onChat(String raw, String text) {
		if (text.startsWith("WOW! You found a Glacite Mineshaft portal!")) {
			data.found++;
			save();
			SessionEngine.touch();
			return;
		}
		if (text.startsWith("The warmth of the campfire reduced your")) {
			campfires++;
			return;
		}
		Matcher m = LOOT_START.matcher(text);
		if (m.matches()) {
			lootOf = Txt.title(m.group(1));
			lootValue = 0;
			return;
		}
		if (lootOf == null) return;
		if (raw.contains("▬")) {
			data.corpses.merge(lootOf, 1, Integer::sum);
			data.corpseValue += lootValue;
			SessionEngine.addDrop(Activity.MINING, lootOf + " corpse", lootValue, -1);
			save();
			lootOf = null;
			return;
		}
		m = LOOT_LINE.matcher(text);
		if (text.isEmpty() || !m.matches()) return;
		String id = ItemNames.id(m.group(1));
		if (!id.isEmpty()) lootValue += Prices.sell(id) * (m.group(2) == null ? 1 : Txt.num(m.group(2)));
	}
}
