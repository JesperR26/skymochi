package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.drops.DropTracker;
import dev.skymochi.drops.SlayerData;
import dev.skymochi.dungeon.DungeonTracker;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import dev.skymochi.rng.RngMeters;
import dev.skymochi.session.Activity;
import dev.skymochi.session.SessionEngine;
import dev.skymochi.slayer.SlayerTracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Items;

final class CombatTabs {
	private CombatTabs() {
	}

	/** The scanned RNG meters, dungeon or slayer ones. */
	private static List<InfoLine> meters(boolean dungeon) {
		List<InfoLine> out = new ArrayList<>();
		for (Map.Entry<String, RngMeters.Meter> e : RngMeters.all().entrySet()) {
			if (e.getKey().startsWith("Catacombs") != dungeon) continue;
			RngMeters.Meter m = e.getValue();
			String pages = m.complete() ? "all " + m.pageCount + " pages read" : m.pages.size() + " of " + m.pageCount + " pages read";
			out.add(InfoLine.of(e.getKey() + ": " + m.items.size() + " items", Parts.l().text, pages, m.complete() ? Parts.l().good : Parts.l().warn));
			if (!m.selected.isEmpty()) out.add(Parts.line("  Selected", m.selected));
		}
		if (out.isEmpty()) out.add(Parts.quiet("None read yet"));
		return out;
	}

	static final class Slayers extends Tab {
		private static String picked = "";

		Slayers() {
			super("Slayers", "Profit per boss and per hour at your own speed", Items.IRON_SWORD);
		}

		private static SlayerData.Boss boss() {
			for (SlayerData.Boss b : SlayerData.bosses()) {
				if (b.label().equals(picked)) return b;
			}
			SlayerData.Boss now = DropTracker.currentBoss();
			return now != null ? now : SlayerData.bosses().getFirst();
		}

		private static List<InfoLine> profit() {
			SlayerData.Boss b = boss();
			List<InfoLine> out = new ArrayList<>();
			out.add(Parts.money("Quest cost", -SlayerData.cost(b.boss(), b.tier())));
			out.add(Parts.money("Rare drops, average luck", SlayerTracker.rareValue(b)));
			out.add(Parts.money("Other loot, measured per boss", SlayerTracker.commonValue()));
			double per = SlayerTracker.profitPerBoss(b);
			out.add(Parts.money("Profit per boss", per));
			double speed = SlayerTracker.bossesPerHour();
			if (speed > 0) {
				out.add(Parts.line("Bosses per hour", String.format(java.util.Locale.ROOT, "%.1f", speed)));
				out.add(Parts.money("Profit per hour", per * speed));
				out.add(Parts.line("Slayer XP per hour", Txt.commas(speed * SlayerData.xp(b.boss(), b.tier()))));
			} else {
				out.add(Parts.quiet("Kill a few bosses to get your profit per hour"));
			}
			return out;
		}

