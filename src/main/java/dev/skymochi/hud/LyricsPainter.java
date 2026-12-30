package dev.skymochi.hud;

import dev.skymochi.config.PlayerLook;
import dev.skymochi.gui.Theme;
import dev.skymochi.music.Lyrics;
import dev.skymochi.music.Music;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Draws the words of a song and moves them along with it. */
final class LyricsPainter {
	private static final int SCROLL = 0;
	private static final int FADE = 1;
	private static final int ROW = 11;
	private static final long MESSAGE_MS = 6000;
	private static final float FADE_SECONDS = 0.15F;
	/** How long a line takes to light up. */
	private static final double LIGHT_MS = 220;
	/** About how long it takes to sing a letter, for lines with a long pause behind them. */
	private static final long LETTER_MS = 95;
	private static final long SHORTEST_MS = 700;

	/**
	 * One row on the screen. Long lines of a song take several.
	 *
	 * @param from how much of the line is in the rows before this one, from 0 to 1
	 * @param to the same with this row
	 */
	private record Row(String text, int line, double from, double to) {
	}

	private List<Row> rows = List.of();
	private Lyrics rowsOf;
	private int rowsWidth;
	private String rowsFont = "";
	/** The row at the top, with a fraction while it moves. */
	private float top;
	/** How visible the words are, for when they fade. */
	private float visible = 1;
	private long lastFrame;

	static int rowHeight(PlayerLook l) {
		return Math.max(6, Math.round(ROW * l.lyricSize / 100.0F * (1 + (l.lyricZoom - 100) / 250.0F)));
	}

	/** How many rows the words of a song take now. */
	static int rows(PlayerLook l, Music.View v) {
		return switch (v.lyrics().state()) {
			// The same room as with words, so the panel does not jump with every song.
			case READY, LOADING -> l.lyricLines;
			default -> System.currentTimeMillis() - v.lyricsAt() < MESSAGE_MS ? 1 : 0;
		};
	}

	private static double left(double room, double width, int align) {
		return align == 0 ? 0 : align == 1 ? (room - width) / 2 : room - width;
	}

	void paint(Brush b, PlayerLook l, Tones tones, Music.View v, long at, double x, double y, double w, int lines) {
		Lyrics words = v.lyrics();
		double size = l.lyricSize / 100.0;
		int row = rowHeight(l);
		if (words.state() != Lyrics.State.READY) {
			String s = switch (words.state()) {
				case LOADING -> "Looking for lyrics...";
				case INSTRUMENTAL -> "This song has no words";
				case NOT_TIMED -> "Lyrics without times, so not shown";
				case FAILED -> "Could not load lyrics";
				default -> "No lyrics found";
			};
			Component message = Theme.styled(Theme.cut(s, (int) (w / size)));
			b.text(message, x + left(w, Brush.width(message, size), l.lyricAlign), y + (lines - 1) * row / 2.0 + 1, size, Brush.faint(tones.lyric(), 0.45));
			return;
		}
		double zoom = l.lyricZoom / 100.0;
		int fit = (int) (w / size / zoom);
		if (words != rowsOf || fit != rowsWidth || !Theme.fontId().equals(rowsFont)) {
			if (words != rowsOf) lastFrame = 0;
			rows = layOut(words, fit);
			rowsOf = words;
			rowsWidth = fit;
			rowsFont = Theme.fontId();
		}
		int line = words.at(at);
		int first = 0;
		while (first < rows.size() && rows.get(first).line < line) first++;
		int count = 0;
		while (first + count < rows.size() && rows.get(first + count).line == Math.max(0, line)) count++;
		// The line that is sung stands in the middle. When it does not fit, it starts at the top.
		float goal = count >= lines ? first : (float) Math.ceil(first + count / 2.0F - lines / 2.0F);
		move(goal, lines, Theme.look().animations ? l.lyricMotion : -1);

		double since = line < 0 ? 0 : Math.clamp((at - words.lines().get(line).ms()) / LIGHT_MS, 0.0, 1.0);
		double sung = sung(words, line, at);
		// A bit wider and higher, for shadows and letters that grow.
		b.g.enableScissor((int) Math.floor(x) - 2, (int) y - 1, (int) Math.ceil(x + w) + 2, (int) y + lines * row);
		int from = Math.max(0, (int) Math.floor(top));
		int to = Math.min(rows.size(), (int) Math.ceil(top) + lines);
		for (int i = from; i < to; i++) {
			Row r = rows.get(i);
			double lit = r.line == line ? since : r.line == line - 1 ? 1 - since : 0;
			double place = i - top;
			double alpha = visible;
			if (l.lyricSoft && lines > 2) alpha *= Math.clamp(Math.min(place + 0.75, lines - place - 0.25) / 1.1, 0.0, 1.0);
			double others = l.lyricOthers / 100.0;
			double bright = l.lyricFill && r.line == line ? others + (1 - others) * 0.15 * lit : others + (1 - others) * lit;
			double s = size * (1 + (zoom - 1) * lit);
			Component text = Theme.styled(r.text);
			double tw = Brush.width(text, s);
			double tx = x + left(w, tw, l.lyricAlign);
			double ty = y + place * row + (row - 9 * s) / 2 + s * 0.5;
			b.text(text, tx, ty, s, Brush.faint(tones.lyric(), bright * alpha));
			if (!l.lyricFill || r.line != line) continue;
			double part = Math.clamp((sung - r.from) / Math.max(0.001, r.to - r.from), 0.0, 1.0);
			int end = (int) Math.round(tx + tw * part);
			if (end <= tx) continue;
			b.g.enableScissor((int) Math.floor(tx) - 1, (int) y - 1, end, (int) y + lines * row);
			b.text(text, tx, ty, s, Brush.faint(tones.bar(), alpha));
			b.g.disableScissor();
		}
		b.g.disableScissor();
	}

