package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.config.PlayerLook;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import dev.skymochi.gui.Theme;
import dev.skymochi.hud.Hud;
import dev.skymochi.hud.MusicHud;
import dev.skymochi.hud.PlayerPainter;
import dev.skymochi.music.App;
import dev.skymochi.music.Music;
import dev.skymochi.music.Player.Button;
import dev.skymochi.music.SpotifyKey;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

final class MusicTab extends Tab {
	private static final int TILE_W = 71;
	private static final int TILE_H = 44;
	private static final int MAX_KEPT = 14;
	private static final List<String> SIDES = List.of("Left", "Middle", "Right");
	private static final IntFunction<String> PERCENT = v -> v + "%";
	private static final IntFunction<String> PLAIN = v -> v == 0 ? "Off" : "" + v;

	private final PlayerPainter preview = new PlayerPainter(() -> c().look);
	private final PlayerPainter words = new PlayerPainter(() -> c().look);
	private final List<Rows.Tile> ready = new ArrayList<>();
	/** The look the page started from. The reset arrows go back to it. */
	private PlayerLook base = new PlayerLook();
	private String typedKey = "";
	private boolean connected;
	private MainScreen screen;

	MusicTab() {
		super("Music Player", "Spotify or YouTube Music, in any look");
	}

	/** It was called Spotify once, and both apps are what people look for. */
	@Override
	public boolean called(String s) {
		return super.called(s) || s.equalsIgnoreCase("Music") || Arrays.stream(App.values()).anyMatch(a -> a.title.equalsIgnoreCase(s));
	}

	private static Config.Music c() {
		return Config.get().music;
	}

	@Override
	public void opened() {
		typedKey = SpotifyKey.id();
	}

	// The preview

	@Override
	public int head() {
		return 100;
	}

	@Override
	public void drawHead(GuiGraphicsExtractor g, int x, int y, int w, int h) {
		Music.look();
		if (connected != SpotifyKey.on()) screen.refresh();
		Theme.panel(g, x, y, w, h, 0xFF8FB7E0);
		g.fillGradient(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF6E9FD6, 0xFF6C9463);
		Music.View v = Music.view();
		boolean apart = c().lyrics && Hud.isOn(MusicHud.LYRICS);
		int room = apart ? w / 2 : w;
		fit(g, x, y, room, h, 6, preview.width(), preview.height(v, c().lyrics && !apart), () -> preview.paint(g, v, c().lyrics && !apart, 1));
		if (apart) fit(g, x + room, y, room, h, 6, words.lyricsWidth(), words.lyricsHeight(), () -> words.paintLyrics(g, v, 1));
	}

	/** Draws something of {@code pw} by {@code ph} in the middle of a box, smaller when it has to be. */
	private static void fit(GuiGraphicsExtractor g, int x, int y, int w, int h, int gap, int pw, int ph, Runnable draw) {
		float s = Math.min(1, Math.min((w - gap * 2.0F) / pw, (h - gap * 2.0F) / ph));
		g.enableScissor(x, y, x + w, y + h);
		g.pose().pushMatrix();
		g.pose().translate(x + (w - pw * s) / 2, y + (h - ph * s) / 2);
		g.pose().scale(s, s);
		draw.run();
		g.pose().popMatrix();
		g.disableScissor();
	}

	// The app

	/** One of the music apps, to click on. */
	private static final class AppRow extends Rows.Row {
		private static final int ICON = 18;
		private final App app;
		private final Runnable picked;

		AppRow(App app, String where, Runnable picked) {
			super(app.title, () -> where);
			this.app = app;
			this.picked = picked;
			half();
		}

		@Override
		public int height() {
			return 34;
		}

