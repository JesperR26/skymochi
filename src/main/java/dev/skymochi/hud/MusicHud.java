package dev.skymochi.hud;

import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.gui.Theme;
import dev.skymochi.music.Beat;
import dev.skymochi.music.Lyrics;
import dev.skymochi.music.Music;
import dev.skymochi.music.Song;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The song that is on, with its cover and the words that are sung. */
public final class MusicHud extends HudWidget {
	public static final int SCROLL = 0;
	public static final int FADE = 1;
	private static final int PAD = 6;
	private static final int ROW = 11;
	/** Room for the title, the artist and the time. */
	private static final int TEXT_H = 30;
	private static final long HIDE_AFTER_MS = 5000;
	private static final long MESSAGE_MS = 6000;
	private static final float FADE_SECONDS = 0.15F;

	/** One row on the screen. Long lines of a song take several. */
	private record Row(String text, int line) {
	}

	private static final Music.View SAMPLE = new Music.View(new Song("Song title", "Artist", "Album", 215_000), new Beat(83_000, 0, false), 0, 0,
		new Lyrics(Lyrics.State.READY, List.of(new Lyrics.Line(70_000, "The line before"), new Lyrics.Line(80_000, "The line that is sung now"),
			new Lyrics.Line(90_000, "The line that comes next"), new Lyrics.Line(100_000, "And the one after that"))), 0);

	private List<Row> rows = List.of();
	private Lyrics rowsOf;
	private int rowsWidth;
	private String rowsFont = "";
	/** The row at the top, with a fraction while it moves. */
	private float top;
	/** Where it is going to, and how visible the words are meanwhile when they fade. */
	private float target;
	private float visible = 1;
	private long lastFrame;

	public MusicHud() {
		super("music", "Spotify", true, 0.01F, 0.5F);
	}

	private static Config.Music cfg() {
		return Config.get().music;
	}

	@Override
	public boolean active() {
		Music.View v = Music.view();
		return v != null && !(cfg().hideWhenPaused && v.quietSince() > 0 && System.currentTimeMillis() - v.quietSince() > HIDE_AFTER_MS);
	}

	private static Music.View shown(boolean preview) {
		Music.View v = Music.view();
		return v == null && preview ? SAMPLE : v;
	}

	private static int headHeight() {
		return cfg().cover ? cfg().coverSize : TEXT_H;
	}

	/** How many rows the words take now. */
	private static int lyricRows(Music.View v) {
		if (v == null || !cfg().lyrics) return 0;
		return switch (v.lyrics().state()) {
			// The same room as with words, so the panel does not jump with every song.
			case READY, LOADING -> cfg().lyricLines;
			default -> System.currentTimeMillis() - v.lyricsAt() < MESSAGE_MS ? 1 : 0;
		};
	}

	@Override
	protected int baseWidth(boolean preview) {
		return cfg().width;
	}

	@Override
	protected int baseHeight(boolean preview) {
		int lines = lyricRows(shown(preview));
		return PAD + headHeight() + (lines > 0 ? 5 + lines * ROW : 0) + PAD - 1;
	}

	private static String clock(long ms) {
		long s = ms / 1000;
		return s >= 3600 ? "%d:%02d:%02d".formatted(s / 3600, s / 60 % 60, s % 60) : "%d:%02d".formatted(s / 60, s % 60);
	}

	@Override
	protected void paint(GuiGraphicsExtractor g, boolean preview, float partialTick) {
		Music.View v = shown(preview);
		if (v == null) return;
		Look l = Theme.look();
		Config.Music c = cfg();
		int w = baseWidth(preview);
		int h = baseHeight(preview);
		int head = headHeight();
		long at = v.at(System.currentTimeMillis());
		if (l.hudBackgroundOn) Theme.panel(g, 0, 0, w, h, l.hudBackground);
		if (l.hudBorder) Theme.border(g, 0, 0, w, h, Theme.withAlpha(l.accent, 170));
		if (l.hudStripe) g.fill(0, l.corners, 2, h - l.corners, l.accent2);

		int x = PAD;
		if (c.cover) {
			cover(g, x, PAD, head, v != SAMPLE, !v.beat().playing() && v != SAMPLE);
			x += head + 7;
		}
		int room = w - PAD - x;
		int y = PAD + Math.max(0, (head - TEXT_H) / 4);
		Theme.hudText(g, Theme.cut(v.song().title(), room), x, y, l.hudTitle);
		Theme.hudText(g, Theme.cut(v.song().artist(), room), x, y + ROW, l.subtextOnHud());
		if (c.time) time(g, l, v, at, x, PAD + head - 8, room);

		int lines = lyricRows(v);
		if (lines > 0) lyrics(g, l, v, at + c.lyricShift, PAD, PAD + head + 5, w - PAD * 2, lines);
	}

	private static void time(GuiGraphicsExtractor g, Look l, Music.View v, long at, int x, int y, int room) {
		String now = clock(at);
		Theme.hudText(g, now, x, y, l.subtextOnHud());
		long length = v.song().lengthMs();
		if (length <= 0) return;
		String end = clock(length);
		int endW = Theme.width(end);
		Theme.hudText(g, end, x + room - endW, y, l.subtextOnHud());
		// As wide as the end, so the bar stands still while the numbers change.
		int barX = x + Math.max(endW, Theme.width(now)) + 5;
		int barW = x + room - endW - 5 - barX;
		if (barW > 8) Theme.bar(g, barX, y + 3, barW, 2, at / (double) length, l.accent, Theme.withAlpha(-1, 50));
	}

