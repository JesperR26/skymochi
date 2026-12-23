package dev.skymochi.hud;

import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.gui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A live 3D model of the player and their armor. */
public final class ArmorHud extends HudWidget {
	private static final int BASE_W = 56;
	private static final int BASE_H = 92;
	private static final long FLASH_MS = 900L;
	private static long flashStart;
	private static int flashLoadout = -1;

	public ArmorHud() {
		super("armor", "3D Armor", false, 0.02F, 0.35F);
	}

	public static void onSwap(int loadout) {
		flashStart = System.currentTimeMillis();
		flashLoadout = loadout;
	}

	@Override
	public boolean active() {
		return true;
	}

	@Override
	public boolean hideInScreens() {
		return Config.get().armorHudHideInScreens;
	}

	@Override
	protected int baseWidth(boolean preview) {
		return BASE_W;
	}

	@Override
	protected int baseHeight(boolean preview) {
		return BASE_H;
	}

	@Override
	protected void paint(GuiGraphicsExtractor g, boolean preview, float partialTick) {
	}

	/** The entity renderer works in screen pixels, so this widget scales itself instead of using the pose. */
	@Override
	public void draw(GuiGraphicsExtractor g, int screenW, int screenH, boolean preview, float partialTick) {
		Config cfg = Config.get();
		Look look = cfg.look;
		LocalPlayer player = Minecraft.getInstance().player;
		float scale = pos().scale;
		int x = x(screenW, preview);
		int y = y(screenH, preview);
		int w = width(preview);
		int h = height(preview);
		long sinceFlash = System.currentTimeMillis() - flashStart;
		float flash = cfg.armorHudFlash && sinceFlash < FLASH_MS ? 1.0F - (float) sinceFlash / FLASH_MS : 0.0F;
		if (cfg.armorHudBackground) Theme.panel(g, x, y, w, h, look.hudBackground);
		if (flash > 0.0F) {
			int a = (int) (flash * 220.0F);
			Theme.border(g, x, y, w, h, Theme.withAlpha(look.accent, a));
			Theme.border(g, x + 1, y + 1, w - 2, h - 2, Theme.withAlpha(look.accent, a / 2));
		}
		if (player == null) return;

		float pop = flash > 0.0F ? 1.0F + 0.08F * (float) Math.sin(Math.PI * (1.0F - flash)) : 1.0F;
		float size = 30.0F * scale * pop;
		EntityRenderState state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player).createRenderState(player, partialTick);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		state.nameTag = null;
		state.scoreText = null;
		float headYaw = 0.0F;
		float pitch = 0.0F;
		float yaw = cfg.armorHudAngle;
		if (cfg.armorHudRotation == 1) {
			yaw = System.currentTimeMillis() % 8000L / 8000.0F * 360.0F;
		} else if (cfg.armorHudRotation == 2) {
			headYaw = Mth.wrapDegrees(player.getYHeadRot() - player.yBodyRot);
			pitch = player.getXRot();
		}
		if (state instanceof LivingEntityRenderState living) {
			living.bodyRot = 180.0F + yaw;
			living.yRot = headYaw;
			living.xRot = pitch;
			living.boundingBoxWidth /= living.scale;
			living.boundingBoxHeight /= living.scale;
			living.scale = 1.0F;
		}
		Vector3f translation = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
		int pad = Math.max(2, Math.round(3.0F * scale));
		g.entity(state, size, translation, new Quaternionf().rotateZ((float) Math.PI), new Quaternionf(), x + pad, y + pad, x + w - pad, y + h - pad);
		if (flash > 0.0F && flashLoadout > 0) {
			String label = "Loadout " + flashLoadout;
			int alpha = (int) (255.0F * Math.min(1.0F, flash * 2.0F));
			// Fully transparent text is drawn opaque by the game, so skip the last frames of the fade.
			if (alpha > 8) Theme.hudText(g, label, x + (w - Theme.width(label)) / 2, y + h - 11, Theme.withAlpha(look.hudText, alpha));
		}
	}
}
