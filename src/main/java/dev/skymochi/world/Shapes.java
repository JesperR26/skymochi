package dev.skymochi.world;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skymochi.config.Config;
import dev.skymochi.config.Sizes;
import dev.skymochi.config.Sizes.Group;
import dev.skymochi.config.Sizes.Hiding;
import dev.skymochi.config.Sizes.Rule;
import dev.skymochi.config.Sizes.Size;
import dev.skymochi.core.Sky;
import dev.skymochi.cosmetics.Cosmetics;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** How big everyone looks, who is hidden and who has an outline. Hitboxes and what you can reach stay the same. */
public final class Shapes {
	/** Worked out once per tick for whoever is in view. */
	private static final Map<Integer, Shape> NOW = new HashMap<>();
	private static final float HAIR = 0.15F;
	private static boolean busy;
	private static boolean needNames;
	/** What the game is looking at. Null outside the world, such as for your character in the inventory. */
	private static Shape current;
	private static boolean inWorld;

	private Shapes() {
	}

	public static void tick(Minecraft mc) {
		NOW.clear();
		if (mc.level == null) {
			busy = false;
			Floating.clear();
			return;
		}
		if (mc.level.getGameTime() % 100 == 0) Floating.clean(mc.level.getGameTime());
		Sizes s = Config.get().sizes;
		needNames = Rules.needNames(s);
		busy = s.on && (s.hiding.who != Hiding.NOBODY || s.rules.stream().anyMatch(r -> r.on) || s.groups.values().stream().anyMatch(g -> !g.normal()));
	}

	/** Null when it looks the way the game has it. */
	static Shape of(Entity e) {
		if (!busy) return null;
		Shape s = NOW.get(e.getId());
		if (s == null) NOW.put(e.getId(), s = make(e));
		return s == Shape.NORMAL ? null : s;
	}

	private static Shape make(Entity e) {
		// These two are lines between two places, so a size makes no sense.
		if (e instanceof FishingHook || e instanceof LightningBolt) return Shape.NORMAL;
		Sizes c = Config.get().sizes;
		Limits.Place place = Limits.place();
		boolean text = Floating.isText(e);
		Entity under = text ? Floating.owner(e) : null;
		Entity who = under == null ? e : under;
		Group group = Who.group(who);
		String player = group == Group.PLAYERS ? who.getName().getString() : null;
		boolean party = player != null && (place == Limits.Place.DUNGEON || Party.has(player));
		Rule rule = Rules.pick(c.rules, player, party, Who.kind(who), needNames ? Who.names(who) : "");
		Size size = rule != null ? rule.size : c.of(group);
		float most = most(place, group);
		float least = place == Limits.Place.MINIGAME && group != Group.YOU || place == Limits.Place.DUNGEON && group != Group.YOU && group != Group.PLAYERS ? 1 : 0;
		float height = Math.clamp(size.height / 100.0F, least, most);
		float width = Math.clamp(size.width / 100.0F, least, most);
		float held = Math.clamp(size.held / 100.0F, least, most);
		float name = Math.clamp(size.name / 100.0F, least, Math.max(most, 1));
		if (c.names.follow) name *= height;
		int hide = hide(c, rule, player, party, who, place);
		boolean hidden = hide == 2 && group != Group.YOU;
		if (under != null) {
			// A bigger head also takes more room above it.
			float lift = (under.getBbHeight() + HAIR) * (height - 1);
			return simple(new Shape(1, 1, name, 1, hidden, false, 0, lift, 0));
		}
		if (e instanceof Display.TextDisplay) return simple(new Shape(name, name, 1, 1, hidden, false, 0, 0, 0));
		float pivot = e instanceof ArmorStand stand && stand.isInvisible() ? stand.getEyeHeight() : 0;
		return simple(new Shape(width, height, name, held, hidden, hide == 1, glow(rule, who, group, place), 0, pivot));
	}

	private static Shape simple(Shape s) {
		return s.equals(Shape.NORMAL) || s.pivot() != 0 && s.equals(new Shape(1, 1, 1, 1, false, false, 0, 0, s.pivot())) ? Shape.NORMAL : s;
	}

	private static float most(Limits.Place place, Group group) {
		if (group == Group.YOU) return 10;
		return place == Limits.Place.DUNGEON || place == Limits.Place.MINIGAME ? 1 : 10;
	}

	/** 0 for shown, 1 for see-through and 2 for gone. */
	private static int hide(Sizes c, Rule rule, String player, boolean party, Entity who, Limits.Place place) {
		if (place == Limits.Place.MINIGAME || place == Limits.Place.DUNGEON && player == null) return 0;
		if (rule != null && rule.show == Rule.SHOW_NEVER) return 2;
		if (player == null || rule != null && rule.show == Rule.SHOW_ALWAYS) return 0;
		Hiding h = c.hiding;
		if (h.who == Hiding.NOBODY || h.party && party || !hereToo(h)) return 0;
		Entity me = Minecraft.getInstance().player;
		if (h.who == Hiding.CLOSE && (me == null || me.distanceToSqr(who) > h.radius * h.radius)) return 0;
		return h.ghost ? 1 : 2;
	}

