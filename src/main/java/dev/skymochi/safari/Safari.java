package dev.skymochi.safari;

import dev.skymochi.config.Config;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Items;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.hud.AlertHud;
import dev.skymochi.session.Activity;
import dev.skymochi.session.SessionEngine;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Connects the safari log to the game: capsules, the critter you aim at, chat. */
public final class Safari {
	private static final Pattern GAIN = Pattern.compile("(?:gained|gave you|received) (?:an? |([\\d,]+)x )(.+? Shard)");
	private static final double AIM_RANGE = 40;
	private static final double AIM_COS = Math.cos(Math.toRadians(12));

	private static class Data {
		Map<String, Integer> total = new LinkedHashMap<>();
		int runs;
	}

	private static final SafariLog LOG = new SafariLog();
	private static Data data = new Data();
	private static boolean inside;
	private static int capsules = -1;
	private static int masterful = -1;
	private static Critters.Critter target;
	private static long targetAt;
	private static String alerted = "";

	private Safari() {
	}

	public static void load() {
		Data d = Config.readData("safari.json", Data.class);
		if (d != null && d.total != null) data = d;
	}

	private static void save() {
		Config.write(Config.dir().resolve("safari.json"), data);
	}

	public static SafariLog log() {
		return LOG;
	}

	public static Map<String, Integer> totals() {
		return data.total;
	}

	public static int runs() {
		return data.runs;
	}

	public static boolean here() {
		return Sky.inArea("Safari", "Critter Safari");
	}

	public static int capsules() {
		return Math.max(0, capsules);
	}

	public static int masterfulCapsules() {
		return Math.max(0, masterful);
	}

	/** The critter you are looking at, kept for a moment after it moves away. */
	public static Critters.Critter target() {
		return System.currentTimeMillis() - targetAt < 4000 ? target : null;
	}

	/** The biome you are in: from the sidebar, else from the last critter you looked at, else empty. */
	public static String biome() {
		for (String b : Critters.BIOMES) {
			if (Sky.location().contains(b)) return b;
		}
		return target == null ? "" : target.biome();
	}

	public static boolean holdingMasterful(Minecraft mc) {
		return mc.player != null && Items.id(mc.player.getMainHandItem()).equals("MASTERFUL_CRITTER_CAPSULE");
	}

	public static void tick(Minecraft mc) {
		if (!here() || mc.player == null || mc.level == null) {
			inside = false;
			target = null;
			capsules = masterful = -1;
			return;
		}
		long now = System.currentTimeMillis();
		if (!inside) {
			inside = true;
			if (now - LOG.started() > 5000) begin(now);
		}
		aim(mc, now);
		count(mc, now);
		LOG.tick(now);
		if (target() != null && Config.get().safari.alertGuaranteed) {
			String key = target.name() + LOG.failed(target.name());
			if (LOG.failed(target.name()) > 0 && target.rarity().chance(LOG.failed(target.name())) >= 1 && !key.equals(alerted)) {
				alerted = key;
				AlertHud.good("Guaranteed catch", "The next hit on " + target.name() + " always works");
			}
		}
	}

	private static void begin(long now) {
		LOG.start(now);
		alerted = "";
		data.runs++;
		save();
	}

	private static void aim(Minecraft mc, long now) {
		Vec3 eye = mc.player.getEyePosition();
		Vec3 look = mc.player.getViewVector(1.0F);
		Critters.Critter best = null;
		double bestCos = AIM_COS;
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e == mc.player || e.getCustomName() == null) continue;
			Vec3 to = e.position().add(0, e.getBbHeight() / 2, 0).subtract(eye);
			double d = to.length();
			if (d > AIM_RANGE || d < 0.1) continue;
			double cos = to.scale(1 / d).dot(look);
			if (cos < bestCos) continue;
			Critters.Critter c = Critters.find(Txt.clean(e.getCustomName().getString()));
			if (c != null) {
				best = c;
				bestCos = cos;
			}
		}
		if (best != null) {
			target = best;
			targetAt = now;
		}
	}

	private static void count(Minecraft mc, long now) {
		int c = 0;
		int m = 0;
		Inventory inv = mc.player.getInventory();
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack s = inv.getItem(i);
			String id = Items.id(s);
			if (id.equals("CRITTER_CAPSULE")) c += s.getCount();
			if (id.equals("MASTERFUL_CRITTER_CAPSULE")) m += s.getCount();
		}
		String at = target() == null ? null : target.name();
		if (capsules >= 0) {
			for (int i = c; i < capsules; i++) LOG.thrown(at, false, now);
			if (c > capsules && c - capsules < 5) {
				for (int i = capsules; i < c; i++) LOG.returned(now);
			}
		}
		if (masterful >= 0) {
			for (int i = m; i < masterful; i++) LOG.thrown(at, true, now);
			if (m > masterful && m - masterful < 5) LOG.returned(now);
		}
		capsules = c;
		masterful = m;
	}

	public static void onChat(String text) {
		long now = System.currentTimeMillis();
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null && text.endsWith(mc.player.getName().getString() + " entered Critter Safari!")) {
			begin(now);
			return;
		}
		SafariLog.Catch c = LOG.onChat(text, now);
		if (c == null) return;
		data.total.merge(c.critter(), 1, Integer::sum);
		save();
		SessionEngine.addKills(Activity.SAFARI, 1);
		Matcher m = GAIN.matcher(text);
		if (m.find()) {
			String id = ItemNames.id(m.group(2));
			int n = m.group(1) == null ? 1 : (int) Txt.num(m.group(1));
			// Shards go to the Hunting Box, so the inventory never shows them.
			if (!id.isEmpty()) SessionEngine.session(Activity.SAFARI).addItem(id, n);
			if (Prices.sell(id) * n > 500_000 || c.sparkling()) SessionEngine.addDrop(Activity.SAFARI, c.critter(), Prices.sell(id) * n, c.tries());
		}
	}
}
