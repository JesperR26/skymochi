package dev.skymochi.slayer;

import dev.skymochi.config.Config;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.drops.DropTracker;
import dev.skymochi.drops.SlayerData;
import dev.skymochi.rng.RngMeters;
import dev.skymochi.session.Activity;
import dev.skymochi.session.Session;
import dev.skymochi.session.SessionEngine;
import dev.skymochi.session.Gains;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Times each boss and works out coins per boss and per hour at your own speed. */
public final class SlayerTracker {
	private static final Pattern AUTO = Pattern.compile("Took ([\\d,.]+[kKmM]?) coins from your bank for auto-slayer");
	/** A break longer than this is not part of the kill cycle. */
	private static final long BREAK_MS = 10 * 60_000;

	private static class Bests {
		Map<String, Double> kill = new HashMap<>();
	}

	private static final Averages SPAWN = new Averages();
	private static final Averages KILL = new Averages();
	private static final Averages CYCLE = new Averages();
	private static Bests bests = new Bests();
	private static String timingFor = "";
	private static long questStart;
	private static long bossSpawn;
	private static long lastComplete;

	private SlayerTracker() {
	}

	public static void load() {
		Bests b = Config.readData("personal_bests.json", Bests.class);
		if (b != null && b.kill != null) bests = b;
	}

	public static Map<String, Double> bests() {
		return bests.kill;
	}

	public static void tick() {
		SlayerData.Boss boss = DropTracker.currentBoss();
		String label = boss == null ? "" : boss.label();
		if (!label.equals(timingFor)) {
			timingFor = label;
			SPAWN.clear();
			KILL.clear();
			CYCLE.clear();
			lastComplete = 0;
		}
		if (questStart > 0 && bossSpawn == 0 && Sky.sidebarContains("Slay the boss!")) spawned(System.currentTimeMillis());
	}

	static void spawned(long now) {
		bossSpawn = now;
		if (now - questStart < BREAK_MS) SPAWN.add((now - questStart) / 1000.0, Config.get().slayer.averageOver);
		SessionEngine.touch();
	}

	public static void onChat(String text) {
		long now = System.currentTimeMillis();
		Matcher m = AUTO.matcher(text);
		if (m.find()) {
			// The quest-start line that follows charges the normal price, so only the difference is added here.
			SlayerData.Boss b = DropTracker.currentBoss();
			double listed = b == null ? 0 : SlayerData.cost(b.boss(), b.tier());
			SessionEngine.addCost(Activity.SLAYER, Txt.num(m.group(1)) - listed);
			return;
		}
		switch (text) {
			case "SLAYER QUEST STARTED!" -> {
				questStart = now;
				bossSpawn = 0;
				DropTracker.tick();
				SlayerData.Boss b = DropTracker.currentBoss();
				if (b != null) SessionEngine.addCost(Activity.SLAYER, SlayerData.cost(b.boss(), b.tier()));
				Gains.forgetPurse();
			}
			case "SLAYER QUEST COMPLETE!" -> completed(now);
			case "SLAYER QUEST FAILED!" -> {
				questStart = 0;
				bossSpawn = 0;
			}
			default -> RngMeters.onChat(text, DropTracker.data().boss);
		}
	}

	private static void completed(long now) {
		SlayerData.Boss b = DropTracker.currentBoss();
		int keep = Config.get().slayer.averageOver;
		if (bossSpawn > 0 && now - bossSpawn < BREAK_MS) {
			double s = (now - bossSpawn) / 1000.0;
			KILL.add(s, keep);
			if (b != null && s > 0.5 && s < bests.kill.getOrDefault(b.label(), Double.MAX_VALUE)) {
				bests.kill.put(b.label(), s);
				Config.write(Config.dir().resolve("personal_bests.json"), bests);
			}
		}
		if (lastComplete > 0 && now - lastComplete < BREAK_MS) CYCLE.add((now - lastComplete) / 1000.0, keep);
		lastComplete = now;
		questStart = 0;
		bossSpawn = 0;
		DropTracker.onBossKilled();
		SessionEngine.addKills(Activity.SLAYER, 1);
		if (b == null) return;
		Session s = SessionEngine.session(Activity.SLAYER);
		s.averageLuck += rareValue(b);
		for (SlayerData.Drop d : b.drops()) s.luckItems.add(d.id());
		RngMeters.Meter meter = RngMeters.get(b.boss());
		if (meter != null) meter.items.values().forEach(i -> s.luckItems.add(i.id));
	}

	/** Seconds from one boss to the next. */
	public static double cycle() {
		if (CYCLE.size() > 0) return CYCLE.mean();
		double sum = SPAWN.mean() + KILL.mean();
		return KILL.size() > 0 ? sum : 0;
	}

	public static double bossesPerHour() {
		double c = cycle();
		return c <= 0 ? 0 : 3600 / c;
	}

	public static double spawnSeconds() {
		return SPAWN.mean();
	}

	public static double killSeconds() {
		return KILL.mean();
	}

	public static double currentFight() {
		return bossSpawn > 0 ? (System.currentTimeMillis() - bossSpawn) / 1000.0 : 0;
	}

	/** Average coins of rare drops per boss. Uses the scanned RNG meter when there is one, else the built-in chances. */
	public static double rareValue(SlayerData.Boss b) {
		double mult = Config.get().slayer.countMagicFind ? DropTracker.magicFindMultiplier() : 1;
		RngMeters.Meter m = RngMeters.get(b.boss());
		double sum = 0;
		java.util.Set<String> counted = new java.util.HashSet<>();
		if (m != null) {
			sum = RngMeters.value(m, Prices::sell, mult);
			m.items.values().forEach(i -> counted.add(i.id));
		}
		for (SlayerData.Drop d : b.drops()) {
			if (!counted.contains(d.id())) sum += Math.min(1, d.chance() * mult) * Prices.sell(priced(d));
		}
		return sum;
	}

	/** Some drops are listed without the level that prices need. */
	static String priced(SlayerData.Drop d) {
		if (Prices.get(d.id()) > 0) return d.id();
		return ItemNames.id(d.name());
	}

	/** Coins of ordinary loot per boss, measured from this session. */
	public static double commonValue() {
		Session s = SessionEngine.session(Activity.SLAYER);
		if (s.kills == 0) return 0;
		double v = s.coins;
		for (Map.Entry<String, Integer> e : s.items.entrySet()) {
			if (!s.luckItems.contains(e.getKey())) v += Math.max(0, e.getValue()) * Prices.sell(e.getKey());
		}
		return v / s.kills;
	}

	public static double profitPerBoss(SlayerData.Boss b) {
		return rareValue(b) + commonValue() - SlayerData.cost(b.boss(), b.tier());
	}

	/** Test hook: forget timings. */
	public static void resetTimers() {
		SPAWN.clear();
		KILL.clear();
		CYCLE.clear();
		lastComplete = questStart = bossSpawn = 0;
	}
}
