package dev.skymochi.hud;

import dev.skymochi.gui.Pictures.Picture;
import dev.skymochi.gui.Shapes;
import dev.skymochi.gui.Shapes.Ramp;
import dev.skymochi.gui.Sheets;
import dev.skymochi.gui.Theme;
import dev.skymochi.music.Art;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;

/** Draws smooth shapes at any place and size, not only on whole pixels, and can fade all of it. */
final class Brush {
	/** More would only cost time. */
	private static final int MAX_PX = 1400;
	/** How many slices a round corner is at most made of. */
	private static final int SLICES = 32;

	final GuiGraphicsExtractor g;
	/** How visible everything is, from 0 to 1. */
	private final float seen;
	private final boolean shadow;

	Brush(GuiGraphicsExtractor g, float seen, boolean shadow) {
		this.g = g;
		this.seen = seen;
		this.shadow = shadow;
	}

	/** Real pixels per unit here. */
	double real() {
		Matrix3x2fStack m = g.pose();
		return Math.hypot(m.m00, m.m01) * Minecraft.getInstance().getWindow().getGuiScale();
	}

	int px(double units) {
		return Math.clamp(Math.round(units * real()), 1, MAX_PX);
	}

	/** The color with a part of its own strength. */
	static int faint(int color, double part) {
		return Theme.withAlpha(color, (int) Math.round((color >>> 24) * part));
	}

	private int tone(int color) {
		return seen >= 1 ? color : faint(color, seen);
	}

	private void at(double x, double y, double w, double h, Runnable draw) {
		g.pose().pushMatrix();
		g.pose().translate((float) x, (float) y);
		g.pose().scale((float) w, (float) h);
		draw.run();
		g.pose().popMatrix();
	}

	void rect(double x, double y, double w, double h, int color) {
		if (w <= 0 || h <= 0) return;
		at(x, y, w, h, () -> g.fill(0, 0, 1, 1, tone(color)));
	}

	/** Goes from one color on the left to another on the right. */
	void across(double x, double y, double w, double h, int left, int right) {
		if (w <= 0 || h <= 0) return;
		if (left == right) {
			rect(x, y, w, h, left);
			return;
		}
		g.pose().pushMatrix();
		g.pose().translate((float) x, (float) (y + h));
		// The game only blends from top to bottom.
		g.pose().rotate((float) (-Math.PI / 2));
		g.pose().scale((float) h, (float) w);
		g.fillGradient(0, 0, 1, 1, tone(left), tone(right));
		g.pose().popMatrix();
	}

