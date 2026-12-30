package dev.skymochi.hud;

import dev.skymochi.config.Config;
import dev.skymochi.config.PlayerLook;
import dev.skymochi.gui.Shapes;
import dev.skymochi.gui.Shapes.Ramp;
import dev.skymochi.gui.Theme;
import dev.skymochi.music.Art;
import dev.skymochi.music.Beat;
import dev.skymochi.music.Lyrics;
import dev.skymochi.music.Music;
import dev.skymochi.music.Song;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Draws the song that is on the way a {@link PlayerLook} says. Every place that shows it has its own painter, because things move. */
public final class PlayerPainter {
	/** What to show while nothing plays. */
	public static final Music.View SAMPLE = new Music.View(new Song("Song title", "Artist", "Album", 215_000), new Beat(83_000, 0, false), 0, 0,
		new Lyrics(Lyrics.State.READY, List.of(new Lyrics.Line(70_000, "The line before"), new Lyrics.Line(80_000, "The line that is sung now"),
			new Lyrics.Line(90_000, "The line that comes next"), new Lyrics.Line(100_000, "And the one after that"))), 0);

	private static final int GAP = 7;
	/** How much of a record comes out of its sleeve. */
	private static final double OUT = 0.42;
	private static final double LABEL = 0.46;
	private static final double TURN = 1.3;
	private static final int BEATS_W = 11;
	private static final double CHANGE_MS = 600;
	private static final double SLIDE_SPEED = 22;
	private static final double SLIDE_WAIT = 2;
	private static final int BLACK = 0xFF000000;

	private static Art sample;
	private static Art blank;
	private static int blankOf;

	private final Supplier<PlayerLook> look;
	private final LyricsPainter words = new LyricsPainter();
	private Art art;
	private Art before;
	private long changedAt;
	private long lastFrame;
	/** 1 while it plays and 0 when it is paused, with everything in between. */
	private float energy;
	private double turned;

	// Of the frame that is drawn now.
	private PlayerLook l;
	private Brush b;
	private Tones tones;
	private Music.View view;
	private long time;
	private float mix;

	public PlayerPainter(Supplier<PlayerLook> look) {
		this.look = look;
	}

	/** Where everything goes. The text starts at {@code textY}, the bar has its middle at {@code barY}. */
	private record Plan(int w, int h, double coverX, double coverY, double textX, double textY, double textW, double barX, double barY, double barW, double lyricsY, int lines) {
	}

	private static int letters(int size) {
		return Math.max(4, Math.round(8 * size / 100.0F));
	}

	private static int textHeight(PlayerLook l) {
		int line = letters(l.textSize) + 3;
		return letters(l.titleSize) + (l.artist ? line : 0) + (l.album ? line : 0);
	}

	private static boolean barInside(PlayerLook l) {
		return l.bar && !barAtEdge(l);
	}

	private static boolean barAtEdge(PlayerLook l) {
		return l.bar && (l.barAtEdge || l.layout == PlayerLook.LINE);
	}

	private static int barHeight(PlayerLook l) {
		return l.barStyle == PlayerLook.BAR_KNOB ? l.barHeight + 4 : l.barStyle == PlayerLook.BAR_WAVE ? l.barHeight + 5 : l.barHeight;
	}

	private static int coverWidth(PlayerLook l) {
		if (!l.cover || l.layout == PlayerLook.BEHIND) return 0;
		return l.shape == PlayerLook.SLEEVE ? (int) Math.ceil(l.coverSize * (1 + OUT)) : l.coverSize;
	}