	/** Whether players are hidden on this island. */
	private static boolean hereToo(Hiding h) {
		return h.islands.isEmpty() || Sky.inArea(h.islands.toArray(String[]::new));
	}

	/** An outline shows through walls, so it is only there for what you can see anyway. */
	private static int glow(Rule rule, Entity who, Group group, Limits.Place place) {
		if (rule == null || !rule.glow || group == Group.YOU) return 0;
		if (place == Limits.Place.DUNGEON || place == Limits.Place.MINIGAME || place == Limits.Place.SKYBLOCK && group == Group.PLAYERS) return 0;
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.hasLineOfSight(who) ? 0xFF000000 | rule.color : 0;
	}

	// ---- called by the game ----

	/** The game starts to look at an entity in the world. */
	public static void begin(Entity e) {
		current = of(e);
		inWorld = true;
	}

	public static void end() {
		current = null;
		inWorld = false;
	}

	static boolean inWorld() {
		return inWorld;
	}

	/** A shadow is as wide as whoever makes it. */
	public static float shadow(float radius) {
		return current == null ? radius : radius * current.width();
	}

	public static Shape shape(EntityRenderState state) {
		return ((Shape.Shaped) state).skymochi$shape();
	}

	/** Changes what the game is about to draw. */
	public static void dress(Entity e, EntityRenderState state) {
		NameLook.farAway(state);
		Shape s = of(e);
		((Shape.Shaped) state).skymochi$shape(s);
		if (s == null) return;
		state.y += s.lift();
		if (state.nameTagAttachment != null && s.height() != 1) {
			double y = state.nameTagAttachment.y;
			state.nameTagAttachment = state.nameTagAttachment.add(0, s.pivot() + (y - s.pivot()) * s.height() - y, 0);
		}
		if (s.glow() != 0) state.outlineColor = s.glow();
		if (s.ghost()) ghost(state);
	}

	/** Leaves only a hint of the body, the way the game shows invisible teammates. */
	private static void ghost(EntityRenderState state) {
		state.isInvisible = true;
		state.shadowPieces.clear();
		if (state instanceof LivingEntityRenderState l) {
			l.isInvisibleToPlayer = false;
			l.headItem.clear();
			l.wornHeadType = null;
		}
		if (state instanceof ArmedEntityRenderState a) {
			a.rightHandItemState.clear();
			a.leftHandItemState.clear();
		}
		if (state instanceof HumanoidRenderState h) {
			h.headEquipment = h.chestEquipment = h.legsEquipment = h.feetEquipment = ItemStack.EMPTY;
		}
		if (state instanceof AvatarRenderState a) {
			a.parrotOnLeftShoulder = null;
			a.parrotOnRightShoulder = null;
			a.arrowCount = 0;
			a.stingerCount = 0;
			((Cosmetics.Wearer) a).skymochi$wear(null);
		}
	}

	public static boolean hidden(Entity e) {
		if (!busy || !e.level().isClientSide()) return false;
		Shape s = of(e);
		return s != null && s.hidden();
	}

	/** Sizes everything the game draws next. */
	public static void size(PoseStack pose, Shape s) {
		pose.translate(0, s.pivot(), 0);
		pose.scale(s.width(), s.height(), s.width());
		pose.translate(0, -s.pivot(), 0);
	}

	/** Takes the size back for names and leads, which have their own place and size. */
	public static void unsize(PoseStack pose, EntityRenderState state) {
		Shape s = shape(state);
		if (s == null || !s.sized()) return;
		pose.translate(0, s.pivot(), 0);
		pose.scale(1 / s.width(), 1 / s.height(), 1 / s.width());
		pose.translate(0, -s.pivot(), 0);
	}

	public static void held(PoseStack pose, EntityRenderState state) {
		Shape s = shape(state);
		if (s != null && s.held() != 1) pose.scale(s.held(), s.held(), s.held());
	}

	/** What the game thinks is on the screen has to be as big as what you see there. */
	public static AABB box(Entity e, AABB box) {
		Shape s = of(e);
		if (s == null || !s.sized() && s.lift() == 0) return box;
		double x = box.getXsize() * (s.width() - 1) / 2;
		double z = box.getZsize() * (s.width() - 1) / 2;
		return new AABB(box.minX - x, box.minY, box.minZ - z, box.maxX + x, box.minY + box.getYsize() * Math.max(s.height(), 1), box.maxZ + z).expandTowards(0, s.lift(), 0);
	}
}
