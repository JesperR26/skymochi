package dev.skymochi.music;

import dev.skymochi.gui.Pictures;
import dev.skymochi.gui.Pictures.Picture;
import java.awt.Color;

/**
 * The colors of a cover, as 0xFFRRGGBB.
 *
 * @param main the color that stands out most, light enough for text on a dark background
 * @param second another one that goes with it
 * @param dark for a background
 * @param darker for the other end of it
 */
public record Palette(int main, int second, int dark, int darker) {
	private static final int SIDE = 40;
	private static final int HUES = 24;
	/** How far apart two hues are at least to count as two colors, out of {@link #HUES}. */
	private static final int APART = 3;

	public static Palette of(Picture cover) {
		Picture p = Pictures.cut(cover, 0, 0, cover.w(), cover.h(), SIDE, SIDE, 0xFF000000);
		double[][] sum = new double[HUES][4];
		double colorful = 0;
		double r = 0;
		double g = 0;
		double b = 0;
		for (int c : p.argb()) {
			int cr = c >> 16 & 255;
			int cg = c >> 8 & 255;
			int cb = c & 255;
			r += cr;
			g += cg;
			b += cb;
			float[] hsb = Color.RGBtoHSB(cr, cg, cb, null);
			// Dark and gray spots hardly have a color.
			double weight = hsb[1] * hsb[1] * hsb[2];
			double[] s = sum[(int) (hsb[0] * HUES) % HUES];
			s[0] += weight;
			s[1] += cr * weight;
			s[2] += cg * weight;
			s[3] += cb * weight;
			colorful += weight;
		}
		int n = p.argb().length;
		float[] average = Color.RGBtoHSB((int) (r / n), (int) (g / n), (int) (b / n), null);
		if (colorful / n < 0.012) {
			// A cover without colors stays that way.
			return new Palette(0xFFE9E9EE, 0xFF9D9DA8, hsb(average[0], Math.min(0.12F, average[1]), 0.2F), 0xFF0E0E11);
		}
		int first = best(sum, -1);
		int other = best(sum, first);
		float[] a = mean(sum[first]);
		boolean two = other >= 0 && sum[other][0] > colorful * 0.06;
		float[] z = two ? mean(sum[other]) : new float[]{(a[0] + 0.09F) % 1, a[1], a[2]};
		float deep = Math.clamp(a[1] * 0.9F, 0.35F, 0.75F);
		return new Palette(light(a), light(z), hsb(a[0], deep, 0.3F), hsb(z[0], Math.clamp(z[1], 0.3F, 0.7F), 0.11F));
	}

	/** The strongest hue that is not close to {@code not}, or -1. */
	private static int best(double[][] sum, int not) {
		int best = -1;
		for (int i = 0; i < HUES; i++) {
			int off = Math.abs(i - not);
			if (not >= 0 && Math.min(off, HUES - off) < APART) continue;
			if (sum[i][0] > 0 && (best < 0 || sum[i][0] > sum[best][0])) best = i;
		}
		return best;
	}

	private static float[] mean(double[] s) {
		return Color.RGBtoHSB((int) (s[1] / s[0]), (int) (s[2] / s[0]), (int) (s[3] / s[0]), null);
	}

	/** The same hue, but readable on a dark background. */
	private static int light(float[] c) {
		float s = Math.clamp(c[1], 0.3F, 0.85F);
		int out = hsb(c[0], s, 1);
		// Pure blue and red are much darker to the eye than yellow and green.
		while (brightness(out) < 0.55 && s > 0.1F) out = hsb(c[0], s -= 0.05F, 1);
		return out;
	}

	private static double brightness(int c) {
		return (0.299 * (c >> 16 & 255) + 0.587 * (c >> 8 & 255) + 0.114 * (c & 255)) / 255;
	}

	private static int hsb(float h, float s, float b) {
		return Color.HSBtoRGB(h, s, b);
	}
}