	private static Plan plan(PlayerLook l, Music.View v, boolean lyrics) {
		int pad = l.padding;
		int inner = l.width - pad * 2;
		int text = textHeight(l);
		int bar = barInside(l) ? Math.max(barHeight(l), l.clock == 3 ? 0 : letters(l.textSize)) : 0;
		int cw = coverWidth(l);
		int ch = cw == 0 ? 0 : l.coverSize;
		double coverX = pad;
		double coverY = pad;
		double textX = pad;
		double textY;
		double textW = inner;
		double barX = pad;
		double barY;
		int bottom;
		switch (l.layout) {
			case PlayerLook.TOP, PlayerLook.BEHIND -> {
				coverX = (l.width - cw) / 2.0;
				textY = l.layout == PlayerLook.BEHIND ? l.coverSize : pad + ch + (ch > 0 ? GAP : 0);
				barY = textY + text + 6 + bar / 2.0;
				bottom = (int) (textY + text + (bar > 0 ? 6 + bar : 0));
			}
			case PlayerLook.LINE -> {
				int high = Math.max(ch, letters(l.titleSize));
				coverY = pad + (high - ch) / 2.0;
				textX = pad + (cw > 0 ? cw + GAP - 1 : 3);
				textW = l.width - pad - 3 - textX;
				textY = pad + (high - letters(l.titleSize)) / 2.0 + 0.5;
				barY = 0;
				bottom = pad + high;
			}
			default -> {
				int below = bar > 0 ? bar + 5 : 0;
				int high = Math.max(ch, text + below);
				if (cw > 0) textW -= cw + GAP;
				if (l.layout == PlayerLook.RIGHT) coverX = l.width - pad - cw;
				else if (cw > 0) textX += cw + GAP;
				coverY = pad + (high - ch) / 2.0;
				textY = pad + (high - below - text) / 2.0;
				barX = textX;
				barY = pad + high - bar / 2.0;
				bottom = pad + high;
			}
		}
		int lines = lyrics ? LyricsPainter.rows(l, v) : 0;
		int lyricsY = bottom + 6;
		if (lines > 0) bottom = lyricsY + lines * LyricsPainter.rowHeight(l) - 1;
		int h = bottom + pad;
		if (barAtEdge(l)) h += Math.max(lines > 0 ? 2 : 0, l.barHeight + 3 - pad);
		return new Plan(l.width, h, coverX, coverY, textX, textY, textW, barX, barY, barInside(l) ? textW : 0, lyricsY, lines);
	}

	public int width() {
		return look.get().width;
	}

	/** @param lyrics whether the words are a part of it */
	public int height(Music.View v, boolean lyrics) {
		return plan(look.get(), v == null ? SAMPLE : v, lyrics).h;
	}

	/** The colors it would have with this song. */
	public Tones tones() {
		return Tones.of(look.get(), cover(Music.view()).palette);
	}

	private static Art cover(Music.View v) {
		if (v == null || v == SAMPLE) {
			if (sample == null) sample = Art.sample();
			return sample;
		}
		Art a = Music.art();
		if (a != null) return a;
		int accent = Theme.look().accent;
		int accent2 = Theme.look().accent2;
		if (blank == null || blankOf != accent * 31 + accent2) {
			blank = Art.none(accent, accent2);
			blankOf = accent * 31 + accent2;
		}
		return blank;
	}

	/** @param seen how visible it is, from 0 to 1 */
	public void paint(GuiGraphicsExtractor g, Music.View v, boolean lyrics, float seen) {
		begin(g, v, seen);
		Plan p = plan(l, view, lyrics);
		Theme.withFont(l.font, () -> {
			background(p);
			if (l.cover && l.layout != PlayerLook.BEHIND) cover(p.coverX, p.coverY, l.coverSize);
			double in = Theme.look().animations && view != SAMPLE ? Shapes.soft((time - view.seenAt()) / 400.0) : 1;
			if (l.layout == PlayerLook.LINE) oneLine(p, in);
			else texts(p, in);
			long at = view.at(time);
			double part = view.song().lengthMs() > 0 ? Math.clamp(at / (double) view.song().lengthMs(), 0.0, 1.0) : 0;
			if (barInside(l)) barWithClock(p, at, part);
			if (barAtEdge(l)) {
				double r = Math.min(l.corners, Math.min(p.w, p.h) / 2.0);
				// Just inside of the curve of the corners.
				double side = r < 2 ? 0 : r - Math.sqrt(r * r - (r - 1.5) * (r - 1.5)) + 1;
				bar(side, p.h - l.barHeight / 2.0 - (r < 2 ? 0 : 1.5), p.w - side * 2, part);
			}
			if (p.lines > 0) words.paint(b, l, tones, view, at + Config.get().music.lyricShift, l.padding, p.lyricsY, p.w - l.padding * 2, p.lines);
		});
	}

	public int lyricsWidth() {
		return look.get().lyricWidth;
	}

	public int lyricsHeight() {
		PlayerLook k = look.get();
		return k.lyricLines * LyricsPainter.rowHeight(k) + (k.lyricBack ? k.padding * 2 - 1 : 0);
	}

