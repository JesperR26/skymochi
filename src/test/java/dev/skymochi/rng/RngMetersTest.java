package dev.skymochi.rng;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skymochi.drops.SlayerData;
import dev.skymochi.dungeon.DungeonDrops;
import java.util.List;
import org.junit.jupiter.api.Test;

class RngMetersTest {
	@Test
	void readsOdds() {
		RngMeters.Read r = RngMeters.parse(List.of("§7Odds: §d§lRNGESUS §7(§b0.12%§7)", "§7Slayer XP: §d12,000§5/§d1.5M"));
		assertEquals(0.0012, r.odds(), 1e-12);
		assertEquals(12_000, r.stored());
		assertEquals(1.5e6, r.required());
	}

	@Test
	void usesTheBaseChanceWhenBothAreShown() {
		RngMeters.Read r = RngMeters.parse(List.of("§7Odds: §7§m0.1%§r §b0.25%", "§aSELECTED"));
		assertEquals(0.001, r.odds(), 1e-12);
		assertTrue(r.selected());
	}

	@Test
	void selectedItemGetsUpToThreeTimesTheChance() {
		RngMeters.Meter m = new RngMeters.Meter();
		RngMeters.Item i = new RngMeters.Item();
		i.id = "X";
		i.odds = 0.01;
		i.required = 1000;
		m.items.put("Thing", i);
		assertEquals(10_000, RngMeters.value(m, x -> 1e6, 1), 1e-6);
		m.selected = "Thing";
		m.stored = 500;
		assertEquals(20_000, RngMeters.value(m, x -> 1e6, 1), 1e-6);
		m.stored = 5000;
		assertEquals(1e6, RngMeters.value(m, x -> 1e6, 1), 1e-6, "a full meter is certain");
	}

	@Test
	void theLongRunRateMatchesPlayingItOut() {
		double odds = 0.002;
		int fill = 400;
		var random = new java.util.Random(7);
		long runs = 0;
		int drops = 40_000;
		for (int d = 0; d < drops; d++) {
			for (int i = 0; ; i++) {
				runs++;
				if (i >= fill || random.nextDouble() < odds * (1 + 2.0 * i / fill)) break;
			}
		}
		double played = drops / (double) runs;
		assertEquals(played, RngMeters.selectedRate(odds, fill), played * 0.02);
		assertEquals(1.0 / 401, RngMeters.selectedRate(0, 400), 1e-9, "without any chance only the full meter counts");
	}

	@Test
	void everyFloorKnowsItsDrops() {
		for (String f : DungeonDrops.floorNames()) assertTrue(RngMeters.dungeon(f).items.size() == DungeonDrops.of(f).size() && DungeonDrops.of(f).size() >= 13, f);
		assertEquals(14, DungeonDrops.floorNames().size());
		assertEquals(0.0013, RngMeters.dungeon("M7").items.get("Necron's Handle").odds, 0.0001);
	}

	@Test
	void ranksByProfitAfterTheChestCost() {
		var prices = java.util.Map.of("NECRON_HANDLE", 500e6, "WITHER_SHIELD_SCROLL", 40e6, "RECOMBOBULATOR_3000", 8e6);
		var best = RngMeters.choices(RngMeters.dungeon("M7"), id -> prices.getOrDefault(id, 0.0), 1, DungeonDrops.S_PLUS);
		assertEquals("Necron's Handle", best.getFirst().name());
		assertEquals(400e6, best.getFirst().profit(), 1);
		assertTrue(best.stream().filter(c -> c.name().equals("Wither Shield")).allMatch(c -> c.profit() == 0), "sells for less than the chest asks");
	}

	@Test
	void slayerDropsAreOnTheMeter() {
		var core = RngMeters.slayer(SlayerData.find("Voidgloom Seraph", 4)).items.get("Judgement Core");
		assertEquals(666_666, core.required);
		assertTrue(RngMeters.slayer(SlayerData.find("Sven Packmaster", 5)).items.containsKey("Plasma Nucleus"));
	}