	void image(Identifier id, double x, double y, double w, double h, int color) {
		at(x, y, w, h, () -> g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0, 0, 1, 1, 1, 1, 1, 1, tone(color)));
	}

	/** One of {@code of} equal parts next to each other. */
	private void part(Identifier id, int part, int of, double x, double y, double w, double h, int color) {
		at(x, y, w, h, () -> g.blit(RenderPipelines.GUI_TEXTURED, id, 0, 0, part, 0, 1, 1, 1, 1, of, 1, tone(color)));
	}

	private record Shape(String kind, int w, int h, int round, int more, Ramp ramp) {
	}

	void box(double x, double y, double w, double h, double round, Ramp ramp, int color) {
		if (w <= 0 || h <= 0 || color >>> 24 == 0) return;
		int pw = px(w);
		int ph = px(h);
		int r = (int) Math.round(round * real());
		if (r == 0 && ramp == Ramp.FLAT) rect(x, y, w, h, color);
		else image(Sheets.get(new Shape("box", pw, ph, r, 0, ramp), () -> Shapes.box(pw, ph, r, ramp)), x, y, w, h, color);
	}

	/** @param thick in tenths of a unit */
	void ring(double x, double y, double w, double h, double round, int thick, Ramp ramp, int color) {
		int pw = px(w);
		int ph = px(h);
		int r = (int) Math.round(round * real());
		int t = Math.max(10, (int) Math.round(thick * real()));
		image(Sheets.get(new Shape("ring", pw, ph, r, t, ramp), () -> Shapes.ring(pw, ph, r, t / 10.0, ramp)), x, y, w, h, color);
	}

	void glow(double x, double y, double w, double h, double round, double size, int color) {
		int pw = px(w);
		int ph = px(h);
		int r = (int) Math.round(round * real());
		int s = px(size);
		double ux = w * s / pw;
		double uy = h * s / ph;
		image(Sheets.get(new Shape("glow", pw, ph, r, s, Ramp.FLAT), () -> Shapes.glow(pw, ph, r, s)), x - ux, y - uy, w + ux * 2, h + uy * 2, color);
	}

	void dot(double cx, double cy, double size, int color) {
		box(cx - size / 2, cy - size / 2, size, size, size / 2, Ramp.FLAT, color);
	}

	/** A bar with round ends that goes from one color to another. */
	void pill(double x, double y, double w, double h, int left, int right) {
		if (w <= 0 || h <= 0) return;
		w = Math.max(w, h);
		int p = px(h);
		if (p < 3) {
			across(x, y, w, h, left, right);
			return;
		}
		Identifier dot = Sheets.get(new Shape("box", p, p, p, 0, Ramp.FLAT), () -> Shapes.box(p, p, p, Ramp.FLAT));
		part(dot, 0, 2, x, y, h / 2, h, left);
		across(x + h / 2, y, w - h, h, left, right);
		part(dot, 1, 2, x + w - h / 2, y, h / 2, h, right);
	}

	/** The same standing up, in one color. */
	void pillUp(double x, double y, double w, double h, int color) {
		if (color >>> 24 <= 2) return;
		box(x, y, w, h, w / 2, Ramp.FLAT, color);
	}

	/** A line that waves, starting {@code ahead} units further on. */
	void wave(double x, double y, double w, double h, double thick, double period, double ahead, int color) {
		if (w <= 0) return;
		int ph = px(h);
		int turn = px(period);
		int t = Math.max(1, (int) Math.round(thick * real() * 4));
		int turns = 1 + (int) Math.ceil(512.0 / turn);
		int tw = turn * turns;
		Identifier id = Sheets.get(new Shape("wave", tw, ph, turn, t, Ramp.FLAT), () -> Shapes.wave(tw, ph, turn, t / 4.0));
		double real = real();
		g.pose().pushMatrix();
		g.pose().translate((float) x, (float) y);
		g.pose().scale((float) (1 / real), (float) (h / ph));
		int all = (int) Math.round(w * real);
		float skip = (float) ((ahead * real % turn + turn) % turn);
		for (int done = 0; done < all; done += tw - turn) {
			int piece = Math.min(all - done, tw - turn);
			g.blit(RenderPipelines.GUI_TEXTURED, id, done, 0, skip, 0, piece, ph, piece, ph, tw, ph, tone(color));
		}
		g.pose().popMatrix();
	}

	/**
	 * Fills a box that has round corners with a part of a square picture.
	 *
	 * @param side how large the whole picture is
	 * @param u how much of it is left of the box
	 * @param v how much of it is above the box
	 */
	void filled(Identifier id, double w, double h, double round, double side, double u, double v, int color) {
		double real = real();
		int pw = px(w);
		int ph = px(h);
		int ps = Math.max(1, (int) Math.round(side * real));
		int r = (int) Math.min(Math.round(round * real), Math.min(pw, ph) / 2);
		float pu = (float) (u * real);
		float pv = (float) (v * real);
		int c = tone(color);
		g.pose().pushMatrix();
		g.pose().scale((float) (w / pw), (float) (h / ph));
		g.blit(RenderPipelines.GUI_TEXTURED, id, 0, r, pu, pv + r, pw, ph - r * 2, pw, ph - r * 2, ps, ps, c);
		int step = Math.max(1, (r + SLICES - 1) / SLICES);
		for (int i = 0; i < r; i += step) {
			int n = Math.min(step, r - i);
			double up = r - i - n / 2.0;
			int in = (int) Math.round(r - Math.sqrt(r * (double) r - up * up));
			int wide = pw - in * 2;
			if (wide <= 0) continue;
			g.blit(RenderPipelines.GUI_TEXTURED, id, in, i, pu + in, pv + i, wide, n, wide, n, ps, ps, c);
			g.blit(RenderPipelines.GUI_TEXTURED, id, in, ph - i - n, pu + in, pv + ph - i - n, wide, n, wide, n, ps, ps, c);
		}
		g.pose().popMatrix();
	}

	// Covers

	private record CoverSheet(int art, String kind, int size, int round) {
	}

	void cover(Art art, double x, double y, double size, double round, int color) {
		int p = px(size);
		int r = (int) Math.round(round * real());
		image(Sheets.get(new CoverSheet(art.id, "cover", p, r), () -> Shapes.rounded(art.picture, p, r)), x, y, size, size, color);
	}

	void record(double x, double y, double size, int color) {
		int p = px(size);
		image(Sheets.get(new Shape("record", p, p, 0, 0, Ramp.FLAT), () -> Shapes.record(p)), x, y, size, size, color);
	}

	static Identifier blurred(Art art) {
		return whole(art, "blurred", () -> art.blurred);
	}

	static Identifier sharp(Art art) {
		return whole(art, "sharp", () -> art.picture);
	}

	private static Identifier whole(Art art, String kind, Supplier<Picture> p) {
		return Sheets.get(new CoverSheet(art.id, kind, 0, 0), p);
	}

	// Text

	void text(Component s, double x, double y, double size, int color) {
		int c = tone(color);
		// The game draws fully transparent text as if it was solid.
		if (c >>> 24 <= 8) return;
		g.pose().pushMatrix();
		g.pose().translate((float) x, (float) y);
		if (size != 1) g.pose().scale((float) size, (float) size);
		g.text(Theme.font(), s, 0, 0, c, shadow);
		g.pose().popMatrix();
	}

	static double width(Component s, double size) {
		return Theme.font().width(s) * size;
	}
}
