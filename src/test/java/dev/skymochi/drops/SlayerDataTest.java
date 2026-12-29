package dev.skymochi.drops;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SlayerDataTest {
	/** The meter needs what 1 / chance bosses of 500 XP give, so a typo in either number shows up here. */
	@Test
	void chancesMatchTheMeter() {
		for (SlayerData.Boss b : SlayerData.bosses()) {
			if (b.tier() != 4 || b.boss().startsWith("Riftstalker")) continue;
			for (SlayerData.Drop d : b.drops()) {
				double xp = SlayerData.meterXp(b.boss(), d.id());
				// Shards and dyes have half the chance or less below tier 5.
				if (xp == 0 || d.id().startsWith("DYE_") || d.id().equals("SLAYER_DISCOUNT")) continue;
				assertEquals(500 / d.chance(), xp, xp * 0.03, b.label() + " " + d.name());
			}
		}
	}

	@Test
	void runesBooksAndShardsHaveTheirPriceId() {
		for (SlayerData.Boss b : SlayerData.bosses()) {
			Set<String> seen = new HashSet<>();
			for (SlayerData.Drop d : b.drops()) {
				String id = d.priceId();
				assertTrue(seen.add(d.name()), b.label() + " has two of " + d.name());
				assertTrue(d.chance() > 0 && d.chance() <= 1, d.name());
				if (d.name().endsWith(" Rune")) assertTrue(id.startsWith("RUNE_"), id);
				if (d.name().endsWith(" Shard")) assertTrue(id.startsWith("ATTRIBUTE_SHARD_"), id);
				if (d.name().matches(".* [IV]+")) assertTrue(id.startsWith("ENCHANTMENT_"), id);
			}
		}
	}

	@Test
	void knownNumbers() {
		SlayerData.Boss v = SlayerData.find("Voidgloom Seraph", 4);
		assertNotNull(v);
		SlayerData.Drop core = v.drops().stream().filter(d -> d.id().equals("JUDGEMENT_CORE")).findFirst().orElseThrow();
		assertEquals(0.00075, core.chance(), 1e-12);
		SlayerData.Drop sphere = v.drops().stream().filter(d -> d.id().equals("NULL_SPHERE")).findFirst().orElseThrow();
		assertEquals(48, sphere.count(), 1e-9);
	}

	@Test
	void magicFindOnlyHelpsRareDrops() {
		assertEquals(0.002, SlayerData.withMagicFind("Voidgloom Seraph", 0.001, 2), 1e-12);
		assertEquals(0.1, SlayerData.withMagicFind("Revenant Horror", 0.1, 2), 1e-12);
		assertEquals(0.01, SlayerData.withMagicFind("Riftstalker Bloodfiend", 0.01, 2), 1e-12);
	}
}
