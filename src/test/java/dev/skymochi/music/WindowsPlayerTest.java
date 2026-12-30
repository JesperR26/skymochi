package dev.skymochi.music;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Runs against src/test/windows/FakeSpotify, which has to be started first with the cover the first variable points to. The second is the program itself. */
@EnabledIfEnvironmentVariable(named = "FAKE_SPOTIFY_COVER", matches = ".+")
class WindowsPlayerTest {
	private static final Player.Source SPOTIFY = new Player.Source(App.SPOTIFY, false);
	private static final Player.Source YOUTUBE = new Player.Source(App.YOUTUBE, false);
	private static final Player.Source ANYTHING = new Player.Source(App.YOUTUBE, true);

	private static Player.Now until(Player p, Player.Source from, Predicate<Player.Now> ok) throws Exception {
		Object last = null;
		for (int i = 0; i < 100; i++) {
			try {
				Player.Now n = p.now(from);
				if (ok.test(n)) return n;
				last = n;
			} catch (IllegalStateException e) {
				// It closed while it was asked, which the mod also tries again.
				last = e;
			}
			Thread.sleep(100);
		}
		throw new AssertionError("Still " + last);
	}

	private static Predicate<Player.Now> title(String s) {
		return n -> n != null && n.title().equals(s);
	}

	private static Predicate<Player.Now> by(String artist) {
		return n -> n != null && n.artist().equals(artist);
	}

	@Test
	void readsAndSteers() throws Exception {
		Player p = new WindowsPlayer();
		Player.Now n = until(p, SPOTIFY, title("First Song"));
		assertEquals("The Testers", n.artist());
		assertEquals("Test Album", n.album());
		assertEquals(200_000, n.lengthMs());
		assertTrue(n.playing());
		long at = n.positionMs() + System.currentTimeMillis() - n.measuredAt();
		assertTrue(at > 25_000 && at < 180_000, "position " + at);
		assertArrayEquals(Files.readAllBytes(Path.of(System.getenv("FAKE_SPOTIFY_COVER"))), p.cover(SPOTIFY));

		assertTrue(p.press(Player.Button.NEXT, SPOTIFY));
		until(p, SPOTIFY, x -> title("Señorita ♪").test(x) && x.positionMs() < 5000);
		assertTrue(p.press(Player.Button.PLAY_PAUSE, SPOTIFY));
		until(p, SPOTIFY, x -> !x.playing());
		assertTrue(p.press(Player.Button.PLAY_PAUSE, SPOTIFY));
		until(p, SPOTIFY, Player.Now::playing);
		assertTrue(p.press(Player.Button.PREVIOUS, SPOTIFY));
		until(p, SPOTIFY, title("First Song"));

		// Many times in a row, because a counting mistake only shows after a while.
		for (int i = 0; i < 3000; i++) p.now(ANYTHING);
		for (int i = 0; i < 200; i++) p.cover(ANYTHING);
		assertEquals("First Song", p.now(ANYTHING).title());
	}

	private static Process start(String id, String artist) throws Exception {
		return new ProcessBuilder(System.getenv("FAKE_SPOTIFY"), System.getenv("FAKE_SPOTIFY_COVER"), "120", id, artist).redirectErrorStream(true)
			.redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
	}

	@Test
	void picksTheChosenApp() throws Exception {
		Player p = new WindowsPlayer();
		until(p, SPOTIFY, by("The Testers"));
		assertNull(p.now(YOUTUBE));
		assertFalse(p.press(Player.Button.NEXT, YOUTUBE));
		assertEquals("The Testers", p.now(ANYTHING).artist());
		List<Process> apps = new ArrayList<>();
		try {
			// A site that is not about music has no artist.
			apps.add(start("MSEdge", "www.example.com"));
			Process browser = start("Chrome", "In the browser");
			apps.add(browser);
			until(p, YOUTUBE, by("In the browser"));
			Process installed = start("music.youtube.com-1A2B3C4D_abcdefghjkmnp!App", "In its app");
			apps.add(installed);
			until(p, YOUTUBE, by("In its app"));
			assertTrue(p.press(Player.Button.NEXT, YOUTUBE));
			until(p, YOUTUBE, title("Señorita ♪"));
			// The others didn't hear that, and it stays with the app when that is paused.
			assertEquals("First Song", p.now(SPOTIFY).title());
			assertTrue(p.press(Player.Button.PLAY_PAUSE, YOUTUBE));
			until(p, YOUTUBE, x -> by("In its app").test(x) && !x.playing());
			installed.destroy();
			assertEquals("First Song", until(p, YOUTUBE, by("In the browser")).title());
			for (int i = 0; i < 1000; i++) p.now(YOUTUBE);
			browser.destroy();
			until(p, YOUTUBE, Objects::isNull);
			assertEquals("The Testers", p.now(SPOTIFY).artist());
		} finally {
			apps.forEach(Process::destroy);
		}
	}
}
