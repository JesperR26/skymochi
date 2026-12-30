package dev.skymochi.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AppTest {
	@Test
	void knowsSpotify() {
		assertEquals(App.SURE, App.SPOTIFY.is("Spotify.exe"));
		assertEquals(App.SURE, App.SPOTIFY.is("SpotifyAB.SpotifyMusic_zpdnekdrzrea0!Spotify"));
		assertEquals(App.OTHER, App.SPOTIFY.is("Chrome"));
	}

	/** The names of Chrome and Edge are what they gave on Windows in December 2026. */
	@Test
	void knowsYouTubeMusic() {
		for (String s : new String[]{"Chrome._crx_cinhimbnkkghhklpknlkffjgod", "MSEdge._crx__cinhimbnkghhklpknlkffjgod", "music.youtube.com-3E85DCB4_apghr7sckcd22!App", "com.github.th-ch.youtube-music", "YouTube Music.exe",
			"com.squirrel.youtube_music_desktop_app.youtube-music-desktop-app"}) assertEquals(App.SURE, App.YOUTUBE.is(s), s);
		for (String s : new String[]{"Chrome", "MSEdge", "308046B0AF4A39CB", "Mozilla.Firefox_n80bbvh6b1yt2!App", "Opera GXStable", "Brave"}) assertEquals(App.MAYBE, App.YOUTUBE.is(s), s);
		for (String s : new String[]{"Spotify.exe", "Chrome._crx_agimnkijcafeangaknmldooml", "www.youtube.com-54E21B02_pd8mbgmqs65xy!App", "Discord", "vlc.exe", ""}) {
			assertEquals(App.OTHER, App.YOUTUBE.is(s), s);
		}
	}

	@Test
	void knowsArtists() {
		for (String s : new String[]{"Queen", "will.i.am", "Mr.Mister", "t.A.T.u.", "Señorita ♪"}) assertTrue(App.artist(s), s);
		for (String s : new String[]{"", " ", "www.twitch.tv", "twitch.tv", "https://example.com/", "localhost:8765"}) assertFalse(App.artist(s), s);
	}
}