	private static void cover(GuiGraphicsExtractor g, int x, int y, int size, boolean real, boolean paused) {
		Identifier id = real ? Music.cover() : null;
		if (id != null) {
			g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0, 0, size, size, 1, 1, 1, 1, paused ? 0xFF707070 : -1);
		} else {
			Look l = Theme.look();
			g.fillGradient(x, y, x + size, y + size, l.accent, l.accent2);
			if (!paused) note(g, x + size / 2, y + size / 2, Math.max(1, size / 18));
		}
		if (!paused) return;
		int bar = Math.max(2, size / 9);
		int tall = size / 3;
		int cx = x + size / 2;
		int cy = y + (size - tall) / 2;
		g.fill(cx - bar - bar / 2, cy, cx - bar / 2, cy + tall, 0xE6FFFFFF);
		g.fill(cx + bar - bar / 2, cy, cx + bar * 2 - bar / 2, cy + tall, 0xE6FFFFFF);
	}

	/** Two notes tied together, out of blocks of {@code s} pixels. */
	private static void note(GuiGraphicsExtractor g, int cx, int cy, int s) {
		int color = 0xE6FFFFFF;
		int x = cx - 4 * s;
		int y = cy - 4 * s;
		g.fill(x + 2 * s, y, x + 8 * s, y + 2 * s, color);
		g.fill(x + 2 * s, y + 2 * s, x + 3 * s, y + 6 * s, color);
		g.fill(x + 7 * s, y + 2 * s, x + 8 * s, y + 5 * s, color);
		g.fill(x, y + 6 * s, x + 3 * s, y + 8 * s, color);
		g.fill(x + 5 * s, y + 5 * s, x + 8 * s, y + 7 * s, color);
	}

	private void lyrics(GuiGraphicsExtractor g, Look l, Music.View v, long at, int x, int y, int w, int lines) {
		Lyrics words = v.lyrics();
		if (words.state() != Lyrics.State.READY) {
			String s = switch (words.state()) {
				case LOADING -> "Looking for lyrics...";
				case INSTRUMENTAL -> "This song has no words";
				case NOT_TIMED -> "Lyrics without times, so not shown";
				case FAILED -> "Could not load lyrics";
				default -> "No lyrics found";
			};
			Theme.hudText(g, Theme.cut(s, w), x, y + (lines - 1) * ROW / 2, Theme.withAlpha(l.hudText, 110));
			return;
		}
		if (words != rowsOf || w != rowsWidth || !l.font.equals(rowsFont)) {
			boolean other = words != rowsOf;
			rows = layOut(words, w);
			rowsOf = words;
			rowsWidth = w;
			rowsFont = l.font;
			if (other) lastFrame = 0;
		}
		int line = words.at(at);
		int first = 0;
		while (first < rows.size() && rows.get(first).line < line) first++;
		int count = 0;
		while (first + count < rows.size() && rows.get(first + count).line == Math.max(0, line)) count++;
		// The line that is sung stands in the middle. When it does not fit, it starts at the top.
		float goal = count >= lines ? first : (float) Math.ceil(first + count / 2.0F - lines / 2.0F);
		move(goal, lines, l.animations ? cfg().lyricMotion : -1);

		g.enableScissor(x, y, x + w, y + lines * ROW);
		g.pose().pushMatrix();
		g.pose().translate(0, -top * ROW);
		int from = Math.max(0, (int) Math.floor(top));
		int to = Math.min(rows.size(), (int) Math.ceil(top) + lines);
		for (int i = from; i < to; i++) {
			Row r = rows.get(i);
			int alpha = Math.round((r.line == line ? 255 : 110) * visible);
			// Fully transparent text is drawn opaque by the game.
			if (alpha > 8) Theme.hudText(g, r.text, x, y + 1 + i * ROW, Theme.withAlpha(l.hudText, alpha));
		}
		g.pose().popMatrix();
		g.disableScissor();
	}

	private void move(float goal, int lines, int motion) {
		long now = System.nanoTime();
		float dt = lastFrame == 0 ? -1 : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
		lastFrame = now;
		boolean far = Math.abs(goal - top) > lines + 3;
		if (dt < 0 || motion != SCROLL && motion != FADE || motion == SCROLL && far) {
			top = target = goal;
			visible = 1;
		} else if (motion == SCROLL) {
			target = goal;
			visible = 1;
			top = Theme.approach(top, goal, 9, dt);
		} else {
			target = goal;
			if (top != target) {
				visible = Math.max(0, visible - dt / FADE_SECONDS);
				if (visible == 0) top = target;
			} else {
				visible = Math.min(1, visible + dt / FADE_SECONDS);
			}
		}
	}

	private static List<Row> layOut(Lyrics words, int w) {
		List<Row> out = new ArrayList<>();
		for (int i = 0; i < words.lines().size(); i++) {
			String text = words.lines().get(i).text();
			if (text.isEmpty()) {
				out.add(new Row("♪", i));
				continue;
			}
			for (String part : Theme.wrap(text, w)) {
				// Some languages have no spaces to break at.
				while (Theme.width(part) > w && part.length() > 1) {
					int n = part.length() - 1;
					while (n > 1 && Theme.width(part.substring(0, n)) > w) n--;
					if (Character.isHighSurrogate(part.charAt(n - 1)) && n < part.length()) n = n > 1 ? n - 1 : n + 1;
					out.add(new Row(part.substring(0, n), i));
					part = part.substring(n);
				}
				out.add(new Row(part, i));
			}
		}
		return out;
	}
}
