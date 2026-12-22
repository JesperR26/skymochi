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
	private static final long BREAK_MS = 20 * 60_000;

	private static class Data {
		Map<String, Double> best = new HashMap<>();
		String floor = "";
	}

	private static Data data = new Data();
	private static final Averages RUN = new Averages();
	private static final Averages CYCLE = new Averages();
	private static String timingFor = "";
	private static long runStart;
	private static long lastEnd;
	private static List<ChestValue.Chest> shown = List.of();
	private static ChestValue.Chest open;
	private static String lastClaim = "";
	private static long lastClaimAt;

	private DungeonTracker() {
	}

	public static void load() {
		Data d = Config.readData("dungeons.json", Data.class);
		if (d != null && d.best != null && d.floor != null) data = d;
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
			RUN.clear();
			CYCLE.clear();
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
		Matcher m = END.matcher(text);
		if (!m.matches()) return;
		if (m.group(3) != null) data.floor = (m.group(1) == null ? "F" : "M") + Txt.fromRoman(m.group(3));
		if (!data.floor.equals(timingFor)) tick();
		if (runStart > 0) {
			double s = (now - runStart) / 1000.0;
			RUN.add(s, 20);
			if (s < data.best.getOrDefault(data.floor, Double.MAX_VALUE)) data.best.put(data.floor, s);
		}
		if (lastEnd > 0 && now - lastEnd < BREAK_MS) CYCLE.add((now - lastEnd) / 1000.0, 20);
		lastEnd = now;
		runStart = 0;
		SessionEngine.addKills(Activity.DUNGEON, 1);
		Session s = SessionEngine.session(Activity.DUNGEON);
		RngMeters.Meter meter = RngMeters.get("Catacombs " + data.floor);
		if (meter != null) {
			s.averageLuck += RngMeters.value(meter, Prices::sell, 1);
			meter.items.values().forEach(i -> s.luckItems.add(i.id));
		}
		save();
	}

	public static double runSeconds() {
		return RUN.mean();
	}

	public static double currentRun() {
		return runStart > 0 ? (System.currentTimeMillis() - runStart) / 1000.0 : 0;
	}

	/** Seconds from the end of one run to the end of the next, falling back to the run itself. */
	public static double cycle() {
		return CYCLE.size() > 0 ? CYCLE.mean() : RUN.mean();
	}

	public static double runsPerHour() {
		double c = cycle();
		return c <= 0 ? 0 : 3600 / c;
	}

	/** Average coins per run of the drops on the scanned RNG meter, minus chest and key costs. */
	public static double profitPerRun(String floor) {
		Config.Dungeons c = Config.get().dungeons;
		double v = RngMeters.value("Catacombs " + floor, 1);
		return v - c.chestCost - (c.key ? Prices.get("DUNGEON_CHEST_KEY") : 0) - (c.kismet ? Prices.get("KISMET_FEATHER") : 0);
	}

	// ---- chests ----

	public static List<ChestValue.Chest> shown() {
		return shown;
	}

	public static void onMenu(Menus.View v) {
		shown = List.of();
		open = null;
		if (!Config.get().dungeons.chestProfit) return;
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
		if (open == null || open.opened || !slotName.contains("Open Reward Chest")) return;
		String key = open.name + Math.round(open.loot());
		long now = System.currentTimeMillis();
		// Clicking twice before the menu closes must not pay out twice.
		if (key.equals(lastClaim) && now - lastClaimAt < 5000) return;
		lastClaim = key;
		lastClaimAt = now;
		claim(open);
	}

	static void claim(ChestValue.Chest c) {
		Activity a = c.name.startsWith("Free") || c.name.startsWith("Paid") ? Activity.KUUDRA : Activity.DUNGEON;
		Session s = SessionEngine.session(a);
		for (ChestValue.Item i : c.items) {
			if (i.id().isEmpty() || i.id().startsWith("ESSENCE_") && !Config.get().dungeons.includeEssence) continue;
			s.addItem(i.id(), i.count());
			if (i.value() >= 1_000_000) SessionEngine.addDrop(a, i.name(), i.value(), -1);
		}
		s.costs += c.coins + c.extraCost;
		if (a == Activity.KUUDRA && c.name.startsWith("Paid")) s.kills++;
		SessionEngine.touch();
		c.opened = true;
	}
}
