package dev.skymochi.music;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Runs against src/test/windows/FakeSpotify, which has to be started first with the cover this variable points to. */
@EnabledIfEnvironmentVariable(named = "FAKE_SPOTIFY_COVER", matches = ".+")
class WindowsPlayerTest {
	private static Player.Now until(Player p, Predicate<Player.Now> ok) throws Exception {
		Player.Now n = null;
		for (int i = 0; i < 50; i++) {
			n = p.now(false);
			if (n != null && ok.test(n)) return n;
			Thread.sleep(100);
		}
		throw new AssertionError("Still " + n);
	}

	@Test
	void readsAndSteers() throws Exception {
		Player p = new WindowsPlayer();
		Player.Now n = until(p, x -> x.title().equals("First Song"));
		assertEquals("The Testers", n.artist());
		assertEquals("Test Album", n.album());
		assertEquals(200_000, n.lengthMs());
		assertTrue(n.playing());
		long at = n.positionMs() + System.currentTimeMillis() - n.measuredAt();
		assertTrue(at > 25_000 && at < 120_000, "position " + at);
		assertArrayEquals(Files.readAllBytes(Path.of(System.getenv("FAKE_SPOTIFY_COVER"))), p.cover(false));

		assertTrue(p.press(Player.Button.NEXT, false));
		until(p, x -> x.title().equals("Señorita ♪") && x.positionMs() < 5000);
		assertTrue(p.press(Player.Button.PLAY_PAUSE, false));
		assertFalse(until(p, x -> !x.playing()).playing());
		assertTrue(p.press(Player.Button.PLAY_PAUSE, false));
		until(p, Player.Now::playing);
		assertTrue(p.press(Player.Button.PREVIOUS, false));
		until(p, x -> x.title().equals("First Song"));

		// Many times in a row, because a counting mistake only shows after a while.
		for (int i = 0; i < 3000; i++) p.now(true);
		for (int i = 0; i < 200; i++) p.cover(true);
		assertEquals("First Song", p.now(true).title());
	}
}