		@Override
		public void draw(GuiGraphicsExtractor g, int mx, int my, float dt) {
			boolean on = Music.app() == app;
			if (on) Theme.panel(g, x - 1, y - 1, w + 2, height() - 1, Parts.l().accent);
			card(g, mx, my, dt);
			int left = x + 8;
			int top = y + (height() - 3 - ICON) / 2;
			Theme.panel(g, left, top, ICON, ICON, app == App.SPOTIFY ? 0xFF1DB954 : 0xFFE8303C);
			if (app == App.SPOTIFY) {
				for (int i = 0; i < 3; i++) g.fill(left + 4 + i, top + 5 + i * 3, left + ICON - 4 - i, top + 6 + i * 3, 0xFFFFFFFF);
			} else {
				for (int i = 0; i < 5; i++) g.fill(left + 7 + i, top + 4 + i, left + 8 + i, top + ICON - 4 - i, 0xFFFFFFFF);
			}
			int room = w - ICON - 22;
			Theme.text(g, Theme.cut(label, room), left + ICON + 7, y + 6, on ? Parts.l().accent : Parts.l().text);
			Theme.text(g, Theme.cut(desc.get(), room), left + ICON + 7, y + 17, Parts.l().subtext);
		}

		@Override
		public boolean click(double mx, double my, int button) {
			if (!isOver(mx, my)) return false;
			c().app = app.ordinal();
			picked.run();
			return true;
		}
	}

	private void youtube(List<Rows.Row> rows) {
		rows.add(Parts.section("About YouTube Music"));
		rows.add(new Rows.Note("It follows music.youtube.com in your browser. A browser doesn't say which tab plays, so a video in another tab can show up too. "
			+ "Install YouTube Music as an app from the menu of Chrome or Edge and it only follows that one while it is open."));
		rows.add(new Rows.Button("YouTube Music", null, "Open", () -> Util.getPlatform().openUri("https://music.youtube.com")));
		rows.add(new Rows.Note("Music on your phone only works with Spotify. Google has no key that lets a mod see or steer it."));
	}

	// Ready-made looks

	private static Rows.Tile tile(PlayerLook l, IntConsumer click) {
		PlayerPainter p = new PlayerPainter(() -> l);
		return new Rows.Tile(l.style, () -> c().look.style.equals(l.style), (g, x, y, w, h) -> {
			g.fillGradient(x, y, x + w, y + h, 0xFF6E9FD6, 0xFF6C9463);
			Music.View v = Music.view();
			fit(g, x, y, w, h, 3, p.width(), p.height(v, true), () -> p.paint(g, v, true, 1));
		}, click);
	}

	private void looks(List<Rows.Row> rows) {
		if (ready.isEmpty()) {
			for (String name : PlayerLook.STYLES.keySet()) {
				ready.add(tile(PlayerLook.of(name), b -> {
					c().look = PlayerLook.of(name);
					screen.refresh();
				}));
			}
		}
		rows.add(Parts.section("Ready-made"));
		rows.add(new Rows.Tiles(TILE_W, TILE_H, true, ready));
		List<Rows.Tile> own = new ArrayList<>();
		for (PlayerLook k : c().kept) {
			own.add(tile(k, b -> {
				if (b == 1) c().kept.remove(k);
				else c().look = k.copy();
				screen.refresh();
			}));
		}
		if (own.size() < MAX_KEPT) own.add(new Rows.Tile("Keep mine", () -> false, null, b -> keep()));
		rows.add(new Rows.Tiles(TILE_W, TILE_H, true, own));
		rows.add(new Rows.Note("Pick one and change every part of it below. The plus keeps what you made, so you can come back to it. Right click removes a kept one."));
	}

	private void keep() {
		int n = 1;
		while (named("Mine " + n)) n++;
		c().look.style = "Mine " + n;
		c().kept.add(c().look.copy());
		screen.refresh();
	}

	private static boolean named(String name) {
		return c().kept.stream().anyMatch(k -> k.style.equals(name));
	}

	// Everything about the look

	private static Rows.Row slide(String label, int min, int max, int step, IntSupplier get, IntConsumer set, IntFunction<String> fmt) {
		return new Rows.Slider(label, null, min, max, step, get, set, fmt).half();
	}

	/** A choice that decides which other settings there are. */
	private Rows.Row pick(String label, String desc, List<String> options, IntSupplier get, IntConsumer set) {
		return new Rows.Dropdown(label, desc, () -> options, get, v -> {
			set.accept(v);
			screen.refresh();
		});
	}

