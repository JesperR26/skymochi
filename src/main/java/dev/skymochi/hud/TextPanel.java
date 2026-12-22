package dev.skymochi.hud;

import dev.skymochi.config.Look;
import dev.skymochi.gui.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A HUD panel made of a title and rows of text, which covers every tracker except the armor model. */
public class TextPanel extends HudWidget {
	private static final int ROW = 11;
	private static final int PAD = 6;
	private static final long REFRESH_MS = 100;

	private final BooleanSupplier active;
	private final Function<Boolean, Content> build;
	private Content cached;
	private Content cachedPreview;
	private long builtAt;
	private long previewBuiltAt;

	public TextPanel(String id, String name, boolean on, float x, float y, BooleanSupplier active, Function<Boolean, Content> build) {
		super(id, name, on, x, y);
		this.active = active;
		this.build = build;
	}

	@Override
	public boolean active() {
		return active.getAsBoolean() && !content(false).lines.isEmpty();
	}

	private Content content(boolean preview) {
		long now = System.currentTimeMillis();
		if (preview) {
			if (cachedPreview == null || now - previewBuiltAt > REFRESH_MS) {
				Content real = active.getAsBoolean() ? build.apply(false) : null;
				cachedPreview = real != null && !real.lines.isEmpty() ? real : build.apply(true);
				previewBuiltAt = now;
			}
			return cachedPreview;
		}
		if (cached == null || now - builtAt > REFRESH_MS) {
			cached = build.apply(false);
			builtAt = now;
		}
		return cached;
	}

	@Override
	protected int baseWidth(boolean preview) {
		Content c = content(preview);
		int w = Theme.width(c.title) + (c.right.isEmpty() ? 0 : Theme.width(c.right) + 12);
		for (Line l : c.lines) w = Math.max(w, l.width());
		return Math.clamp(w + PAD * 2, c.minWidth, 320);
	}

	@Override
	protected int baseHeight(boolean preview) {
		Content c = content(preview);
		int h = 4 + (c.title.isEmpty() ? 0 : 12);
		for (Line l : c.lines) h += l.height();
		return h + 3;
	}

	@Override
	protected void paint(GuiGraphicsExtractor g, boolean preview, float partialTick) {
		Look l = Theme.look();
		Content c = content(preview);
		int w = baseWidth(preview);
		int h = baseHeight(preview);
		if (l.hudBackgroundOn) Theme.panel(g, 0, 0, w, h, l.hudBackground);
		if (l.hudBorder) Theme.border(g, 0, 0, w, h, Theme.withAlpha(l.accent, 170));
		if (l.hudStripe) g.fill(0, l.corners, 2, h - l.corners, l.accent2);
		int y = 4;
		if (!c.title.isEmpty()) {
			Theme.hudText(g, c.title, PAD, y, l.hudTitle);
			if (!c.right.isEmpty()) Theme.hudText(g, c.right, w - PAD - Theme.width(c.right), y, l.subtextOnHud());
			y += 12;
		}
		for (Line line : c.lines) {
			line.draw(g, y, w);
			y += line.height();
		}
	}

	/** What a panel shows. Built fresh about ten times a second. */
	public static final class Content {
		public String title = "";
		public String right = "";
		public int minWidth = 110;
		public final List<Line> lines = new ArrayList<>();

		public Content(String title) {
			this.title = title;
		}

		public Content right(String s) {
			this.right = s;
			return this;
		}

		public Content add(String left, String right, int rightColor) {
			lines.add(new Line(left, Theme.look().subtextOnHud(), right, rightColor, -1, null));
			return this;
		}

		public Content add(String left, String right) {
			return add(left, right, Theme.look().hudText);
		}

		public Content note(String s, int color) {
			lines.add(new Line(s, color, "", 0, -1, null));
			return this;
		}

		public Content bar(double fraction, int color) {
			lines.add(new Line("", 0, "", 0, Math.clamp(fraction, 0.0, 1.0), color));
			return this;
		}

		public Content raw(String left, int leftColor, String right, int rightColor) {
			lines.add(new Line(left, leftColor, right, rightColor, -1, null));
			return this;
		}

		public Content header(String s) {
			lines.add(new Line(s, Theme.look().accent2, "", 0, -1, null));
			return this;
		}
	}

	public record Line(String left, int leftColor, String right, int rightColor, double bar, Integer barColor) {
		int height() {
			return barColor != null ? 5 : ROW;
		}

		int width() {
			if (barColor != null) return 0;
			return Theme.width(left) + (right.isEmpty() ? 0 : 10 + Theme.width(right));
		}

		void draw(GuiGraphicsExtractor g, int y, int w) {
			if (barColor != null) {
				Theme.bar(g, PAD, y, w - PAD * 2, 2, bar, barColor, Theme.withAlpha(-1, 40));
				return;
			}
			int room = w - PAD * 2;
			String r = Theme.cut(right, room);
			int rw = r.isEmpty() ? 0 : Theme.width(r);
			Theme.hudText(g, Theme.cut(left, Math.max(0, room - rw - (rw > 0 ? 6 : 0))), PAD, y, leftColor);
			if (rw > 0) Theme.hudText(g, r, w - PAD - rw, y, rightColor);
		}
	}
}
