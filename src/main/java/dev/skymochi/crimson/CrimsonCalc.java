package dev.skymochi.crimson;

import com.google.gson.reflect.TypeToken;
import dev.skymochi.core.Resources;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Adds up what it takes to star and prestige Crimson Isle gear. */
public final class CrimsonCalc {
	public static final List<String> SETS = List.of("Crimson", "Aurora", "Terror", "Hollow", "Fervor");
	public static final List<String> PIECES = List.of("Helmet", "Chestplate", "Leggings", "Boots", "Full set");
	public static final List<String> TIERS = List.of("Basic", "Hot", "Burning", "Fiery", "Infernal");
	/** Stars a piece needs before it can go up a tier. Going up removes them. */
	public static final int PRESTIGE_STARS = 10;
	/** Essence, teeth and coins to leave each tier. */
	private static final long[][] PRESTIGE = {{150, 10, 2_000_000}, {800, 20, 5_000_000}, {4_500, 50, 0}, {25_500, 80, 0}};

	private record Star(int essence, Map<String, Integer> items) {
	}

	public static final class Materials {
		public final Map<String, Long> items = new LinkedHashMap<>();
		/** A tier-up is included whose coin fee could not be confirmed. */
		public boolean feeUnknown;

		public void add(String id, long n) {
			if (n > 0) items.merge(id, n, Long::sum);
		}

		void addAll(Materials o) {
			o.items.forEach(this::add);
			feeUnknown |= o.feeUnknown;
		}

		public long get(String id) {
			return items.getOrDefault(id, 0L);
		}
	}

	private static Map<String, List<Star>> stars;

	private CrimsonCalc() {
	}

	private static Map<String, List<Star>> stars() {
		if (stars == null) stars = Resources.load("crimson_stars.json", new TypeToken<Map<String, List<Star>>>() {
		});
		return stars;
	}

	/** "Hot" + "Crimson" + "Helmet" is HOT_CRIMSON_HELMET. */
	public static String id(int tier, String set, String piece) {
		String base = set.toUpperCase(java.util.Locale.ROOT) + "_" + piece.toUpperCase(java.util.Locale.ROOT);
		return tier == 0 ? base : TIERS.get(tier).toUpperCase(java.util.Locale.ROOT) + "_" + base;
	}

	public static boolean known(String id) {
		return stars().containsKey(id);
	}

	public static int maxStars(String id) {
		List<Star> s = stars().get(id);
		return s == null ? 0 : s.size();
	}

	/** Materials for stars {@code from}+1 up to {@code to}. */
	public static Materials starring(String id, int from, int to) {
		Materials m = new Materials();
		List<Star> s = stars().get(id);
		if (s == null) return m;
		for (int i = Math.max(0, from); i < Math.min(to, s.size()); i++) {
			m.add("ESSENCE_CRIMSON", s.get(i).essence);
			s.get(i).items.forEach(m::add);
		}
		return m;
	}

	/**
	 * Everything from one tier and star count to another, for one piece.
	 *
	 * @param fieryFee    coins you paid or expect to pay for Burning to Fiery, 0 when unknown
	 * @param infernalFee the same for Fiery to Infernal
	 */
	public static Materials upgrade(String set, String piece, int fromTier, int fromStars, int toTier, int toStars, long fieryFee, long infernalFee) {
		Materials m = new Materials();
		int stars = fromStars;
		for (int t = fromTier; t < toTier; t++) {
			m.addAll(starring(id(t, set, piece), stars, PRESTIGE_STARS));
			m.add("ESSENCE_CRIMSON", PRESTIGE[t][0]);
			m.add("KUUDRA_TEETH", PRESTIGE[t][1]);
			long fee = t == 2 ? fieryFee : t == 3 ? infernalFee : PRESTIGE[t][2];
			m.add("SKYBLOCK_COIN", fee);
			if (fee == 0) m.feeUnknown = true;
			stars = 0;
		}
		m.addAll(starring(id(toTier, set, piece), stars, toStars));
		return m;
	}

	public static Materials upgradeAll(String set, String piece, int fromTier, int fromStars, int toTier, int toStars, long fieryFee, long infernalFee) {
		if (!piece.equals("Full set")) return upgrade(set, piece, fromTier, fromStars, toTier, toStars, fieryFee, infernalFee);
		Materials m = new Materials();
		for (String p : PIECES.subList(0, 4)) m.addAll(upgrade(set, p, fromTier, fromStars, toTier, toStars, fieryFee, infernalFee));
		return m;
	}

	/** Splits HOT_CRIMSON_HELMET into set, piece and tier, or returns null for other gear. */
	public static int[] split(String id) {
		for (int s = 0; s < SETS.size(); s++) {
			for (int p = 0; p < 4; p++) {
				for (int t = 0; t < TIERS.size(); t++) {
					if (id(t, SETS.get(s), PIECES.get(p)).equals(id)) return new int[]{s, p, t};
				}
			}
		}
		return null;
	}
}
