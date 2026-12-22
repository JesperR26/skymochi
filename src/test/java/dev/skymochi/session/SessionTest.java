package dev.skymochi.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SessionTest {
	@Test
	void addsUpProfit() {
		Session s = new Session();
		s.activeMs = 30 * 60_000;
		s.addItem("A", 5);
		s.addItem("A", -2);
		s.coins = 1000;
		s.costs = 400;
		double p = s.profit(id -> 100);
		assertEquals(900, p);
		assertEquals(1800, s.perHour(p));
	}

	@Test
	void idleTimeDoesNotCount() {
		Session s = new Session();
		SessionClock c = new SessionClock();
		long t = 0;
		c.tick(s, t, 90_000);
		c.touch();
		for (int i = 0; i < 60; i++) c.tick(s, t += 1000, 90_000);
		c.touch();
		for (int i = 0; i < 300; i++) c.tick(s, t += 1000, 90_000);
		assertTrue(c.paused());
		assertEquals(60_000, s.activeMs);
	}

	@Test
	void loadingScreensDoNotCount() {
		Session s = new Session();
		SessionClock c = new SessionClock();
		c.tick(s, 0, 0);
		c.touch();
		c.tick(s, 60_000, 0);
		assertEquals(0, s.activeMs);
	}
}
