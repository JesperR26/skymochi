package dev.skymochi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skymochi.config.Sizes.Rule;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class RulesTest {
	private final Rule mochi = new Rule(Rule.PLAYER, "Mochi");
	private final Rule party = new Rule(Rule.PLAYER, Rule.PARTY);
	private final Rule zealot = new Rule(Rule.NAME, "zealot");
	private final Rule endermen = new Rule(Rule.KIND, "minecraft:enderman");
	private final List<Rule> all = List.of(endermen, zealot, party, mochi);

	@Test
	void theMostExactRuleCounts() {
		assertSame(mochi, Rules.pick(all, "mochi", true, "minecraft:player", "mochi"));
		assertSame(party, Rules.pick(all, "Rice", true, "minecraft:player", "Rice"));
		assertNull(Rules.pick(all, "Rice", false, "minecraft:player", "Rice"));
		assertSame(zealot, Rules.pick(all, null, false, "minecraft:enderman", "[Lv55] Zealot 13k/13k❤ Enderman"));
		assertSame(endermen, Rules.pick(all, null, false, "minecraft:enderman", "Enderman"));
		zealot.on = false;
		assertSame(endermen, Rules.pick(all, null, false, "minecraft:enderman", "[Lv55] Zealot"));
	}

	@Test
	void understandsRegularExpressions() {
		assertTrue(Rules.matches("/zealot|bruiser/", "[Lv55] Zealot"));
		assertFalse(Rules.matches("/^zealot/", "[Lv55] Zealot"));
		assertFalse(Rules.matches("zealot", ""));
		assertTrue(Rules.works("/a+/"));
		assertFalse(Rules.works("/a(/"));
		assertFalse(Rules.matches("/a(/", "a("));
		assertTrue(Rules.works("a("));
	}

	@Test
	void aSlowOneCannotFreezeTheGame() {
		String name = "a".repeat(60) + "!";
		assertTimeoutPreemptively(Duration.ofSeconds(2), () -> assertFalse(Rules.matches("/(a|aa)+\\1b/", name)));
		assertFalse(Rules.works("/(a|aa)+\\1b/"));
	}

	@Test
	void findsTheNameOfAMob() {
		assertEquals("Zealot", Rules.bare("[Lv55] Zealot 13k/13k❤"));
		assertEquals("Graveyard Zombie", Rules.bare("[Lv1] Graveyard Zombie 100/100❤ Zombie"));
		assertEquals("Ashfang", Rules.bare("﴾ [Lv200] Ashfang ﴿ 50M/50M❤"));
		assertEquals("Banker", Rules.bare("Banker"));
		assertEquals("", Rules.bare("❤"));
	}
}
