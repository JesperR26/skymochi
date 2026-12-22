package dev.skymochi.fishing;

import dev.skymochi.config.Config;
import dev.skymochi.core.Menus;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.session.Activity;
import dev.skymochi.session.SessionEngine;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

/** Remembers every trophy fish and frog per tier. */
public final class TrophyLog {
	public static final List<String> TIERS = List.of("BRONZE", "SILVER", "GOLD", "DIAMOND");
	private static final Pattern CAUGHT = Pattern.compile("^TROPHY (FISH|FROG)! You caught an? (.+?) (BRONZE|SILVER|GOLD|DIAMOND)!?");
	private static final Pattern TIER_LINE = Pattern.compile("^(Bronze|Silver|Gold|Diamond):? (?:✔|✖)?\\s*\\(?([\\d,]+)?\\)?.*");
	private static final int[] PITY_FISH = {0, 0, 100, 600};
	private static final int[] PITY_FROG = {0, 0, 50, 300};

	private static class Data {
		Map<String, int[]> counts = new LinkedHashMap<>();
	}

	private static Data data = new Data();
	private static long fishingSince;
	private static long lastHook;

	private TrophyLog() {
	}

	public static void load() {
		Data d = Config.readData("trophies.json", Data.class);
		if (d == null || d.counts == null) return;
		d.counts.values().removeIf(c -> c == null || c.length != 4);
		data = d;
	}

	private static void save() {
		Config.write(Config.dir().resolve("trophies.json"), data);
	}

	/** "Obfuscated Fish 1" and "Obfuscated-1" are the same fish. */
	static String canonical(String name) {
		String n = Txt.clean(name).replaceAll("(?i)obfuscated[ -]*(?:fish)?[ -]*(\\d)", "Obfuscated $1").replace("Lava Horse", "Lavahorse");
		for (List<Trophy.Fish> l : List.of(Trophy.FISH, Trophy.FROGS)) {
			for (Trophy.Fish f : l) {
				if (f.name().replaceAll("[ -]", "").equalsIgnoreCase(n.replaceAll("[ -]", ""))) return f.name();
			}
		}
		return n;
	}

	public static int count(String fish, int tier) {
		int[] c = data.counts.get(fish);
		return c == null ? 0 : c[tier];
	}

	public static int total(String fish) {
		int[] c = data.counts.get(fish);
		return c == null ? 0 : c[0] + c[1] + c[2] + c[3];
	}

	/** Highest tier caught, 0 for none up to 4 for diamond. */
	public static int best(String fish) {
		for (int t = 3; t >= 0; t--) {
			if (count(fish, t) > 0) return t + 1;
		}
		return 0;
	}

	/** Names whose best tier is below {@code tier} (1 bronze to 4 diamond). */
	public static Set<String> missing(Collection<String> names, int tier) {
		Set<String> out = new LinkedHashSet<>();
		for (String n : names) {
			if (best(n) < tier) out.add(n);
		}
		return out;
	}

	/** Catches of this fish until the tier is certain, or 0 when unknown or already caught. */
	public static int pityLeft(String fish, int tier, boolean frog) {
		if (count(fish, tier) > 0) return 0;
		int need = (frog && !fish.equals("Common Frog") ? PITY_FROG : PITY_FISH)[tier];
		return need == 0 ? 0 : Math.max(1, need - total(fish));
	}

	public static void onChat(String text) {
		Matcher m = CAUGHT.matcher(text);
		if (!m.find()) return;
		String name = canonical(m.group(2));
		int tier = TIERS.indexOf(m.group(3));
		data.counts.computeIfAbsent(name, k -> new int[4])[tier]++;
		save();
		SessionEngine.noteFishing();
		SessionEngine.addKills(Activity.FISHING, 1);
		if (tier >= 2) SessionEngine.addDrop(Activity.FISHING, name + " " + Txt.title(m.group(3)), 0, -1);
	}

	/** Odger and the frog collector list your totals, which fills in everything caught before the mod was installed. */
	public static void onMenu(Menus.View v) {
		if (!v.title().contains("Trophy Fish") && !v.title().contains("Trophy Frog")) return;
		boolean changed = false;
		for (Menus.Entry e : v.items()) {
			String name = canonical(e.name());
			boolean known = Trophy.names(Trophy.FISH).contains(name) || Trophy.names(Trophy.FROGS).contains(name);
			if (!known) continue;
			int[] c = new int[4];
			boolean any = false;
			for (String l : e.lore()) {
				Matcher m = TIER_LINE.matcher(l);
				if (!m.matches()) continue;
				any = true;
				if (m.group(2) != null) c[TIERS.indexOf(m.group(1).toUpperCase(java.util.Locale.ROOT))] = (int) Txt.num(m.group(2));
			}
			if (any) {
				data.counts.put(name, c);
				changed = true;
			}
		}
		if (changed) save();
	}

	public static void tick(Minecraft mc) {
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		if (mc.player.fishing != null) {
			if (now - lastHook > 60_000) fishingSince = now;
			lastHook = now;
			SessionEngine.noteFishing();
		}
	}

	/** Minutes of fishing without a longer break. */
	public static double minutesFishing() {
		return System.currentTimeMillis() - lastHook > 60_000 ? 0 : (System.currentTimeMillis() - fishingSince) / 60_000.0;
	}

	public static boolean here() {
		return Sky.inArea("Crimson Isle", "Lotus Atoll") && System.currentTimeMillis() - lastHook < 60_000 && lastHook > 0;
	}

	public static boolean frogs() {
		return Sky.inArea("Lotus Atoll");
	}

	/** What the check boxes ask for, narrowed to missing ones when that is switched on. */
	public static Set<String> wanted(boolean frog) {
		Config.Fishing c = Config.get().fishing;
		List<String> all = Trophy.names(frog ? Trophy.FROGS : Trophy.FISH);
		Set<String> picked = frog ? c.wantFrogs : c.wantFish;
		Collection<String> base = picked.isEmpty() ? all : picked;
		return c.onlyMissing ? missing(base, c.minTier) : new LinkedHashSet<>(base);
	}

	public static List<Trophy.Spot> spots(boolean frog) {
		Set<String> want = wanted(frog);
		if (want.isEmpty()) return List.of();
		return Trophy.rank(frog ? Trophy.FROGS : Trophy.FISH, want, Config.get().fishing.have);
	}
}
