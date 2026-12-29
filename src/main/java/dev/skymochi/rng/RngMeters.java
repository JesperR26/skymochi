package dev.skymochi.rng;

import dev.skymochi.config.Config;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Items;
import dev.skymochi.core.Menus;
import dev.skymochi.core.Txt;
import dev.skymochi.drops.SlayerData;
import dev.skymochi.dungeon.DungeonDrops;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remembers the odds shown in the RNG meter menus, page by page, and turns them into coins per run. */
public final class RngMeters {
	private static final Pattern TITLE = Pattern.compile("^(?:\\((\\d+)/(\\d+)\\) )?(.*?) ?RNG Meter$");
	private static final Pattern PAGE = Pattern.compile("(?:Page |\\()(\\d+)\\s*(?:/|of)\\s*(\\d+)");
	private static final Pattern PERCENT = Pattern.compile("([\\d,]*\\.?\\d+)%");
	private static final Pattern ONE_IN = Pattern.compile("1(?: in |/)([\\d,.]+[kKmM]?)");
	private static final Pattern PROGRESS = Pattern.compile("([\\d,.]+[kKmM]?)/([\\d,.]+[kKmM]?)");
	/** The selected item has its progress behind a bar, on a line without a name. */
	private static final Pattern BAR = Pattern.compile("[\\s-]*[\\d,.]+[kKmM]?/[\\d,.]+[kKmM]?\\s*");
	private static final Pattern FLOOR = Pattern.compile("\\(([FM][1-7])\\)|(?:^| )([FM][1-7])(?:$| )");
	private static final Pattern PLACE = Pattern.compile("Floor ([IV]+)\\b");
	private static final Pattern SET = Pattern.compile("^You set your (.+?) RNG Meter to drop (.+?)!$");
	private static final Pattern STORED = Pattern.compile("RNG Meter - ([\\d,]+) Stored XP");

	public static class Item {
		public String id = "";
		/** Chance per run without the meter, 0 to 1. */
		public double odds;
		/** Meter XP or score for a guaranteed drop. */
		public double required;
		/** Coins the drop adds to its chest. */
		public double cost;
		/** How many drop at once on average. */
		public double amount = 1;
		/** Whether Magic Find does nothing for it. */
		public transient boolean fixed;

		public double profit(ToDoubleFunction<String> price) {
			return Math.max(0, price.applyAsDouble(id) * amount - cost);
		}

		/** Chance per run without the meter, with Magic Find. */
		double chance(double multiplier) {
			return Math.min(1, fixed ? odds : odds * multiplier);
		}
	}

	/**
	 * One item you could select.
	 *
	 * @param extra coins that selecting it adds to every run in the long run
	 * @param runs runs per drop in the long run
	 * @param next runs until the next one, counted from how full the meter is now
	 */
	public record Choice(String name, Item item, double profit, double extra, double runs, double next) {
	}

	public static class Meter {
		public Map<String, Item> items = new LinkedHashMap<>();
		public String selected = "";
		public double stored;
		public TreeSet<Integer> pages = new TreeSet<>();
		public int pageCount = 1;
		public long scannedAt;

		public boolean complete() {
			return !items.isEmpty() && pages.size() >= pageCount;
		}
	}

	private static class Data {
		Map<String, Meter> meters = new LinkedHashMap<>();
	}

	/** One item as read from its tooltip. */
	public record Read(double odds, double required, double stored, boolean selected) {
	}

	private static Data data = new Data();
	private static String lastFloor = "";
	private static String open = "";

	private RngMeters() {
	}

	public static void load() {
		Data d = Config.readData("rng_meters.json", Data.class);
		if (d == null || d.meters == null) return;
		d.meters.values().removeIf(m -> m == null || m.items == null || m.pages == null || m.selected == null);
		data = d;
	}

	private static void save() {
		Config.write(Config.dir().resolve("rng_meters.json"), data);
	}

	public static Map<String, Meter> all() {
		return data.meters;
	}

	public static Meter get(String key) {
		return data.meters.get(key);
	}

	public static String dungeonKey(String floor) {
		return "Catacombs " + floor;
	}

	/** Every drop of a floor with the known odds, plus your selected item and progress. */
	public static Meter dungeon(String floor) {
		Meter m = new Meter();
		for (DungeonDrops.Drop d : DungeonDrops.of(floor)) {
			Item i = new Item();
			i.id = d.id();
			i.odds = d.odds();
			i.required = d.score();
			i.cost = d.cost();
			m.items.put(ItemNames.name(d.id()), i);
		}
		return withProgress(m, dungeonKey(floor));
	}

