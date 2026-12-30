package dev.skymochi.music;

import dev.skymochi.gui.Pictures;
import dev.skymochi.gui.Pictures.Picture;
import java.util.concurrent.atomic.AtomicInteger;

/** A cover, prepared for drawing. Two are only equal when they are the same one. */
public final class Art {
	private static final int SIZE = 300;
	private static final int BLUR_SIZE = 64;
	private static final int BLUR = 7;
	private static final AtomicInteger COUNT = new AtomicInteger();

	/** Tells covers apart. */
	public final int id = COUNT.incrementAndGet();
	/** Square. */
	public final Picture picture;
	/** Small and without any detail, for behind the text. */
	public final Picture blurred;
	public final Palette palette;

	private Art(Picture square) {
		picture = square;
		blurred = blur(Pictures.cut(square, 0, 0, square.w(), square.h(), BLUR_SIZE, BLUR_SIZE, 0xFF000000));
		palette = Palette.of(square);
	}

	/** Takes the middle when the picture is not square. */
	public static Art of(Picture p) {
		int side = Math.min(p.w(), p.h());
		int size = Math.min(side, SIZE);
		return new Art(Pictures.cut(p, (p.w() - side) / 2.0, (p.h() - side) / 2.0, side, side, size, size, 0xFF000000));
	}

	/** For songs without a cover: two notes tied together on a blend of two colors. */
	public static Art none(int color, int color2) {
		int n = SIZE;
		int[] out = new int[n * n];
		for (int y = 0; y < n; y++) {
			for (int x = 0; x < n; x++) {
				double t = (x + y) / (2.0 * n);
				// A soft light in the corner keeps it from looking flat.
				double light = Math.max(0, 1 - Math.hypot(x - n * 0.2, y - n * 0.1) / n) * 0.35;
				int c = mix(mix(color, color2, t), 0xFFFFFFFF, light);
				double u = x / (double) n;
				double v = y / (double) n;
				boolean note = inside(u, v, 0.36, 0.66) || inside(u, v, 0.62, 0.61) || v > 0.29 && v < 0.66 && u > 0.415 && u < 0.45 || v > 0.24 && v < 0.61 && u > 0.675 && u < 0.71
					|| u > 0.415 && u < 0.71 && Math.abs(v - (0.33 - (u - 0.415) * 0.17)) < 0.05;
				out[y * n + x] = note ? 0xFFFFFFFF : c;
			}
		}
		return new Art(new Picture(n, n, out));
	}

	/** An evening by the sea, to show what a look is like when nothing plays. */
	public static Art sample() {
		int n = SIZE;
		int[] out = new int[n * n];
		for (int y = 0; y < n; y++) {
			for (int x = 0; x < n; x++) {
				double u = x / (double) n;
				double v = y / (double) n;
				int c = v < 0.45 ? mix(0xFF3B1C6B, 0xFFB03A8C, v / 0.45) : mix(0xFFB03A8C, 0xFFFF9A6B, (v - 0.45) / 0.3);
				double sun = Math.hypot(u - 0.5, v - 0.5);
				c = mix(c, 0xFFFFE9A8, Math.max(0, 1 - sun * 2.4) * 0.5);
				if (sun < 0.2) c = mix(0xFFFFF3C4, 0xFFFF8FB8, (v - 0.3) / 0.4);
				if (v > 0.68 + 0.02 * Math.sin(u * 14)) c = mix(0xFF5A2A86, 0xFF7C4BC0, 0.5 + 0.5 * Math.sin(v * 60 + Math.sin(u * 9) * 2));
				if (v > 0.8 + 0.03 * Math.sin(u * 9 + 2)) c = mix(0xFF2A1550, 0xFF432274, 0.5 + 0.5 * Math.sin(v * 50 + Math.sin(u * 7)));
				out[y * n + x] = c;
			}
		}
		return new Art(new Picture(n, n, out));
	}

	/** Whether a point is on the head of a note. */
	private static boolean inside(double u, double v, double cu, double cv) {
		double dx = (u - cu) / 0.09;
		double dy = (v - cv + (u - cu) * 0.25) / 0.068;
		return dx * dx + dy * dy < 1;
	}

	private static int mix(int a, int b, double t) {
		int out = 0xFF000000;
		for (int shift = 0; shift < 24; shift += 8) {
			int ca = a >> shift & 255;
			int cb = b >> shift & 255;
			out |= (int) Math.round(ca + (cb - ca) * t) << shift;
		}
		return out;
	}

	private static Picture blur(Picture p) {
		int[] a = p.argb();
		// Three rounds of averaging look like a real blur.
		for (int i = 0; i < 3; i++) a = turned(turned(a));
		for (int i = 0; i < a.length; i++) a[i] = vivid(a[i]);
		return new Picture(BLUR_SIZE, BLUR_SIZE, a);
	}

	/** Averages every row and swaps rows and columns, so doing it twice blurs both ways. */
	private static int[] turned(int[] in) {
		int n = BLUR_SIZE;
		int[] out = new int[n * n];
		for (int y = 0; y < n; y++) {
			for (int x = 0; x < n; x++) {
				int r = 0;
				int g = 0;
				int b = 0;
				for (int d = -BLUR; d <= BLUR; d++) {
					int c = in[y * n + Math.clamp(x + d, 0, n - 1)];
					r += c >> 16 & 255;
					g += c >> 8 & 255;
					b += c & 255;
				}
				int count = BLUR * 2 + 1;
				out[x * n + y] = 0xFF000000 | r / count << 16 | g / count << 8 | b / count;
			}
		}
		return out;
	}

	/** Blurring makes colors dull, this brings some of them back. */
	private static int vivid(int c) {
		double gray = 0.299 * (c >> 16 & 255) + 0.587 * (c >> 8 & 255) + 0.114 * (c & 255);
		int out = 0xFF000000;
		for (int shift = 0; shift < 24; shift += 8) out |= (int) Math.clamp(Math.round(gray + ((c >> shift & 255) - gray) * 1.35), 0, 255) << shift;
		return out;
	}
}