	private void layout(List<Rows.Row> rows, PlayerLook l) {
		rows.add(Parts.closed("Layout"));
		rows.add(pick("Layout", null, PlayerLook.LAYOUTS, () -> l.layout, v -> l.layout = v));
		rows.add(slide("Width", 80, 400, 5, () -> l.width, v -> l.width = v, v -> "" + v));
		rows.add(slide("Space inside", 0, 24, 1, () -> l.padding, v -> l.padding = v, PLAIN));
		if (l.layout != PlayerLook.LINE) rows.add(new Rows.Dropdown("Text alignment", null, () -> SIDES, () -> l.align, v -> l.align = v));
		List<String> fonts = new ArrayList<>(Theme.FONTS.keySet());
		List<String> names = new ArrayList<>(Theme.FONTS.values());
		names.addFirst("Same as the menu");
		rows.add(new Rows.Dropdown("Font", null, () -> names, () -> l.font.isEmpty() ? 0 : fonts.indexOf(l.font) + 1, v -> l.font = v == 0 ? "" : fonts.get(v - 1)));
		rows.add(new Rows.Toggle("Shadow under letters", null, () -> l.shadow, v -> l.shadow = v));
	}

	private void colors(List<Rows.Row> rows, PlayerLook l) {
		rows.add(Parts.closed("Colors"));
		rows.add(pick("Colors", "From the cover changes them with every song", PlayerLook.COLORS, () -> l.colors, v -> l.colors = v));
		if (l.colors != PlayerLook.OWN) {
			rows.add(new Rows.Button("Start with these colors", "Makes the ones you see now your own, to change them", "Use", () -> {
				preview.tones().keep(l);
				screen.refresh();
			}));
			return;
		}
		boolean behind = l.layout == PlayerLook.BEHIND;
		rows.add(Rows.Color.solid("Title", () -> l.titleColor, v -> l.titleColor = v));
		rows.add(Rows.Color.solid("Artist and time", () -> l.textColor, v -> l.textColor = v));
		rows.add(Rows.Color.solid("Progress bar", () -> l.barColor, v -> l.barColor = v));
		rows.add(Rows.Color.solid("End of the progress bar", () -> l.barColor2, v -> l.barColor2 = v));
		rows.add(Rows.Color.solid("Lyrics", () -> l.lyricColor, v -> l.lyricColor = v));
		if (l.back == PlayerLook.PLAIN || l.back == PlayerLook.BLEND) rows.add(Rows.Color.solid("Background", () -> l.backColor, v -> l.backColor = v));
		if (l.back == PlayerLook.BLEND || behind) rows.add(Rows.Color.solid(behind ? "Shade behind the text" : "Other end of the background", () -> l.backColor2, v -> l.backColor2 = v));
		if (l.border > 0) rows.add(Rows.Color.solid("Border", () -> l.borderColor, v -> l.borderColor = v));
		if (l.border > 0 || l.glow > 0) rows.add(Rows.Color.solid(l.border > 0 ? "Glow and end of the border" : "Glow", () -> l.glowColor, v -> l.glowColor = v));
	}