	/** The same for a slayer boss, where the odds depend on the tier. */
	public static Meter slayer(SlayerData.Boss b) {
		Meter m = new Meter();
		for (SlayerData.Drop d : b.drops()) {
			Item i = new Item();
			i.id = d.priceId();
			i.amount = d.count();
			i.odds = d.chance();
			i.fixed = SlayerData.withMagicFind(b.boss(), d.chance(), 2) <= d.chance();
			i.required = SlayerData.meterXp(b.boss(), d.id());
			m.items.put(d.name(), i);
		}
		Meter seen = withProgress(m, b.boss());
		// The menu lists the drops of every tier, but a lower tier does not give them all.
		for (SlayerData.Drop d : SlayerData.dropsFor(b.boss()).values()) {
			if (b.drops().stream().noneMatch(x -> x.id().equals(d.id()))) seen.items.entrySet().removeIf(e -> e.getKey().equals(d.name()) || e.getValue().id.equals(d.priceId()));
		}
		return seen;
	}

	private static Meter withProgress(Meter m, String key) {
		Meter seen = data.meters.get(key);
		if (seen == null) return m;
		m.stored = seen.stored;
		m.selected = seen.selected;
		// Drops newer than this version of the mod only exist in what the menu showed.
		seen.items.forEach((name, i) -> {
			String known = find(m, name, i.id);
			if (known == null) m.items.put(name, i);
			else if (m.items.get(known).required <= 0) m.items.get(known).required = i.required;
		});
		String known = find(m, seen.selected, "");
		if (known != null) m.selected = known;
		return m;
	}

	private static String find(Meter m, String name, String id) {
		if (m.items.containsKey(name)) return name;
		String wanted = ItemNames.id(name);
		for (Map.Entry<String, Item> e : m.items.entrySet()) {
			String own = e.getValue().id;
			if (!own.isEmpty() && (own.equals(id) || own.equals(wanted)) || e.getKey().equalsIgnoreCase(name)) return e.getKey();
		}
		return null;
	}

	/**
	 * Drops per run in the long run while an item stays selected. The chance climbs to three times the base as the meter fills, a full
	 * meter guarantees the drop, and the meter starts over after it.
	 */
	public static double selectedRate(double odds, double runsToFill) {
		return runsToFill <= 0 ? odds : 1 / runsUntil(odds, runsToFill, 0);
	}

	/** Average runs until the drop when the meter already holds {@code done} runs. */
	public static double runsUntil(double odds, double runsToFill, double done) {
		double runs = 0;
		double without = 1;
		for (double i = done; i < runsToFill && without > 1e-6; i++) {
			runs += without;
			without *= 1 - Math.min(1, odds * (1 + 2 * i / runsToFill));
		}
		return runs + without;
	}

	/** What each item would add per run when selected, best first. */
	public static List<Choice> choices(Meter m, ToDoubleFunction<String> price, double multiplier, double perRun) {
		List<Choice> out = new ArrayList<>();
		m.items.forEach((name, i) -> {
			if (i.required <= 0) return;
			double odds = i.chance(multiplier);
			double rate = selectedRate(odds, i.required / perRun);
			// The XP stays when you select something else, so it counts for every item.
			out.add(new Choice(name, i, i.profit(price), (rate - odds) * i.profit(price), 1 / rate, runsUntil(odds, i.required / perRun, m.stored / perRun)));
		});
		out.sort(java.util.Comparator.comparingDouble(Choice::extra).reversed());
		return out;
	}

	/** Average coins per run in the long run with {@code selected} on the meter. */
	public static double average(Meter m, String selected, ToDoubleFunction<String> price, double multiplier, double perRun) {
		double sum = 0;
		for (Map.Entry<String, Item> e : m.items.entrySet()) {
			Item i = e.getValue();
			double odds = i.chance(multiplier);
			if (e.getKey().equals(selected) && i.required > 0) odds = selectedRate(odds, i.required / perRun);
			sum += odds * i.profit(price);
		}
		return sum;
	}

	/** The meter whose menu is open, or nothing. */
	public static String open() {
		return Menus.current() == null ? "" : open;
	}

	/** Whether this item is on a meter that was seen in the game. */
	public static boolean has(String key, String id) {
		Meter m = data.meters.get(key);
		return m != null && m.items.values().stream().anyMatch(i -> i.id.equals(id));
	}

