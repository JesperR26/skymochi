package dev.skymochi.dungeon;

import dev.skymochi.core.Txt;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads what a reward chest holds and costs. Works on plain text so it can be tested. */
public final class ChestValue {
	private static final Pattern ESSENCE = Pattern.compile("^(Undead|Wither|Dragon|Spider|Ice|Diamond|Gold|Crimson) Essence x([\\d,]+)$");
	private static final Pattern COUNT = Pattern.compile("^(.+?) x([\\d,]+)$");
	private static final Pattern LEAD_COUNT = Pattern.compile("^([\\d,]+)x (.+)$");
	private static final Pattern COINS = Pattern.compile("^([\\d,]+) Coins$");

	public record Item(String name, String id, int count, double value) {
	}

	public static final class Chest {
		public String name = "";
		public final List<Item> items = new ArrayList<>();
		public double coins;
		public double extraCost;
		public int keys;
		public boolean opened;
		public boolean unknown;

		public double loot() {
			return items.stream().mapToDouble(Item::value).sum();
		}

		public double profit() {
			return loot() - coins - extraCost;
		}
	}

	private ChestValue() {
	}

	/** @param countEssence whether essence counts as money */
	public static Item item(String raw, Function<String, String> ids, ToDoubleFunction<String> price, boolean countEssence) {
		String s = Txt.clean(raw);
		Matcher m = ESSENCE.matcher(s);
		if (m.matches()) {
			String id = "ESSENCE_" + m.group(1).toUpperCase(java.util.Locale.ROOT);
			int n = (int) Txt.num(m.group(2));
			return new Item(m.group(1) + " Essence", id, n, countEssence ? n * price.applyAsDouble(id) : 0);
		}
		int n = 1;
		m = COUNT.matcher(s);
		Matcher lead = LEAD_COUNT.matcher(s);
		if (m.matches()) {
			s = m.group(1);
			n = (int) Txt.num(m.group(2));
		} else if (lead.matches()) {
			s = lead.group(2);
			n = (int) Txt.num(lead.group(1));
		}
		String id = ids.apply(s);
		if (id == null) id = "";
		return new Item(s, id, n, id.isEmpty() ? 0 : n * price.applyAsDouble(id));
	}

	/** A chest as listed in Croesus or on the run overview: contents and cost in its tooltip. */
	public static Chest fromLore(String name, List<String> lore, Function<String, String> ids, ToDoubleFunction<String> price, boolean countEssence) {
		Chest c = new Chest();
		c.name = Txt.clean(name);
		int part = 0;
		for (String raw : lore) {
			String l = Txt.clean(raw);
			if (l.equals("Contents")) {
				part = 1;
			} else if (l.equals("Cost")) {
				part = 2;
			} else if (l.startsWith("Already opened") || l.startsWith("Opened")) {
				c.opened = true;
				part = 0;
			} else if (l.isEmpty() || l.startsWith("Click") || l.startsWith("NOTE")) {
				if (part == 2) part = 0;
			} else if (part == 1) {
				Item i = item(l, ids, price, countEssence);
				c.items.add(i);
				c.unknown |= i.id.isEmpty();
			} else if (part == 2) {
				cost(c, l, ids, price);
			}
		}
		return c;
	}

	static void cost(Chest c, String line, Function<String, String> ids, ToDoubleFunction<String> price) {
		Matcher m = COINS.matcher(line);
		if (m.matches()) {
			c.coins += Txt.num(m.group(1));
		} else if (!line.equals("FREE")) {
			Item i = item(line, ids, price, true);
			c.extraCost += i.value;
			if (i.name.equals("Dungeon Chest Key")) c.keys += i.count;
		}
	}

	/** The cost lines on the "Open Reward Chest" button. */
	public static void applyCost(Chest c, List<String> lore, Function<String, String> ids, ToDoubleFunction<String> price) {
		boolean in = false;
		for (String raw : lore) {
			String l = Txt.clean(raw);
			if (l.equals("Cost")) {
				in = true;
			} else if (l.startsWith("Already opened")) {
				c.opened = true;
			} else if (l.isEmpty()) {
				in = false;
			} else if (in) {
				cost(c, l, ids, price);
			}
		}
	}
}
