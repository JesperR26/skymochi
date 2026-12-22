package dev.skymochi.rng;

import dev.skymochi.config.Config;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Items;
import dev.skymochi.core.Menus;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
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
	private static final Pattern FLOOR = Pattern.compile("\\(([FM][1-7])\\)|(?:^| )([FM][1-7])(?:$| )");
	private static final Pattern STORED = Pattern.compile("RNG Meter - ([\\d,]+) Stored XP");

	public static class Item {
		public String id = "";
		/** Chance per run without the meter, 0 to 1. */
		public double odds;
		/** Meter XP or score for a guaranteed drop. */
		public double required;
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

	private RngMeters() {
	}

	public static void load() {
		Data d = Config.readData("rng_meters.json", Data.class);
		if (d == null || d.meters == null) return;
		d.meters.values().removeIf(m -> m == null || m.items == null || m.pages == null);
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

	public static void put(String key, Meter m) {
		data.meters.put(key, m);
	}

	public static void forget(String key) {
		data.meters.remove(key);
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
			} else if (low.contains("xp") || low.contains("score")) {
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

	/** The chance right now, with the meter bonus: up to three times the base chance as the meter fills. */
	public static double boosted(Item i, Meter m, String name) {
		if (!name.equals(m.selected) || i.required <= 0) return i.odds;
		return Math.min(1, i.odds * (1 + 2 * Math.min(1, m.stored / i.required)));
	}

	/** Average coins per run from the drops on this meter. */
	public static double value(Meter m, ToDoubleFunction<String> price, double multiplier) {
		double sum = 0;
		for (Map.Entry<String, Item> e : m.items.entrySet()) sum += Math.min(1, boosted(e.getValue(), m, e.getKey()) * multiplier) * price.applyAsDouble(e.getValue().id);
		return sum;
	}

	public static double value(String key, double multiplier) {
		Meter m = get(key);
		return m == null ? 0 : value(m, Prices::sell, multiplier);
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
		Matcher t = TITLE.matcher(v.title());
		if (!t.matches()) return;
		String name = t.group(3).trim();
		if (name.isEmpty() || name.equals("Slayer")) return;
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

	/** Chat after each slayer boss: "RNG Meter - 12,000 Stored XP". */
	public static void onChat(String text, String slayerBoss) {
		Matcher m = STORED.matcher(text);
		if (!m.find() || slayerBoss == null) return;
		Meter meter = get(slayerBoss);
		if (meter != null) {
			meter.stored = Txt.num(m.group(1));
			save();
		}
	}
}
