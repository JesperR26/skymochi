package dev.skymochi.safari;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class SafariLogTest {
	@Test
	void listsAllCritters() {
		assertEquals(37, Critters.all().size());
		assertEquals("Flitter", Critters.find("Lv5 Yubat").name());
		assertEquals("Mantis Shrimp", Critters.find("a Mantis Shrimp!").name());
		assertNull(Critters.find("Zombie"));
	}

	@Test
	void guaranteeComesOnTheLastTry() {
		assertEquals(0.5, Critters.Rarity.RARE.chance(0));
		assertEquals(0.5, Critters.Rarity.RARE.chance(1));
		assertEquals(1, Critters.Rarity.RARE.chance(2));
		assertEquals(0.05, Critters.Rarity.LEGENDARY.chance(18));
		assertEquals(1, Critters.Rarity.LEGENDARY.chance(19));
		assertEquals(1, Critters.Rarity.COMMON.chance(0));
	}

	@Test
	void capsulesThatDoNotComeBackAreFailedTries() {
		SafariLog l = new SafariLog();
		l.start(0);
		l.thrown("Gemzie", false, 1000);
		l.tick(4000);
		assertEquals(0, l.failed("Gemzie"));
		l.tick(1000 + SafariLog.RESOLVE_MS);
		assertEquals(1, l.failed("Gemzie"));
		l.thrown("Gemzie", false, 20_000);
		l.returned(25_000);
		l.tick(60_000);
		assertEquals(1, l.failed("Gemzie"));
	}

	@Test
	void catchGivesTimeAndResetsTheCount() {
		SafariLog l = new SafariLog();
		l.start(0);
		l.thrown("Gemzie", false, 1000);
		l.tick(10_000);
		l.thrown("Gemzie", false, 20_000);
		SafariLog.Catch c = l.onChat("CAPTURE! You caught a Gemzie and gained 2x Gemzie Shard!", 22_500);
		assertNotNull(c);
		assertEquals(2.5, c.afterThrow());
		assertEquals(2, c.tries());
		assertEquals(0, l.failed("Gemzie"));
		assertEquals(22.5, l.caughtAt("Gemzie"));
		l.tick(60_000);
		assertEquals(0, l.failed("Gemzie"));
	}

	@Test
	void readsEveryKindOfCaptureMessage() {
		SafariLog l = new SafariLog();
		l.start(0);
		assertEquals("Hideyho", l.onChat("CAPTURE! You found the Hideyho, and gained 4x Hideyho Shard!", 1).critter());
		assertEquals("Macaw", l.onChat("CAPTURE! You caught a SPARKLING Macaw and received a Rainbow Feather and 1x Macaw Shard!", 2).critter());
		assertEquals("Areita", l.onChat("CAPTURE! You caught an Areita and gained an Areita Shard!", 3).critter());
		assertEquals(3, l.kinds());
		assertNull(l.onChat("LOOT SHARE! You received an Areita Shard from Someone catching a Areita!", 4));
	}
}
