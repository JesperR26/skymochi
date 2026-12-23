package dev.skymochi.drops;

import com.google.gson.reflect.TypeToken;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Resources;
import dev.skymochi.core.Txt;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Base drop chances per slayer boss and tier, and what starting each one costs. */
public final class SlayerData {
	private static final int[] COST = {2_000, 7_500, 20_000, 50_000, 100_000};
	private static final int[] COST_BLAZE = {10_000, 25_000, 60_000, 150_000};
	private static final int[] XP = {5, 25, 100, 500, 1500};
	private static final int[] XP_VAMPIRE = {10, 25, 60, 120, 150};
	private static List<Boss> bosses;
	private static Map<String, Map<String, Double>> meter;

	private SlayerData() {
	}

	public record Drop(String id, String name, double chance) {
	}

	public record Boss(String id, String boss, int tier, List<Drop> drops) {
		public String label() {
			return boss + " " + Txt.roman(tier);
		}
	}

	private record Json(List<Boss> bosses, Map<String, Map<String, Double>> meter) {
	}

	public static List<Boss> bosses() {
		if (bosses == null) {
			Json j = Resources.load("slayer_drops.json", new TypeToken<Json>() {
			});
			meter = j.meter;
			bosses = j.bosses;
		}
		return bosses;
	}

	/** Slayer XP that guarantees a drop on the RNG meter, or 0 when it is not on there. */
	public static double meterXp(String boss, String id) {
		bosses();
		return meter.getOrDefault(boss, Map.of()).getOrDefault(id, 0.0);
	}

	/** Some drops are listed without the level that prices need. */
	public static String priceId(Drop d) {
		if (Prices.get(d.id) > 0) return d.id;
		String id = ItemNames.id(d.name);
		return id.isEmpty() ? d.id : id;
	}

	public static Boss find(String name, int tier) {
		for (Boss b : bosses()) {
			if (b.boss.equalsIgnoreCase(name) && b.tier == tier) return b;
		}
		return null;
	}

	public static List<String> bossNames() {
		Set<String> names = new LinkedHashSet<>();
		for (Boss b : bosses()) names.add(b.boss);
		return new ArrayList<>(names);
	}

	/** Every drop of a boss at its best tier, rarest first. */
	public static Map<String, Drop> dropsFor(String bossName) {
		Map<String, Drop> best = new LinkedHashMap<>();
		for (Boss b : bosses()) {
			if (!b.boss.equalsIgnoreCase(bossName)) continue;
			for (Drop d : b.drops) best.merge(d.id, d, (x, y) -> y.chance > x.chance ? y : x);
		}
		List<Drop> sorted = new ArrayList<>(best.values());
		sorted.sort(Comparator.comparingDouble(Drop::chance));
		Map<String, Drop> out = new LinkedHashMap<>();
		for (Drop d : sorted) out.put(d.id, d);
		return out;
	}

	public static Set<String> defaultTracked() {
		Set<String> out = new LinkedHashSet<>();
		for (Boss b : bosses()) {
			for (Drop d : b.drops) {
				if (d.chance < 0.005 && !d.id.startsWith("DYE_") && !d.id.equals("SLAYER_DISCOUNT")) out.add(d.id);
			}
		}
		return out;
	}

	/** Coins to start a quest. Vampire quests cost motes, not coins. */
	public static int cost(String boss, int tier) {
		if (boss.startsWith("Riftstalker")) return 0;
		int[] t = boss.startsWith("Inferno") ? COST_BLAZE : COST;
		return tier < 1 || tier > t.length ? 0 : t[tier - 1];
	}

	public static int xp(String boss, int tier) {
		int[] t = boss.startsWith("Riftstalker") ? XP_VAMPIRE : XP;
		return tier < 1 || tier > t.length ? 0 : t[tier - 1];
	}
}