	/** Adds the score of a finished run to the item selected for that floor. */
	public static void addScore(String floor, double score) {
		addXp(dungeonKey(floor), score);
	}

	public static void addXp(String key, double xp) {
		Meter m = data.meters.get(key);
		if (m == null || m.selected.isEmpty()) return;
		m.stored += xp;
		save();
	}

	/** A drop that was selected empties its meter. */
	public static void dropped(String key, String id) {
		Meter m = data.meters.get(key);
		if (m == null || m.selected.isEmpty() || !ItemNames.id(m.selected).equals(id)) return;
		m.stored = 0;
		save();
	}

	/**
	 * Reads the odds off a tooltip. The menu crosses out the base chance and shows the boosted one next to it when an item is selected, so
	 * the smaller number on the line is the base chance.
	 */
	public static Read parse(List<String> lore) {
		double odds = 0;
		double required = 0;
		double stored = 0;
		boolean selected = false;
		for (String raw : lore) {
			String l = Txt.clean(raw);
			String low = l.toLowerCase(java.util.Locale.ROOT);
			if (low.contains("odds") || low.contains("chance")) {
				double min = Double.MAX_VALUE;
				Matcher m = PERCENT.matcher(l);
				while (m.find()) {
					double v = Txt.num(m.group(1)) / 100;
					if (v > 0) min = Math.min(min, v);
				}
				m = ONE_IN.matcher(l);
				while (m.find()) {
					double v = Txt.num(m.group(1));
					if (v >= 1) min = Math.min(min, 1 / v);
				}
				if (min != Double.MAX_VALUE && odds == 0) odds = Math.min(1, min);
			} else if (low.contains("xp") || low.contains("score") || BAR.matcher(l).matches()) {
				Matcher m = PROGRESS.matcher(l);
				if (m.find()) {
					stored = Txt.num(m.group(1));
					required = Txt.num(m.group(2));
				}
			}
			if (l.equals("SELECTED") || low.contains("currently selected") || low.contains("click to deselect")) selected = true;
		}
		return new Read(odds, required, stored, selected);
	}

	/** The chance right now, with the meter bonus: up to three times the base chance as the meter fills, certain when it is full. */
	public static double boosted(Item i, Meter m, String name) {
		if (!name.equals(m.selected) || i.required <= 0) return i.odds;
		if (m.stored >= i.required) return 1;
		return Math.min(1, i.odds * (1 + 2 * m.stored / i.required));
	}

	/** Average coins of the next run, with the meter as full as it is now. */
	public static double value(Meter m, ToDoubleFunction<String> price, double multiplier) {
		double sum = 0;
		for (Map.Entry<String, Item> e : m.items.entrySet()) sum += Math.min(1, boosted(e.getValue(), m, e.getKey()) * (e.getValue().fixed ? 1 : multiplier)) * e.getValue().profit(price);
		return sum;
	}

	static String floor(Menus.View v) {
		for (Menus.Entry e : v.items()) {
			if (!e.name().contains("RNG Meter") && !e.name().contains("Catacombs")) continue;
			List<String> all = new ArrayList<>(e.lore());
			all.add(0, e.name());
			for (String l : all) {
				Matcher m = FLOOR.matcher(l);
				if (m.find()) return m.group(1) != null ? m.group(1) : m.group(2);
			}
		}
		return "";
	}

