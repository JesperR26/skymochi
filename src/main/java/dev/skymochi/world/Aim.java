package dev.skymochi.world;

import dev.skymochi.config.Config;
import dev.skymochi.config.Sizes;
import dev.skymochi.config.Sizes.Rule;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Who or what you look at, also when it is out of reach, to make a rule for it. */
public final class Aim {
	private static final double FAR = 40;

	private Aim() {
	}

	/** Null when you look at nobody. */
	public static Entity at(Minecraft mc) {
		if (mc.player == null || mc.level == null) return null;
		Vec3 eye = mc.player.getEyePosition();
		HitResult wall = mc.player.pick(FAR, 1, false);
		double nearest = wall.getType() == HitResult.Type.MISS ? FAR * FAR : wall.getLocation().distanceToSqr(eye);
		Vec3 end = eye.add(mc.player.getViewVector(1).scale(FAR));
		Entity best = null;
		for (Entity e : mc.level.getEntities(mc.player, new AABB(eye, end).inflate(2), e -> !e.isSpectator())) {
			// Small things are hard to point at.
			AABB box = e.getBoundingBox().inflate(0.15);
			Optional<Vec3> hit = box.contains(eye) ? Optional.of(eye) : box.clip(eye, end);
			double d = hit.map(v -> v.distanceToSqr(eye)).orElse(Double.MAX_VALUE);
			if (d < nearest) {
				best = e;
				nearest = d;
			}
		}
		if (best == null || !Floating.isText(best)) return best;
		Entity under = Floating.owner(best);
		return under == null ? best : under;
	}

	/** A rule for just this one: a player by name, a SkyBlock mob by the name above it, and other mobs by their kind. */
	public static Rule rule(Entity e) {
		Sizes c = Config.get().sizes;
		Rule r;
		if (Who.isRealPlayer(e)) {
			r = new Rule(Rule.PLAYER, e.getName().getString());
		} else {
			String name = Rules.bare(Who.names(e));
			boolean named = !name.isEmpty() && (Who.group(e) == Sizes.Group.DROPS || !Floating.above(e).isEmpty() || Floating.isText(e) || e.hasCustomName());
			r = named ? new Rule(Rule.NAME, name) : new Rule(Rule.KIND, Who.kind(e));
		}
		// It starts the way it looks now.
		r.size = c.of(Who.group(e)).copy();
		return r;
	}
}
