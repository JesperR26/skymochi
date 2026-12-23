package dev.skymochi.cosmetics;

import dev.skymochi.config.Config;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A hanging sheet of points held together by distance rules, in the space of the player model. Walking, falling and turning
 * reach it only as a wind that builds up and dies down smoothly and has a limit. So it leans and sways, but no speed,
 * jump or teleport can throw it over the player's head.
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
	private static final float ROW = LENGTH / (ROWS - 1);
	private static final int STEPS = 3;
	private static final int ROUNDS = 6;
	/** Pull per step. Everything else that pushes the cape is given as a share of this. */
	private static final float GRAVITY = 0.0036F;
	/** What a point keeps of its speed per step. Just enough to come to rest without swinging on. */
	private static final float KEEP = 0.88F;
	/** How far a player moves in a tick before the wind stops getting stronger quickly. Sprinting is 0.28. */
	private static final float FAST = 0.3F;
	/** Moving further than this in one tick is a teleport and says nothing about the wind. */
	private static final float TELEPORT = 2.5F;

	private final float[] now = new float[POINTS * 3];
	private final float[] before = new float[POINTS * 3];
	private final float[] last = new float[POINTS * 3];
	/** The speed of the player as the cape feels it: to the side, down and to the back. */
	private final Vector3f speed = new Vector3f();
	private float turning;
	private boolean started;
	private double x;
	private double y;
	private double z;
	private float yaw;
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
		for (int i = 0; i < POINTS; i++) set(out, i, rest(i % COLS, i / COLS, crouching));
		return out;
	}

	private static void set(float[] a, int i, Vector3f p) {
		a[i * 3] = p.x;
		a[i * 3 + 1] = p.y;
		a[i * 3 + 2] = p.z;
	}

	boolean unused() {
		return idle++ > 2;
	}

	void tick(LivingEntity e, float size) {
		float swim = e.getSwimAmount(1);
		Matrix4f frame = frame(e.yBodyRot, swim, e.isInWater() ? -90 - e.getXRot() : -90, e.isVisuallySwimming());
		tick(frame, e.yBodyRot, e.isCrouching(), e.getX(), e.getY(), e.getZ(), Math.max(0.1F, e.getScale() * size), e.isInWater());
	}

	void tick(Matrix4f frame, float bodyRot, boolean crouching, double px, double py, double pz, float scale, boolean water) {
		idle = 0;
		age++;
		Vector3f moved = new Vector3f((float) (px - x), (float) (py - y), (float) (pz - z)).div(scale);
		float turned = Mth.wrapDegrees(bodyRot - yaw);
		x = px;
		y = py;
		z = pz;
		yaw = bodyRot;
		if (!started) {
			started = true;
			System.arraycopy(still(crouching), 0, now, 0, now.length);
			System.arraycopy(now, 0, before, 0, now.length);
			System.arraycopy(now, 0, last, 0, now.length);
			return;
		}
		Matrix4f toModel = frame.invertAffine(new Matrix4f());
		if (moved.lengthSquared() < TELEPORT * TELEPORT) {
			toModel.transformDirection(moved);
			// The wind drops sooner than it rises, so the cape is at rest soon after a stop.
			speed.lerp(moved, moved.lengthSquared() < speed.lengthSquared() ? 0.32F : 0.2F);
			turning = Mth.lerp(0.25F, turning, Mth.clamp(turned, -30, 30));
		}
		move(toModel.transformDirection(new Vector3f(0, -1, 0)).normalize(), crouching, water);
	}

	/** Grows quickly at first and then levels off, from 0 to 1. */
	private static float level(float speed) {
		return speed / (Math.abs(speed) + FAST);
	}

	/** The push on the cape as a share of gravity. Its limits keep the cape behind the back and below the shoulders. */
	private Vector3f wind(float strength) {
		float side = -0.45F * level(speed.x) - 0.012F * turning;
		// Rising presses the cape down a little, falling lifts it.
		float lift = speed.y > 0 ? -0.85F * level(speed.y * 0.7F) : 0.3F * level(-speed.y);
		float back = 1.4F * level(-speed.z);
		return new Vector3f(Mth.clamp(side * strength, -0.4F, 0.4F), Mth.clamp(lift * strength, -0.8F, 0.3F), Mth.clamp(back * strength, -0.2F, 1.6F));
	}

	private void move(Vector3f down, boolean crouching, boolean water) {
		Config.Cosmetics c = Config.get().cosmetics;
		System.arraycopy(now, 0, last, 0, now.length);
		for (int i = 0; i < COLS; i++) set(now, i, rest(i, 0, crouching));
		System.arraycopy(now, 0, before, 0, COLS * 3);

		Vector3f wind = wind(c.capeMovement / 100.0F);
		Vector3f push = down.mul(water ? 0.35F : 1).add(wind);
		float breeze = c.capeWind / 100.0F * (0.05F + 0.025F * Mth.sin(age * 0.045F));
		// Faster means more ripple, but never much.
		float ripple = c.capeWind / 100.0F * 0.03F + 0.16F * c.capeMovement / 100.0F * level(speed.length() * 0.6F);
		Vector3f back = onBack(new Vector3f(0, 0, DEPTH - 0.6F * PX), crouching);
		Vector3f out = crouching ? new Vector3f(0, 0, 1).rotateX(0.5F) : new Vector3f(0, 0, 1);
		Vector3f legs = new Vector3f(0, 0, (crouching ? 6.6F : 2.6F) * PX);
		Vector3f behind = new Vector3f(0, 0, 1);
		for (int step = 0; step < STEPS; step++) {
			float time = age + (float) step / STEPS;
			for (int i = COLS; i < POINTS; i++) {
				float row = (float) (i / COLS) / (ROWS - 1);
				float wave = breeze + ripple * row * Mth.sin(time * 0.32F - row * 5.5F + i % COLS * 0.28F);
				for (int k = 0; k < 3; k++) {
					int n = i * 3 + k;
					float v = (now[n] - before[n]) * KEEP;
					before[n] = now[n];
					now[n] += v + GRAVITY * (push.get(k) + (k == 2 ? wave + wind.z * (row - 0.5F) * 0.5F : 0));
				}
			}
			for (int round = 0; round < ROUNDS; round++) {
				hold();
				for (int i = COLS; i < POINTS; i++) {
					push(i, back, out);
					push(i, legs, behind);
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
			float col = (WIDTH + (HEM - WIDTH) * r / (ROWS - 1)) / (COLS - 1);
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

	/** The points between the last two ticks. */
	float[] shape(boolean crouching, float partialTicks) {
		float[] out = new float[POINTS * 3];
		for (int i = 0; i < out.length; i++) out[i] = Mth.lerp(partialTicks, last[i], now[i]);
		// The shoulders move at once when sneaking starts, so the top edge has to follow at once.
		for (int i = 0; i < COLS; i++) set(out, i, rest(i, 0, crouching));
		return out;
	}
}
