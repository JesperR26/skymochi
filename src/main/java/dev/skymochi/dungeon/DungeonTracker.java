package dev.skymochi.dungeon;

import dev.skymochi.config.Config;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Items;
import dev.skymochi.core.Menus;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.rng.RngMeters;
import dev.skymochi.session.Activity;
import dev.skymochi.session.Session;
import dev.skymochi.session.SessionEngine;
import dev.skymochi.slayer.Averages;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Run times, reward chests and coins per run and per hour for the Catacombs. */
public final class DungeonTracker {
	private static final Pattern PLACE = Pattern.compile("The Catacombs \\(([FM][1-7]|E)\\)");
	private static final Pattern END = Pattern.compile("^(Master Mode )?The Catacombs - (Entrance|Floor ([IV]+))$");
	private static final Pattern CHEST = Pattern.compile("^(Wood|Gold|Diamond|Emerald|Obsidian|Bedrock|Free|Paid)( Chest)?$");
	private static final Pattern RUN_MENU = Pattern.compile("^(?:Master )?(?:Mode )?(?:The )?Catacombs - Flo.*|^Kuudra - .*");
	private static final Pattern SLOT_CHEST = Pattern.compile("^(Wood|Gold|Diamond|Emerald|Obsidian|Bedrock|Free|Paid)(?: Chest)?$");
	private static final Pattern SCORE = Pattern.compile("^Team Score: (\\d+) \\((S\\+?)\\)");
	private static final int KEEP = 20;
	private static final long BREAK_MS = 20 * 60_000;

	/** Timings per floor, kept between restarts so the profit per hour is there right away. */
	private static class Speed {
		Averages run = new Averages();
		Averages cycle = new Averages();
	}

	private static class Data {
		Map<String, Double> best = new HashMap<>();
		Map<String, Speed> speed = new HashMap<>();
		String floor = "";
	}

	private static Data data = new Data();
	private static String timingFor = "";
	private static long runStart;
	private static long lastEnd;
	private static List<ChestValue.Chest> shown = List.of();
	private static ChestValue.Chest open;
	private static String lastClaim = "";
	private static long lastClaimAt;
	private static boolean rerolled;
	private static long rerollClickAt;

	private DungeonTracker() {
	}

	public static void load() {
		Data d = Config.readData("dungeons.json", Data.class);
		if (d == null || d.best == null || d.floor == null) return;
		if (d.speed == null) d.speed = new HashMap<>();
		d.speed.values().removeIf(s -> s == null || s.run == null || s.cycle == null);
		data = d;
	}

	private static void save() {
		Config.write(Config.dir().resolve("dungeons.json"), data);
	}

	/** The last floor entered, such as "M7". */
	public static String floor() {
		return data.floor;
	}

	public static Map<String, Double> bests() {
		return data.best;
	}

	public static void tick() {
		Matcher m = PLACE.matcher(Sky.location());
		if (m.find() && !m.group(1).equals(data.floor)) {
			data.floor = m.group(1);
			save();
		}
		if (!data.floor.equals(timingFor)) {
			timingFor = data.floor;
			lastEnd = 0;
		}
		if (SessionEngine.activity() != Activity.DUNGEON) runStart = 0;
		if (Menus.current() == null) {
			shown = List.of();
			open = null;
		}
	}

	public static void onChat(String text) {
		long now = System.currentTimeMillis();
		if (text.equals("Starting in 1 second.") || text.startsWith("[NPC] Mort: Here, I found this map")) {
			if (runStart == 0 || now - runStart > 10_000) runStart = now;
			return;
		}
		Matcher score = SCORE.matcher(text);
		if (score.find()) {
			// An S run fills the meter by 70% of its score, anything lower by nothing.
			RngMeters.addScore(data.floor, Txt.num(score.group(1)) * (score.group(2).equals("S+") ? 1 : 0.7));
			return;
		}
		Matcher m = END.matcher(text);
		if (!m.matches()) return;
		if (m.group(3) != null) data.floor = (m.group(1) == null ? "F" : "M") + Txt.fromRoman(m.group(3));
		if (!data.floor.equals(timingFor)) tick();
		if (runStart > 0) {
			double s = (now - runStart) / 1000.0;
			speed(data.floor).run.add(s, KEEP);
			if (s < data.best.getOrDefault(data.floor, Double.MAX_VALUE)) data.best.put(data.floor, s);
		}
		if (lastEnd > 0 && now - lastEnd < BREAK_MS) speed(data.floor).cycle.add((now - lastEnd) / 1000.0, KEEP);
		lastEnd = now;
		runStart = 0;
		SessionEngine.addKills(Activity.DUNGEON, 1);
		Session s = SessionEngine.session(Activity.DUNGEON);
		RngMeters.Meter meter = RngMeters.dungeon(data.floor);
		s.averageLuck += RngMeters.value(meter, Prices::sell, 1);
		meter.items.values().forEach(i -> s.luckItems.add(i.id));
		save();
	}

	private static Speed speed(String floor) {
		return data.speed.computeIfAbsent(floor, k -> new Speed());
	}

	public static double runSeconds(String floor) {
		return speed(floor).run.mean();
	}

	public static double runSeconds() {
		return runSeconds(data.floor);
	}

	public static double currentRun() {
		return runStart > 0 ? (System.currentTimeMillis() - runStart) / 1000.0 : 0;
	}

	/** Seconds from the end of one run to the end of the next, falling back to the run itself. */
	public static double cycle(String floor) {
		Speed s = speed(floor);
		return s.cycle.size() > 0 ? s.cycle.typical() : s.run.typical();
	}

