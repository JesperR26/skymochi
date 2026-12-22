package dev.skymochi.mining;

import dev.skymochi.config.Config;
import dev.skymochi.core.Items;
import dev.skymochi.core.Txt;
import dev.skymochi.core.Sky;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;

/** Finds Bal nearby and works out what is left with the gear you have on. */
public final class Bal {
	/** "﴾ [Lv100] Bal 187/200❤ ﴿", with the maximum left out by some health formats. */
	private static final Pattern NAME = Pattern.compile("\\bBal\\b[^\\d]*([\\d,.]+[kM]?)(?:/([\\d,.]+[kM]?))?\\s*❤");
	private static double health = -1;
	private static long seenAt;
	private static long firstHit;
	private static double healthAtFirst;
	private static int scan;

	private Bal() {
	}

	static double health(String nametag) {
		Matcher m = NAME.matcher(Txt.strip(nametag));
		return m.find() ? Txt.num(m.group(1), -1) : -1;
	}

	public static void tick(Minecraft mc) {
		if (!Config.get().mining.bal || !Sky.inArea("Crystal Hollows") || mc.level == null || --scan > 0) return;
		scan = 4;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e.getCustomName() == null) continue;
			double h = health(e.getCustomName().getString());
			if (h < 0) continue;
			long now = System.currentTimeMillis();
			// A new fight starts when the health goes back up.
			if (health < 0 || h > health + 0.5 || now - seenAt > 20_000) firstHit = 0;
			if (firstHit == 0 && h < BalMath.HEALTH) {
				firstHit = now;
				healthAtFirst = h;
			}
			health = h;
			seenAt = now;
			return;
		}
	}

	public static boolean near() {
		return System.currentTimeMillis() - seenAt < 5000 && health > 0;
	}

	public static double health() {
		return near() ? health : BalMath.HEALTH;
	}

	/** Hits per second measured in this fight, or 0. */
	public static double measured() {
		double s = (seenAt - firstHit) / 1000.0;
		return firstHit == 0 || s < 3 || healthAtFirst <= health ? 0 : (healthAtFirst - health) / s;
	}

	public static int terrorPieces(Minecraft mc) {
		int n = 0;
		for (EquipmentSlot s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			if (Items.id(mc.player.getItemBySlot(s)).contains("TERROR_")) n++;
		}
		return n;
	}

	public static boolean cloakActive(Minecraft mc) {
		return Items.id(mc.player.getMainHandItem()).equals("WITHER_CLOAK");
	}

	/** What you hold and wear. Attack speed comes from the tab list when the stats widget shows it. */
	public static BalMath.Setup setup(Minecraft mc) {
		boolean term = Items.id(mc.player.getMainHandItem()).equals("TERMINATOR");
		if (!term) {
			for (int i = 0; i < 9 && !term; i++) term = Items.id(mc.player.getInventory().getItem(i)).equals("TERMINATOR");
		}
		return setup(term, terrorPieces(mc), cloakActive(mc));
	}

	public static BalMath.Setup setup(boolean term, int terror, boolean cloak) {
		double speed = Math.min(100, Sky.stat("Bonus Attack Speed", Sky.stat("Attack Speed", 0)));
		return new BalMath.Setup(term, terror, cloak, 2 * (1 + speed / 100));
	}
}
