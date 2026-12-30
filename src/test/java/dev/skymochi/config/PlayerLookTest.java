package dev.skymochi.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

class PlayerLookTest {
	private static Config.Music upgraded(String music) {
		JsonObject o = Config.GSON.fromJson("{\"music\":" + music + "}", JsonObject.class);
		Config.upgradeMusic(o);
		return Config.GSON.fromJson(o, Config.class).music;
	}

	@Test
	void oldSettingsStayWhenTheyWereChanged() {
		Config.Music m = upgraded("{\"cover\":true,\"coverSize\":40,\"width\":250,\"time\":false,\"lyrics\":true,\"lyricLines\":5,\"lyricMotion\":0,\"lyricShift\":300,\"hideWhenPaused\":true}");
		PlayerLook fresh = new PlayerLook();
		assertEquals(250, m.look.width);
		assertEquals(5, m.look.lyricLines);
		assertEquals(fresh.coverSize, m.look.coverSize);
		assertEquals(fresh.back, m.look.back);
		assertFalse(m.look.bar);
		assertEquals(300, m.lyricShift);
		assertEquals(Config.Music.SHOW_PLAYING, m.show);
	}

	@Test
	void newSettingsAreLeftAlone() {
		Config.Music m = upgraded("{\"show\":2,\"look\":{\"width\":123}}");
		assertEquals(123, m.look.width);
		assertEquals(2, m.show);
		Config.upgradeMusic(new JsonObject());
		Config.upgradeMusic(null);
	}

	@Test
	void everyStyleIsWithinItsLimitsAndDifferent() {
		String plain = Config.GSON.toJson(new PlayerLook());
		for (String style : PlayerLook.STYLES.keySet()) {
			PlayerLook l = PlayerLook.of(style);
			String before = Config.GSON.toJson(l);
			l.clamp();
			assertEquals(before, Config.GSON.toJson(l), style);
			assertEquals(style, l.style);
			if (!style.equals("Aurora")) assertNotEquals(plain, before, style);
		}
	}
}
