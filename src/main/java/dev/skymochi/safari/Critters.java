package dev.skymochi.safari;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The 37 Critter Safari critters and their catch chances. */
public final class Critters {
	public enum Rarity {
		COMMON("Common", 1.0, 1, 0xFFFFFFFF),
		UNCOMMON("Uncommon", 0.75, 2, 0xFF55FF55),
		RARE("Rare", 0.5, 3, 0xFF7C8CFF),
		EPIC("Epic", 0.25, 5, 0xFFC65CFF),
		LEGENDARY("Legendary", 0.05, 20, 0xFFFFAA00);

		public final String label;
		public final double chance;
		/** The try that always works. */
		public final int guaranteed;
		public final int color;

		Rarity(String label, double chance, int guaranteed, int color) {
			this.label = label;
			this.chance = chance;
			this.guaranteed = guaranteed;
			this.color = color;
		}

		/** Chance of the next throw after {@code failed} failed ones. */
		public double chance(int failed) {
			return failed + 1 >= guaranteed ? 1 : chance;
		}

		public int triesLeft(int failed) {
			return Math.max(1, guaranteed - failed);
		}
	}

	public record Critter(String name, String biome, Rarity rarity) {
	}

	public static final List<String> BIOMES = List.of("Cavern", "Forest", "Haunted", "Icy");
	private static final Map<String, Critter> ALL = new LinkedHashMap<>();

	static {
		add("Cavern", Rarity.COMMON, "Cavernfish", "Flitter", "Shyworm");
		add("Cavern", Rarity.UNCOMMON, "Driftling");
		add("Cavern", Rarity.RARE, "Chuckwalla", "Rockmite", "Scrappy", "Snoozle");
		add("Cavern", Rarity.EPIC, "Gemzie");
		add("Forest", Rarity.COMMON, "Foxtrot");
		add("Forest", Rarity.UNCOMMON, "Honeybug", "Treefrog", "Woodchucker", "Bluebird");
		add("Forest", Rarity.RARE, "Hideonfloor", "Fluffling", "Parakeet");
		add("Forest", Rarity.LEGENDARY, "Macaw");
		add("Haunted", Rarity.UNCOMMON, "Solsnatcher", "Areita", "Bloodbat", "Litterbug", "Duplico", "Gazer");
		add("Haunted", Rarity.RARE, "Hideonwall", "Hideyho", "Gimmiegold");
		add("Haunted", Rarity.LEGENDARY, "Doomspiral");
		add("Icy", Rarity.COMMON, "Strongarm", "Tepid");
		add("Icy", Rarity.UNCOMMON, "Polaris", "Shuddersquid");
		add("Icy", Rarity.RARE, "Billygoat", "Mantis Shrimp", "Nozzlenose", "Troodon");
		add("Icy", Rarity.LEGENDARY, "Wumpa");
	}

	private Critters() {
	}

	private static void add(String biome, Rarity r, String... names) {
		for (String n : names) ALL.put(n, new Critter(n, biome, r));
	}

	public static List<Critter> all() {
		return new ArrayList<>(ALL.values());
	}

	public static List<Critter> in(String biome) {
		return ALL.values().stream().filter(c -> c.biome.equals(biome)).toList();
	}

	/** Matches a name from chat or a nametag. "Yubat" is what the game sometimes calls the Flitter. */
	public static Critter find(String text) {
		for (Critter c : ALL.values()) {
			if (java.util.regex.Pattern.compile("(?i)\\b" + java.util.regex.Pattern.quote(c.name) + "\\b").matcher(text).find()) return c;
		}
		return text.contains("Yubat") ? ALL.get("Flitter") : null;
	}
}
