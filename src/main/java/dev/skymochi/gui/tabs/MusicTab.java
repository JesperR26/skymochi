package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import dev.skymochi.music.Music;
import dev.skymochi.music.Player.Button;
import java.util.List;

final class MusicTab extends Tab {
	MusicTab() {
		super("Spotify", "Song, cover and lyrics on your screen");
	}

	private static List<InfoLine> status() {
		Music.look();
		if (!Music.problem().isEmpty()) return List.of(InfoLine.of(Music.problem(), Parts.l().warn));
		Music.View v = Music.view();
		if (v == null) return List.of(Parts.quiet("Open Spotify on this PC and play something. No login needed."));
		return List.of(InfoLine.of(v.song().title(), Parts.l().text, v.song().artist(), Parts.l().subtext));
	}

	private static Rows.Row key(String label, Button b) {
		return new Rows.KeyBind(label, null, () -> Music.key(b), v -> Music.key(b, v));
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		Config.Music c = Config.get().music;
		rows.add(new Rows.Info(MusicTab::status));
		rows.add(Parts.panel("music", "Show the player", "Whenever Spotify plays on this PC"));
		rows.add(Parts.layout(screen));
		rows.add(Parts.size("music"));

		rows.add(Parts.section("Keys"));
		rows.add(key("Back", Button.PREVIOUS));
		rows.add(key("Play and pause", Button.PLAY_PAUSE));
		rows.add(key("Skip", Button.NEXT));
		rows.add(new Rows.Note("The keys work while you play, not with a menu or the chat open. They are in Minecraft's own controls too."));
		rows.add(new Rows.Buttons("From here", null, List.of(
			new Rows.Action("Back", () -> Music.press(Button.PREVIOUS)), new Rows.Action("Play / pause", () -> Music.press(Button.PLAY_PAUSE)),
			new Rows.Action("Skip", () -> Music.press(Button.NEXT)))));

		rows.add(Parts.section("Lyrics"));
		rows.add(new Rows.Toggle("Lyrics", "The song's title, artist, album and length go to lrclib.net to find them", () -> c.lyrics, v -> c.lyrics = v));
		rows.add(new Rows.Slider("Lines", null, 1, 7, 1, () -> c.lyricLines, v -> c.lyricLines = v, v -> "" + v));
		rows.add(new Rows.Dropdown("Next line", "How it comes in", () -> List.of("Scroll", "Fade", "At once"), () -> c.lyricMotion, v -> c.lyricMotion = v));
		rows.add(new Rows.Slider("Timing", "When the words run ahead or behind", -3000, 3000, 100, () -> c.lyricShift, v -> c.lyricShift = v,
			v -> v == 0 ? "On time" : Math.abs(v) / 1000.0 + "s " + (v > 0 ? "sooner" : "later")));

		rows.add(Parts.section("Player"));
		rows.add(new Rows.Toggle("Cover", null, () -> c.cover, v -> c.cover = v).half());
		rows.add(new Rows.Toggle("Time and progress", null, () -> c.time, v -> c.time = v).half());
		rows.add(new Rows.Slider("Cover size", null, 30, 90, 2, () -> c.coverSize, v -> c.coverSize = v, v -> "" + v).half());
		rows.add(new Rows.Slider("Width", null, 130, 320, 10, () -> c.width, v -> c.width = v, v -> "" + v).half());
		rows.add(new Rows.Toggle("Hide when paused", "Five seconds after you pause", () -> c.hideWhenPaused, v -> c.hideWhenPaused = v));
		rows.add(new Rows.Toggle("Other music apps too", "When Spotify is closed, follow what else plays, such as a browser", () -> c.otherApps, v -> c.otherApps = v));
	}
}
