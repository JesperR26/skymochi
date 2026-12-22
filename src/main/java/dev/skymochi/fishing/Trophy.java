package dev.skymochi.fishing;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Which spot gives the most of the trophies you still want. */
public final class Trophy {
	/** Something you can catch: its chance, where, and what you need to have or do. */
	public record Fish(String name, double chance, Set<String> places, Set<String> needs, String tip) {
	}

	/** A spot with every wanted fish it can give at once. */
	public record Spot(String place, Set<String> setup, List<Fish> fish, double total) {
	}

	public static final String ANY = "Anywhere";

	// Requirements that can be ticked.
	public static final String CORRUPTED_BAIT = "Corrupted Bait";
	public static final String OBF1_BAIT = "Obfuscated 1 as bait";
	public static final String OBF2_BAIT = "Obfuscated 2 as bait";
	public static final String STARTER_ROD = "Starter Lava Rod";
	public static final String MANA = "1,200+ mana";
	public static final String ERUPTION = "Volcano just erupted";
	public static final String GEYSER = "Fish next to a geyser";
	public static final String SULPHUR = "Fish next to sulphur ore";
	public static final String LOW_BOBBER = "Bobber 8 below you";
	public static final String SLOW = "Wait 20s per catch";
	public static final String LONG = "Fish for 8+ minutes";

	public static final List<String> FISH_NEEDS = List.of(GEYSER, SULPHUR, LOW_BOBBER, SLOW, LONG, ERUPTION, CORRUPTED_BAIT, OBF1_BAIT, OBF2_BAIT, STARTER_ROD, MANA);

	public static final String LILY = "Lily Pads to combine";
	public static final String MIDAIR = "Reel in while midair";
	public static final String RAIN = "Raining";
	public static final String WORMHOLE = "Fish in a Wormhole";
	public static final String BLESSING = "Active Blessing";
	public static final String SWEATER = "Red Sweater";
	public static final String UNDERWATER = "Stand underwater";
	public static final String LEAVES = "Stand on leaves";
	public static final String FLYING = "Able to fly";
	public static final List<String> FROG_NEEDS = List.of(MIDAIR, RAIN, UNDERWATER, LEAVES, WORMHOLE, BLESSING, SWEATER, FLYING, LILY);

	public static final List<Fish> FISH = List.of(
		new Fish("Blobfish", 25, Set.of(ANY), Set.of(), "Any lava on the isle"),
		new Fish("Lavahorse", 4, Set.of(ANY), Set.of(), "Any lava on the isle"),
		new Fish("Gusher", 20, Set.of("Blazing Volcano"), Set.of(ERUPTION), "10 to 15 minutes after an eruption"),
		new Fish("Steaming-Hot Flounder", 20, Set.of("Blazing Volcano"), Set.of(GEYSER), "Bobber within 2 blocks of a geyser"),
		new Fish("Flyfish", 8, Set.of("Blazing Volcano"), Set.of(LOW_BOBBER), "Bobber at least 8 blocks below you"),
		new Fish("Volcanic Stonefish", 4, Set.of("Blazing Volcano"), Set.of(), "Anywhere in the volcano"),
		new Fish("Sulphur Skitter", 30, Set.of(ANY), Set.of(SULPHUR), "Bobber within 4 blocks of sulphur ore"),
		new Fish("Obfuscated 1", 25, Set.of(ANY), Set.of(CORRUPTED_BAIT), "Corrupted Bait"),
		new Fish("Obfuscated 2", 20, Set.of(ANY), Set.of(OBF1_BAIT), "Obfuscated 1 as bait"),
		new Fish("Obfuscated 3", 10, Set.of(ANY), Set.of(OBF2_BAIT), "Obfuscated 2 as bait"),
		new Fish("Slugfish", 15, Set.of(ANY), Set.of(SLOW), "Bobber out for 20 seconds, 10 with a level 100 Slug pet"),
		new Fish("Mana Ray", 1.2, Set.of(ANY), Set.of(MANA), "About 1% per 1,000 mana, from 1,200 mana"),
		new Fish("Vanille", 8, Set.of(ANY), Set.of(STARTER_ROD), "Starter Lava Rod without enchantments"),
		new Fish("Karate Fish", 2, Set.of("Dojo"), Set.of(), "Lava at the Dojo"),
		new Fish("Moldfin", 2, Set.of("Mystic Marsh", "Scarleton"), Set.of(), "Mystic Marsh or Scarleton"),
		new Fish("Skeleton Fish", 2, Set.of("Burning Desert", "Dragontail"), Set.of(), "Burning Desert or Dragontail"),
		new Fish("Soul Fish", 2, Set.of("Stronghold"), Set.of(), "Around the Stronghold"),
		new Fish("Golden Fish", 0, Set.of(ANY), Set.of(LONG), "After 8 minutes of fishing without a break; certain after 12"));

