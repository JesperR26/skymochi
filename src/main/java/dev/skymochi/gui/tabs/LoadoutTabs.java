package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.drops.DropTracker;
import dev.skymochi.drops.SlayerData;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.world.item.Items;

/** The pages Loadout Swapper already had. */
final class LoadoutTabs {
	private LoadoutTabs() {
	}

	static final class Loadouts extends Tab {
		Loadouts() {
			super("Loadouts", "Swap between two loadouts with one key", Items.NETHERITE_CHESTPLATE);
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config c = Config.get();
			rows.add(new Rows.Toggle("Enabled", "Turns the swap key on or off", () -> c.enabled, v -> c.enabled = v));
			rows.add(new Rows.KeyBind("Swap key", "Click, then press a key or mouse button. Esc clears it", () -> c.swapKey, v -> c.swapKey = v));
			rows.add(new Rows.Slider("Set 1", "First loadout of the pair", 1, Config.MAX_LOADOUT, 1, () -> c.setA, v -> c.setA = v, v -> "Loadout " + v));
			rows.add(new Rows.Slider("Set 2", "Second loadout of the pair", 1, Config.MAX_LOADOUT, 1, () -> c.setB, v -> c.setB = v, v -> "Loadout " + v));
			rows.add(Parts.section("Timing"));
			rows.add(new Rows.Slider("Ping", "Wait before clicking and before closing. Raise it if swaps fail", 0, 600, 5, () -> c.ping, v -> c.ping = v, v -> v + " ms"));
			rows.add(new Rows.Slider("Give up after", "How long to wait for the menu", 500, 10000, 250, () -> c.timeout, v -> c.timeout = v, v -> v / 1000.0 + "s"));
			rows.add(Parts.section("Menu"));
			rows.add(new Rows.Toggle("Hide menu while swapping", "Swaps in the background, so you can keep moving", () -> c.hideMenu, v -> c.hideMenu = v));
			rows.add(new Rows.Toggle("Close menu after swap", "Only matters when the menu is shown", () -> c.closeAfterSwap, v -> c.closeAfterSwap = v));
			rows.add(new Rows.Toggle("Chat message", "Say which loadout was equipped", () -> c.chatFeedback, v -> c.chatFeedback = v));
		}
	}

	static final class Armor extends Tab {
		Armor() {
			super("Armor HUD", "Your character in its current armor", Items.ARMOR_STAND);
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config c = Config.get();
			rows.add(Parts.panel("armor", "Show 3D armor", "Your character in its current armor, on the HUD"));
			rows.add(Parts.layout(screen));
			rows.add(Parts.size("armor"));
			rows.add(new Rows.Cycle("Rotation", "How the model faces", () -> List.of("Fixed angle", "Slow spin", "Follow your view"), () -> c.armorHudRotation,
				v -> c.armorHudRotation = v));
			rows.add(new Rows.Slider("Angle", "Used by Fixed angle and Follow your view", -180, 180, 5, () -> c.armorHudAngle, v -> c.armorHudAngle = v, v -> v + "°"));
			rows.add(Parts.section("Style"));
			rows.add(new Rows.Toggle("Background", null, () -> c.armorHudBackground, v -> c.armorHudBackground = v));
			rows.add(new Rows.Toggle("Flash on swap", "Glow and loadout number when a swap finishes", () -> c.armorHudFlash, v -> c.armorHudFlash = v));
			rows.add(new Rows.Toggle("Hide in menus", "Hide while a menu or chat is open", () -> c.armorHudHideInScreens, v -> c.armorHudHideInScreens = v));
		}
	}

	static final class Overdue extends Tab {
		private static int boss;

		Overdue() {
			super("Overdue", "How unlucky you are with rare slayer drops", Items.NETHER_STAR);
		}

