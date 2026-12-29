package dev.skymochi.drops;

import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.core.Chat;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.hud.AlertHud;
import dev.skymochi.rng.RngMeters;
import dev.skymochi.session.Activity;
import dev.skymochi.session.SessionEngine;
import dev.skymochi.slayer.SlayerTracker;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.FabricLoader;

/** Counts bosses since each rare drop and says how unlucky that is. */
public final class DropTracker {
	static final Pattern BOSS_LINE = Pattern.compile(
		"(Revenant Horror|Tarantula Broodfather|Sven Packmaster|Voidgloom Seraph|Inferno Demonlord|Riftstalker Bloodfiend) (IV|V|I{1,3})\\b");
	static final Pattern DROP = Pattern.compile("^[A-Z!\\s]*DROP!\\s+\\(?(?:\\d+x\\s+)?(.+?)\\)?(?:\\s+\\(\\+([\\d,]+)%?\\s*\\S*\\s*Magic Find\\))?$");
	private static final int HISTORY = 50;

	public static final class Counter {
		public int kills;
		/** Sum of log(1 - chance) over those kills, so the odds stay right when Magic Find changes along the way. */
		public double logMiss;
		public int dropped;
		public List<Integer> history = new ArrayList<>();
		public long lastDrop;
		public boolean alerted;
	}

	public static final class Data {
		/** 1 since the drop chances of late 2026. */
		public int odds = 0;
		public Map<String, Counter> counters = new HashMap<>();
		public String boss;
		public int tier;
		public int totalKills;
		public Map<String, Integer> magicFindBonus = new HashMap<>();
	}

	private static Data data = fresh();
	private static long lastSeen;

	private DropTracker() {
	}

	private static Data fresh() {
		Data d = new Data();
		d.odds = 1;
		return d;
	}

	public static Data data() {
		return data;
	}

	public static Counter counter(String id) {
		return data.counters.computeIfAbsent(id, k -> new Counter());
	}

	public static SlayerData.Boss currentBoss() {
		return data.boss == null ? null : SlayerData.find(data.boss, data.tier);
	}

	/** Whether a quest was on the sidebar in the last three minutes. */
	public static boolean recentlySlaying() {
		return currentBoss() != null && System.currentTimeMillis() - lastSeen < 180_000;
	}

	/** Your Magic Find at this moment. Automatic mode adds what your last drop had on top of the tab list, such as a bestiary bonus. */
	public static int magicFind() {
		Config c = Config.get();
		double tab = Sky.stat("Magic Find", -1);
		return c.autoMagicFind && tab >= 0 ? (int) Math.round(tab) + magicFindBonus() : c.magicFind;
	}

	/** Magic Find that only counts for this boss and is not in the tab list. */
	public static int magicFindBonus() {
		return magicFindBonus(data.boss);
	}

	private static int magicFindBonus(String boss) {
		return boss == null ? 0 : data.magicFindBonus.getOrDefault(boss, 0);
	}

	private static void readMagicFind(int shown) {
		Config c = Config.get();
		if (!c.autoMagicFind) return;
		c.magicFind = shown;
		double tab = Sky.stat("Magic Find", -1);
		if (tab >= 0 && data.boss != null) data.magicFindBonus.put(data.boss, Math.max(0, shown - (int) Math.round(tab)));
	}

	public static double magicFindMultiplier() {
		return 1.0 + magicFind() / 100.0;
	}

	/** The same against another boss, which can have a bonus of its own. */
	public static double magicFindMultiplier(String boss) {
		Config c = Config.get();
		double tab = Sky.stat("Magic Find", -1);
		return c.autoMagicFind && tab >= 0 ? 1.0 + (tab + magicFindBonus(boss)) / 100.0 : magicFindMultiplier();
	}

	/** Chance per boss with Magic Find, and with the RNG meter when that drop is selected on it. */
	public static double chance(SlayerData.Drop d) {
		double base = d.chance();
		SlayerData.Boss b = currentBoss();
		if (b != null) {
			RngMeters.Meter m = RngMeters.slayer(b);
			RngMeters.Item i = m.items.get(d.name());
			if (i != null) base = RngMeters.boosted(i, m, d.name());
		}
		double luck = SlayerData.withMagicFind(b == null ? "" : b.boss(), d.chance(), magicFindMultiplier()) / d.chance();
		return Math.min(0.999, base * luck);
	}

	/** Chance that an average player would have had it by now. */
	public static double chanceByNow(Counter c) {
		return 1.0 - Math.exp(c.logMiss);
	}

	/** Average kills between drops, from your own history. 0 when there is none. */
	public static double averageKills(Counter c) {
		return c.history.stream().mapToInt(Integer::intValue).average().orElse(0);
	}

	/** Reads the current boss off the sidebar. */
	public static void tick() {
		for (String line : Sky.sidebar()) {
			Matcher m = BOSS_LINE.matcher(line);
			if (!m.find()) continue;
			lastSeen = System.currentTimeMillis();
			int tier = Txt.fromRoman(m.group(2));
			if (!m.group(1).equals(data.boss) || tier != data.tier) {
				data.boss = m.group(1);
				data.tier = tier;
				save();
			}
			return;
		}
	}

	public static void onChat(String text) {
		if (!text.contains("DROP!")) return;
		Matcher m = DROP.matcher(text);
		if (!m.find()) return;
		if (m.group(2) != null) readMagicFind((int) Txt.num(m.group(2)));
		onDrop(m.group(1).trim());
	}

