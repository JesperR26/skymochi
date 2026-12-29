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
	/** Loot differs more from boss to boss than time does. */
	private static final int KEEP_LOOT = 50;
	/** The sidebar needs a moment to show the new quest and the coins it took. */
	private static final long SETTLE_MS = 2500;

	/** Timings per boss, kept between restarts so the profit per hour is there right away. */
	private static class Speed {
		Averages spawn = new Averages();
		Averages kill = new Averages();
		Averages cycle = new Averages();
		/** Coins from everything that is not in the drop table, per boss. */
		Averages loot = new Averages();
		/** Quests paid for every boss killed, which is more than one when some fail. */
		Averages quests = new Averages();
		int started;
	}

	private static class Bests {
		Map<String, Double> kill = new HashMap<>();
		Map<String, Speed> speed = new HashMap<>();
		/** What you last paid as a part of the normal price, and the XP you got as a part of the normal XP. */
		double price = 1;
		double xp = 1;
	}

	private record Paid(double coins, long at) {
	}

	private static Bests bests = new Bests();
	private static String timingFor = "";
	private static long questStart;
	private static long bossSpawn;
	private static long lastComplete;

	private static final java.util.Deque<Paid> PAID = new java.util.ArrayDeque<>();
	private static double purse = -1;
	/** When the quest started that is not charged yet, or 0. */
	private static long uncharged;
	private static Paid bank;
	private static double charged;

	private static Session lootFrom;
	private static Map<String, Integer> lootItems = Map.of();
	private static double lootCoins;
	private static long lootAt;

	private static String storedFor = "";
	private static double stored;
	private static int bossesSinceStored;

	private SlayerTracker() {
	}

	public static void load() {
		Bests b = Config.readData("personal_bests.json", Bests.class);
		if (b == null || b.kill == null) return;
		if (b.speed == null) b.speed = new HashMap<>();
		b.speed.values().removeIf(s -> s == null || s.spawn == null || s.kill == null || s.cycle == null || s.loot == null || s.quests == null);
		if (!(b.price > 0)) b.price = 1;
		if (!(b.xp > 0)) b.xp = 1;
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
		long now = System.currentTimeMillis();
		double p = Sky.purse();
		if (p >= 0 && purse > p) PAID.addLast(new Paid(purse - p, now));
		purse = p;
		while (!PAID.isEmpty() && now - PAID.getFirst().at > 2 * SETTLE_MS) PAID.removeFirst();
		if (uncharged > 0 && now - uncharged > SETTLE_MS) charge();
		SlayerData.Boss boss = DropTracker.currentBoss();
		String label = boss == null ? "" : boss.label();
		if (!label.equals(timingFor)) {
			timingFor = label;
			lastComplete = 0;
			markLoot(now);
		}
		if (questStart > 0 && bossSpawn == 0 && Sky.sidebarContains("Slay the boss!")) spawned(now);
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
			double coins = Txt.num(m.group(1));
			bank = new Paid(coins, now);
			// Already charged when this line comes late.
			if (uncharged == 0 && questStart > 0 && now - questStart < 2 * SETTLE_MS) {
				SessionEngine.addCost(Activity.SLAYER, coins - charged);
				learnPrice(DropTracker.currentBoss(), coins);
			}
			return;
		}
		switch (text) {
			case "SLAYER QUEST STARTED!" -> {
				if (uncharged > 0) charge();
				questStart = now;
				bossSpawn = 0;
				uncharged = now;
				if (lastComplete == 0) markLoot(now);
				Gains.forgetPurse();
			}
			case "SLAYER QUEST COMPLETE!" -> completed(now);
			case "SLAYER QUEST FAILED!" -> {
				if (uncharged > 0) charge();
				questStart = 0;
				bossSpawn = 0;
			}
			default -> {
				double xp = RngMeters.onChat(text, DropTracker.data().boss);
				if (xp >= 0) learnXp(xp);
			}
		}
	}

	/** Books the quest that started a moment ago, for what it really cost. */
	private static void charge() {
		DropTracker.tick();
		SlayerData.Boss b = DropTracker.currentBoss();
		long from = uncharged - SETTLE_MS;
		uncharged = 0;
		if (b == null) return;
		if (bank != null && bank.at >= from) {
			learnPrice(b, bank.coins);
		} else {
			PAID.stream().filter(p -> p.at >= from).mapToDouble(Paid::coins).max().ifPresent(coins -> learnPrice(b, coins));
		}
		charged = questCost(b);
		SessionEngine.addCost(Activity.SLAYER, charged);
		speed(b.label()).started++;
		save();
	}

	private static void learnPrice(SlayerData.Boss b, double coins) {
		double part = b == null ? 0 : priceFactor(coins, SlayerData.cost(b.boss(), b.tier()));
		if (part > 0) bests.price = part;
	}

	/**
	 * What part of the normal price this is, or 0 when it can't be the price of the quest. Coins from a mob in the same moment make it look
	 * slightly cheaper, so it is rounded up to half a percent.
	 */
	static double priceFactor(double paid, double listed) {
		// On the cheapest quests one mob is already worth a few percent.
		double part = listed < 20_000 ? 0 : paid / listed;
		if (part < 0.4 || part > 1.02) return 0;
		return Math.min(1, Math.ceil(part * 200 - 1e-6) / 200);
	}

	/** One boss between two of these lines shows how much XP you really get, such as 25% more with Aatrox. */
	private static void learnXp(double now) {
		SlayerData.Boss b = DropTracker.currentBoss();
		if (b != null && storedFor.equals(b.boss()) && bossesSinceStored == 1) {
			double part = (now - stored) / Math.max(1, SlayerData.xp(b.boss(), b.tier()));
			if (part > 0.99 && part < 3) bests.xp = Math.round(part * 100) / 100.0;
		}
		storedFor = b == null ? "" : b.boss();
		stored = now;
		bossesSinceStored = 0;
	}

	private static void markLoot(long now) {
		lootFrom = SessionEngine.session(Activity.SLAYER);
		lootItems = new HashMap<>(lootFrom.items);
		lootCoins = lootFrom.coins;
		lootAt = now;
	}

	private static void countLoot(SlayerData.Boss b, long now) {
		Session s = SessionEngine.session(Activity.SLAYER);
		if (s == lootFrom && now - lootAt < BREAK_MS) {
			java.util.Set<String> table = new java.util.HashSet<>();
			b.drops().forEach(d -> table.add(d.priceId()));
			speed(b.label()).loot.add(otherLoot(lootItems, s.items, table, Prices::sell) + s.coins - lootCoins, KEEP_LOOT);
		}
		markLoot(now);
	}

	/** Coins of what was gained in between, without the drops in {@code table}. */
	static double otherLoot(Map<String, Integer> before, Map<String, Integer> after, java.util.Set<String> table, java.util.function.ToDoubleFunction<String> price) {
		double v = 0;
		java.util.Set<String> ids = new java.util.HashSet<>(before.keySet());
		ids.addAll(after.keySet());
		for (String id : ids) {
			if (!table.contains(id)) v += (after.getOrDefault(id, 0) - before.getOrDefault(id, 0)) * price.applyAsDouble(id);
		}
		return v;
	}

	private static void completed(long now) {
		if (uncharged > 0) charge();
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
		speed.quests.add(Math.max(1, speed.started), KEEP);
		speed.started = 0;
		if (b != null) countLoot(b, now);
		save();
		bossesSinceStored++;
		lastComplete = now;
		questStart = 0;
		bossSpawn = 0;
		DropTracker.onBossKilled();
		SessionEngine.addKills(Activity.SLAYER, 1);
		if (b == null) return;
		Session s = SessionEngine.session(Activity.SLAYER);
		RngMeters.Meter meter = RngMeters.slayer(b);
		s.averageLuck += RngMeters.value(meter, Prices::sell, magicFind(b));
		meter.items.values().forEach(i -> s.luckItems.add(i.id));
	}

	/** Seconds from one boss to the next. */
	public static double cycle(String boss) {
		Speed s = speed(boss);
		if (s.cycle.size() > 0) return s.cycle.typical();
		return s.kill.size() > 0 ? s.spawn.typical() + s.kill.typical() : 0;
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
		return Math.max(1, SlayerData.xp(b.boss(), b.tier()) * bests.xp);
	}

	public static double magicFind(SlayerData.Boss b) {
		return Config.get().slayer.countMagicFind ? DropTracker.magicFindMultiplier(b.boss()) : 1;
	}

	/** Average coins of the boss drops per boss with {@code meterItem} selected on the RNG meter. */
	public static double rareValue(SlayerData.Boss b, String meterItem) {
		return RngMeters.average(RngMeters.slayer(b), meterItem, Prices::sell, magicFind(b), meterXp(b));
	}

	/** Coins per boss from everything else, such as mob coins, measured for each boss on its own. */
	public static double otherLoot(SlayerData.Boss b) {
		return speed(b.label()).loot.mean();
	}

	/** What one quest costs you, with the discount you had last time. */
	public static double questCost(SlayerData.Boss b) {
		return SlayerData.cost(b.boss(), b.tier()) * bests.price;
	}

	/** 0.04 for 4% off. */
	public static double discount() {
		return 1 - bests.price;
	}

	/** Quests you pay for every boss you kill. */
	public static double questsPerBoss(SlayerData.Boss b) {
		return Math.max(1, speed(b.label()).quests.mean());
	}

	public static double costPerBoss(SlayerData.Boss b) {
		return questCost(b) * questsPerBoss(b);
	}

	public static double profitPerBoss(SlayerData.Boss b) {
		return profitPerBoss(b, RngMeters.slayer(b).selected);
	}

	public static double profitPerBoss(SlayerData.Boss b, String meterItem) {
		return rareValue(b, meterItem) + otherLoot(b) - costPerBoss(b);
	}
}
