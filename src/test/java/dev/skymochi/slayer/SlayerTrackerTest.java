package dev.skymochi.slayer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SlayerTrackerTest {
	@Test
	void recognizesDiscounts() {
		assertEquals(1, SlayerTracker.priceFactor(100_000, 100_000));
		assertEquals(0.96, SlayerTracker.priceFactor(95_700, 100_000), "a mob gave 300 coins in the same moment");
		assertEquals(0.5, SlayerTracker.priceFactor(50_000, 100_000));
		assertEquals(0.475, SlayerTracker.priceFactor(23_750, 50_000));
		assertEquals(0, SlayerTracker.priceFactor(1_200, 50_000), "too little to be the quest");
		assertEquals(0, SlayerTracker.priceFactor(2_000_000, 50_000), "something else was bought");
		assertEquals(0, SlayerTracker.priceFactor(500, 0), "vampires cost no coins");
	}

	@Test
	void otherLootLeavesOutTheDropTable() {
		Map<String, Double> price = Map.of("ENCHANTED_ENDER_PEARL", 200.0, "NULL_SPHERE", 100.0);
		double v = SlayerTracker.otherLoot(Map.of("ENCHANTED_ENDER_PEARL", 10), Map.of("ENCHANTED_ENDER_PEARL", 25, "NULL_SPHERE", 64), Set.of("NULL_SPHERE"),
			id -> price.getOrDefault(id, 0.0));
		assertEquals(3000, v, 1e-9);
	}

	@Test
	void oneLongBreakDoesNotCountAsSpeed() {
		Averages a = new Averages();
		for (double s : new double[] {60, 70, 65, 540}) a.add(s, 20);
		assertEquals(65, a.typical(), 1e-9);
	}
}