	@Test
	void readsProgressBehindTheBarOfTheSelectedItem() {
		RngMeters.Read r = RngMeters.parse(List.of("§7Odds: §9Rare §7(§8§m1%§r §71.4%)", "", "§7Progress: §d10%", "§d§l§m    §f§l§m      §r §d32,000§5/§d320k", "§a§lSELECTED"));
		assertEquals(32_000, r.stored());
		assertEquals(320_000, r.required());
	}

	@Test
	void totalProfitIsTheAverageWithThatItemSelected() {
		var prices = java.util.Map.of("NECRON_HANDLE", 500e6, "RECOMBOBULATOR_3000", 8e6);
		java.util.function.ToDoubleFunction<String> price = id -> prices.getOrDefault(id, 0.0);
		RngMeters.Meter m = RngMeters.dungeon("M7");
		double base = RngMeters.average(m, "", price, 1, DungeonDrops.S_PLUS) - 2e6;
		MeterProfit p = new MeterProfit("run", "S+ runs", m, RngMeters.choices(m, price, 1, DungeonDrops.S_PLUS), base, 2e6, 0, DungeonDrops.S_PLUS, 1);
		RngMeters.Choice c = p.find("Necron's Handle");
		assertEquals(RngMeters.average(m, "Necron's Handle", price, 1, DungeonDrops.S_PLUS) - 2e6, p.perRun(c), 1);
		assertTrue(p.text(c).endsWith(" per run"), p.text(c));
	}

	@Test
	void showsLossesPerHour() {
		RngMeters.Choice c = new RngMeters.Choice("Rock", new RngMeters.Item(), 0, 0, 1, 1);
		RngMeters.Meter m = new RngMeters.Meter();
		assertEquals("-3.00M/h", new MeterProfit("boss", "bosses", m, List.of(c), -100_000, 0, 30, 1, 1).text(c));
		assertEquals("+3.00M/h", new MeterProfit("boss", "bosses", m, List.of(c), 100_000, 0, 30, 1, 1).text(c));
	}

	@Test
	void metersWithoutRunsShowWhatTheirXpIsWorth() {
		RngMeters.Meter m = new RngMeters.Meter();
		RngMeters.Item i = new RngMeters.Item();
		i.required = 150_000;
		m.items.put("Book", i);
		MeterProfit p = MeterProfit.other(m);
		assertEquals("0 per 1k XP", p.text(p.choices().getFirst()));
	}

	@Test
	void waitingForAnItemAddsUpToTheSameProfit() {
		var prices = java.util.Map.of("NECRON_HANDLE", 500e6, "RECOMBOBULATOR_3000", 8e6);
		java.util.function.ToDoubleFunction<String> price = id -> prices.getOrDefault(id, 0.0);
		RngMeters.Meter m = RngMeters.dungeon("M7");
		double base = RngMeters.average(m, "", price, 1, DungeonDrops.S_PLUS) - 2e6;
		MeterProfit p = new MeterProfit("run", "S+ runs", m, RngMeters.choices(m, price, 1, DungeonDrops.S_PLUS), base, 2e6, 10, DungeonDrops.S_PLUS, 1);
		RngMeters.Choice c = p.find("Necron's Handle");
		MeterProfit.Until u = p.until(c);
		assertEquals(p.perRun(c), u.total() / u.runs(), 1);
		assertEquals(u.runs() * 2e6, u.costs(), 1);
	}

	@Test
	void aFullerMeterMeansAShorterWait() {
		assertEquals(RngMeters.runsUntil(0.001, 1000, 0), 1 / RngMeters.selectedRate(0.001, 1000), 1e-9);
		assertTrue(RngMeters.runsUntil(0.001, 1000, 500) < RngMeters.runsUntil(0.001, 1000, 0));
		assertEquals(1, RngMeters.runsUntil(0.001, 1000, 1000), 1e-9, "a full meter gives it on the next boss");
	}

	@Test
	void lowerTiersOnlyCountWhatTheyDrop() {
		var third = RngMeters.slayer(SlayerData.find("Revenant Horror", 3));
		assertTrue(!third.items.containsKey("Warden Heart") && third.items.containsKey("Revenant Flesh"));
	}
}