	private void background(List<Rows.Row> rows, PlayerLook l) {
		rows.add(Parts.closed("Background"));
		boolean behind = l.layout == PlayerLook.BEHIND;
		if (!behind) rows.add(pick("Background", null, PlayerLook.BACKS, () -> l.back, v -> l.back = v));
		if (!behind && l.back == PlayerLook.NOTHING) return;
		if (!behind && l.back == PlayerLook.BLEND) rows.add(new Rows.Dropdown("Colors blend", null, () -> List.of("Down", "To the right", "Corner to corner"), () -> l.blend, v -> l.blend = v));
		rows.add(slide("How solid", 5, 100, 1, () -> l.solid, v -> l.solid = v, PERCENT));
		rows.add(slide("Corners", 0, 30, 1, () -> l.corners, v -> l.corners = v, PLAIN));
		if (behind || l.back == PlayerLook.BLURRED) rows.add(slide("Darker", 0, 90, 5, () -> l.dark, v -> l.dark = v, PERCENT));
		if (!behind && l.back == PlayerLook.BLURRED) rows.add(new Rows.Toggle("Drifting colors", null, () -> l.drift, v -> l.drift = v).half());
		rows.add(new Rows.Slider("Border", null, 0, 40, 5, () -> l.border, v -> {
			boolean other = l.border > 0 != v > 0;
			l.border = v;
			if (other) screen.refresh();
		}, v -> v == 0 ? "Off" : "" + v / 10.0).half());
		rows.add(new Rows.Slider("Glow", null, 0, 30, 1, () -> l.glow, v -> {
			boolean other = l.glow > 0 != v > 0;
			l.glow = v;
			if (other) screen.refresh();
		}, PLAIN).half());
		if (l.glow == 0) return;
		rows.add(slide("Strength", 5, 100, 5, () -> l.glowStrength, v -> l.glowStrength = v, PERCENT));
		rows.add(new Rows.Toggle("Breathing glow", null, () -> l.pulse, v -> l.pulse = v).half());
	}

	private void cover(List<Rows.Row> rows, PlayerLook l) {
		rows.add(Parts.closed("Cover"));
		if (l.layout == PlayerLook.BEHIND) {
			rows.add(new Rows.Slider("Room above the text", null, 12, 200, 2, () -> l.coverSize, v -> l.coverSize = v, v -> "" + v));
			return;
		}
		rows.add(new Rows.Toggle("Show the cover", null, () -> l.cover, v -> {
			l.cover = v;
			screen.refresh();
		}));
		if (!l.cover) return;
		rows.add(pick("Shape", null, PlayerLook.SHAPES, () -> l.shape, v -> l.shape = v));
		rows.add(slide("Size", 12, 200, 2, () -> l.coverSize, v -> l.coverSize = v, v -> "" + v));
		boolean corners = l.shape == PlayerLook.SQUARE || l.shape == PlayerLook.SLEEVE;
		if (corners) rows.add(slide("Corners", 0, 40, 1, () -> l.coverCorners, v -> l.coverCorners = v, PLAIN));
		if (l.shape != PlayerLook.SQUARE) rows.add(new Rows.Toggle("Spin while it plays", null, () -> l.spin, v -> l.spin = v).half());
		rows.add(new Rows.Toggle("Shadow around it", null, () -> l.coverShadow, v -> l.coverShadow = v).half());
	}

	private void text(List<Rows.Row> rows, PlayerLook l) {
		rows.add(Parts.closed("Title and artist"));
		rows.add(slide("Title size", 50, 250, 5, () -> l.titleSize, v -> l.titleSize = v, PERCENT));
		rows.add(slide("Other text", 50, 250, 5, () -> l.textSize, v -> l.textSize = v, PERCENT));
		rows.add(new Rows.Toggle("Bold title", null, () -> l.bold, v -> l.bold = v).half());
		rows.add(new Rows.Toggle("Title in two colors", null, () -> l.titleBlend, v -> l.titleBlend = v).half());
		rows.add(new Rows.Toggle("Artist", null, () -> l.artist, v -> l.artist = v).half());
		if (l.layout != PlayerLook.LINE) rows.add(new Rows.Toggle("Album", null, () -> l.album, v -> l.album = v).half());
		rows.add(new Rows.Toggle("Slide long titles", "Off cuts what does not fit", () -> l.slide, v -> l.slide = v));
		rows.add(new Rows.Dropdown("Dancing bars", "They move while a song plays, but can't hear the beat", () -> PlayerLook.BEATS, () -> l.beats, v -> l.beats = v));
	}

