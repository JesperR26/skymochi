package dev.skymochi.pets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PetDataTest {
	@Test
	void knownXpTotals() {
		assertEquals(25_353_230, PetData.xpTo("GRIFFIN", "LEGENDARY", 100));
		assertEquals(5_624_785, PetData.xpTo("GRIFFIN", "COMMON", 100));
		assertEquals(210_255_385, PetData.xpTo("GOLDEN_DRAGON", "LEGENDARY", 200), 1);
		assertEquals(0, PetData.xpTo("GRIFFIN", "LEGENDARY", 1));
	}

	@Test
	void ratesByType() {
		assertEquals(1, PetData.share("COMBAT", "Combat"));
		assertEquals(1.5, PetData.share("MINING", "Mining"));
		assertEquals(1.0 / 3, PetData.share("COMBAT", "Farming"));
		assertEquals(0.5, PetData.share("COMBAT", "Mining"));
		assertEquals(1.0 / 12, PetData.share("COMBAT", "Alchemy"));
		assertEquals(0, PetData.share("COMBAT", "Taming"));
	}

	@Test
	void everyPointOfGrowthIsOnePercent() {
		double base = PetData.rate("GRIFFIN", "Combat", 0);
		assertEquals(base * 1.6, PetData.rate("GRIFFIN", "Combat", 60), 1e-9);
	}

	@Test
	void aLowerRarityIsNeverWorthMore() {
		Map<String, Double> p = Map.of("LVL_1_RARE_GRIFFIN", 1e6, "LVL_100_RARE_GRIFFIN", 500e6, "LVL_1_LEGENDARY_GRIFFIN", 10e6, "LVL_100_LEGENDARY_GRIFFIN", 12e6);
		List<PetData.Offer> o = PetData.offers("Combat", 0, k -> p.getOrDefault(k, 0.0), k -> p.getOrDefault(k, 0.0));
		assertEquals(11e6, o.stream().filter(x -> x.rarity().equals("RARE")).findFirst().orElseThrow().profit());
	}

	@Test
	void ranksByProfitPerXp() {
		Map<String, Double> p = Map.of("LVL_1_LEGENDARY_GRIFFIN", 10e6, "LVL_100_LEGENDARY_GRIFFIN", 40e6, "LVL_1_LEGENDARY_ENDERMAN", 10e6, "LVL_100_LEGENDARY_ENDERMAN", 20e6);
		List<PetData.Offer> o = PetData.offers("Combat", 0, k -> p.getOrDefault(k, 0.0), k -> p.getOrDefault(k, 0.0));
		assertEquals(2, o.size());
		assertEquals("GRIFFIN", o.getFirst().id());
		assertEquals(30e6 / 25_353_230, o.getFirst().perXp(), 1e-6);
		assertTrue(PetData.offers("Taming", 0, k -> 1, k -> 2).isEmpty());
	}
}
