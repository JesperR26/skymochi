package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Chat;
import dev.skymochi.core.Txt;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import dev.skymochi.mining.Bal;
import dev.skymochi.mining.BalMath;
import dev.skymochi.mining.Mineshafts;
import dev.skymochi.mining.MiningBlock;
import dev.skymochi.mining.MiningMath;
import dev.skymochi.mining.MiningSpeed;
import dev.skymochi.mining.Nucleus;
import dev.skymochi.mining.Shaft;
import dev.skymochi.rng.MeterProfit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;

/** Mining speed, mineshafts, nucleus runs and Bal. */
final class MiningTabs {
	private static final int AHEAD = 8;
	private static final int BEHIND = 2;
	private static int block = MiningBlock.JASPER.ordinal();
	private static boolean everyStep;

	private MiningTabs() {
	}

	static List<Tab> all() {
		return List.of(new Speed(), new Shafts(), new NucleusRuns(), new BalPage());
	}

	private static List<InfoLine> thresholds() {
		MiningBlock b = MiningBlock.values()[block];
		double speed = MiningSpeed.on(b);
		int now = MiningMath.ticks(b.strength, speed, b.oreLike());
		List<InfoLine> out = new ArrayList<>();
		out.add(Parts.line("Your speed on " + b.label, Txt.commas(speed) + (MiningSpeed.live() ? " from the tab list" : " from the slider")));
		out.add(Parts.line("Block strength", Txt.commas(b.strength)));
		out.add(InfoLine.of("You break it in", Parts.l().accent, now == 0 ? "an instant" : now == Integer.MAX_VALUE ? "?" : now + " ticks", Parts.l().accent));
		MiningMath.Threshold next = MiningMath.next(b.strength, speed, b.oreLike());
		if (next != null) {
			out.add(InfoLine.of("Next step: " + (next.ticks() == 0 ? "instant" : next.ticks() + " ticks"), Parts.l().text, Txt.commas(next.speed()) + "  (+" + Txt.commas(next.speed() - speed)
				+ ")", Parts.l().warn));
		}
		int ahead = 0;
		for (MiningMath.Threshold t : MiningMath.thresholds(b.strength, b.oreLike())) {
			// The far ends of the list only matter to someone who asks for them.
			if (!everyStep && t.ticks() != 0 && (t.ticks() > now + BEHIND || t.ticks() < now && ++ahead > AHEAD)) continue;
			boolean here = t.ticks() == now;
			boolean reached = speed >= t.speed();
			String name = (t.ticks() == 0 ? "Instant" : t.ticks() + " ticks") + (here ? "  < you are here" : "");
			String right = Txt.commas(t.speed()) + (reached ? "" : "  (+" + Txt.commas(t.speed() - speed) + ")");
			out.add(InfoLine.of(name, here ? Parts.l().accent : reached ? Parts.l().good : Parts.l().text, right, reached ? Parts.l().good : Parts.l().subtext));
		}
		return out;
	}

	private static List<InfoLine> shaftStats() {
		List<InfoLine> out = new ArrayList<>();
		out.add(Parts.line("Found / entered", Mineshafts.found() + " / " + Mineshafts.entered()));
		out.add(Parts.money("Corpse loot", Mineshafts.corpseValue()));
		sorted(out, Mineshafts.typeCounts());
		sorted(out, Mineshafts.corpseCounts());
		return out;
	}