		private static List<InfoLine> speed() {
			List<InfoLine> out = new ArrayList<>();
			out.add(Parts.line("Time to spawn", SlayerTracker.spawnSeconds() > 0 ? Txt.seconds(SlayerTracker.spawnSeconds()) : "-"));
			out.add(Parts.line("Time to kill", SlayerTracker.killSeconds() > 0 ? Txt.seconds(SlayerTracker.killSeconds()) : "-"));
			out.add(Parts.line("Whole cycle", SlayerTracker.cycle() > 0 ? Txt.seconds(SlayerTracker.cycle()) : "-"));
			SlayerTracker.bests().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e -> out.add(Parts.line("Fastest " + e.getKey(), Txt.seconds(e.getValue()))));
			return out;
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Slayer c = Config.get().slayer;
			List<String> names = SlayerData.bosses().stream().map(SlayerData.Boss::label).toList();
			rows.add(new Rows.Cycle("Boss", "Starts on the one you are doing", () -> names, () -> Math.max(0, names.indexOf(boss().label())), v -> picked = names.get(v)));
			rows.add(new Rows.Info(Slayers::profit));
			rows.add(Parts.prices());
			rows.add(Parts.section("Your speed"));
			rows.add(new Rows.Info(Slayers::speed));
			rows.add(new Rows.Slider("Average over", "Recent bosses used for the speed", 3, 100, 1, () -> c.averageOver, v -> c.averageOver = v, v -> v + " bosses"));
			rows.add(new Rows.Button("Reset speed", null, "Reset", SlayerTracker::resetTimers));
			rows.add(Parts.section("RNG meter"));
			rows.add(new Rows.Note("Open a boss's RNG meter and flip through its pages once. The odds shown there, including your selected item, are then used for the profit. "
				+ "Without a scan the mod uses the known drop chances."));
			rows.add(new Rows.Info(() -> meters(false)));
			rows.add(Parts.section("Options"));
			rows.add(new Rows.Toggle("Count Magic Find", "Raises the odds of rare drops the way the game does", () -> c.countMagicFind, v -> c.countMagicFind = v));
			rows.add(new Rows.Toggle("Show timers", "Spawn and kill time in the session panel", () -> c.timers, v -> c.timers = v));
			rows.add(Parts.panel("session", "Show session panel", "Slayer profit, speed and overdue drops together"));
		}
	}

	static final class Dungeons extends Tab {
		Dungeons() {
			super("Dungeons", "Profit per run and per hour, and what each chest is worth", Items.TOTEM_OF_UNDYING);
		}

		private static List<InfoLine> profit() {
			List<InfoLine> out = new ArrayList<>();
			String floor = DungeonTracker.floor();
			out.add(Parts.line("Floor", floor.isEmpty() ? "none yet" : floor));
			if (!floor.isEmpty() && RngMeters.get("Catacombs " + floor) != null) {
				double per = DungeonTracker.profitPerRun(floor);
				out.add(Parts.money("Average per run", per));
				if (DungeonTracker.runsPerHour() > 0) out.add(Parts.money("Average per hour", per * DungeonTracker.runsPerHour()));
			}
			var s = SessionEngine.session(Activity.DUNGEON);
			double real = s.profit(Prices::sell);
			out.add(Parts.money("Your profit this session", real));
			if (s.kills > 0) out.add(Parts.money("Your profit per run", real / s.kills));
			out.add(Parts.money("Your profit per hour", s.perHour(real)));
			out.add(Parts.line("Runs per hour", DungeonTracker.runsPerHour() > 0 ? String.format(java.util.Locale.ROOT, "%.1f", DungeonTracker.runsPerHour()) : "-"));
			out.add(Parts.line("Average run", DungeonTracker.runSeconds() > 0 ? Txt.duration(DungeonTracker.runSeconds()) : "-"));
			DungeonTracker.bests().entrySet().stream().sorted(Comparator.comparing(Map.Entry::getKey))
				.forEach(e -> out.add(Parts.line("Fastest " + e.getKey(), Txt.duration(e.getValue()))));
			return out;
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Dungeons c = Config.get().dungeons;
			rows.add(new Rows.Info(Dungeons::profit));
			rows.add(Parts.prices());
			rows.add(Parts.section("RNG meter"));
			rows.add(new Rows.Note("Open the Catacombs RNG meter for your floor and flip through every page once. That gives the mod the real odds, so the average per run is based on "
				+ "them and not only on the chests you happened to get."));
			rows.add(new Rows.Info(() -> meters(true)));
			rows.add(Parts.section("Chests"));
			rows.add(new Rows.Toggle("Chest profit", "Lists loot and profit beside reward chests, best chest first", () -> c.chestProfit, v -> c.chestProfit = v));
			rows.add(new Rows.Toggle("Count essence", null, () -> c.includeEssence, v -> c.includeEssence = v));
			rows.add(new Rows.Number("Chest cost", "Coins you spend on chests in an average run", "coins", () -> c.chestCost, v -> c.chestCost = (int) v));
			rows.add(new Rows.Toggle("You use a chest key", "Adds the price of one Dungeon Chest Key per run", () -> c.key, v -> c.key = v));
			rows.add(new Rows.Toggle("You use a Kismet", "Adds the price of one Kismet Feather per run", () -> c.kismet, v -> c.kismet = v));
			rows.add(Parts.panel("session", "Show session panel", "Dungeon profit and run timer"));
		}
	}
}