	public static void onBossKilled() {
		SlayerData.Boss boss = currentBoss();
		if (boss == null) return;
		data.totalKills++;
		Set<String> tracked = Config.get().trackedDropsOrDefault();
		for (SlayerData.Drop d : boss.drops()) {
			if (!tracked.contains(d.id())) continue;
			Counter c = counter(d.id());
			c.kills++;
			c.logMiss += Math.log(1.0 - chance(d));
			if (Config.get().overdueAlert && !c.alerted && chanceByNow(c) * 100 >= Config.get().overdueAlertPercent) {
				c.alerted = true;
				AlertHud.warn("Overdue: " + d.name(), c.kills + " bosses without one, " + Txt.percent(chanceByNow(c)) + " would have had it");
			}
		}
		save();
	}

	private static void onDrop(String itemText) {
		String lower = itemText.toLowerCase(Locale.ROOT);
		SlayerData.Boss boss = currentBoss();
		SlayerData.Drop best = boss != null ? bestMatch(lower, boss.drops()) : null;
		if (best == null) {
			List<SlayerData.Drop> all = new ArrayList<>();
			for (SlayerData.Boss b : SlayerData.bosses()) all.addAll(b.drops());
			best = bestMatch(lower, all);
		}
		if (best == null) {
			SessionEngine.addDrop(SessionEngine.activity(), itemText, Prices.sell(dev.skymochi.core.ItemNames.id(itemText)), -1);
			return;
		}
		Counter c = counter(best.id());
		SessionEngine.addDrop(Activity.SLAYER, best.name(), Prices.sell(best.priceId()) * best.count(), c.kills);
		if (c.kills > 0) {
			Chat.say(best.name() + " took " + Txt.commas(c.kills) + (c.kills == 1 ? " boss (" : " bosses (") + luck(chanceByNow(c)) + ").");
		}
		c.history.add(c.kills);
		if (c.history.size() > HISTORY) c.history.removeFirst();
		c.dropped++;
		c.lastDrop = System.currentTimeMillis();
		c.kills = 0;
		c.logMiss = 0;
		c.alerted = false;
		save();
	}

	public static String luck(double byNow) {
		if (byNow < 0.2) return "very lucky";
		if (byNow < 0.45) return "lucky";
		if (byNow < 0.7) return "about average";
		if (byNow < 0.9) return "unlucky";
		return "very unlucky";
	}

	static SlayerData.Drop bestMatch(String lowerText, List<SlayerData.Drop> drops) {
		SlayerData.Drop best = null;
		for (SlayerData.Drop d : drops) {
			if (lowerText.contains(d.name().toLowerCase(Locale.ROOT)) && (best == null || d.name().length() > best.name().length())) best = d;
		}
		return best;
	}

	public record Line(SlayerData.Drop drop, Counter counter, int expected, double byNow, double value, double hours) {
		public boolean overdue() {
			return counter.kills > expected;
		}
	}

	/** Tracked drops of the current boss in the order chosen in the settings. */
	public static List<Line> lines(int max) {
		List<Line> out = new ArrayList<>();
		SlayerData.Boss boss = currentBoss();
		if (boss == null) return out;
		Set<String> tracked = Config.get().trackedDropsOrDefault();
		double perHour = SlayerTracker.bossesPerHour();
		for (SlayerData.Drop d : boss.drops()) {
			if (!tracked.contains(d.id())) continue;
			Counter c = data.counters.getOrDefault(d.id(), new Counter());
			double p = chance(d);
			int expected = (int) Math.round(1 / p);
			out.add(new Line(d, c, expected, chanceByNow(c), Prices.sell(d.priceId()) * d.count(), perHour > 0 ? expected / perHour : 0));
		}
		out.sort(Config.get().trackerSort == 1 ? Comparator.comparingDouble(Line::byNow).reversed().thenComparingDouble(l -> l.drop.chance())
			: Comparator.comparingDouble(l -> l.drop.chance()));
		return out.size() > max ? new ArrayList<>(out.subList(0, max)) : out;
	}

	public static void reset(String id) {
		data.counters.remove(id);
		save();
	}

	public static void load() {
		Data d = Config.readData("drops.json", Data.class);
		if (d == null && !Files.exists(Config.dir().resolve("drops.json"))) d = readOld();
		if (d == null) return;
		if (d.counters == null) d.counters = new HashMap<>();
		if (d.magicFindBonus == null) d.magicFindBonus = new HashMap<>();
		d.counters.values().removeIf(c -> c == null);
		d.counters.values().forEach(c -> {
			if (c.history == null) c.history = new ArrayList<>();
		});
		data = d;
		if (data.odds < 1) newOdds();
	}

	/** Counts the kills so far again with the chances the game has now. */
	private static void newOdds() {
		double luck = 1.0 + Config.get().magicFind / 100.0;
		for (String boss : SlayerData.bossNames()) {
			Map<String, SlayerData.Drop> drops = SlayerData.dropsFor(boss);
			SlayerData.Boss now = boss.equals(data.boss) ? currentBoss() : null;
			if (now != null) now.drops().forEach(d -> drops.put(d.id(), d));
			drops.forEach((id, d) -> {
				Counter c = data.counters.get(id);
				if (c != null) c.logMiss = c.kills * Math.log(1 - Math.min(0.999, SlayerData.withMagicFind(boss, d.chance(), luck)));
			});
		}
		data.odds = 1;
		save();
	}

	/** Kill counts from Loadout Swapper carry over. */
	private static Data readOld() {
		Path old = FabricLoader.getInstance().getConfigDir().resolve("loadoutswapper_drops.json");
		if (!Files.exists(old)) return null;
		try (Reader r = Files.newBufferedReader(old)) {
			return Config.GSON.fromJson(r, Data.class);
		} catch (Exception e) {
			Skymochi.LOGGER.warn("Could not import {}", old, e);
			return null;
		}
	}

	public static void save() {
		Config.write(Config.dir().resolve("drops.json"), data);
	}
}
