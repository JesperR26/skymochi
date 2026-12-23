package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.drops.DropTracker;
import dev.skymochi.drops.SlayerData;
import dev.skymochi.dungeon.DungeonDrops;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class CombatTabs {
	private static final int CHOICES = 8;

	private CombatTabs() {
	}

	private static String odds(double chance) {
		return chance <= 0 ? "" : "1 in " + Txt.commas(1 / chance);
	}

	/** The item the page counts with: the one picked here, else the one selected in the game, else the best one. */
	private static String meterItem(RngMeters.Meter m, List<RngMeters.Choice> choices, String key) {
		String picked = Config.get().rng.item.getOrDefault(key, "");
		if (picked.equals("best") || picked.isEmpty() && m.selected.isEmpty()) return choices.isEmpty() ? "" : choices.getFirst().name();
		return picked.isEmpty() ? m.selected : picked;
	}

	private static Rows.Row picker(java.util.function.Supplier<RngMeters.Meter> meter, java.util.function.Supplier<String> key) {
		return new Rows.Dropdown("RNG meter item", "The profit above counts with this one", () -> {
			RngMeters.Meter m = meter.get();
			List<String> out = new ArrayList<>(List.of("Selected in game" + (m.selected.isEmpty() ? "" : ": " + m.selected), "Always the best one"));
			out.addAll(m.items.keySet());
			return out;
		}, () -> {
			String picked = Config.get().rng.item.getOrDefault(key.get(), "");
			if (picked.isEmpty()) return 0;
			return picked.equals("best") ? 1 : 2 + Math.max(0, new ArrayList<>(meter.get().items.keySet()).indexOf(picked));
		}, v -> {
			if (v == 0) Config.get().rng.item.remove(key.get());
			else Config.get().rng.item.put(key.get(), v == 1 ? "best" : new ArrayList<>(meter.get().items.keySet()).get(v - 2));
		});
	}

	/** The items worth the most on the meter, best first. */
	private static List<InfoLine> best(RngMeters.Meter m, List<RngMeters.Choice> choices, String chosen, String unit) {
		List<InfoLine> out = new ArrayList<>();
		if (!Prices.ready()) return List.of(Parts.quiet("Waiting for prices"));
		int rank = 0;
		for (RngMeters.Choice c : choices) {
			boolean mine = c.name().equals(chosen);
			if (++rank > CHOICES && !mine) continue;
			if (c.extra() <= 0 && !mine) continue;
			int color = rank == 1 ? Parts.l().accent : mine ? Parts.l().good : Parts.l().text;
			out.add(InfoLine.of(rank + ". " + c.name() + (c.name().equals(m.selected) ? "  (selected)" : ""), color,
				"+" + Txt.compact(c.extra()) + " per " + unit + ", one every " + Txt.commas(c.runs()), color == Parts.l().text ? Parts.l().subtext : color));
		}
		if (out.isEmpty()) out.add(Parts.quiet("Nothing on this meter sells for more than its chest costs"));
		return out;
	}

	private static List<InfoLine> progress(RngMeters.Meter m) {
		if (m.selected.isEmpty()) return List.of(Parts.quiet("No item selected yet. The mod sees it when you select one or open the meter"));
		RngMeters.Item i = m.items.get(m.selected);
		List<InfoLine> out = new ArrayList<>();
		out.add(Parts.line("Selected in game", m.selected));
		if (i != null && i.required > 0) {
			out.add(Parts.line("Progress", Txt.commas(m.stored) + " / " + Txt.commas(i.required) + "  (" + Txt.percent(Math.min(1, m.stored / i.required)) + ")"));
			out.add(Parts.line("Chance right now", odds(RngMeters.boosted(i, m, m.selected))));
		}
		return out;
	}

	static final class Slayers extends Tab {
		private static String picked = "";
		private static String pickedDuring = "";

		Slayers() {
			super("Slayers", "Profit per boss and per hour at your own speed");
		}

		/** Your own pick, until you start another boss. */
		private static SlayerData.Boss boss() {
			SlayerData.Boss now = DropTracker.currentBoss();
			String label = now == null ? "" : now.label();
			if (!label.equals(pickedDuring)) picked = "";
			for (SlayerData.Boss b : SlayerData.bosses()) {
				if (b.label().equals(picked)) return b;
			}
			return now != null ? now : SlayerData.bosses().getFirst();
		}

		private static RngMeters.Meter meter() {
			return RngMeters.slayer(boss());
		}

		private static List<RngMeters.Choice> choices() {
			return RngMeters.choices(meter(), Prices::sell, SlayerTracker.magicFind(), SlayerTracker.meterXp(boss()));
		}

		private static String chosen() {
			return meterItem(meter(), choices(), boss().boss());
		}

		private static List<InfoLine> profit() {
			SlayerData.Boss b = boss();
			String item = chosen();
			List<InfoLine> out = new ArrayList<>();
			out.add(Parts.money("Quest cost", -SlayerData.cost(b.boss(), b.tier())));
			out.add(Parts.money("Rare drops, average luck", SlayerTracker.rareValue(b, item)));
			out.add(Parts.money("Other loot, measured per boss", SlayerTracker.commonValue()));
			double per = SlayerTracker.profitPerBoss(b, item);
			out.add(Parts.money("Profit per boss", per));
			double speed = SlayerTracker.bossesPerHour(b.label());
			if (speed > 0) {
				out.add(Parts.money("Profit per hour", per * speed));
				out.add(Parts.line("Slayer XP per hour", Txt.commas(speed * SlayerData.xp(b.boss(), b.tier()))));
			} else {
				out.add(Parts.quiet("Your profit per hour appears after the first boss"));
			}
			return out;
		}

		private static List<InfoLine> speed() {
			String b = boss().label();
			List<InfoLine> out = new ArrayList<>();
			if (SlayerTracker.cycle(b) <= 0) return List.of(Parts.quiet("Measured by itself while you do " + b));
			out.add(Parts.line("Bosses per hour", String.format(Locale.ROOT, "%.1f", SlayerTracker.bossesPerHour(b))));
			out.add(Parts.line("Time to spawn", SlayerTracker.spawnSeconds(b) > 0 ? Txt.seconds(SlayerTracker.spawnSeconds(b)) : "-"));
			out.add(Parts.line("Time to kill", SlayerTracker.killSeconds(b) > 0 ? Txt.seconds(SlayerTracker.killSeconds(b)) : "-"));
			out.add(Parts.line("From boss to boss", Txt.seconds(SlayerTracker.cycle(b))));
			Double best = SlayerTracker.bests().get(b);
			if (best != null) out.add(Parts.line("Your fastest kill", Txt.seconds(best)));
			return out;
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Slayer c = Config.get().slayer;
			List<String> names = SlayerData.bosses().stream().map(SlayerData.Boss::label).toList();
			rows.add(new Rows.Dropdown("Boss", "Follows the quest you are doing", () -> names, () -> Math.max(0, names.indexOf(boss().label())), v -> {
				SlayerData.Boss now = DropTracker.currentBoss();
				pickedDuring = now == null ? "" : now.label();
				picked = names.get(v);
			}));
			rows.add(new Rows.Info(Slayers::profit));
			rows.add(Parts.prices());
			rows.add(Parts.section("RNG meter"));
			rows.add(picker(Slayers::meter, () -> boss().boss()));
			rows.add(new Rows.Info(() -> best(meter(), choices(), chosen(), "boss")));
			rows.add(new Rows.Info(() -> progress(meter())));
			rows.add(Parts.section("Your speed"));
			rows.add(new Rows.Info(Slayers::speed));
			rows.add(Parts.section("On screen"));
			rows.add(Parts.panel("session", "Session panel", "Slayer profit, speed and overdue drops together"));
			rows.add(Parts.panel("rng", "RNG meter panel", "Your selected item, progress and chance"));
			rows.add(new Rows.Toggle("Spawn and kill time", "In the session panel", () -> c.timers, v -> c.timers = v));
			rows.add(new Rows.Toggle("Count Magic Find", "Raises the odds of rare drops the way the game does", () -> c.countMagicFind, v -> c.countMagicFind = v));
		}
	}

	static final class Dungeons extends Tab {
		Dungeons() {
			super("Dungeons", "Profit per run, the best RNG meter item and chest values");
		}

		/** The floor picked here, else the last one you played. */
		private static String floor() {
			String f = Config.get().dungeons.floor;
			if (!f.isEmpty()) return f;
			String last = DungeonTracker.floor();
			return DungeonDrops.of(last).isEmpty() ? "F7" : last;
		}

		private static RngMeters.Meter meter() {
			return RngMeters.dungeon(floor());
		}

		private static List<RngMeters.Choice> choices() {
			return RngMeters.choices(meter(), Prices::sell, 1, DungeonDrops.S_PLUS);
		}

		private static String chosen() {
			return meterItem(meter(), choices(), RngMeters.dungeonKey(floor()));
		}

		private static List<InfoLine> profit() {
			List<InfoLine> out = new ArrayList<>();
			String floor = floor();
			String item = chosen();
			double per = DungeonTracker.profitPerRun(floor, item);
			out.add(Parts.line("Counting with", item.isEmpty() ? "nothing on the meter" : item));
			if (DungeonTracker.extrasPerRun() > 0) out.add(Parts.money("Keys and Kismets per run", -DungeonTracker.extrasPerRun()));
			out.add(Parts.money("Average per S+ run", per));
			double speed = DungeonTracker.runsPerHour(floor);
			if (speed > 0) {
				out.add(Parts.money("Average per hour", per * speed));
				out.add(Parts.line("Your " + floor + " runs", Txt.duration(DungeonTracker.runSeconds(floor)) + " each, " + String.format(Locale.ROOT, "%.1f", speed) + " per hour"));
			} else {
				out.add(Parts.quiet("Your average per hour appears after the first " + floor + " run"));
			}
			Double best = DungeonTracker.bests().get(floor);
			if (best != null) out.add(Parts.line("Your fastest " + floor, Txt.duration(best)));
			return out;
		}

		private static List<InfoLine> session() {
			var s = SessionEngine.session(Activity.DUNGEON);
			double real = s.profit(Prices::sell);
			List<InfoLine> out = new ArrayList<>();
			out.add(Parts.line("Runs", Txt.commas(s.kills)));
			out.add(Parts.money("Profit", real));
			if (s.kills > 0) out.add(Parts.money("Profit per run", real / s.kills));
			out.add(Parts.money("Profit per hour", s.perHour(real)));
			out.add(Parts.line("Chest keys used", s.keys + costs(s.keys, "DUNGEON_CHEST_KEY")));
			out.add(Parts.line("Kismets used", s.kismets + costs(s.kismets, "KISMET_FEATHER")));
			return out;
		}

		private static String costs(int n, String id) {
			return n == 0 ? "" : "  (" + Txt.compact(n * Prices.get(id)) + ")";
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Dungeons c = Config.get().dungeons;
			List<String> floors = DungeonDrops.floorNames();
			rows.add(new Rows.Dropdown("Floor", "Automatic follows the floor you play", () -> {
				List<String> out = new ArrayList<>(List.of(c.floor.isEmpty() ? "Automatic (" + floor() + ")" : "Automatic"));
				for (String f : floors) out.add((f.startsWith("M") ? "Master Mode " : "Floor ") + f.substring(1) + " (" + f + ")");
				return out;
			}, () -> floors.indexOf(c.floor) + 1, v -> c.floor = v == 0 ? "" : floors.get(v - 1)));
			rows.add(new Rows.Info(Dungeons::profit));
			rows.add(Parts.prices());
			rows.add(Parts.section("Best item for your RNG meter"));
			rows.add(picker(Dungeons::meter, () -> RngMeters.dungeonKey(floor())));
			rows.add(new Rows.Info(() -> best(meter(), choices(), chosen(), "run")));
			rows.add(new Rows.Info(() -> progress(meter())));
			rows.add(new Rows.Note("Counts with S+ runs and with what each item adds to the price of its chest."));
			rows.add(Parts.section("This session"));
			rows.add(new Rows.Info(Dungeons::session));
			rows.add(Parts.section("On screen"));
			rows.add(Parts.panel("session", "Session panel", "Dungeon profit, keys, Kismets and run timer"));
			rows.add(Parts.panel("rng", "RNG meter panel", "Your selected item, progress and chance"));
			rows.add(new Rows.Toggle("Chest profit", "Lists loot and profit beside reward chests, best chest first", () -> c.chestProfit, v -> c.chestProfit = v));
			rows.add(new Rows.Toggle("Count essence", null, () -> c.includeEssence, v -> c.includeEssence = v));
		}
	}
}
