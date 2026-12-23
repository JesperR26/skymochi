package dev.skymochi.cosmetics;

import dev.skymochi.config.Config;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;

/** Who wears what, and the moving parts that belong to it. */
public final class Cosmetics {
	private static final double CLOTH_RANGE = 48;
	private static final Map<UUID, Cloth> CLOTHS = new HashMap<>();
	private static volatile Map<UUID, Outfit> others = Map.of();

	private Cosmetics() {
	}

	/** Lets the renderer find the outfit from a render state. */
	public interface Wearer {
		Worn skymochi$worn();

		void skymochi$wear(Worn worn);
	}

	/** What one player wears in one frame. {@code cape} holds the cloth in the space of the player model. */
	public record Worn(Outfit outfit, float[] cape, boolean flying) {
	}

	static void setOthers(Map<UUID, Outfit> all) {
		others = Map.copyOf(all);
		Names.clear();
	}

	static int otherCount() {
		return others.size();
	}

	static boolean isSelf(UUID id) {
		return id.equals(Minecraft.getInstance().getUser().getProfileId()) || Minecraft.getInstance().player != null && id.equals(Minecraft.getInstance().player.getUUID());
	}

	public static Outfit of(UUID id) {
		Config.Cosmetics c = Config.get().cosmetics;
		if (!c.enabled) return null;
		if (isSelf(id)) return c.own;
		return c.others ? others.get(id) : null;
	}

	public static void tick(Minecraft mc) {
		Names.tick(mc);
		Sharing.tick(mc);
		CapeArt.tick();
		OwnCapes.prepare();
		if (mc.level == null) {
			CLOTHS.clear();
			return;
		}
		for (AbstractClientPlayer p : mc.level.players()) {
			Outfit o = of(p.getUUID());
			if (o == null || o.cape.isEmpty() || mc.player != null && p != mc.player && p.distanceToSqr(mc.player) > CLOTH_RANGE * CLOTH_RANGE) continue;
			CLOTHS.computeIfAbsent(p.getUUID(), id -> new Cloth()).tick(p, size(o));
		}
		for (Iterator<Cloth> it = CLOTHS.values().iterator(); it.hasNext(); ) {
			if (it.next().unused()) it.remove();
		}
	}

	private static float size(Outfit o) {
		return Config.get().cosmetics.bodies ? o.height / 100.0F : 1;
	}

	/** Called after the game filled in the render state of a player. */
	public static void extract(Avatar entity, AvatarRenderState state, float partialTicks) {
		Wearer wearer = (Wearer) state;
		wearer.skymochi$wear(null);
		state.nameTag = Names.apply(state.nameTag, Names.Place.ABOVE_HEAD);
		Outfit o = of(entity.getUUID());
		if (o == null) return;
		float[] cape = null;
		// Without a picture yet, the normal cape stays.
		if (!o.cape.isEmpty() && (!o.cape.equals(OwnCapes.ID) || CapeArt.of(o, o == Config.get().cosmetics.own) != null)) {
			Cloth cloth = CLOTHS.get(entity.getUUID());
			cape = cloth == null ? Cloth.still(state.isCrouching) : cloth.shape(state.isCrouching, partialTicks);
		}
		wearer.skymochi$wear(new Worn(o, cape, !entity.onGround() && !state.isInWater));
		if (!Config.get().cosmetics.bodies) return;
		if (state.nameTagAttachment != null && !o.upsideDown) state.nameTagAttachment = state.nameTagAttachment.multiply(1, o.height / 100.0, 1);
		if (o.upsideDown) state.isUpsideDown = true;
		if (o.spin) state.bodyRot = state.bodyRot + (System.currentTimeMillis() % 2000) * 0.18F;
	}

	public static Worn worn(AvatarRenderState state) {
		return ((Wearer) state).skymochi$worn();
	}

	/** The outfit to use for body changes, or null when they are off. */
	public static Outfit body(AvatarRenderState state) {
		Worn w = worn(state);
		return w == null || !Config.get().cosmetics.bodies ? null : w.outfit;
	}
}
