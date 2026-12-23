package dev.skymochi.fishing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TrophyTest {
	@Test
	void volcanoIsBestForEverything() {
		List<Trophy.Spot> s = Trophy.rank(Trophy.FISH, Set.of(), Set.of());
		assertEquals("Blazing Volcano", s.getFirst().place());
		assertEquals(List.of("Blobfish", "Lavahorse", "Volcanic Stonefish"), Trophy.names(s.getFirst().fish()));
	}

	@Test
	void onlyWantedFishCount() {
		List<Trophy.Spot> s = Trophy.rank(Trophy.FISH, Set.of("Moldfin", "Karate Fish"), Set.of());
		assertEquals(Set.of("Dojo", "Mystic Marsh", "Scarleton"), Set.copyOf(s.stream().map(Trophy.Spot::place).toList()));
	}

	@Test
	void setupsAddFishButOnlyOneBait() {
		List<Trophy.Spot> s = Trophy.rank(Trophy.FISH, Set.of(), Set.of(Trophy.GEYSER, Trophy.CORRUPTED_BAIT, Trophy.OBF1_BAIT));
		Trophy.Spot best = s.getFirst();
		assertEquals("Blazing Volcano", best.place());
		List<String> names = Trophy.names(best.fish());
		assertTrue(names.contains("Steaming-Hot Flounder"));
		assertTrue(names.contains("Obfuscated 1") ^ names.contains("Obfuscated 2"));
	}

	@Test
	void goldenFishTimer() {
		assertEquals(0, Trophy.goldenChance(7));
		assertEquals(0.5, Trophy.goldenChance(10));
		assertEquals(1, Trophy.goldenChance(20));
	}

	@Test
	void namesFromChatMatch() {
		assertEquals("Obfuscated 1", TrophyLog.canonical("Obfuscated Fish 1"));
		assertEquals("Steaming-Hot Flounder", TrophyLog.canonical("Steaming-Hot Flounder"));
		assertEquals("Lavahorse", TrophyLog.canonical("Lava Horse"));
	}

	@Test
	void importsFromSkyHanni() {
		var json = new com.google.gson.Gson().fromJson("""
			{"storage":{"players":{"abc-1":{"profiles":{"mango":{"crimsonIsle":{"trophyFishes":{
			"steaminghotflounder":{"BRONZE":4,"GOLD":1},"obfuscatedfish1":{"SILVER":2},"unknownthing":{"BRONZE":1}}}}}}}}}""", com.google.gson.JsonObject.class);
		var counts = TrophyLog.readSkyHanni(json, "abc-1", "Mango");
		assertEquals(Set.of("Steaming-Hot Flounder", "Obfuscated 1"), counts.keySet());
		assertEquals(4, counts.get("Steaming-Hot Flounder")[0]);
		assertEquals(1, counts.get("Steaming-Hot Flounder")[2]);
		assertTrue(TrophyLog.readSkyHanni(json, "abc-1", "Kiwi").isEmpty());
	}

	@Test
	void everyPlaceHasAWaypoint() {
		for (List<Trophy.Fish> all : List.of(Trophy.FISH, Trophy.FROGS)) {
			for (Trophy.Fish f : all) {
				for (String place : f.places()) assertTrue(place.equals(Trophy.ANY) || TrophySpots.known(place), place);
			}
		}
	}
}