	private void bar(List<Rows.Row> rows, PlayerLook l) {
		rows.add(Parts.closed("Progress bar"));
		rows.add(new Rows.Toggle("Show the progress bar", null, () -> l.bar, v -> {
			l.bar = v;
			screen.refresh();
		}));
		if (!l.bar) return;
		rows.add(new Rows.Dropdown("Style", null, () -> PlayerLook.BARS, () -> l.barStyle, v -> l.barStyle = v));
		rows.add(new Rows.Dropdown("Time", null, () -> List.of("Now and the end", "Only now", "What is left", "Hidden"), () -> l.clock, v -> l.clock = v));
		rows.add(slide("Height", 1, 20, 1, () -> l.barHeight, v -> l.barHeight = v, v -> "" + v));
		if (l.layout != PlayerLook.LINE) rows.add(new Rows.Toggle("Along the bottom edge", null, () -> l.barAtEdge, v -> l.barAtEdge = v).half());
	}

	private void lyrics(List<Rows.Row> rows, PlayerLook l) {
		Config.Music c = c();
		rows.add(Parts.closed("Lyrics"));
		rows.add(pick("Lyrics", "The song's title, artist, album and length go to lrclib.net to find them", List.of("In the player", "In a panel of their own", "Off"),
			() -> !c.lyrics ? 2 : Hud.isOn(MusicHud.LYRICS) ? 1 : 0, v -> {
				c.lyrics = v != 2;
				Hud.setOn(MusicHud.LYRICS, v == 1);
			}));
		if (!c.lyrics) return;
		boolean apart = Hud.isOn(MusicHud.LYRICS);
		if (apart) {
			rows.add(slide("Width of the panel", 100, 500, 10, () -> l.lyricWidth, v -> l.lyricWidth = v, v -> "" + v));
			rows.add(new Rows.Toggle("Background", null, () -> l.lyricBack, v -> l.lyricBack = v).half());
		}
		rows.add(slide("Lines", 1, 9, 1, () -> l.lyricLines, v -> l.lyricLines = v, v -> "" + v));
		rows.add(slide("Letter size", 50, 300, 5, () -> l.lyricSize, v -> l.lyricSize = v, PERCENT));
		rows.add(slide("Other lines", 0, 100, 5, () -> l.lyricOthers, v -> l.lyricOthers = v, PERCENT));
		rows.add(new Rows.Dropdown("Alignment", null, () -> SIDES, () -> l.lyricAlign, v -> l.lyricAlign = v));
		rows.add(new Rows.Dropdown("Next line", "How it comes in", () -> List.of("Scroll", "Fade", "At once"), () -> l.lyricMotion, v -> l.lyricMotion = v));
		rows.add(new Rows.Slider("Grow the line that is sung", null, 100, 160, 5, () -> l.lyricZoom, v -> l.lyricZoom = v, v -> v == 100 ? "Off" : v + "%"));
		rows.add(new Rows.Toggle("Color the line while it is sung", "A guess, because lyrics only say when a line starts", () -> l.lyricFill, v -> l.lyricFill = v));
		rows.add(new Rows.Toggle("Soft first and last line", null, () -> l.lyricSoft, v -> l.lyricSoft = v));
		rows.add(new Rows.Slider("Timing", "When the words run ahead or behind", -3000, 3000, 100, () -> c.lyricShift, v -> c.lyricShift = v,
			v -> v == 0 ? "On time" : Math.abs(v) / 1000.0 + "s " + (v > 0 ? "sooner" : "later")));
	}

	// The rest

	private static Rows.Row key(String label, Button b) {
		return new Rows.KeyBind(label, null, () -> Music.key(b), v -> Music.key(b, v));
	}

	private static void keys(List<Rows.Row> rows) {
		rows.add(Parts.section("Keys"));
		rows.add(key("Back", Button.PREVIOUS));
		rows.add(key("Play and pause", Button.PLAY_PAUSE));
		rows.add(key("Skip", Button.NEXT));
		rows.add(new Rows.Note("The keys work while you play, not with a menu or the chat open. They are in Minecraft's own controls too."));
		rows.add(new Rows.Buttons("From here", null, List.of(
			new Rows.Action("Back", () -> Music.press(Button.PREVIOUS)), new Rows.Action("Play / pause", () -> Music.press(Button.PLAY_PAUSE)),
			new Rows.Action("Skip", () -> Music.press(Button.NEXT)))));
	}