	public static final List<Fish> FROGS = List.of(
		new Fish("Common Frog", 25, Set.of(ANY), Set.of(), "Anywhere"),
		new Fish("Leap Frog", 20, Set.of(ANY), Set.of(MIDAIR), "Be in the air when you reel in"),
		new Fish("Wetlands Frog", 15, Set.of(ANY), Set.of(RAIN), "While it rains"),
		new Fish("Reality Hopper Frog", 10, Set.of("Wormholes"), Set.of(WORMHOLE), "In a Wormhole"),
		new Fish("Blessed Frog", 10, Set.of("Lotus Eater's Cave"), Set.of(BLESSING), "Throw a Frogcoin into the cave water first"),
		new Fish("Bullfrog", 5, Set.of(ANY), Set.of(SWEATER), "Wear the Red Sweater"),
		new Fish("Sea Frog", 5, Set.of(ANY), Set.of(UNDERWATER), "Stand underwater"),
		new Fish("Cave Frog", 2, Set.of("Lotus Eater's Cave"), Set.of(), "In the Lotus Eater's Cave"),
		new Fish("Highlands Frog", 2, Set.of("Lotus Highlands"), Set.of(), "On the Lotus Highlands"),
		new Fish("Tree Frog", 2, Set.of(ANY), Set.of(LEAVES), "Stand on leaves"),
		new Fish("Puddle Jumper Frog", 100, Set.of(ANY), Set.of(FLYING), "While flying, or from a sea creature"),
		new Fish("Exploding Frog", 100, Set.of(ANY), Set.of(LILY), "Combine Lily Pads until they explode"));

	private static final List<String> FISH_PLACES = List.of("Blazing Volcano", "Dojo", "Mystic Marsh", "Scarleton", "Burning Desert", "Dragontail", "Stronghold");
	private static final List<String> FROG_PLACES = List.of("Lotus Eater's Cave", "Lotus Highlands", "Wormholes");
	/** Only one bait fits on the hook, and the Starter Lava Rod is the only rod in hand. */
	private static final List<Set<String>> EXCLUSIVE = List.of(Set.of(CORRUPTED_BAIT, OBF1_BAIT, OBF2_BAIT), Set.of(UNDERWATER, MIDAIR, LEAVES, FLYING));

	private Trophy() {
	}

	public static List<String> names(List<Fish> all) {
		return all.stream().map(Fish::name).toList();
	}

	/**
	 * Best spots first.
	 *
	 * @param wanted names you are after; empty means everything
	 * @param have   ticked requirements
	 */
	public static List<Spot> rank(List<Fish> all, Collection<String> wanted, Collection<String> have) {
		List<String> places = new ArrayList<>();
		places.add(ANY);
		places.addAll(all == FROGS ? FROG_PLACES : FISH_PLACES);
		List<Spot> out = new ArrayList<>();
		for (String place : places) {
			for (Set<String> setup : setups(have)) {
				List<Fish> here = new ArrayList<>();
				Set<String> used = new LinkedHashSet<>();
				double total = 0;
				for (Fish f : all) {
					if (!wanted.isEmpty() && !wanted.contains(f.name)) continue;
					if (!f.places.contains(ANY) && !f.places.contains(place)) continue;
					if (!setup.containsAll(f.needs)) continue;
					here.add(f);
					used.addAll(f.needs);
					total += f.chance;
				}
				if (here.isEmpty()) continue;
				here.sort(Comparator.comparingDouble(Fish::chance).reversed());
				out.add(new Spot(place, used, here, total));
			}
		}
		// Same place with the same or fewer fish adds nothing.
		Map<String, Spot> best = new LinkedHashMap<>();
		out.sort(Comparator.<Spot>comparingInt(s -> s.fish.size()).thenComparingDouble(Spot::total).reversed());
		for (Spot s : out) {
			boolean covered = false;
			for (Spot b : best.values()) {
				covered |= (b.place.equals(s.place) || s.place.equals(ANY)) && b.fish.containsAll(s.fish);
			}
			if (!covered) best.put(s.place + s.setup, s);
		}
		return new ArrayList<>(best.values());
	}

	/** Every way to pick one from each group of things that exclude each other. */
	private static List<Set<String>> setups(Collection<String> have) {
		List<Set<String>> out = new ArrayList<>();
		Set<String> free = new LinkedHashSet<>(have);
		EXCLUSIVE.forEach(free::removeAll);
		out.add(free);
		for (Set<String> group : EXCLUSIVE) {
			List<Set<String>> next = new ArrayList<>();
			for (Set<String> base : out) {
				boolean any = false;
				for (String option : group) {
					if (!have.contains(option)) continue;
					Set<String> s = new LinkedHashSet<>(base);
					s.add(option);
					next.add(s);
					any = true;
				}
				if (!any) next.add(base);
			}
			out = next;
		}
		return out;
	}

	/** Chance per catch of the Golden Fish after fishing non-stop for this long. */
	public static double goldenChance(double minutes) {
		return Math.clamp((minutes - 8) / 4, 0, 1);
	}
}
