package dev.skymochi.dungeon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ChestValueTest {
	private static final Map<String, String> IDS = Map.of("Recombobulator 3000", "RECOMBOBULATOR_3000", "Dungeon Chest Key", "DUNGEON_CHEST_KEY");
	private static final Map<String, Double> PRICES = Map.of("RECOMBOBULATOR_3000", 8e6, "ESSENCE_WITHER", 3000.0, "DUNGEON_CHEST_KEY", 200_000.0);

	@Test
	void addsLootAndTakesCosts() {
		ChestValue.Chest c = ChestValue.fromLore("§5Obsidian", List.of("§7Contents", "§6Recombobulator 3000", "§dWither Essence §8x12", "", "§7Cost", "§62,000,000 Coins",
			"§9Dungeon Chest Key", "", "§eClick to open!"), s -> IDS.getOrDefault(s, ""), i -> PRICES.getOrDefault(i, 0.0), true);
		assertEquals(8_036_000, c.loot());
		assertEquals(8_036_000 - 2_000_000 - 200_000, c.profit());
	}

	@Test
	void marksUnknownItemsAndFreeChests() {
		ChestValue.Chest c = ChestValue.fromLore("Wood", List.of("Contents", "Mystery Thing", "", "Cost", "FREE"), s -> "", i -> 0, true);
		assertTrue(c.unknown);
		assertEquals(0, c.profit());
	}
}
