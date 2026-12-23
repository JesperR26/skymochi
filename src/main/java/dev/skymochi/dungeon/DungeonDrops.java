package dev.skymochi.dungeon;

import com.google.gson.reflect.TypeToken;
import dev.skymochi.core.Resources;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The rare drops of every floor, with the score that fills the RNG meter and what they add to the chest. */
public final class DungeonDrops {
	/** Meter score of an S+ run. One run in {@code score / 300} drops the item, which is how the game sets both numbers. */
	public static final double S_PLUS = 300;
	private static Map<String, List<Drop>> floors;

	/** @param guaranteeOnly dyes, whose chance is far lower than their score suggests */
	public record Drop(String id, double score, double cost, boolean guaranteeOnly) {
		public double odds() {
			return guaranteeOnly ? 0 : S_PLUS / score;
		}
	}

	private DungeonDrops() {
	}

	private static Map<String, List<Drop>> floors() {
		if (floors == null) floors = Resources.load("dungeon_drops.json", new TypeToken<Map<String, List<Drop>>>() {
		});
		return floors;
	}

	/** F1 to F7 and M1 to M7. */
	public static List<String> floorNames() {
		return new ArrayList<>(floors().keySet());
	}

	public static List<Drop> of(String floor) {
		return floors().getOrDefault(floor, List.of());
	}
}
