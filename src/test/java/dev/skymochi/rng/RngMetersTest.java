package dev.skymochi.rng;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
		assertEquals(30_000, RngMeters.value(m, x -> 1e6, 1), 1e-6);
	}
}
