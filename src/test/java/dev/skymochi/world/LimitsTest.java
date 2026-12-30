package dev.skymochi.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.skymochi.config.Sizes;
import org.junit.jupiter.api.Test;

class LimitsTest {
	@Test
	void knowsHypixel() {
		assertTrue(Limits.isHypixel("mc.hypixel.net", null));
		assertTrue(Limits.isHypixel("MC.Hypixel.net:25565", null));
		assertTrue(Limits.isHypixel("some.tunnel.example", "Hypixel BungeeCord"));
		assertFalse(Limits.isHypixel("nothypixel.net", "Paper"));
		assertFalse(Limits.isHypixel("", null));
	}

	@Test
	void namesStayReadableFromFarAway() {
		Sizes.Names n = new Sizes.Names();
		assertEquals(1, NameLook.readable(n, 400));
		n.readable = true;
		n.readableFrom = 10;
		assertEquals(1, NameLook.readable(n, 25));
		assertEquals(2, NameLook.readable(n, 400));
	}

	@Test
	void fadesAColor() {
		assertEquals(0x80000000, Overlays.fade(0xFF000000, 50));
		assertEquals(0x00FFFFFF, Overlays.fade(-1, 0));
		assertEquals(-436207617, Overlays.fade(-436207617, 100));
	}
}
