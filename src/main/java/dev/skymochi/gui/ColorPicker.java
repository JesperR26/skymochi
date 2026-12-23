package dev.skymochi.gui;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The field and bars for picking a color, which several rows show under themselves. */
public final class ColorPicker {
	private static final int BOX_H = 44;
	private static final int COLUMNS = 48;
	private static final int STEPS = 60;

	private final IntSupplier get;
	private final IntConsumer set;
	private final boolean alpha;
	private int x;
	private int y;
	private int w;
	/** What the mouse holds: 0 nothing, 1 the field, 2 the hue, 3 the opacity. */
	private int part;
	private float hue;
	private float sat;
	private float val;

	/** @param alpha whether there is a bar for how see-through the color is */
	public ColorPicker(IntSupplier get, IntConsumer set, boolean alpha) {
		this.get = get;
		this.set = set;
		this.alpha = alpha;
	}

	public static int height(boolean alpha) {
		return BOX_H + (alpha ? 22 : 13);
	}

	public void draw(GuiGraphicsExtractor g, int x, int y, int w) {
		this.x = x;
		this.y = y;
		this.w = w;
		int c = get.getAsInt();
		if (part == 0) read(c);
		for (int i = 0; i < COLUMNS; i++) {
			g.fillGradient(x + w * i / COLUMNS, y, x + w * (i + 1) / COLUMNS, y + BOX_H, hsv(hue, (i + 0.5F) / COLUMNS, 1), 0xFF000000);
		}
		int px = x + Math.round(sat * (w - 1));
		int py = y + Math.round((1 - val) * (BOX_H - 1));
		g.fill(px - 3, py, px + 4, py + 1, 0xFFFFFFFF);
		g.fill(px, py - 3, px + 1, py + 4, 0xFFFFFFFF);
		int hy = y + BOX_H + 3;
		for (int i = 0; i < STEPS; i++) g.fill(x + w * i / STEPS, hy, x + w * (i + 1) / STEPS, hy + 6, hsv((i + 0.5F) / STEPS, 1, 1));
		mark(g, hue, hy);
		if (!alpha) return;
		int ay = hy + 9;
		for (int i = 0; i < STEPS; i++) {
			int x0 = x + w * i / STEPS;
			int x1 = x + w * (i + 1) / STEPS;
			g.fill(x0, ay, x1, ay + 6, (i & 1) == 0 ? 0xFF8A8A8A : 0xFF5E5E5E);
			g.fill(x0, ay, x1, ay + 6, Theme.withAlpha(c, 255 * i / (STEPS - 1)));
		}
		mark(g, (c >>> 24) / 255.0F, ay);
	}

	private void mark(GuiGraphicsExtractor g, float at, int y) {
		int mx = x + Math.round(at * (w - 1));
		g.fill(mx - 1, y - 1, mx + 2, y + 7, 0xFFFFFFFF);
	}

	public void click(double mx, double my) {
		part = my < y + BOX_H + 2 ? 1 : !alpha || my < y + BOX_H + 11 ? 2 : 3;
		drag(mx, my);
	}

	public void drag(double mx, double my) {
		if (part == 0) return;
		float t = (float) Math.clamp((mx - x) / (w - 1), 0.0, 1.0);
		int a = get.getAsInt() >>> 24;
		if (part == 3) {
			set.accept(Theme.withAlpha(get.getAsInt(), Math.round(t * 255)));
			return;
		}
		if (part == 1) {
			sat = t;
			val = 1 - (float) Math.clamp((my - y) / (BOX_H - 1), 0.0, 1.0);
		} else {
			hue = Math.min(t, 0.9999F);
			// On a grey the hue bar would seem broken, because nothing changes.
			if (sat < 0.02F) sat = 1;
			if (val < 0.02F) val = 1;
		}
		set.accept(Theme.withAlpha(hsv(hue, sat, val), a));
	}

	public void release() {
		part = 0;
	}

	private void read(int c) {
		float r = (c >> 16 & 255) / 255.0F;
		float g = (c >> 8 & 255) / 255.0F;
		float b = (c & 255) / 255.0F;
		float max = Math.max(r, Math.max(g, b));
		float d = max - Math.min(r, Math.min(g, b));
		val = max;
		sat = max == 0 ? 0 : d / max;
		// Greys have no hue of their own, so the bar keeps its last position.
		if (d == 0) return;
		float h = max == r ? (g - b) / d : max == g ? 2 + (b - r) / d : 4 + (r - g) / d;
		hue = ((h / 6) % 1 + 1) % 1;
	}

	static int hsv(float h, float s, float v) {
		float i = h * 6;
		int k = (int) i % 6;
		float f = i - (int) i;
		float p = v * (1 - s);
		float q = v * (1 - s * f);
		float t = v * (1 - s * (1 - f));
		float[] c = switch (k) {
			case 0 -> new float[]{v, t, p};
			case 1 -> new float[]{q, v, p};
			case 2 -> new float[]{p, v, t};
			case 3 -> new float[]{p, q, v};
			case 4 -> new float[]{t, p, v};
			default -> new float[]{v, p, q};
		};
		return 0xFF000000 | Math.round(c[0] * 255) << 16 | Math.round(c[1] * 255) << 8 | Math.round(c[2] * 255);
	}
}
