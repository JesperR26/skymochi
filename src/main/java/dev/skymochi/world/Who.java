package dev.skymochi.world;

import dev.skymochi.config.Sizes.Group;
import dev.skymochi.core.Items;
import dev.skymochi.core.Txt;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Tells players, NPCs, mobs and bosses apart, also on SkyBlock where they all may look like players. */
public final class Who {
	private Who() {
	}

	/** Real players have a random id (version 4). Hypixel's NPCs and player-shaped mobs have one of version 2. */
	static boolean isRealPlayer(Entity e) {
		if (!(e instanceof Player p)) return false;
		if (p == Minecraft.getInstance().player) return true;
		return switch (p.getUUID().version()) {
			case 2 -> false;
			case 4 -> true;
			default -> Minecraft.getInstance().getConnection() != null && Minecraft.getInstance().getConnection().getPlayerInfo(p.getUUID()) != null;
		};
	}

	public static Group group(Entity e) {
		if (e == Minecraft.getInstance().player) return Group.YOU;
		if (e instanceof Player && isRealPlayer(e)) return Group.PLAYERS;
		if (e instanceof ArmorStand || e instanceof Display) return Group.STANDS;
		if (e instanceof ItemEntity) return Group.DROPS;
		if (e instanceof WitherBoss || e instanceof EnderDragon) return Group.BOSSES;
		if (!(e instanceof LivingEntity)) return Group.OTHERS;
		String above = Floating.above(e);
		if (isBoss(above)) return Group.BOSSES;
		if (e instanceof Avatar) return above.contains("❤") ? Group.MONSTERS : Group.NPCS;
		if (e instanceof NeutralMob) return Group.NEUTRAL;
		return e instanceof Enemy ? Group.MONSTERS : Group.ANIMALS;
	}

	/** SkyBlock writes a skull before slayer bosses, and these brackets around every other boss. */
	static boolean isBoss(String above) {
		return above.contains("☠") || above.contains("﴾");
	}

	static String kind(Entity e) {
		return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
	}

	/** Every name something goes by. */
	public static String names(Entity e) {
		if (e instanceof ItemEntity i) return Items.name(i.getItem());
		if (Floating.isText(e)) return Floating.read(e);
		String own = Txt.strip(e.getName().getString());
		if (!(e instanceof LivingEntity)) return own;
		String above = Floating.above(e);
		return above.isEmpty() ? own : above + " " + own;
	}
}
