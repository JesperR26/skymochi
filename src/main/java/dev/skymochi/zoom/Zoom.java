package dev.skymochi.zoom;

import dev.skymochi.config.Config;
import dev.skymochi.core.Items;
import dev.skymochi.core.Keys;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** Zooms in while you aim an Etherwarp. */
public final class Zoom {
	private static final float SPEED = 16;
	private static float amount;
	private static long last = System.nanoTime();
	private static boolean wanted;

	private Zoom() {
	}

	/** The Etherwarp Conduit works on its own; an Aspect of the Void or End needs the Etherwarp Transmitter on it. */
	public static boolean canEtherwarp(ItemStack stack) {
		CompoundTag d = Items.data(stack);
		return switch (d.getStringOr("id", "")) {
			case "ETHERWARP_CONDUIT" -> true;
			case "ASPECT_OF_THE_VOID", "ASPECT_OF_THE_END" -> d.getIntOr("ethermerge", 0) == 1;
			default -> false;
		};
	}

	public static void tick(Minecraft mc) {
		Config.Zoom c = Config.get().zoom;
		boolean aiming = false;
		if (mc.player != null && mc.gui.screen() == null) {
			if (c.etherwarp && canEtherwarp(mc.player.getMainHandItem())) aiming = !c.requireSneak || mc.player.isShiftKeyDown();
			aiming |= Keys.isDown(mc, c.key);
		}
		wanted = aiming;
	}

	/** 1 for no zoom, otherwise how many times closer things look. */
	public static float factor() {
		return 1 + (Config.get().zoom.percent / 100.0F - 1) * amount;
	}

	/** Called once per frame by the camera. */
	public static float apply(float fov) {
		long now = System.nanoTime();
		float dt = Math.min(0.1F, (now - last) / 1.0E9F);
		last = now;
		float target = wanted ? 1 : 0;
		if (Config.get().zoom.smooth) {
			amount += (target - amount) * (1 - (float) Math.exp(-SPEED * dt));
			if (Math.abs(target - amount) < 0.002F) amount = target;
		} else {
			amount = target;
		}
		if (amount == 0) return fov;
		// Zooming by angle would distort, so scale the visible width instead.
		return (float) Math.toDegrees(2 * Math.atan(Math.tan(Math.toRadians(fov) / 2) / factor()));
	}

	/** Slows the mouse by the same factor, so aiming feels the same at any zoom. */
	public static double mouse(double sensitivity) {
		return Config.get().zoom.slowMouse && amount > 0 ? sensitivity / factor() : sensitivity;
	}

	public static boolean active() {
		return amount > 0;
	}
}
