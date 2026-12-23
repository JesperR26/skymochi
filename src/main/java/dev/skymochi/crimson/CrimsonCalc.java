package dev.skymochi.crimson;

import com.google.gson.reflect.TypeToken;
import dev.skymochi.core.Resources;
import java.util.ArrayList;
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
	private static final long[][] PRESTIGE = {{150, 10, 2_000_000}, {800, 20, 5_000_000}, {4_500, 50, 10_000_000}, {25_500, 80, 20_000_000}};

	private record Star(int essence, Map<String, Integer> items) {
	}

	public static final class Materials {
		public final Map<String, Long> items = new LinkedHashMap<>();

		public void add(String id, long n) {
			if (n > 0) items.merge(id, n, Long::sum);
		}

		void addAll(Materials o) {
			o.items.forEach(this::add);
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

	/** One stretch of the way there: a run of stars, or going up a tier. */
	public record Step(String name, Materials cost) {
	}

	/** Every step from one tier and star count to another, for one piece. */
	public static List<Step> steps(String set, String piece, int fromTier, int fromStars, int toTier, int toStars) {
		List<Step> out = new ArrayList<>();
		int stars = fromStars;
		for (int t = fromTier; t < toTier; t++) {
			stars(out, set, piece, t, stars, PRESTIGE_STARS);
			Materials up = new Materials();
			up.add("ESSENCE_CRIMSON", PRESTIGE[t][0]);
			up.add("KUUDRA_TEETH", PRESTIGE[t][1]);
			up.add("SKYBLOCK_COIN", PRESTIGE[t][2]);
			out.add(new Step(TIERS.get(t) + " to " + TIERS.get(t + 1), up));
			stars = 0;
		}
		stars(out, set, piece, toTier, stars, toStars);
		return out;
	}

	private static void stars(List<Step> out, String set, String piece, int tier, int from, int to) {
		Materials m = starring(id(tier, set, piece), from, to);
		if (!m.items.isEmpty()) out.add(new Step(TIERS.get(tier) + " stars " + (from + 1) + " to " + to, m));
	}

	/** Everything from one tier and star count to another, for one piece. */
	public static Materials upgrade(String set, String piece, int fromTier, int fromStars, int toTier, int toStars) {
		Materials m = new Materials();
		for (Step s : steps(set, piece, fromTier, fromStars, toTier, toStars)) m.addAll(s.cost);
		return m;
	}

	/** "Full set" means all four pieces. */
	public static List<String> pieces(String piece) {
		return piece.equals("Full set") ? PIECES.subList(0, 4) : List.of(piece);
	}

	public static Materials upgradeAll(String set, String piece, int fromTier, int fromStars, int toTier, int toStars) {
		Materials m = new Materials();
		for (String p : pieces(piece)) m.addAll(upgrade(set, p, fromTier, fromStars, toTier, toStars));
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
