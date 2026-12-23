package dev.skymochi.cosmetics;

import dev.skymochi.config.Config;
import java.util.Arrays;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A hanging sheet of points held together by distance rules. Points are kept relative to the player's feet but along the
 * axes of the world, so walking, turning and falling move the cape by themselves.
 */
final class Cloth {
	static final int COLS = 9;
	static final int ROWS = 17;
	static final int POINTS = COLS * ROWS;
	private static final float PX = 1 / 16.0F;
	private static final float WIDTH = 10 * PX;
	private static final float HEM = 11.4F * PX;
	private static final float LENGTH = 16 * PX;
	/** Behind the back, clear of the jacket layer and of armor. */
	private static final float DEPTH = 3.4F * PX;
	private static final float MODEL_SCALE = 0.9375F;
	private static final float ROW = LENGTH * MODEL_SCALE / (ROWS - 1);
	private static final int STEPS = 3;
	private static final int ROUNDS = 6;

	private final float[] now = new float[POINTS * 3];
	private final float[] before = new float[POINTS * 3];
	private final float[] last = new float[POINTS * 3];
	private final float[] holdFrom = new float[COLS * 3];
	private final float[] holdTo = new float[COLS * 3];
	private boolean started;
	private double x;
	private double y;
	private double z;
	private int age;
	private int idle;

	/** From the space of the player model to the world axes, with the feet at the origin. */
	static Matrix4f frame(float bodyRot, float swim, float swimPitch, boolean visuallySwimming) {
		Matrix4f m = new Matrix4f().rotateY((180 - bodyRot) * Mth.DEG_TO_RAD);
		if (swim > 0) {
			m.rotateX(Mth.lerp(swim, 0, swimPitch) * Mth.DEG_TO_RAD);
			if (visuallySwimming) m.translate(0, -1, 0.3F);
		}
		return m.scale(-1, -1, 1).scale(MODEL_SCALE).translate(0, -1.501F, 0);
	}

	/** Moves a point on the upright back to where it is on a sneaking one. */
	private static Vector3f onBack(Vector3f p, boolean crouching) {
		if (crouching) p.rotateX(0.5F).add(0, 3.2F * PX, 0);
		return p;
	}

	private static Vector3f rest(int col, int row, boolean crouching) {
		float down = (float) row / (ROWS - 1);
		float side = 0.5F - (float) col / (COLS - 1);
		Vector3f top = onBack(new Vector3f(side * WIDTH, 0.3F * PX, DEPTH), crouching);
		return top.add(side * (HEM - WIDTH) * down, LENGTH * down, 0.12F * LENGTH * down);
	}

	/** The cape of someone too far away to simulate. */
	static float[] still(boolean crouching) {
		float[] out = new float[POINTS * 3];
		for (int i = 0; i < POINTS; i++) {
			Vector3f p = rest(i % COLS, i / COLS, crouching);
			out[i * 3] = p.x;
			out[i * 3 + 1] = p.y;
			out[i * 3 + 2] = p.z;
		}
		return out;
	}

	boolean unused() {
		return idle++ > 2;
	}

	void tick(LivingEntity e, float size) {
		float swim = e.getSwimAmount(1);
		Matrix4f frame = frame(e.yBodyRot, swim, e.isInWater() ? -90 - e.getXRot() : -90, e.isVisuallySwimming());
		float scale = Math.max(0.1F, e.getScale() * size);
		tick(frame, e.isCrouching(), e.getX(), e.getY(), e.getZ(), scale, e.isInWater(), e.onGround());
	}

	void tick(Matrix4f frame, boolean crouching, double px, double py, double pz, float scale, boolean water, boolean ground) {
		idle = 0;
		age++;
		float dx = (float) (px - x) / scale;
		float dy = (float) (py - y) / scale;
		float dz = (float) (pz - z) / scale;
		x = px;
		y = py;
		z = pz;
		// A teleport is not a gust of wind.
		if (!started || dx * dx + dy * dy + dz * dz > 36) reset(frame, crouching);
		else move(frame, crouching, dx, dy, dz, water, ground);
	}

	private void reset(Matrix4f frame, boolean crouching) {
		started = true;
		for (int i = 0; i < POINTS; i++) set(now, i, frame.transformPosition(rest(i % COLS, i / COLS, crouching)));
		System.arraycopy(now, 0, before, 0, now.length);
		System.arraycopy(now, 0, last, 0, now.length);
	}

	private static void set(float[] a, int i, Vector3f p) {
		a[i * 3] = p.x;
		a[i * 3 + 1] = p.y;
		a[i * 3 + 2] = p.z;
	}

