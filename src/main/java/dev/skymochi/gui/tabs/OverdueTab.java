package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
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

final class OverdueTab extends Tab {
	/** Boss whose drops are listed, or -1 to follow the current one. */
	private static int boss = -1;

	OverdueTab() {
		super("Overdue", "How unlucky you are with rare slayer drops");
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

	private static int shown() {
		SlayerData.Boss now = DropTracker.currentBoss();
		return boss >= 0 ? boss : now == null ? 0 : Math.max(0, SlayerData.bossNames().indexOf(now.boss()));
	}

	private static List<InfoLine> magicFind() {
		double tab = Sky.stat("Magic Find", -1);
		List<InfoLine> out = new ArrayList<>();
		out.add(InfoLine.of("Right now", Parts.l().subtext, DropTracker.magicFind() + " MF", Parts.l().accent));
		if (tab >= 0) {
			out.add(Parts.line("Tab list", Txt.commas(tab)));
			if (DropTracker.magicFindBonus() > 0) out.add(Parts.line("Extra for this boss, from your last drop", "+" + DropTracker.magicFindBonus()));
		} else {
			out.add(Parts.quiet("From your last drop. Add Magic Find to the Stats widget with /tab to follow it live"));
		}
		return out;
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		Config c = Config.get();
		rows.add(new Rows.Info(OverdueTab::lines));
		rows.add(Parts.section("On screen"));
		rows.add(new Rows.Toggle("Show in session panel", "Overdue drops under your slayer profit", () -> c.session.showOverdue, v -> c.session.showOverdue = v));
		rows.add(Parts.panel("overdue", "Show as its own panel", "For when you want the list on a different spot"));
		rows.add(Parts.layout(screen));
		rows.add(new Rows.Slider("Lines", null, 1, 12, 1, () -> c.trackerLines, v -> c.trackerLines = v, v -> "" + v).half());
		rows.add(new Rows.Dropdown("Order", null, () -> List.of("Rarest", "Most overdue"), () -> c.trackerSort, v -> c.trackerSort = v).half());
		rows.add(Parts.section("Alert"));
		rows.add(new Rows.Toggle("Alert", "Tells you once when a drop becomes unusually late", () -> c.overdueAlert, v -> c.overdueAlert = v));
		rows.add(new Rows.Slider("Alert at", "Share of players who would have had the drop by now", 50, 99, 1, () -> c.overdueAlertPercent, v -> c.overdueAlertPercent = v,
			v -> v + "%"));
		rows.add(Parts.section("Magic Find"));
		rows.add(new Rows.Dropdown("Magic Find", "Automatic reads it again for every boss and every drop", () -> List.of("Automatic", "Typed in"), () -> c.autoMagicFind ? 0 : 1, v -> {
			c.autoMagicFind = v == 0;
			screen.refresh();
		}));
		if (c.autoMagicFind) {
			rows.add(new Rows.Info(OverdueTab::magicFind));
		} else {
			rows.add(new Rows.Number("Your Magic Find", "Used for every boss from now on", "MF", () -> c.magicFind, v -> c.magicFind = (int) v));
		}
		rows.add(Parts.section("Drops"));
		List<String> bosses = SlayerData.bossNames();
		rows.add(new Rows.Dropdown("Boss", "Pick whose drops to show", () -> bosses, OverdueTab::shown, v -> {
			boss = v;
			screen.refresh();
		}).input());
		Set<String> tracked = c.trackedDropsOrDefault();
		for (Map.Entry<String, SlayerData.Drop> e : SlayerData.dropsFor(bosses.get(shown())).entrySet()) {
			SlayerData.Drop d = e.getValue();
			// Nobody waits for what drops every few bosses.
			if (d.chance() > 0.05) continue;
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
		double price = Prices.sell(d.priceId()) * d.count();
		if (price > 0) s += " · " + Txt.compact(price);
		if (n == null) return s;
		s += " · " + Txt.commas(n.kills) + " kills since last";
		if (n.kills > 0) s += " · " + Txt.percent(DropTracker.chanceByNow(n)) + " by now, " + DropTracker.luck(DropTracker.chanceByNow(n));
		if (n.dropped > 0) s += " · got " + n.dropped + "×, average " + Txt.commas(DropTracker.averageKills(n));
		return s;
	}
}