		private static List<InfoLine> lines() {
			SlayerData.Boss b = DropTracker.currentBoss();
			List<InfoLine> out = new ArrayList<>();
			if (b == null) {
				out.add(Parts.quiet("Start a slayer quest and the tracker picks up the boss by itself"));
				return out;
			}
			out.add(InfoLine.of(b.label(), Parts.l().accent, Txt.commas(DropTracker.data().totalKills) + " bosses tracked", Parts.l().subtext));
			for (DropTracker.Line d : DropTracker.lines(12)) {
				String when = d.hours() > 0 && !Double.isInfinite(d.hours()) ? ", about " + Txt.duration(d.hours() * 3600) + " each" : "";
				out.add(InfoLine.of(d.drop().name() + (d.value() > 0 ? " (" + Txt.compact(d.value()) + ")" : ""), d.overdue() ? Parts.l().bad : Parts.l().text,
					Txt.commas(d.counter().kills) + " of " + Txt.commas(d.expected()) + when, Parts.l().subtext));
			}
			return out;
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config c = Config.get();
			rows.add(new Rows.Info(Overdue::lines));
			rows.add(new Rows.Toggle("Show in session panel", "Overdue drops under your slayer profit", () -> c.session.showOverdue, v -> c.session.showOverdue = v));
			rows.add(Parts.panel("overdue", "Show as its own panel", "For when you want the list on a different spot"));
			rows.add(Parts.layout(screen));
			rows.add(new Rows.Slider("Lines", "How many drops the separate panel lists", 1, 12, 1, () -> c.trackerLines, v -> c.trackerLines = v, v -> "" + v));
			rows.add(new Rows.Cycle("Order", null, () -> List.of("Rarest first", "Most overdue first"), () -> c.trackerSort, v -> c.trackerSort = v));
			rows.add(new Rows.Toggle("Alert", "Tells you once when a drop becomes unusually late", () -> c.overdueAlert, v -> c.overdueAlert = v));
			rows.add(new Rows.Slider("Alert at", "Share of players who would have had the drop by now", 50, 99, 1, () -> c.overdueAlertPercent, v -> c.overdueAlertPercent = v,
				v -> v + "%"));
			rows.add(Parts.section("Magic Find"));
			rows.add(new Rows.Slider("Magic Find", "Raises drop odds. Arrow keys for exact values", 0, 1500, 5, () -> c.magicFind, v -> c.magicFind = v, v -> v + " MF"));
			rows.add(new Rows.Toggle("Automatic", "Follow the Magic Find shown in drop messages", () -> c.autoMagicFind, v -> c.autoMagicFind = v));
			rows.add(Parts.section("Drops"));
			List<String> bosses = SlayerData.bossNames();
			rows.add(new Rows.Cycle("Boss", "Pick whose drops to show", () -> bosses, () -> boss, v -> {
				boss = v;
				screen.refresh();
			}));
			Set<String> tracked = c.trackedDropsOrDefault();
			for (Map.Entry<String, SlayerData.Drop> e : SlayerData.dropsFor(bosses.get(Math.clamp(boss, 0, bosses.size() - 1))).entrySet()) {
				SlayerData.Drop d = e.getValue();
				String id = e.getKey();
				rows.add(new Rows.DropRow(d.name(), () -> describe(id, d), () -> tracked.contains(id), v -> {
					if (v) tracked.add(id);
					else tracked.remove(id);
				}, () -> DropTracker.reset(id)));
			}
		}

		private static String describe(String id, SlayerData.Drop d) {
			DropTracker.Counter n = DropTracker.data().counters.get(id);
			String s = "1 in " + Txt.commas(1 / DropTracker.chance(d));
			double price = Prices.sell(id);
			if (price > 0) s += " · " + Txt.compact(price);
			if (n == null) return s;
			s += " · " + Txt.commas(n.kills) + " kills since last";
			if (n.kills > 0) s += " · " + Txt.percent(DropTracker.chanceByNow(n)) + " by now, " + DropTracker.luck(DropTracker.chanceByNow(n));
			if (n.dropped > 0) s += " · got " + n.dropped + "×, average " + Txt.commas(DropTracker.averageKills(n));
			return s;
		}
	}
}