	public static void onMenu(Menus.View v) {
		open = "";
		Matcher t = TITLE.matcher(v.title());
		if (!t.matches()) return;
		String name = t.group(3).trim();
		if (name.isEmpty() || name.equals("Slayer")) return;
		if (name.equals("Catacombs")) floors(v);
		// The floor list itself has no drops on it, but clicking a floor opens a menu with the same title.
		String key = name;
		if (name.startsWith("Catacombs") || name.matches("[FM][1-7].*|.*\\([FM][1-7]\\).*")) {
			Matcher f = FLOOR.matcher(name);
			String floor = f.find() ? f.group(1) != null ? f.group(1) : f.group(2) : floor(v);
			if (floor.isEmpty()) floor = lastFloor;
			if (floor.isEmpty()) return;
			lastFloor = floor;
			key = "Catacombs " + floor;
		}
		Map<String, Item> found = new LinkedHashMap<>();
		String selected = "";
		double stored = -1;
		for (Menus.Entry e : v.items()) {
			Read r = parse(e.lore());
			if (r.odds <= 0) continue;
			String itemName = itemName(e);
			Item i = new Item();
			i.odds = r.odds;
			i.required = r.required;
			i.id = priceId(e, itemName);
			found.put(itemName, i);
			if (r.selected) selected = itemName;
			if (r.required > 0) stored = Math.max(stored, r.stored);
		}
		if (found.isEmpty()) return;
		open = key;
		int page = 1;
		int pages = 1;
		if (t.group(1) != null) {
			page = Integer.parseInt(t.group(1));
			pages = Integer.parseInt(t.group(2));
		} else {
			boolean next = false;
			for (Menus.Entry e : v.items()) {
				if (e.name().contains("Next Page")) next = true;
				if (!e.name().contains("Page")) continue;
				for (String l : e.lore()) {
					Matcher m = PAGE.matcher(l);
					if (m.find()) {
						int n = Integer.parseInt(m.group(1));
						// The arrows name the page they lead to.
						page = e.name().contains("Next") ? n - 1 : e.name().contains("Previous") ? n + 1 : n;
						pages = Integer.parseInt(m.group(2));
					}
				}
			}
			if (pages == 1 && next) pages = page + 1;
		}
		Meter m = data.meters.computeIfAbsent(key, k -> new Meter());
		// A new pass over the pages replaces the old numbers instead of mixing patches together.
		if (m.complete() && System.currentTimeMillis() - m.scannedAt > 10 * 60_000) {
			m.items.clear();
			m.pages.clear();
		}
		m.pageCount = Math.max(pages, m.pages.isEmpty() ? 1 : m.pageCount);
		m.pages.add(page);
		m.items.putAll(found);
		if (!selected.isEmpty()) m.selected = selected;
		if (stored >= 0) m.stored = stored;
		m.scannedAt = System.currentTimeMillis();
		save();
	}

	/** The floor overview names the selected drop of every floor. */
	private static void floors(Menus.View v) {
		for (Menus.Entry e : v.items()) {
			String floor = "";
			String selected = "";
			double stored = 0;
			List<String> lines = new ArrayList<>(e.lore().stream().map(Txt::clean).toList());
			lines.add(0, Txt.clean(e.name()));
			for (int i = 0; i < lines.size(); i++) {
				String l = lines.get(i);
				Matcher f = PLACE.matcher(l);
				if (f.find()) floor = (lines.stream().anyMatch(x -> x.contains("Master")) ? "M" : "F") + Txt.fromRoman(f.group(1));
				if (l.startsWith("Selected Drop") && i + 1 < lines.size()) selected = l.length() > 15 ? l.substring(14).trim() : lines.get(i + 1);
				Matcher p = PROGRESS.matcher(l);
				if (p.find()) stored = Txt.num(p.group(1));
			}
			if (floor.isEmpty() || selected.isEmpty()) continue;
			Meter m = data.meters.computeIfAbsent(dungeonKey(floor), k -> new Meter());
			m.selected = selected;
			m.stored = stored;
			save();
		}
	}

	private static String itemName(Menus.Entry e) {
		String n = Txt.clean(e.name());
		if (!n.equals("Enchanted Book") || e.lore().isEmpty()) return n;
		for (String l : e.lore()) {
			String c = Txt.clean(l);
			if (!c.isEmpty()) return "Enchanted Book (" + c + ")";
		}
		return n;
	}

	private static String priceId(Menus.Entry e, String name) {
		String id = ItemNames.id(name);
		if (!id.isEmpty()) return id;
		id = Items.priceId(e.stack());
		return id.equals("ENCHANTED_BOOK") ? "" : id;
	}

	/** Chat when an item is selected, and after each slayer boss: "RNG Meter - 12,000 Stored XP". Returns that XP, or -1. */
	public static double onChat(String text, String slayerBoss) {
		Matcher set = SET.matcher(text);
		if (set.matches()) {
			Matcher f = FLOOR.matcher(set.group(1));
			String key = set.group(1).trim();
			if (f.find()) {
				key = dungeonKey(f.group(1) != null ? f.group(1) : f.group(2));
			} else if (key.startsWith("Catacombs")) {
				if (lastFloor.isEmpty()) return -1;
				key = dungeonKey(lastFloor);
			}
			data.meters.computeIfAbsent(key, k -> new Meter()).selected = set.group(2).trim();
			save();
			return -1;
		}
		Matcher m = STORED.matcher(text);
		if (!m.find() || slayerBoss == null) return -1;
		double stored = Txt.num(m.group(1));
		data.meters.computeIfAbsent(slayerBoss, k -> new Meter()).stored = stored;
		save();
		return stored;
	}
}