	private static void sorted(List<InfoLine> out, Map<String, Integer> counts) {
		counts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).forEach(e -> out.add(Parts.line(e.getKey(), e.getValue() + "x")));
	}

	private static List<InfoLine> bal() {
		List<InfoLine> out = new ArrayList<>();
		String[] names = {"Any weapon, one hit at a time", "Terminator", "Terminator, Wither Cloak", "Terminator, Terror, Wither Cloak", "Melee, Wither Cloak"};
		BalMath.Setup[] all = {Bal.setup(false, 0, false), Bal.setup(true, 0, false), Bal.setup(true, 0, true), Bal.setup(true, 4, true), Bal.setup(false, 0, true)};
		for (int i = 0; i < all.length; i++) {
			BalMath.Result r = BalMath.solve(BalMath.HEALTH, all[i]);
			out.add(Parts.line(names[i], r.hits() + " hits, " + r.uses() + (all[i].terminator() ? " shots, " : " clicks, ") + Txt.duration(r.seconds())));
		}
		return out;
	}

	private static void clipboard(MainScreen screen) {
		int n = Nucleus.importRoute(Minecraft.getInstance().keyboardHandler.getClipboard());
		Chat.say(n > 0 ? "Imported " + n + " waypoints" : "There are no waypoints on the clipboard");
		screen.refresh();
	}

	private static final class Speed extends Tab {
		Speed() {
			super("Tick Speed", "How fast you break a block and what the next step needs");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Mining c = Config.get().mining;
			List<String> blocks = Arrays.stream(MiningBlock.values()).map(b -> b.label).toList();
			rows.add(new Rows.Dropdown("Block", null, () -> blocks, () -> block, v -> block = v));
			rows.add(new Rows.Slider("Speed boost", "To see your ticks during an ability", 0, 400, 10, () -> c.boostPercent, v -> c.boostPercent = v, v -> "+" + v + "%").input());
			rows.add(new Rows.Info(MiningTabs::thresholds));
			rows.add(new Rows.Toggle("List every step", "Instead of only the ones near your speed", () -> everyStep, v -> everyStep = v).input());
			rows.add(new Rows.Toggle("Panel on mining islands", "Your ticks on the block you look at and what the next step needs", () -> c.ticksHud, v -> c.ticksHud = v));
			rows.add(new Rows.Toggle("Read speed from tab list", "Needs the Stats widget with Mining Speed, set up with /tab", () -> c.autoSpeed, v -> c.autoSpeed = v));
			rows.add(Parts.closed("Speed the tab list does not show"));
			rows.add(new Rows.Number("Mining Speed", "Used when the tab list does not show it", "", () -> c.manualSpeed, v -> c.manualSpeed = (int) v));
			rows.add(new Rows.Number("Extra on gemstones", "Gemstone-only speed, such as from Professional", "", () -> c.gemstoneSpeed, v -> c.gemstoneSpeed = (int) v));
			rows.add(new Rows.Number("Extra on dwarven metals", "Speed that only counts on metals", "", () -> c.metalSpeed, v -> c.metalSpeed = (int) v));
			rows.add(new Rows.Number("Extra on ores", null, "", () -> c.oreSpeed, v -> c.oreSpeed = (int) v));
		}
	}

	private static final class Shafts extends Tab {
		Shafts() {
			super("Mineshafts", "Which shafts are worth it, and when to light a campfire");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Mining c = Config.get().mining;
			UnaryOperator<String> same = s -> s;
			rows.add(Parts.panel("mineshaft", "Mineshaft panel", "Type, corpses, cold and the next campfire"));
			rows.add(new Rows.Toggle("Tell me if it is worth it", "A message on screen as soon as you enter", () -> c.shaftAlert, v -> c.shaftAlert = v));
			rows.add(new Rows.Chips("Gemstones worth mining", null, Shaft.typeNames(), same, c.shaftTypes, Config::save));
			rows.add(new Rows.Chips("Corpses worth looting", null, Shaft.CORPSES, same, c.shaftCorpses, Config::save));
			rows.add(new Rows.Slider("Or at least this many corpses", null, 1, 8, 1, () -> c.minCorpses, v -> c.minCorpses = v, v -> v > 7 ? "off" : "" + v));
			rows.add(new Rows.Dropdown("Rule", null, () -> List.of("Gemstone or corpses", "Gemstone and corpses"), () -> c.shaftRule, v -> c.shaftRule = v));
			rows.add(new Rows.Toggle("Crystal shafts always count", null, () -> c.crystalAlwaysWorth, v -> c.crystalAlwaysWorth = v));
			rows.add(Parts.section("Your shafts"));
			rows.add(new Rows.Info(MiningTabs::shaftStats));
			rows.add(new Rows.Button("Reset shaft statistics", null, "Reset", Mineshafts::resetStats).confirm());

			rows.add(Parts.section("Campfires"));
			rows.add(new Rows.Toggle("Campfire reminders", "Tells you when your cold reaches the next campfire", () -> c.campfire, v -> c.campfire = v));
			rows.add(new Rows.Dropdown("In", null, () -> List.of("Jasper and crystal shafts", "Every shaft"), () -> c.campfireScope, v -> c.campfireScope = v));
			rows.add(new Rows.Dropdown("Count", null, () -> List.of("Corpses you opened", "Corpses in the shaft"), () -> c.campfireCount, v -> c.campfireCount = v));
			rows.add(new Rows.Text("1 or 2 corpses", "Cold values, split by commas", "50", 90, () -> c.campfire12, v -> c.campfire12 = v));
			rows.add(new Rows.Text("3 corpses", null, "40, 60", 90, () -> c.campfire3, v -> c.campfire3 = v));
			rows.add(new Rows.Text("4 or more corpses", null, "30, 50, 70", 90, () -> c.campfire4, v -> c.campfire4 = v));
		}
	}

	private static final class NucleusRuns extends Tab {
		NucleusRuns() {
			super("Nucleus", "Ordered waypoints and crystal alerts");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Mining c = Config.get().mining;
			rows.add(new Rows.Note("Automaton spots are different in every lobby, so the mod remembers each spot where you see one and turns them into an ordered route. "
				+ "You can also paste your own route: Skytils, ColeWeight and Soopy lists work."));
			rows.add(new Rows.Toggle("Waypoints", "Ordered stops on screen, plus the places you discover", () -> c.nucleus, v -> c.nucleus = v));
			rows.add(Parts.panel("nucleus", "Nucleus panel", "Crystals, next stop and average run time"));
			rows.add(new Rows.Toggle("Crystal alerts", null, () -> c.nucleusAlert, v -> c.nucleusAlert = v));
			rows.add(new Rows.Slider("Next stop within", "How close you need to get before the next one lights up", 2, 20, 1, () -> c.waypointReach, v -> c.waypointReach = v,
				v -> v + " blocks"));
			rows.add(new Rows.Toggle("Loop the route", null, () -> c.waypointsLoop, v -> c.waypointsLoop = v));
			rows.add(Parts.section("RNG meter"));
			rows.add(new Rows.Info(() -> {
				MeterProfit p = MeterProfit.nucleus();
				return p == null ? List.of(Parts.quiet("Open the Crystal Nucleus RNG meter once and its items show here")) : CombatTabs.best(p, p.meter().selected);
			}));
			rows.add(CombatTabs.menuList());
			rows.add(Parts.section("Your own route"));
			rows.add(new Rows.Buttons("Clipboard", () -> "Share a route or use one from somebody else",
				List.of(new Rows.Action("Paste", () -> clipboard(screen)), new Rows.Action("Copy", () -> Minecraft.getInstance().keyboardHandler.setClipboard(Nucleus.exportRoute())))));
			rows.add(new Rows.Button("Add a stop here", null, "Add", () -> Nucleus.addHere("Stop " + (Nucleus.route().size() + 1))));
			rows.add(new Rows.Button("Shortest order", "Sorts the stops from where you stand", "Sort", () -> Nucleus.reorder(Minecraft.getInstance())));
			rows.add(new Rows.Button("Remove your route", "Goes back to the Automaton spots", "Remove", Nucleus::clearCustom).confirm());
		}
	}

	private static final class BalPage extends Tab {
		BalPage() {
			super("Bal", "Hits and time it takes with every setup");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			rows.add(new Rows.Info(MiningTabs::bal));
			rows.add(Parts.panel("bal", "Bal panel", "Hits, shots and time left with the gear you hold"));
		}
	}
}
