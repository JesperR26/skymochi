package dev.skymochi.goals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skymochi.config.Config;
import java.util.List;
import org.junit.jupiter.api.Test;

class GoalsTest {
	private static Config.Goal goal(double price) {
		Config.Goal g = new Config.Goal();
		g.id = g.name = "X";
		g.customPrice = price;
		return g;
	}

	@Test
	void savesForOneGoalAfterTheOther() {
		List<Goals.Status> s = Goals.solve(List.of(goal(100), goal(50), goal(200)), 120, 10, g -> g.customPrice);
		assertTrue(s.get(0).affordable());
		assertEquals(3, s.get(1).hours());
		assertEquals(0.4, s.get(1).fraction());
		assertEquals(23, s.get(2).hours());
	}

	@Test
	void unknownIncomeAndPrice() {
		assertTrue(Double.isInfinite(Goals.solve(List.of(goal(100)), 0, 0, g -> 100).getFirst().hours()));
		assertTrue(Double.isNaN(Goals.solve(List.of(goal(0)), 0, 10, g -> 0).getFirst().hours()));
	}
}
