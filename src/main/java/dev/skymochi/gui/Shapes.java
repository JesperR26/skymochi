package dev.skymochi.gui;

import dev.skymochi.gui.Pictures.Picture;

/** Draws smooth shapes into pictures. They are white and get their color when they go on the screen. All sizes are in real pixels. */
public final class Shapes {
	/** How a shape gets more see-through from one side to the other. */
	public enum Ramp {
		FLAT, DOWN, RIGHT, DIAGONAL,
		/** Nothing at the top and solid from the middle down, for text on top of a picture. */
		SHADE;

		double at(double x, double y) {
			return switch (this) {
				case FLAT -> 1;
				case DOWN -> y;
				case RIGHT -> x;
				case DIAGONAL -> (x + y) / 2;
				case SHADE -> soft((y - 0.15) / 0.6);
			};
		}
	}

	private Shapes() {
	}

	private interface Alpha {
		double at(double x, double y);
	}

	private static Picture white(int w, int h, Alpha a) {
		int[] out = new int[w * h];
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) out[y * w + x] = (int) Math.round(Math.clamp(a.at(x + 0.5, y + 0.5), 0.0, 1.0) * 255) << 24 | 0xFFFFFF;
		}
		return new Picture(w, h, out);
	}

	/** Slow at both ends. */
	public static double soft(double t) {
		t = Math.clamp(t, 0.0, 1.0);
		return t * t * (3 - 2 * t);
	}

	/** How far a point is outside of a box with round corners, below zero inside. */
	private static double outside(double x, double y, double w, double h, double round) {
		double qx = Math.abs(x - w / 2) - w / 2 + round;
		double qy = Math.abs(y - h / 2) - h / 2 + round;
		return Math.hypot(Math.max(qx, 0), Math.max(qy, 0)) + Math.min(Math.max(qx, qy), 0) - round;
	}

	private static double round(double w, double h, double round) {
		return Math.clamp(round, 0, Math.min(w, h) / 2);
	}

	public static Picture box(int w, int h, double round, Ramp ramp) {
		double r = round(w, h, round);
		return white(w, h, (x, y) -> Math.min(1, 0.5 - outside(x, y, w, h, r)) * ramp.at(x / w, y / h));
	}

	public static Picture ring(int w, int h, double round, double thick, Ramp ramp) {
		double r = round(w, h, round);
		return white(w, h, (x, y) -> {
			double d = outside(x, y, w, h, r);
			return (Math.clamp(0.5 - d, 0.0, 1.0) - Math.clamp(0.5 - d - thick, 0.0, 1.0)) * ramp.at(x / w, y / h);
		});
	}

	/** Light around a box, which is {@code size} wider on every side and has nothing where the box is. */
	public static Picture glow(int w, int h, double round, int size) {
		double r = round(w, h, round);
		return white(w + size * 2, h + size * 2, (x, y) -> {
			double d = outside(x - size, y - size, w, h, r);
			double far = 1 - Math.max(0, d) / size;
			return far <= 0 ? 0 : far * far * Math.clamp(d + 0.5, 0.0, 1.0);
		});
	}

	/** A wavy line that repeats every {@code period}. */
	public static Picture wave(int w, int h, double period, double thick) {
		double high = Math.max(0, (h - thick) / 2 - 0.5);
		double turn = Math.PI * 2 / period;
		return white(w, h, (x, y) -> {
			double slope = high * turn * Math.cos(x * turn);
			double d = Math.abs(y - h / 2.0 - high * Math.sin(x * turn)) / Math.sqrt(1 + slope * slope);
			return thick / 2 + 0.5 - d;
		});
	}

	/** Gives a square picture another size and round corners. */
	public static Picture rounded(Picture p, int size, double round) {
		Picture out = Pictures.cut(p, 0, 0, p.w(), p.h(), size, size, 0xFF000000);
		double r = round(size, size, round);
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				double a = Math.clamp(0.5 - outside(x + 0.5, y + 0.5, size, size, r), 0.0, 1.0);
				if (a < 1) out.argb()[y * size + x] = (int) Math.round(a * 255) << 24 | out.argb()[y * size + x] & 0xFFFFFF;
			}
		}
		return out;
	}

	/** A record with grooves and two streaks of light, in its own colors. The middle is for the cover. */
	public static Picture record(int size) {
		int[] out = new int[size * size];
		double half = size / 2.0;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				double dx = x + 0.5 - half;
				double dy = y + 0.5 - half;
				double far = Math.hypot(dx, dy);
				double a = Math.clamp(half - far, 0.0, 1.0);
				if (a == 0) continue;
				double part = far / half;
				double angle = Math.atan2(dy, dx);
				// Light falls on it from two opposite sides.
				double shine = Math.pow(Math.abs(Math.cos(angle + 0.8)), 10);
				double groove = part > 0.94 ? 0 : 0.5 + 0.5 * Math.sin(part * 95);
				double light = 0.055 + 0.03 * groove + shine * (0.14 + 0.08 * groove) * soft((part - 0.3) * 3);
				if (part > 0.965) light += 0.08;
				int c = (int) Math.round(Math.clamp(light, 0.0, 1.0) * 255);
				out[y * size + x] = (int) Math.round(a * 255) << 24 | c << 16 | c << 8 | Math.min(255, c + 3);
			}
		}
		return new Picture(size, size, out);
	}
}
