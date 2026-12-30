package dev.skymochi.world;

import dev.skymochi.core.Txt;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;

/**
 * SkyBlock writes the names of its mobs on invisible armor stands that follow them. This finds out which name belongs to
 * whom, so that both can be sized together and a mob can be told by its name.
 */
final class Floating {
	/** How many ticks an answer is good for. */
	private static final int KEEP = 10;
	private static final Map<Integer, Link> OWNERS = new HashMap<>();
	private static final Map<Integer, Text> TEXTS = new HashMap<>();

	private Floating() {
	}

	private record Link(int owner, long until) {
	}

	private record Text(String text, long until) {
	}

	static void clean(long now) {
		OWNERS.values().removeIf(l -> l.until < now);
		TEXTS.values().removeIf(t -> t.until < now);
	}

	static void clear() {
		OWNERS.clear();
		TEXTS.clear();
	}

	static boolean isText(Entity e) {
		return e instanceof Display.TextDisplay || e instanceof ArmorStand s && s.isCustomNameVisible() && s.getCustomName() != null && (s.isInvisible() || s.isMarker());
	}

	/** The mob or NPC under a floating name, or null for a text of its own. */
	static Entity owner(Entity text) {
		long now = text.level().getGameTime();
		Link known = OWNERS.get(text.getId());
		if (known != null && known.until >= now) return known.owner == -1 ? null : text.level().getEntity(known.owner);
		Entity found = find(text);
		OWNERS.put(text.getId(), new Link(found == null ? -1 : found.getId(), now + KEEP));
		return found;
	}

	private static Entity find(Entity text) {
		// Hypixel sends a mob and its names right after each other.
		for (int back = 1; back <= 3; back++) {
			Entity e = text.level().getEntity(text.getId() - back);
			if (e != null && canOwn(e) && above(text, e, 1.5)) return e;
		}
		Entity best = null;
		double nearest = Double.MAX_VALUE;
		AABB under = new AABB(text.getX(), text.getY(), text.getZ(), text.getX(), text.getY() + text.getBbHeight(), text.getZ()).inflate(0.6, 0, 0.6).expandTowards(0, -4, 0);
		for (Entity e : text.level().getEntities(text, under, Floating::canOwn)) {
			double d = flat(text, e);
			if (d < nearest && above(text, e, 0.6)) {
				best = e;
				nearest = d;
			}
		}
		return best;
	}

	private static boolean canOwn(Entity e) {
		return e instanceof LivingEntity && !(e instanceof ArmorStand) && !Who.isRealPlayer(e);
	}

	private static double flat(Entity a, Entity b) {
		return Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ());
	}

	/** Whether the text is right above someone, with room for a few lines. */
	private static boolean above(Entity text, Entity e, double reach) {
		if (flat(text, e) > reach) return false;
		double gap = text.getY() + text.getBbHeight() - (e.getY() + e.getBbHeight());
		return gap > -0.8 && gap < 2.6;
	}

	/** Everything written above someone, as one text. */
	static String above(Entity e) {
		long now = e.level().getGameTime();
		Text known = TEXTS.get(e.getId());
		if (known != null && known.until >= now) return known.text;
		List<String> lines = new ArrayList<>();
		AABB over = e.getBoundingBox().inflate(1, 0, 1).expandTowards(0, 2.6, 0);
		for (Entity t : e.level().getEntities(e, over, Floating::isText)) {
			if (owner(t) == e) lines.add(read(t));
		}
		String all = String.join(" ", lines).strip();
		TEXTS.put(e.getId(), new Text(all, now + KEEP));
		return all;
	}

	static String read(Entity text) {
		if (text instanceof Display.TextDisplay d) {
			Display.TextDisplay.TextRenderState s = d.textRenderState();
			return s == null ? "" : Txt.strip(s.text().getString());
		}
		return text.getCustomName() == null ? "" : Txt.strip(text.getCustomName().getString());
	}
}