	/** About how much of a line was sung. Lyrics only say when a line starts, not when each word comes. */
	private static double sung(Lyrics words, int line, long at) {
		if (line < 0) return 0;
		Lyrics.Line now = words.lines().get(line);
		long guess = Math.max(SHORTEST_MS, now.text().length() * LETTER_MS);
		long room = line + 1 < words.lines().size() ? words.lines().get(line + 1).ms() - now.ms() : guess;
		return Math.clamp((at - now.ms()) / (Math.min(guess, room) * 0.95), 0.0, 1.0);
	}

	private void move(float goal, int lines, int motion) {
		long now = System.nanoTime();
		float dt = lastFrame == 0 ? -1 : Math.min(0.1F, (now - lastFrame) / 1.0E9F);
		lastFrame = now;
		boolean far = Math.abs(goal - top) > lines + 3;
		if (dt < 0 || motion != SCROLL && motion != FADE || motion == SCROLL && far) {
			top = goal;
			visible = 1;
		} else if (motion == SCROLL) {
			top = Theme.approach(top, goal, 9, dt);
			visible = 1;
		} else if (top != goal) {
			visible = Math.max(0, visible - dt / FADE_SECONDS);
			if (visible == 0) top = goal;
		} else {
			visible = Math.min(1, visible + dt / FADE_SECONDS);
		}
	}

	private static List<Row> layOut(Lyrics words, int w) {
		List<Row> out = new ArrayList<>();
		for (int i = 0; i < words.lines().size(); i++) {
			String text = words.lines().get(i).text();
			if (text.isEmpty()) {
				out.add(new Row("♪", i, 0, 1));
				continue;
			}
			List<String> parts = new ArrayList<>();
			for (String part : Theme.wrap(text, w)) {
				// Some languages have no spaces to break at.
				while (Theme.width(part) > w && part.length() > 1) {
					int n = part.length() - 1;
					while (n > 1 && Theme.width(part.substring(0, n)) > w) n--;
					if (Character.isHighSurrogate(part.charAt(n - 1)) && n < part.length()) n = n > 1 ? n - 1 : n + 1;
					parts.add(part.substring(0, n));
					part = part.substring(n);
				}
				parts.add(part);
			}
			double all = parts.stream().mapToInt(String::length).sum();
			double done = 0;
			for (String part : parts) {
				out.add(new Row(part, i, done / all, (done + part.length()) / all));
				done += part.length();
			}
		}
		return out;
	}
}
