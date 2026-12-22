package dev.skymochi.mining;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class MiningTest {
	@Test
	void everyThresholdIsTheFirstSpeedThatReachesIt() {
		for (int strength : new int[]{30, 500, 2500, 3000, 3500, 4000, 5600, 6000}) {
			for (MiningMath.Threshold t : MiningMath.thresholds(strength, true)) {
				assertEquals(t.ticks(), MiningMath.ticks(strength, t.speed(), true), strength + " at " + t);
				assertTrue(MiningMath.ticks(strength, t.speed() - 1, true) != t.ticks(), strength + " just below " + t);
			}
		}
	}

	@Test
	void knownBreakTimes() {
		// 30 * 4000 / 4000 = 30 ticks for Jasper at 4,000 speed.
		assertEquals(30, MiningMath.ticks(4000, 4000, true));
		assertEquals(4, MiningMath.ticks(4000, 40_000, true));
		assertEquals(0, MiningMath.ticks(4000, 240_001, true));
	}

	@Test
	void nextThresholdIsFaster() {
		MiningMath.Threshold n = MiningMath.next(4000, 4000, true);
		assertEquals(29, n.ticks());
		assertTrue(n.speed() > 4000);
		assertNull(MiningMath.next(4000, 300_000, true));
	}

	@Test
	void readsShaft() {
		Shaft.Type t = Shaft.type(List.of("SKYBLOCK", "12/22/26 m12A JASP_C"));
		assertEquals("Jasper Crystal shaft", t.label());
		assertNull(Shaft.type(List.of("12/22/26 m12A DWARVEN")));
		List<Shaft.Corpse> c = Shaft.corpses(List.of("Frozen Corpses:", " Lapis: NOT LOOTED", " Umber: LOOTED", " Lapis: LOOTED"));
		assertEquals("3 corpses: 2 Lapis, 1 Umber", Shaft.describe(c));
		assertEquals(2, c.stream().filter(Shaft.Corpse::looted).count());
	}

	@Test
	void judgesShaft() {
		Shaft.Type ruby = new Shaft.Type("RUBY_1", "Ruby", false);
		Shaft.Type jasper = new Shaft.Type("JASP_1", "Jasper", false);
		List<Shaft.Corpse> two = List.of(new Shaft.Corpse("Lapis", false), new Shaft.Corpse("Lapis", false));
		assertFalse(Shaft.judge(ruby, two, Set.of("Jasper"), Set.of("Vanguard"), 3, true, false).worth());
		assertTrue(Shaft.judge(ruby, two, Set.of("Jasper"), Set.of("Vanguard"), 2, true, false).worth());
		assertTrue(Shaft.judge(jasper, List.of(), Set.of("Jasper"), Set.of("Vanguard"), 3, true, false).worth());
		assertFalse(Shaft.judge(jasper, List.of(), Set.of("Jasper"), Set.of("Vanguard"), 3, true, true).worth());
	}

	@Test
	void campfiresFollowTheCorpses() {
		assertEquals(List.of(), CampfirePlan.plan(0, "50", "40, 60", "30, 50, 70"));
		assertEquals(List.of(50), CampfirePlan.plan(1, "50", "40, 60", "30, 50, 70"));
		assertEquals(List.of(50), CampfirePlan.plan(2, "50", "40, 60", "30, 50, 70"));
		assertEquals(List.of(40, 60), CampfirePlan.plan(3, "50", "40, 60", "30, 50, 70"));
		assertEquals(List.of(30, 50, 70), CampfirePlan.plan(4, "50", "40, 60", "30, 50, 70"));
		assertFalse(CampfirePlan.due(List.of(40, 60), 0, 39));
		assertTrue(CampfirePlan.due(List.of(40, 60), 0, 40));
		assertFalse(CampfirePlan.due(List.of(40, 60), 1, 59));
		assertFalse(CampfirePlan.due(List.of(40, 60), 2, 99));
	}

	@Test
	void ordersAndSharesRoutes() {
		Route.Point start = new Route.Point(0, 0, 0, "start");
		List<Route.Point> mixed = List.of(new Route.Point(30, 0, 0, "c"), new Route.Point(10, 0, 0, "a"), new Route.Point(20, 0, 0, "b"));
		List<Route.Point> sorted = Route.order(mixed, start);
		assertEquals(List.of("a", "b", "c"), sorted.stream().map(Route.Point::name).toList());
		assertEquals(sorted, Route.parse(Route.export(sorted)));
		assertEquals(new Route.Point(-5, 64, 12, "Automaton"), Route.parse("-5 64 12 Automaton").getFirst());
		assertTrue(Route.parse("hello").isEmpty());
		assertTrue(Route.parse("[broken").isEmpty());
	}

	@Test
	void balHits() {
		BalMath.Result plain = BalMath.solve(200, new BalMath.Setup(false, 0, false, 5));
		assertEquals(200, plain.hits());
		assertEquals(60, plain.seconds(), 0.01);
		BalMath.Result cloak = BalMath.solve(200, new BalMath.Setup(true, 0, true, 4));
		assertEquals(67, cloak.uses());
		BalMath.Result terror = BalMath.solve(200, new BalMath.Setup(true, 4, true, 4));
		assertTrue(terror.uses() < cloak.uses());
		assertTrue(terror.uses() >= 40);
	}
}
