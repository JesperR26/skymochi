package dev.skymochi.crimson;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CrimsonCalcTest {
	@Test
	void everyPieceIsKnown() {
		for (String s : CrimsonCalc.SETS) {
			for (String p : CrimsonCalc.PIECES.subList(0, 4)) {
				for (int t = 0; t < 5; t++) assertTrue(CrimsonCalc.maxStars(CrimsonCalc.id(t, s, p)) >= 10, CrimsonCalc.id(t, s, p));
			}
		}
	}

	@Test
	void splitsStarRangesExactly() {
		String id = CrimsonCalc.id(1, "Crimson", "Helmet");
		long all = CrimsonCalc.starring(id, 0, 10).get("ESSENCE_CRIMSON");
		assertEquals(all, CrimsonCalc.starring(id, 0, 4).get("ESSENCE_CRIMSON") + CrimsonCalc.starring(id, 4, 10).get("ESSENCE_CRIMSON"));
		assertTrue(CrimsonCalc.starring(id, 7, 7).items.isEmpty());
	}

	@Test
	void prestigeNeedsTenStarsThenStartsOver() {
		var up = CrimsonCalc.upgrade("Aurora", "Boots", 0, 10, 1, 0);
		assertEquals(150, up.get("ESSENCE_CRIMSON"));
		assertEquals(10, up.get("KUUDRA_TEETH"));
		assertEquals(2_000_000, up.get("SKYBLOCK_COIN"));
		var fromZero = CrimsonCalc.upgrade("Aurora", "Boots", 0, 0, 1, 0);
		assertEquals(150 + CrimsonCalc.starring("AURORA_BOOTS", 0, 10).get("ESSENCE_CRIMSON"), fromZero.get("ESSENCE_CRIMSON"));
	}

	@Test
	void everyTierHasItsCoinFee() {
		assertEquals(10_000_000, CrimsonCalc.upgrade("Terror", "Helmet", 2, 10, 3, 0).get("SKYBLOCK_COIN"));
		assertEquals(20_000_000, CrimsonCalc.upgrade("Terror", "Helmet", 3, 10, 4, 0).get("SKYBLOCK_COIN"));
	}

	@Test
	void stepsAddUpToTheTotal() {
		var total = CrimsonCalc.upgradeAll("Crimson", "Full set", 0, 3, 4, 15);
		var sum = new CrimsonCalc.Materials();
		for (String p : CrimsonCalc.pieces("Full set")) CrimsonCalc.steps("Crimson", p, 0, 3, 4, 15).forEach(s -> s.cost().items.forEach(sum::add));
		assertEquals(sum.items, total.items);
		assertTrue(total.get("HEAVY_PEARL") > 0 && total.get("KUUDRA_TEETH") > 0);
	}

	@Test
	void recognisesHeldGear() {
		assertArrayEquals(new int[]{0, 1, 3}, CrimsonCalc.split("FIERY_CRIMSON_CHESTPLATE"));
		assertArrayEquals(new int[]{3, 3, 0}, CrimsonCalc.split("HOLLOW_BOOTS"));
		assertNull(CrimsonCalc.split("HYPERION"));
	}
}
