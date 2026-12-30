package dev.skymochi.world;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skymochi.config.Config;
import dev.skymochi.config.Sizes;
import dev.skymochi.config.Sizes.Names;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** How the names above everyone's heads look. */
public final class NameLook {
	private static final Names GAME = new Names();
	/** From where a name hangs to the bottom of its letters. */
	private static final double BOTTOM = 0.275;

	private NameLook() {
	}

	private static Names c() {
		Sizes s = Config.get().sizes;
		return s.on ? s.names : GAME;
	}

	static void farAway(EntityRenderState state) {
		Names n = c();
		if (n.distance >= Names.FAR || state.distanceToCameraSq <= (double) n.distance * n.distance) return;
		state.nameTag = null;
		state.scoreText = null;
	}

	/** Only in the world, or your name would also hang over your character in the inventory. */
	public static boolean showOwn(Entity e) {
		Minecraft mc = Minecraft.getInstance();
		return c().own && Shapes.inWorld() && e == mc.player && !e.isInvisible() && !mc.options.getCameraType().isFirstPerson() && !mc.gui.hud.isHidden();
	}

	/** A name grows upwards from where it is. */
	public static void size(PoseStack pose, EntityRenderState state) {
		Vec3 at = state.nameTagAttachment;
		if (at == null) return;
		Shape s = Shapes.shape(state);
		float k = (s == null ? 1 : s.name()) * readable(c(), state.distanceToCameraSq);
		if (k == 1) return;
		pose.translate(at.x, at.y + BOTTOM, at.z);
		pose.scale(k, k, k);
		pose.translate(-at.x, -at.y - BOTTOM, -at.z);
	}

	/** Twice as far away means twice as big, which looks the same size on the screen. */
	static float readable(Names n, double distanceSq) {
		return n.readable ? (float) Math.max(1, Math.sqrt(distanceSq) / n.readableFrom) : 1;
	}

	public static int background(int own) {
		Names n = c();
		return switch (n.background) {
			case Names.NONE -> 0;
			case Names.OWN -> n.color;
			default -> own;
		};
	}

	/** Without the dim half, which has the background, the bright half (plain white) has to bring it. */
	public static int brightBackground(int color, int background) {
		if (color != -1 || c().throughWalls) return background;
		return background(Minecraft.getInstance().options.getBackgroundColor(0.25F));
	}

	public static boolean throughWalls() {
		return c().throughWalls;
	}

	public static boolean shadow() {
		return c().shadow;
	}
}