	private void move(Matrix4f frame, boolean crouching, float dx, float dy, float dz, boolean water, boolean ground) {
		Config.Cosmetics c = Config.get().cosmetics;
		System.arraycopy(now, 0, last, 0, now.length);
		for (int i = 0; i < POINTS; i++) {
			now[i * 3] -= dx;
			now[i * 3 + 1] -= dy;
			now[i * 3 + 2] -= dz;
			before[i * 3] -= dx;
			before[i * 3 + 1] -= dy;
			before[i * 3 + 2] -= dz;
		}
		System.arraycopy(now, 0, holdFrom, 0, holdFrom.length);
		for (int i = 0; i < COLS; i++) set(holdTo, i, frame.transformPosition(rest(i, 0, crouching)));

		Vector3f back = frame.transformPosition(onBack(new Vector3f(0, 0, DEPTH - 0.6F * PX), crouching));
		Vector3f out = frame.transformDirection(crouching ? new Vector3f(0, 0, 1).rotateX(0.5F) : new Vector3f(0, 0, 1)).normalize();
		Vector3f legs = frame.transformPosition(new Vector3f(0, 0, (crouching ? 6.6F : 2.6F) * PX));
		Vector3f behind = frame.transformDirection(new Vector3f(0, 0, 1)).normalize();

		float gravity = 0.0036F * c.capeWeight / 100 * (water ? 0.3F : 1);
		float drag = water ? 0.12F : 0.04F;
		// The air moves a little, stronger and weaker, and never quite the same across the sheet.
		float gust = 0.02F * c.capeWind / 100 * (1.2F + Mth.sin(age * 0.06F) + 0.6F * Mth.sin(age * 0.17F));
		for (int step = 1; step <= STEPS; step++) {
			float t = (float) step / STEPS;
			for (int i = 0; i < COLS * 3; i++) now[i] = before[i] = Mth.lerp(t, holdFrom[i], holdTo[i]);
			for (int i = COLS; i < POINTS; i++) {
				float wave = gust * (1 + 0.8F * Mth.sin(age * 0.35F + i / COLS * 0.55F + i % COLS * 0.4F));
				for (int k = 0; k < 3; k++) {
					int n = i * 3 + k;
					float wind = (k == 0 ? behind.x : k == 1 ? behind.y : behind.z) * wave;
					float v = now[n] - before[n];
					before[n] = now[n];
					now[n] += v + (wind / STEPS - v) * drag - (k == 1 ? gravity : 0);
				}
			}
			for (int round = 0; round < ROUNDS; round++) {
				hold();
				for (int i = COLS; i < POINTS; i++) {
					push(i, back, out);
					push(i, legs, behind);
					if (ground && now[i * 3 + 1] < 0.03F) now[i * 3 + 1] = 0.03F;
				}
			}
		}
	}

	private void push(int i, Vector3f from, Vector3f dir) {
		float d = (now[i * 3] - from.x) * dir.x + (now[i * 3 + 1] - from.y) * dir.y + (now[i * 3 + 2] - from.z) * dir.z;
		if (d >= 0) return;
		now[i * 3] -= dir.x * d;
		now[i * 3 + 1] -= dir.y * d;
		now[i * 3 + 2] -= dir.z * d;
	}

	private void hold() {
		for (int r = 0; r < ROWS; r++) {
			float col = (WIDTH + (HEM - WIDTH) * r / (ROWS - 1)) * MODEL_SCALE / (COLS - 1);
			float diagonal = Mth.sqrt(col * col + ROW * ROW);
			for (int c = 0; c < COLS; c++) {
				int i = r * COLS + c;
				if (c + 1 < COLS && r > 0) pull(i, i + 1, col, 1, false);
				if (r + 1 < ROWS) {
					pull(i, i + COLS, ROW, 1, false);
					if (c + 1 < COLS) pull(i, i + COLS + 1, diagonal, 0.5F, false);
					if (c > 0) pull(i, i + COLS - 1, diagonal, 0.5F, false);
				}
				// Two points further on, so the sheet bends in folds and does not crumple.
				if (c + 2 < COLS && r > 0) pull(i, i + 2, col * 2, 0.4F, false);
				if (r + 2 < ROWS) pull(i, i + 2 * COLS, ROW * 2, 0.25F, false);
				// Nothing gets further from the shoulders than the cloth is long.
				if (r > 1) pull(c, i, ROW * r * 1.03F, 1, true);
			}
		}
	}

	private void pull(int a, int b, float length, float strength, boolean onlyTooLong) {
		float dx = now[b * 3] - now[a * 3];
		float dy = now[b * 3 + 1] - now[a * 3 + 1];
		float dz = now[b * 3 + 2] - now[a * 3 + 2];
		float d = Mth.sqrt(dx * dx + dy * dy + dz * dz);
		if (d < 1.0E-5F || onlyTooLong && d <= length) return;
		float f = (d - length) / d * strength;
		float fa = a < COLS ? 0 : 0.5F;
		float fb = a < COLS ? 1 : 0.5F;
		now[a * 3] += dx * f * fa;
		now[a * 3 + 1] += dy * f * fa;
		now[a * 3 + 2] += dz * f * fa;
		now[b * 3] -= dx * f * fb;
		now[b * 3 + 1] -= dy * f * fb;
		now[b * 3 + 2] -= dz * f * fb;
	}

	float[] shape(AvatarRenderState s, float partialTicks) {
		return shape(frame(s.bodyRot, s.swimAmount, s.isInWater ? -90 - s.xRot : -90, s.isVisuallySwimming), s.isCrouching, partialTicks);
	}

	/** The points in model space, between the last two ticks. */
	float[] shape(Matrix4f frame, boolean crouching, float partialTicks) {
		Matrix4f back = frame.invertAffine(new Matrix4f());
		float[] out = new float[POINTS * 3];
		Vector3f p = new Vector3f();
		for (int i = 0; i < POINTS; i++) {
			if (i < COLS) {
				p.set(rest(i, 0, crouching));
			} else {
				p.set(Mth.lerp(partialTicks, last[i * 3], now[i * 3]), Mth.lerp(partialTicks, last[i * 3 + 1], now[i * 3 + 1]), Mth.lerp(partialTicks, last[i * 3 + 2], now[i * 3 + 2]));
				back.transformPosition(p);
			}
			set(out, i, p);
		}
		return out;
	}

	/** For tests: the points along the world axes. */
	float[] points() {
		return Arrays.copyOf(now, now.length);
	}
}
