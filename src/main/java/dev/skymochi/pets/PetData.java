package dev.skymochi.pets;

import com.google.gson.reflect.TypeToken;
import dev.skymochi.core.Resources;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/** Pet XP tables and the profit from levelling. */
public final class PetData {
	public static final List<String> SKILLS = List.of("Combat", "Mining", "Farming", "Fishing", "Foraging", "Enchanting", "Alchemy", "Hunting");

	public record Pet(String type, String name, List<String> rarities) {
	}

	private static class Custom {
		int[] pet_levels;
		Map<String, Integer> rarity_offset;
		Integer max_level;
		Double xp_multiplier;
	}

	private static class Json {
		Map<String, Integer> rarityOffset;
		int[] levels;
		Map<String, Custom> custom;
		Map<String, Pet> pets;
	}

	/** One line of the "most profitable" list. */
	public record Offer(String id, String name, String rarity, int maxLevel, double buy, double sell, double petXp, double skillXp) {
		public double profit() {
			return sell - buy;
		}

		/** Coins per point of skill XP earned with the chosen skill. */
		public double perXp() {
			return profit() / skillXp;
		}
	}

	private static Json data;

	private PetData() {
	}

	private static Json data() {
		if (data == null) data = Resources.load("pets.json", new TypeToken<Json>() {
		});
		return data;
	}

	public static Map<String, Pet> all() {
		return data().pets;
	}

	public static int maxLevel(String id) {
		Custom c = data().custom.get(id);
		return c != null && c.max_level != null ? c.max_level : 100;
	}

	/** Pet XP from level 1 to {@code level}. */
	public static double xpTo(String id, String rarity, int level) {
		Json d = data();
		Custom c = d.custom.get(id);
		int offset = c != null && c.rarity_offset != null ? c.rarity_offset.getOrDefault(rarity, 0) : d.rarityOffset.getOrDefault(rarity, 20);
		double sum = 0;
		for (int i = 0; i < Math.min(level, 100) - 1; i++) sum += d.levels[offset + i];
		if (level > 100 && c != null && c.pet_levels != null) {
			for (int i = 0; i < Math.min(level - 100, c.pet_levels.length); i++) sum += c.pet_levels[i];
		}
		return sum;
	}

	/** Share of skill XP that reaches the pet before Pet Growth. */
	public static double share(String petType, String skill) {
		String s = skill.toUpperCase(java.util.Locale.ROOT);
		if (s.equals("TAMING") || s.equals("CARPENTRY") || petType.equals("GABAGOOL")) return 0;
		boolean strong = s.equals("MINING") || s.equals("FISHING");
		if (petType.equals(s)) return strong ? 1.5 : 1;
		if (petType.equals("ALL")) return strong ? 1.5 : 1;
		if (s.equals("ENCHANTING") || s.equals("ALCHEMY")) return 1.0 / 12;
		return strong ? 0.5 : 1.0 / 3;
	}

	/** Pet XP per point of skill XP. Every point of Pet Growth adds one percent. */
	public static double rate(String id, String skill, double growth) {
		Pet p = data().pets.get(id);
		Custom c = data().custom.get(id);
		double own = c != null && c.xp_multiplier != null ? c.xp_multiplier : 1;
		return p == null ? 0 : share(p.type, skill) * (1 + growth / 100) * own;
	}

	/**
	 * Pets by coins earned per skill XP, best first.
	 *
	 * @param price market price
	 * @param sell  what is left of a sale after tax
	 */
	public static List<Offer> offers(String skill, double growth, ToDoubleFunction<String> price, ToDoubleFunction<String> sell) {
		List<Offer> out = new ArrayList<>();
		for (Map.Entry<String, Pet> e : data().pets.entrySet()) {
			String id = e.getKey();
			double rate = rate(id, skill, growth);
			if (rate <= 0) continue;
			int max = maxLevel(id);
			// Nobody pays more for a lower rarity, so one silly auction there must not look like a profit.
			double cap = Double.MAX_VALUE;
			for (String r : e.getValue().rarities.reversed()) {
				double buy = price.applyAsDouble("LVL_1_" + r + "_" + id);
				double got = Math.min(cap, sell.applyAsDouble("LVL_" + max + "_" + r + "_" + id));
				if (got > 0) cap = got;
				if (buy <= 0 || got <= buy) continue;
				double xp = xpTo(id, r, max);
				out.add(new Offer(id, e.getValue().name, r, max, buy, got, xp, xp / rate));
			}
		}
		out.sort(Comparator.comparingDouble(Offer::perXp).reversed());
		return out;
	}

	/** Finds a pet id from its display name, or an empty string. */
	public static String byName(String name) {
		for (Map.Entry<String, Pet> e : data().pets.entrySet()) {
			if (e.getValue().name.equalsIgnoreCase(name)) return e.getKey();
		}
		return "";
	}
}
