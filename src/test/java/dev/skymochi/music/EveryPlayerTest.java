package dev.skymochi.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EveryPlayerTest {
	private static Player.Now song(String title, boolean playing) {
		return new Player.Now(title, "", "", playing, 0, 1, 1000);
	}

	private static final class Here implements Player {
		Now spotify;
		Now browser;
		boolean broken;
		int pressed;

		@Override
		public Now now(boolean others) {
			if (broken) throw new IllegalStateException("broken");
			return spotify != null || !others ? spotify : browser;
		}

		@Override
		public byte[] cover(boolean others) {
			return new byte[]{1};
		}

		@Override
		public boolean press(Button button, boolean others) {
			pressed++;
			return true;
		}
	}

	private static final class Web extends WebPlayer {
		Now song;
		int asked;
		int pressed;

		@Override
		public Now now(boolean others) {
			asked++;
			return song;
		}

		@Override
		public byte[] cover(boolean others) {
			return new byte[]{2};
		}

		@Override
		public boolean press(Button button, boolean others) {
			pressed++;
			return true;
		}
	}

	private final Here here = new Here();
	private final Web web = new Web();
	private boolean key = true;
	private final EveryPlayer all = new EveryPlayer(here, web, () -> key);

	private String title(boolean others) throws Exception {
		Player.Now n = all.now(others);
		return n == null ? null : n.title();
	}

	@Test
	void thisPcGoesFirst() throws Exception {
		here.spotify = song("pc", true);
		web.song = song("phone", true);
		assertEquals("pc", title(false));
		assertEquals(0, web.asked);
		assertTrue(all.press(Player.Button.NEXT, false));
		assertEquals(1, here.pressed);
	}

	@Test
	void thePhoneWinsWhenThisPcIsPaused() throws Exception {
		here.spotify = song("pc", false);
		web.song = song("phone", true);
		assertEquals("phone", title(false));
		assertEquals(2, all.cover(false)[0]);
		all.press(Player.Button.PLAY_PAUSE, false);
		assertEquals(1, web.pressed);
		web.song = song("phone", false);
		assertEquals("pc", title(false));
		assertEquals(1, all.cover(false)[0]);
	}

	@Test
	void withoutKeyNothingIsAsked() throws Exception {
		key = false;
		web.song = song("phone", true);
		assertNull(title(false));
		here.spotify = song("pc", false);
		assertEquals("pc", title(false));
		assertEquals(0, web.asked);
	}

	@Test
	void otherAppsComeAfterSpotify() throws Exception {
		here.browser = song("video", true);
		web.song = song("phone", true);
		assertEquals("phone", title(true));
		web.song = song("phone", false);
		assertEquals("video", title(true));
		assertEquals("phone", title(false));
	}

	@Test
	void theWebHelpsWhenWindowsDoesNot() throws Exception {
		here.broken = true;
		web.song = song("phone", true);
		assertEquals("phone", title(false));
		key = false;
		assertThrows(IllegalStateException.class, () -> all.now(false));
		assertFalse(new EveryPlayer(null, web, () -> false).press(Player.Button.NEXT, false));
	}
}