	public static double runsPerHour(String floor) {
		double c = cycle(floor);
		return c <= 0 ? 0 : 3600 / c;
	}

	public static double runsPerHour() {
		return runsPerHour(data.floor);
	}

	/** Coins per run spent on chest keys and Kismet Feathers this session. */
	public static double extrasPerRun() {
		Session s = SessionEngine.session(Activity.DUNGEON);
		return s.kills == 0 ? 0 : (s.keys * Prices.get("DUNGEON_CHEST_KEY") + s.kismets * Prices.get("KISMET_FEATHER")) / s.kills;
	}

	/** Average coins per S+ run with {@code meterItem} selected, after chest costs, keys and Kismets. */
	public static double profitPerRun(String floor, String meterItem) {
		return RngMeters.average(RngMeters.dungeon(floor), meterItem, Prices::sell, 1, DungeonDrops.S_PLUS) - extrasPerRun();
	}

	public static double profitPerRun(String floor) {
		return profitPerRun(floor, RngMeters.dungeon(floor).selected);
	}

	// ---- chests ----

	public static List<ChestValue.Chest> shown() {
		return Config.get().dungeons.chestProfit ? shown : List.of();
	}

	public static void onMenu(Menus.View v) {
		shown = List.of();
		open = null;
		rerolled = false;
		boolean essence = Config.get().dungeons.includeEssence;
		if (RUN_MENU.matcher(v.title()).matches()) {
			List<ChestValue.Chest> out = new ArrayList<>();
			for (Menus.Entry e : v.items()) {
				if (!SLOT_CHEST.matcher(Txt.clean(e.name())).matches()) continue;
				ChestValue.Chest c = ChestValue.fromLore(e.name(), e.lore(), DungeonTracker::itemId, Prices::sell, essence);
				if (!c.items.isEmpty()) out.add(c);
			}
			out.sort((a, b) -> Double.compare(b.profit(), a.profit()));
			shown = out;
		} else if (CHEST.matcher(v.title()).matches()) {
			ChestValue.Chest c = new ChestValue.Chest();
			c.name = v.title();
			for (Menus.Entry e : v.items()) {
				String n = Txt.clean(e.name());
				if (n.contains("Reroll")) rerolled = e.lore().stream().anyMatch(l -> Txt.clean(l).contains("already rerolled"));
				if (n.isEmpty() || n.equals("Close") || n.contains("Reroll") || n.equals("Go Back")) continue;
				if (n.contains("Open Reward Chest")) {
					ChestValue.applyCost(c, e.lore(), DungeonTracker::itemId, Prices::sell);
					continue;
				}
				if (n.equals("Enchanted Book")) n = "Enchanted Book (" + (e.lore().isEmpty() ? "" : Txt.clean(e.lore().get(0))) + ")";
				ChestValue.Item i = ChestValue.item(n, DungeonTracker::itemId, Prices::sell, essence);
				if (i.id().isEmpty()) {
					String id = Items.priceId(e.stack());
					if (id.isEmpty()) continue;
					i = new ChestValue.Item(n, id, e.stack().getCount(), Prices.sell(id) * e.stack().getCount());
				}
				c.items.add(i);
			}
			if (!c.items.isEmpty()) {
				open = c;
				shown = List.of(c);
			}
			if (rerolled && rerollClickAt > 0 && System.currentTimeMillis() - rerollClickAt < 10_000) {
				rerollClickAt = 0;
				kismet(activity(c));
			}
		}
	}

	private static String itemId(String name) {
		String n = name.replace("✪", "").trim();
		String id = ItemNames.id(n);
		if (!id.isEmpty()) return id;
		return switch (n) {
			case "[Lvl 1] Spirit" -> "LVL_1_EPIC_SPIRIT";
			case "Dungeon Chest Key" -> "DUNGEON_CHEST_KEY";
			default -> "";
		};
	}

	/** Called when a slot is clicked, before the server answers. */
	public static void onClick(String slotName) {
		if (open != null && slotName.contains("Reroll Chest") && !rerolled) rerollClickAt = System.currentTimeMillis();
		if (open == null || open.opened || !slotName.contains("Open Reward Chest")) return;
		String key = open.name + Math.round(open.loot());
		long now = System.currentTimeMillis();
		// Clicking twice before the menu closes must not pay out twice.
		if (key.equals(lastClaim) && now - lastClaimAt < 5000) return;
		lastClaim = key;
		lastClaimAt = now;
		claim(open);
	}

	private static Activity activity(ChestValue.Chest c) {
		return c.name.startsWith("Free") || c.name.startsWith("Paid") ? Activity.KUUDRA : Activity.DUNGEON;
	}

	/** A reroll went through, which costs one Kismet Feather. */
	private static void kismet(Activity a) {
		Session s = SessionEngine.session(a);
		s.kismets++;
		s.costs += Prices.get("KISMET_FEATHER");
		SessionEngine.touch();
	}

	static void claim(ChestValue.Chest c) {
		Activity a = activity(c);
		Session s = SessionEngine.session(a);
		for (ChestValue.Item i : c.items) {
			if (i.id().isEmpty() || i.id().startsWith("ESSENCE_") && !Config.get().dungeons.includeEssence) continue;
			s.addItem(i.id(), i.count());
			if (a == Activity.DUNGEON) RngMeters.dropped(RngMeters.dungeonKey(data.floor), i.id());
			if (i.value() >= 1_000_000) SessionEngine.addDrop(a, i.name(), i.value(), -1);
		}
		s.costs += c.coins + c.extraCost;
		s.keys += c.keys;
		if (a == Activity.KUUDRA && c.name.startsWith("Paid")) s.kills++;
		SessionEngine.touch();
		c.opened = true;
	}
}
