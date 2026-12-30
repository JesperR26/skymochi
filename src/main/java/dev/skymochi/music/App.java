package dev.skymochi.music;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** The music apps to choose from. */
public enum App {
	SPOTIFY("Spotify"),
	YOUTUBE("YouTube Music");

	/** It is the app itself, and nothing else. */
	static final int SURE = 2;
	/** A browser. It has the site open in one of its tabs, or something else. */
	static final int MAYBE = 1;
	static final int OTHER = 0;

	/** Browsers call an installed site by a code. This is how the one of music.youtube.com starts, and Windows gets to see it with a part left out. */
	private static final Pattern INSTALLED = Pattern.compile("_crx_+cinhim");
	private static final List<String> YOUTUBE_NAMES = List.of("music.youtube", "youtube-music", "youtubemusic", "youtube music", "ytmdesktop", "pear-desktop");
	private static final List<String> BROWSERS = List.of("chrome", "msedge", "microsoftedge", "microsoft.edge", "firefox", "opera", "brave", "vivaldi", "chromium",
		"thebrowsercompany", "duckduckgo");

	public final String title;

	App(String title) {
		this.title = title;
	}

	/** How sure it is that an app is this one, going by the name Windows knows it by. */
	int is(String id) {
		String s = id.toLowerCase(Locale.ROOT);
		if (this == SPOTIFY) return s.contains("spotify") ? SURE : OTHER;
		if (INSTALLED.matcher(s).find() || YOUTUBE_NAMES.stream().anyMatch(s::contains)) return SURE;
		// Other sites that are installed as an app are certainly something else.
		if (s.contains("_crx_")) return OTHER;
		// Firefox goes by a number made of the folder it is in.
		return BROWSERS.stream().anyMatch(s::contains) || s.matches("[0-9a-f]{14,16}") ? MAYBE : OTHER;
	}

	/** Whether a browser names a real artist. For a site that has none it gives nothing, or the address of the site. */
	static boolean artist(String s) {
		return !s.isBlank() && !s.strip().matches("(https?://)?(([a-z0-9-]{2,}\\.)+[a-z]{2,}|localhost)(:\\d+)?/?");
	}
}