	/** Only the words, for a panel of their own. */
	public void paintLyrics(GuiGraphicsExtractor g, Music.View v, float seen) {
		begin(g, v, seen);
		int pad = l.lyricBack ? l.padding : 0;
		Theme.withFont(l.font, () -> {
			if (l.lyricBack) background(new Plan(lyricsWidth(), lyricsHeight(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
			words.paint(b, l, tones, view, view.at(time) + Config.get().music.lyricShift, pad, pad, lyricsWidth() - pad * 2, l.lyricLines);
		});
	}

	private void begin(GuiGraphicsExtractor g, Music.View v, float seen) {
		l = look.get();
		view = v == null ? SAMPLE : v;
		b = new Brush(g, seen, l.shadow);
		time = System.currentTimeMillis();
		long nano = System.nanoTime();
		float dt = lastFrame == 0 ? 10 : Math.min(0.1F, (nano - lastFrame) / 1.0E9F);
		lastFrame = nano;
		boolean plays = view.beat().playing() || view == SAMPLE;
		energy = Theme.approach(energy, plays ? 1 : 0, 6, dt);
		if (l.spin && Theme.look().animations) turned = (turned + dt * TURN * energy) % (Math.PI * 2);
		Art now = cover(view);
		if (now != art) {
			before = art;
			art = now;
			changedAt = time;
		}
		mix = before == null || !Theme.look().animations ? 1 : (float) Shapes.soft((time - changedAt) / CHANGE_MS);
		if (mix >= 1) before = null;
		tones = Tones.of(l, art.palette);
		if (before != null) tones = Tones.of(l, before.palette).mix(tones, mix);
	}

	/** Goes up and down between -1 and 1. */
	private double sway(double seconds, double from) {
		if (!Theme.look().animations) return 0;
		return Math.sin(time % 10_000_000 / 1000.0 / seconds * Math.PI * 2 + from);
	}

	// Behind it all

	private void background(Plan p) {
		int w = p.w;
		int h = p.h;
		boolean behind = l.layout == PlayerLook.BEHIND;
		int back = behind ? PlayerLook.BLURRED : l.back;
		if (back == PlayerLook.NOTHING) {
			if (l.beats == PlayerLook.BEATS_BELOW) beats(0, h, w, h * 0.7, 0.25);
			return;
		}
		double r = l.corners;
		double solid = l.solid / 100.0;
		if (l.glow > 0) {
			double strong = l.glowStrength / 100.0 * (l.pulse ? 0.8 + 0.2 * sway(4, 0) * energy : 1);
			b.glow(0, 0, w, h, r, l.glow, Brush.faint(tones.glow(), strong));
		}
		if (behind) {
			for (Art a : before == null ? new Art[]{art} : new Art[]{before, art}) {
				double side = Math.max(w, h);
				b.filled(Brush.sharp(a), w, h, r, side, (side - w) / 2, (side - h) / 2, Brush.faint(-1, a == art ? mix * solid : solid));
			}
			b.box(0, 0, w, h, r, Ramp.FLAT, Brush.faint(tones.back2(), l.dark / 100.0 * 0.5 * solid));
			b.box(0, 0, w, h, r, Ramp.SHADE, Brush.faint(tones.back2(), 0.93 * solid));
		} else if (back == PlayerLook.BLURRED) {
			for (Art a : before == null ? new Art[]{art} : new Art[]{before, art}) blurred(a, w, h, r, a == art ? mix * solid : solid);
			b.box(0, 0, w, h, r, Ramp.FLAT, Brush.faint(BLACK, l.dark / 100.0 * solid));
		} else {
			b.box(0, 0, w, h, r, Ramp.FLAT, Brush.faint(tones.back(), solid));
			if (back == PlayerLook.BLEND) {
				Ramp ramp = l.blend == 0 ? Ramp.DOWN : l.blend == 1 ? Ramp.RIGHT : Ramp.DIAGONAL;
				b.box(0, 0, w, h, r, ramp, Brush.faint(tones.back2(), solid));
			}
		}
		if (l.beats == PlayerLook.BEATS_BELOW) beats(r * 0.6, h - 1, w - r * 1.2, h * 0.7, 0.22);
		if (l.border > 0) {
			b.ring(0, 0, w, h, r, l.border, Ramp.FLAT, tones.border());
			b.ring(0, 0, w, h, r, l.border, Ramp.DIAGONAL, tones.glow());
		}
	}

	/** Two layers of the blurred cover that slide over each other. */
	private void blurred(Art a, int w, int h, double r, double alpha) {
		double long1 = Math.max(w, h);
		boolean moves = l.drift;
		double side = long1 * 1.3;
		b.filled(Brush.blurred(a), w, h, r, side, (side - w) * (0.5 + (moves ? 0.5 * sway(23, 0) : 0)), (side - h) * (0.5 + (moves ? 0.5 * sway(31, 1) : 0)), Brush.faint(-1, alpha));
		if (!moves) return;
		double wide = long1 * 2;
		b.filled(Brush.blurred(a), w, h, r, wide, (wide - w) * (0.5 + 0.5 * sway(17, 2)), (wide - h) * (0.5 + 0.5 * sway(27, 4)), Brush.faint(-1, alpha * 0.45));
	}

	/** Bars that dance along. They do not hear the music, so they only know whether it plays. */
	private void beats(double x, double bottom, double w, double h, double alpha) {
		int n = Math.max(3, (int) (w / 6));
		double step = w / n;
		for (int i = 0; i < n; i++) {
			double high = h * beat(i);
			b.rect(x + i * step + step * 0.15, bottom - high, step * 0.7, high, Brush.faint(Theme.lerpColor(tones.bar(), tones.bar2(), i / (float) n), alpha));
		}
	}

	private double beat(int i) {
		double t = Theme.look().animations ? time % 10_000_000 / 1000.0 : 0;
		double jump = 0.5 + 0.22 * Math.sin(t * (4.1 + i * 7 % 5 * 0.9) + i * 1.7) + 0.18 * Math.sin(t * (7.3 + i * 3 % 4 * 1.3) + i * 2.9) + 0.1 * Math.sin(t * 2.2);
		return 0.12 + 0.88 * Math.clamp(jump, 0.05, 1.0) * energy;
	}

	private void smallBeats(double x, double bottom, double h, int color, int color2) {
		for (int i = 0; i < 4; i++) {
			double high = Math.max(1, h * beat(i * 3 + 1));
			b.rect(x + i * 3, bottom - high, 2, high, Theme.lerpColor(color, color2, i / 3.0F));
		}
	}

	// The cover

	private void cover(double x, double y, double size) {
		double r = switch (l.shape) {
			case PlayerLook.SQUARE, PlayerLook.SLEEVE -> Math.min(l.coverCorners, size / 2);
			default -> size / 2;
		};
		if (l.shape == PlayerLook.SLEEVE) {
			double disc = size * 0.94;
			double dx = x + size - disc + size * OUT * (0.25 + 0.75 * energy);
			record(dx, y + (size - disc) / 2, disc);
		}
		if (l.coverShadow) b.glow(x, y + 0.8, size, size, r, Math.max(3, size / 9), 0x90000000);
		if (l.shape == PlayerLook.RECORD) {
			record(x, y, size);
		} else {
			int light = Theme.lerpColor(0xFF8A8A8A, -1, energy);
			picture(x, y, size, r, l.shape == PlayerLook.CIRCLE, light);
		}
		if (l.beats == PlayerLook.BEATS_ON_COVER) {
			double high = Math.max(6, size * 0.24);
			b.box(x + size / 2 - 8, y + size - high - 5, 16, high + 4, 2.5, Ramp.FLAT, 0x80000000);
			smallBeats(x + size / 2 - 5.5, y + size - 3, high, -1, -1);
		}
		int pause = Brush.faint(0xF0FFFFFF, 1 - energy);
		double thick = Math.max(1.5, size / 11);
		double tall = size * 0.3;
		b.pillUp(x + size / 2 - thick * 1.6, y + (size - tall) / 2, thick, tall, pause);
		b.pillUp(x + size / 2 + thick * 0.6, y + (size - tall) / 2, thick, tall, pause);
	}

	private void record(double x, double y, double size) {
		b.record(x, y, size, -1);
		double label = size * LABEL;
		picture(x + (size - label) / 2, y + (size - label) / 2, label, label / 2, true, -1);
		b.dot(x + size / 2, y + size / 2, size * 0.045, 0xFF17151C);
	}

	private void picture(double x, double y, double size, double r, boolean turns, int light) {
		b.g.pose().pushMatrix();
		b.g.pose().translate((float) (x + size / 2), (float) (y + size / 2));
		if (turns) b.g.pose().rotate((float) turned);
		if (before != null) b.cover(before, -size / 2, -size / 2, size, r, light);
		b.cover(art, -size / 2, -size / 2, size, r, Brush.faint(light, mix));
		b.g.pose().popMatrix();
	}

	// Text

	private void texts(Plan p, double in) {
		double y = p.textY + (1 - in) * 4;
		double small = l.textSize / 100.0;
		boolean dance = l.beats == PlayerLook.BEATS_AT_TITLE;
		double room = p.textW - (dance ? BEATS_W + 4 : 0);
		line(title(), p.textX, y, room, l.titleSize / 100.0, tones.title(), in);
		if (dance) smallBeats(p.textX + p.textW - BEATS_W, y + letters(l.titleSize) - 1, letters(l.titleSize), tones.bar(), tones.bar2());
		y += letters(l.titleSize) + 3;
		if (l.artist) {
			String clock = barAtEdge(l) ? clock() : "";
			double cw = clock.isEmpty() ? 0 : Theme.width(clock) * small + 6;
			line(Theme.styled(view.song().artist()), p.textX, y, p.textW - cw, small, tones.text(), in);
			if (cw > 0) b.text(Theme.styled(clock), p.textX + p.textW - cw + 6, y, small, tones.text());
			y += letters(l.textSize) + 3;
		}
		if (l.album) line(Theme.styled(view.song().album()), p.textX, y, p.textW, small, Brush.faint(tones.text(), 0.75), in);
	}

	private void oneLine(Plan p, double in) {
		double small = l.textSize / 100.0;
		double right = p.textX + p.textW;
		if (l.beats == PlayerLook.BEATS_AT_TITLE) {
			right -= BEATS_W;
			smallBeats(right, p.textY + letters(l.titleSize) - 0.5, letters(l.titleSize), tones.bar(), tones.bar2());
			right -= 5;
		}
		String clock = l.bar ? clock() : "";
		if (!clock.isEmpty()) {
			right -= Theme.width(clock) * small;
			b.text(Theme.styled(clock), right, p.textY + (letters(l.titleSize) - letters(l.textSize)) / 2.0, small, tones.text());
			right -= 5;
		}
		MutableComponent all = Component.empty().append(title());
		if (l.artist && !view.song().artist().isBlank()) all.append(Theme.styled("  " + view.song().artist()).copy().withColor(tones.text() & 0xFFFFFF));
		line(all, p.textX, p.textY + (1 - in) * 4, right - p.textX, l.titleSize / 100.0, tones.title(), in);
	}

	private Component title() {
		Style style = l.bold ? Theme.style().withBold(true) : Theme.style();
		String s = view.song().title();
		if (!l.titleBlend) return Component.literal(s).setStyle(style);
		MutableComponent out = Component.empty();
		int n = s.codePointCount(0, s.length());
		int[] letters = s.codePoints().toArray();
		for (int i = 0; i < n; i++) {
			out.append(Component.literal(Character.toString(letters[i])).setStyle(style.withColor(Theme.lerpColor(tones.bar(), tones.bar2(), i / (float) Math.max(1, n - 1)) & 0xFFFFFF)));
		}
		return out;
	}

	/** One line of text. What does not fit slides from one end to the other, or is cut off. */
	private void line(Component s, double x, double y, double room, double size, int color, double alpha) {
		double w = Brush.width(s, size);
		color = Brush.faint(color, alpha);
		if (w <= room) {
			b.text(s, x + (l.align == 0 ? 0 : l.align == 1 ? (room - w) / 2 : room - w), y, size, color);
			return;
		}
		if (room < 4) return;
		double over = 0;
		if (l.slide && Theme.look().animations) {
			double way = (w - room) / SLIDE_SPEED;
			double t = Math.max(0, time - view.seenAt()) / 1000.0 % (2 * (way + SLIDE_WAIT));
			double there = Math.clamp((t - SLIDE_WAIT) / way, 0.0, 1.0);
			double back = Math.clamp((t - way - SLIDE_WAIT * 2) / way, 0.0, 1.0);
			over = Math.round((w - room) * (there - back) * b.real()) / b.real();
		}
		b.g.enableScissor((int) Math.floor(x), (int) Math.floor(y) - 1, (int) Math.round(x + room), (int) Math.ceil(y + 10 * size) + 1);
		b.text(s, x - over, y, size, color);
		b.g.disableScissor();
	}

	private static String time(long ms) {
		long s = ms / 1000;
		return s >= 3600 ? "%d:%02d:%02d".formatted(s / 3600, s / 60 % 60, s % 60) : "%d:%02d".formatted(s / 60, s % 60);
	}

	/** Both times in one, for where there is no bar between them. */
	private String clock() {
		long at = view.at(time);
		long length = view.song().lengthMs();
		return switch (l.clock) {
			case 0 -> length > 0 ? time(at) + " / " + time(length) : time(at);
			case 1 -> time(at);
			case 2 -> length > 0 ? "-" + time(length - at) : time(at);
			default -> "";
		};
	}

	// The bar

	private void barWithClock(Plan p, long at, double part) {
		double size = l.textSize / 100.0;
		long length = view.song().lengthMs();
		double x = p.barX;
		double w = p.barW;
		double y = p.barY - letters(l.textSize) / 2.0 + 0.5;
		if (l.clock == 0 || l.clock == 1 || l.clock == 2 && length <= 0) {
			String now = time(at);
			// As wide as the end, so the bar stands still while the numbers change.
			double room = Math.max(Theme.width(now), length > 0 ? Theme.width(time(length)) : 0) * size + 5;
			b.text(Theme.styled(now), x, y, size, tones.text());
			x += room;
			w -= room;
		}
		if ((l.clock == 0 || l.clock == 2) && length > 0) {
			String end = l.clock == 2 ? "-" + time(length - at) : time(length);
			double room = Theme.width(l.clock == 2 ? "-" + time(length) : end) * size + 5;
			b.text(Theme.styled(end), p.barX + p.barW - Theme.width(end) * size, y, size, tones.text());
			w -= room;
		}
		if (w > 8) bar(x, p.barY, w, part);
	}

	/** @param y the middle of it */
	private void bar(double x, double y, double w, double part) {
		double h = l.barHeight;
		double top = y - h / 2;
		double done = w * part;
		int one = tones.bar();
		int two = tones.bar2();
		int rest = Theme.withAlpha(tones.text(), 60);
		int here = Theme.lerpColor(one, two, (float) part);
		switch (l.barStyle) {
			case PlayerLook.BAR_FLAT -> {
				b.rect(x, top, w, h, rest);
				b.across(x, top, done, h, one, here);
			}
			case PlayerLook.BAR_BLOCKS -> {
				int n = Math.max(4, (int) (w / Math.max(4, h * 1.2 + 1.5)));
				double step = (w + 1.5) / n;
				for (int i = 0; i < n; i++) {
					double full = Math.clamp(part * n - i, 0.0, 1.0);
					b.rect(x + i * step, top, step - 1.5, h, rest);
					b.rect(x + i * step, top, step - 1.5, h, Brush.faint(Theme.lerpColor(one, two, i / (float) n), full));
				}
			}
			case PlayerLook.BAR_WAVE -> {
				double high = h + 5;
				double thick = Math.max(1.2, h);
				b.pill(x + done, y - thick / 2, w - done, thick, rest, rest);
				if (energy > 0.02) b.wave(x, y - high / 2 * energy, done, high * energy, thick, 14, -time % 100_000 / 1000.0 * 9, Brush.faint(one, energy));
				if (energy < 0.98) b.pill(x, y - thick / 2, done, thick, Brush.faint(one, 1 - energy), Brush.faint(one, 1 - energy));
				b.pillUp(x + done - thick / 2, y - high / 2, thick, high, two);
			}
			case PlayerLook.BAR_SOUND -> {
				int n = Math.max(6, (int) (w / 3));
				double step = w / n;
				int seed = view.song().title().hashCode();
				for (int i = 0; i < n; i++) {
					double high = h * loud(seed, i, n);
					boolean played = (i + 0.5) / n <= part;
					if (played) high *= 1 + 0.12 * Math.sin(time % 100_000 / 1000.0 * 6 + i * 0.7) * energy;
					b.rect(x + i * step, y - high / 2, step * 0.66, high, played ? Theme.lerpColor(one, two, i / (float) n) : rest);
				}
			}
			default -> {
				b.pill(x, top, w, h, rest, rest);
				if (done > 0) b.pill(x, top, done, h, one, here);
				if (l.barStyle == PlayerLook.BAR_KNOB) b.dot(x + Math.clamp(done, h / 2, w - h / 2), y, h + 4, Theme.lerpColor(-1, here, 0.15F));
			}
		}
	}

	/** How high one of the sound bars is. It is made up from the title, so a song always has the same ones. */
	private static double loud(int seed, int i, int n) {
		double a = Math.sin(seed % 1000 + i * 1.37) * 0.5 + 0.5;
		double c = Math.sin(seed % 777 * 1.7 + i * 0.41) * 0.5 + 0.5;
		double d = Math.sin(seed % 313 * 2.3 + i * 3.1) * 0.5 + 0.5;
		// Songs start and end softly.
		double ends = Math.min(1, 0.35 + Math.min(i, n - 1 - i) / (n * 0.12));
		return 0.18 + 0.82 * (a * 0.4 + c * 0.35 + d * 0.25) * ends;
	}
}
