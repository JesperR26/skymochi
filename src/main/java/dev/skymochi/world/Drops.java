package dev.skymochi.world;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skymochi.config.Config;
import dev.skymochi.config.Sizes;
import net.minecraft.world.phys.AABB;

/** How dropped items spin, bob or lie on the ground. */
public final class Drops {
	/** Items this thin are flat pictures, everything else is a block. The game draws the line at the same place. */
	private static final double FLAT = 0.0625;

	private Drops() {
	}

	private static Sizes c() {
		return Config.get().sizes;
	}

	public static float bob(float wave) {
		if (!c().on) return wave;
		// The lowest point of a wave is where the item touches the ground.
		return c().flat ? -1 : wave * c().bob / 100.0F;
	}

	public static float spin(float age) {
		if (!c().on) return age;
		return c().flat ? 0 : age * c().spin / 100.0F;
	}

	/** Puts a flat item on its back. Blocks already stand on the ground. */
	public static void lie(PoseStack pose, AABB box, int count) {
		if (!c().on || !c().flat || box.getZsize() > FLAT) return;
		double thick = box.getZsize();
		// The game puts the pieces of a stack behind each other, half of them on either side.
		double under = thick / 2 + thick * 1.5 * (count - 1) / 2;
		pose.translate(0, box.minY - FLAT + under + 0.01, 0);
		pose.mulPose(Axis.XP.rotationDegrees(-90));
	}
}
