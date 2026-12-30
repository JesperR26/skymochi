package dev.skymochi.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SpotifyKeyTest {
	@Test
	void makesTheChallengeOfTheStandard() {
		// The example in RFC 7636.
		assertEquals("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", SpotifyKey.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"));
	}

	@Test
	void readsWhatTheBrowserBrings() {
		assertEquals(Map.of("code", "a/b", "state", "x"), SpotifyKey.query("GET /callback?code=a%2Fb&state=x HTTP/1.1\r"));
		assertNull(SpotifyKey.query("GET /favicon.ico HTTP/1.1"));
		assertNull(SpotifyKey.query("POST /callback?code=1 HTTP/1.1"));
		assertNull(SpotifyKey.query("GET /callback?code=%zz HTTP/1.1"));
		assertNull(SpotifyKey.query(""));
	}

	@Test
	void readsWhatPlays() {
		WebPlayer.Report r = WebPlayer.read("""
			{"is_playing":true,"progress_ms":4200,"device":{"id":null},"item":{"name":"Song","duration_ms":180000,"artists":[{"name":"One"},{"name":"Two"}],
			"album":{"name":"Album","images":[{"url":"l","width":640},{"url":"m","width":300},{"url":"s","width":64}]}}}""", 99);
		assertEquals(new Player.Now("Song", "One, Two", "Album", true, 4200, 99, 180_000), r.now());
		assertEquals("l", r.cover());
	}

	@Test
	void copesWithPodcastsAdsAndGaps() {
		WebPlayer.Report r = WebPlayer.read("""
			{"is_playing":false,"progress_ms":null,"item":{"name":"Episode","duration_ms":1,"images":[{"url":"e","width":null}],"show":{"name":"Show"}}}""", 5);
		assertEquals(new Player.Now("Episode", "Show", "", false, 0, 5, 1), r.now());
		assertEquals("e", r.cover());
		assertNull(WebPlayer.read("{\"is_playing\":true,\"currently_playing_type\":\"ad\",\"item\":null}", 5));
		assertNull(WebPlayer.read("", 5));
		assertTrue(WebPlayer.read("{\"item\":{\"name\":\"X\"}}", 5).cover().isEmpty());
	}
}
