package dev.skymochi.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HeldTest {
	private static Config.Held upgraded(String json) {
		Config.Held h = Config.GSON.fromJson(json, Config.Held.class);
		h.upgrade();
		return h;
	}

	private static String json(Config.HeldPose p) {
		return Config.GSON.toJson(p);
	}

	@Test
	void anOwnLookComesOnTop() {
		Config.HeldPose all = new Config.HeldPose();
		all.size = 50;
		all.x = 10;
		all.roll = 30;
		assertEquals(json(all), json(all.with(new Config.HeldPose())));
		Config.HeldPose own = new Config.HeldPose();
		own.size = 150;
		own.x = -4;
		own.roll = 20;
		Config.HeldPose both = all.with(own);
		assertEquals(75, both.size);
		assertEquals(6, both.x);
		assertEquals(50, both.roll);
		assertEquals(-10, all.mirrored().x);
		assertEquals(-30, all.mirrored().roll);
	}

	/** The settings of a player who saw nothing change in 2.8.0. */
	@Test
	void aLookThatWasNeverChangedNoLongerKeepsItemsNormal() {
		Config.Held h = upgraded("""
			{"hand":{"size":45,"x":8,"y":-8},"sameInHand":false,"looks":[{"by":1,"key":"SWORD","name":"Swords"}]}""");
		assertTrue(h.looks.getFirst().pose.normal());
		assertEquals(json(h.hand), json(h.hand.with(h.looks.getFirst().pose)));
		assertTrue(h.sameInHand, "F5 follows too");
	}

	@Test
	void aLookThatWasChangedStaysTheSame() {
		Config.Held h = upgraded("""
			{"hand":{"size":50,"x":8,"yaw":-170},"body":{"size":70},"sameInHand":false,"looks":[{"by":1,"key":"SWORD","pose":{"size":80,"x":-10,"yaw":170,"roll":5}}]}""");
		Config.HeldPose now = h.hand.with(h.looks.getFirst().pose);
		assertEquals(80, now.size);
		assertEquals(-10, now.x);
		assertEquals(5, now.roll);
		assertEquals(0, Math.floorMod(now.yaw - 170, 360));
		assertFalse(h.sameInHand, "an own look for F5 stays");
	}

	@Test
	void keptHandsFollowInF5() {
		Config.Held h = upgraded("""
			{"kept":[{"name":"Mine 1","held":{"hand":{"size":45},"sameInHand":false}}]}""");
		assertTrue(h.kept.getFirst().held.sameInHand);
	}
}