	private static List<InfoLine> keyStatus() {
		if (SpotifyKey.busy()) return List.of(InfoLine.of("Say yes in your browser, then come back here", Parts.l().warn));
		if (!SpotifyKey.message().isEmpty()) return List.of(InfoLine.of(SpotifyKey.message(), Parts.l().warn));
		return List.of(SpotifyKey.on() ? InfoLine.of("Connected. This follows your Spotify on every device", Parts.l().good) : Parts.quiet("Not connected"));
	}

	private void ownKey(List<Rows.Row> rows) {
		rows.add(Parts.closed("Your own Spotify key"));
		rows.add(new Rows.Note("Not needed for Spotify on this PC. With a key of your own, the player also shows and steers what plays on your phone or another device. Spotify only gives keys to people with Premium."));
		rows.add(new Rows.Info(MusicTab::keyStatus));
		if (SpotifyKey.on()) {
			rows.add(new Rows.Button("Your key", null, "Disconnect", () -> {
				SpotifyKey.disconnect();
				screen.refresh();
			}).confirm());
			return;
		}
		rows.add(new Rows.Button("1. Make an app on Spotify's site", "Any name will do. Tick \"Web API\"", "Open", () -> Util.getPlatform().openUri(SpotifyKey.DASHBOARD)));
		rows.add(new Rows.Button("2. Give it this Redirect URI", SpotifyKey.BACK, "Copy", () -> Minecraft.getInstance().keyboardHandler.setClipboard(SpotifyKey.BACK)));
		rows.add(new Rows.Text("3. Paste its Client ID", null, "Client ID", 150, () -> typedKey, v -> typedKey = v.strip()).input());
		rows.add(new Rows.Button("4. Log in with your browser", "You do this again twice a year, Spotify wants that", "Connect", () -> {
			SpotifyKey.id(typedKey);
			SpotifyKey.connect();
		}));
	}

	private static List<InfoLine> status() {
		if (!Music.problem().isEmpty()) return List.of(InfoLine.of(Music.problem(), Parts.l().warn));
		Music.View v = Music.view();
		if (v == null) return List.of(Parts.quiet(Music.app() == App.SPOTIFY ? "Open Spotify on this PC and play something. No login needed."
			: "Play something on YouTube Music, in your browser or its app. No login needed."));
		return List.of(InfoLine.of(v.song().title(), Parts.l().text, v.song().artist(), Parts.l().subtext));
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		this.screen = screen;
		connected = SpotifyKey.on();
		Config.Music c = c();
		if (Config.showingDefaults()) c.look = base.copy();
		else base = c.kept.stream().filter(k -> k.style.equals(c.look.style)).findFirst().orElseGet(() -> PlayerLook.of(c.look.style));
		PlayerLook l = c.look;

		String app = Music.app().title;
		rows.add(new Rows.Info(MusicTab::status));
		rows.add(new AppRow(App.SPOTIFY, "Its app on this PC", screen::refresh));
		rows.add(new AppRow(App.YOUTUBE, "Your browser or its app", screen::refresh));
		rows.add(Parts.panel(MusicHud.PLAYER, "Show the player", "Whenever " + app + " plays on this PC"));
		rows.add(Parts.layout(screen));
		rows.add(Parts.size(MusicHud.PLAYER));
		looks(rows);
		layout(rows, l);
		colors(rows, l);
		background(rows, l);
		cover(rows, l);
		text(rows, l);
		bar(rows, l);
		lyrics(rows, l);
		keys(rows);
		rows.add(Parts.section("When it shows"));
		rows.add(new Rows.Dropdown("Show it", null, () -> List.of("Always", "While music plays", "When a new song starts"), () -> c.show, v -> c.show = v));
		rows.add(new Rows.Toggle("Other music apps too", "When " + app + " is closed, follow what else plays", () -> c.otherApps, v -> c.otherApps = v));
		if (Music.app() == App.SPOTIFY) ownKey(rows);
		else youtube(rows);
	}
}
