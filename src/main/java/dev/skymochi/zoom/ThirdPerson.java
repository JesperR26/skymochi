package dev.skymochi.zoom;

import dev.skymochi.config.Config;
import dev.skymochi.config.View;
import dev.skymochi.core.Keys;
import dev.skymochi.world.Limits;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;

/** Where the camera is in F5, and the crosshair there. */
public final class ThirdPerson {
	/** One notch of the wheel, in blocks. */
	private static final float NOTCH = 0.5F;
	private static final float SPEED = 14;
	/** How far you scrolled away from the distance in the menu. Going back to first person forgets it. */
	private static float scrolled;
	private static float shown = -1;
	private static long last = System.nanoTime();

	private ThirdPerson() {
	}

	private static View c() {
		return Config.get().view;
	}

	public static void tick(Minecraft mc) {
		if (!mc.options.getCameraType().isFirstPerson()) return;
		scrolled = 0;
		shown = -1;
	}

	private static float wanted() {
		return Math.clamp(c().distance / 10.0F + scrolled, View.NEAR / 10.0F, most());
	}

	private static float most() {
		return (Limits.shortCamera() ? View.NORMAL : View.FAR) / 10.0F;
	}

	/** @param blocks how far the game would go, which is 4 for someone of normal size */
	public static float distance(float blocks) {
		float want = wanted();
		long now = System.nanoTime();
		float dt = Math.min(0.1F, (now - last) / 1.0E9F);
		last = now;
		shown = shown < 0 ? want : shown + (want - shown) * (1 - (float) Math.exp(-SPEED * dt));
		if (Math.abs(want - shown) < 0.01F) shown = want;
		return blocks * shown / (View.NORMAL / 10.0F);
	}

	/** Returns whether the wheel moved the camera, and so should not switch items. */
	public static boolean scroll(Minecraft mc, double y) {
		View c = c();
		if (!c.scroll || y == 0 || mc.player == null || mc.gui.screen() != null || mc.options.getCameraType().isFirstPerson() || !Keys.isDown(mc, c.scrollKey)) return false;
		float now = wanted();
		scrolled = Math.clamp(now - (float) Math.signum(y) * NOTCH, View.NEAR / 10.0F, most()) - c.distance / 10.0F;
		return true;
	}

	/** The view after the one that was skipped. */
	public static CameraType skip(CameraType next) {
		if (next == CameraType.THIRD_PERSON_BACK && c().skipBehind) return CameraType.THIRD_PERSON_FRONT;
		if (next == CameraType.THIRD_PERSON_FRONT && c().skipFront) return CameraType.FIRST_PERSON;
		return next;
	}

	/** The game only shows the crosshair in first person. */
	public static boolean crosshair(boolean firstPerson) {
		return switch (c().crosshair) {
			case View.CROSSHAIR_BEHIND -> firstPerson || Minecraft.getInstance().options.getCameraType() == CameraType.THIRD_PERSON_BACK;
			case View.CROSSHAIR_ALWAYS -> true;
			case View.CROSSHAIR_NEVER -> false;
			default -> firstPerson;
		};
	}
}
