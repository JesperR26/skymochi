package dev.skymochi.slayer;

import dev.skymochi.config.Config;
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

	/** Recent bosses the speed is averaged over. */
	private static final int KEEP = 20;

	/** Timings per boss, kept between restarts so the profit per hour is there right away. */
	private static class Speed {
		Averages spawn = new Averages();
		Averages kill = new Averages();
		Averages cycle = new Averages();
	}

	private static class Bests {
		Map<String, Double> kill = new HashMap<>();
		Map<String, Speed> speed = new HashMap<>();
	}

	private static Bests bests = new Bests();
	private static String timingFor = "";
	private static long questStart;
	private static long bossSpawn;
	private static long lastComplete;

	private SlayerTracker() {
	}

	public static void load() {
		Bests b = Config.readData("personal_bests.json", Bests.class);
		if (b == null || b.kill == null) return;
		if (b.speed == null) b.speed = new HashMap<>();
		b.speed.values().removeIf(s -> s == null || s.spawn == null || s.kill == null || s.cycle == null);
		bests = b;
	}

	private static void save() {
		Config.write(Config.dir().resolve("personal_bests.json"), bests);
	}

	private static Speed speed(String boss) {
		return bests.speed.computeIfAbsent(boss, k -> new Speed());
	}

	private static String now() {
		SlayerData.Boss b = DropTracker.currentBoss();
		return b == null ? "" : b.label();
	}

	public static Map<String, Double> bests() {
		return bests.kill;
	}

	public static void tick() {
		SlayerData.Boss boss = DropTracker.currentBoss();
		String label = boss == null ? "" : boss.label();
		if (!label.equals(timingFor)) {
			timingFor = label;
			lastComplete = 0;
		}
		if (questStart > 0 && bossSpawn == 0 && Sky.sidebarContains("Slay the boss!")) spawned(System.currentTimeMillis());
	}

	static void spawned(long now) {
		bossSpawn = now;
		if (now - questStart < BREAK_MS) speed(now()).spawn.add((now - questStart) / 1000.0, KEEP);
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
		Speed speed = speed(now());
		if (bossSpawn > 0 && now - bossSpawn < BREAK_MS) {
			double s = (now - bossSpawn) / 1000.0;
			speed.kill.add(s, KEEP);
			if (b != null && s > 0.5 && s < bests.kill.getOrDefault(b.label(), Double.MAX_VALUE)) {
				bests.kill.put(b.label(), s);
			}
		}
		if (lastComplete > 0 && now - lastComplete < BREAK_MS) speed.cycle.add((now - lastComplete) / 1000.0, KEEP);
		save();
		lastComplete = now;
		questStart = 0;
		bossSpawn = 0;
		DropTracker.onBossKilled();
		SessionEngine.addKills(Activity.SLAYER, 1);
		if (b == null) return;
		Session s = SessionEngine.session(Activity.SLAYER);
		RngMeters.Meter meter = RngMeters.slayer(b);
		s.averageLuck += RngMeters.value(meter, Prices::sell, magicFind());
		meter.items.values().forEach(i -> s.luckItems.add(i.id));
	}

	/** Seconds from one boss to the next. */
	public static double cycle(String boss) {
		Speed s = speed(boss);
		if (s.cycle.size() > 0) return s.cycle.mean();
		return s.kill.size() > 0 ? s.spawn.mean() + s.kill.mean() : 0;
	}

	public static double bossesPerHour(String boss) {
		double c = cycle(boss);
		return c <= 0 ? 0 : 3600 / c;
	}

	public static double bossesPerHour() {
		return bossesPerHour(now());
	}

	public static double spawnSeconds(String boss) {
		return speed(boss).spawn.mean();
	}

	public static double spawnSeconds() {
		return spawnSeconds(now());
	}

	public static double killSeconds(String boss) {
		return speed(boss).kill.mean();
	}

	public static double killSeconds() {
		return killSeconds(now());
	}

	public static double currentFight() {
		return bossSpawn > 0 ? (System.currentTimeMillis() - bossSpawn) / 1000.0 : 0;
	}

	/** Slayer XP one boss puts on the meter. */
	public static double meterXp(SlayerData.Boss b) {
		return Math.max(1, SlayerData.xp(b.boss(), b.tier()));
	}

	public static double magicFind() {
		return Config.get().slayer.countMagicFind ? DropTracker.magicFindMultiplier() : 1;
	}

	/** Average coins of rare drops per boss with {@code meterItem} selected on the RNG meter. */
	public static double rareValue(SlayerData.Boss b, String meterItem) {
		return RngMeters.average(RngMeters.slayer(b), meterItem, Prices::sell, magicFind(), meterXp(b));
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
		return profitPerBoss(b, RngMeters.slayer(b).selected);
	}

	public static double profitPerBoss(SlayerData.Boss b, String meterItem) {
		return rareValue(b, meterItem) + commonValue() - SlayerData.cost(b.boss(), b.tier());
	}
}
