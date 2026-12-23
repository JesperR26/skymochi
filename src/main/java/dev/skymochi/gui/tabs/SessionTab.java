package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import dev.skymochi.session.Activity;
import dev.skymochi.session.Session;
import dev.skymochi.session.SessionEngine;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class SessionTab extends Tab {
	SessionTab() {
		super("Session", "One tracker for profit, kills, drops, XP and goals");
	}

	private static List<InfoLine> summary() {
		Activity a = SessionEngine.activity();
		Session s = SessionEngine.session();
		List<InfoLine> out = new ArrayList<>();
		out.add(Parts.line("Now tracking", a.label + (SessionEngine.paused() ? " (paused)" : "")));
		out.add(Parts.line("Time", Txt.duration(s.activeMs / 1000.0)));
		double profit = s.profit(Prices::sell);
		out.add(Parts.money("Profit per hour", s.perHour(profit)));
		out.add(Parts.money("Profit", profit));
		if (s.costs > 0) out.add(Parts.line("Costs included", Txt.compact(s.costs)));
		if (s.kills > 0) out.add(Parts.line(a.unit, Txt.commas(s.kills) + " (" + Txt.compact(Math.round(s.perHour(s.kills))) + "/h)"));
		s.xp.entrySet().stream().sorted(Map.Entry.<String, Double>comparingByValue().reversed()).limit(3)
			.forEach(e -> out.add(Parts.line(e.getKey() + " XP per hour", Txt.compact(s.perHour(e.getValue())))));
		return out;
	}

	private static List<InfoLine> loot() {
		Session s = SessionEngine.session();
		List<Map.Entry<String, Integer>> all = new ArrayList<>(s.items.entrySet());
		all.removeIf(e -> e.getValue() <= 0);
		all.sort(Comparator.comparingDouble((Map.Entry<String, Integer> e) -> e.getValue() * Prices.sell(e.getKey())).reversed());
		List<InfoLine> out = new ArrayList<>();
		for (Map.Entry<String, Integer> e : all.subList(0, Math.min(12, all.size()))) {
			out.add(Parts.line(Txt.commas(e.getValue()) + "x " + ItemNames.name(e.getKey()), Txt.compact(e.getValue() * Prices.sell(e.getKey()))));
		}
		if (out.isEmpty()) out.add(Parts.quiet("Nothing picked up yet"));
		return out;
	}

	private static List<InfoLine> history() {
		List<InfoLine> out = new ArrayList<>();
		for (Activity a : Activity.values()) {
			if (!SessionEngine.session(a).isEmpty()) out.add(Parts.line(a.label, SessionEngine.summary(a)));
		}
		if (out.isEmpty()) out.add(Parts.quiet("Start playing and every activity gets its own total here"));
		return out;
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		Config.Session c = Config.get().session;
		rows.add(new Rows.Info(SessionTab::summary));
		List<Activity> all = List.of(Activity.values());
		List<String> names = new ArrayList<>(List.of("Automatic"));
		all.forEach(a -> names.add(a.label));
		rows.add(new Rows.Dropdown("Activity", "Automatic follows where you are and what you do", () -> names, () -> {
			Activity a = Activity.parse(c.pinned);
			return a == null ? 0 : a.ordinal() + 1;
		}, v -> c.pinned = v == 0 ? "" : all.get(v - 1).name()));
		rows.add(new Rows.Button("Reset this session", "Starts the current activity from zero", "Reset", () -> SessionEngine.reset(SessionEngine.activity())).confirm());
		rows.add(Parts.section("Loot"));
		rows.add(new Rows.Info(SessionTab::loot));
		rows.add(Parts.section("All activities"));
		rows.add(new Rows.Info(SessionTab::history));
		rows.add(new Rows.Button("Reset everything", "Clears every activity above", "Reset all", SessionEngine::resetAll).confirm());
		rows.add(Parts.section("On screen"));
		rows.add(Parts.panel("session", "Session panel", "The one panel every tracker plugs into"));
		rows.add(Parts.layout(screen));
		rows.add(new Rows.Toggle("Profit", null, () -> c.showProfit, v -> c.showProfit = v).half());
		rows.add(new Rows.Toggle("Kills and speed", null, () -> c.showKills, v -> c.showKills = v).half());
		rows.add(new Rows.Toggle("Skill XP", null, () -> c.showXp, v -> c.showXp = v).half());
		rows.add(new Rows.Toggle("Time to goal", null, () -> c.showGoal, v -> c.showGoal = v).half());
		rows.add(new Rows.Toggle("Loot", null, () -> c.showItems, v -> c.showItems = v).half());
		rows.add(new Rows.Slider("Loot lines", null, 1, 12, 1, () -> c.itemLines, v -> c.itemLines = v, v -> "" + v).half());
		rows.add(new Rows.Toggle("Rare drops", null, () -> c.showDrops, v -> c.showDrops = v).half());
		rows.add(new Rows.Slider("Drop lines", null, 1, 10, 1, () -> c.dropLines, v -> c.dropLines = v, v -> "" + v).half());
		rows.add(new Rows.Toggle("Overdue drops", null, () -> c.showOverdue, v -> c.showOverdue = v).half());
		rows.add(new Rows.Slider("Overdue lines", null, 1, 12, 1, () -> c.overdueLines, v -> c.overdueLines = v, v -> "" + v).half());
		rows.add(Parts.section("Timer"));
		rows.add(new Rows.Toggle("Pause when idle", "Keeps breaks out of your profit per hour", () -> c.pauseWhenIdle, v -> c.pauseWhenIdle = v));
		rows.add(new Rows.Slider("Idle after", null, 15, 600, 15, () -> c.idleSeconds, v -> c.idleSeconds = v, v -> v + "s"));
		rows.add(new Rows.Toggle("Keep after restart", "Continue the same sessions next time you play", () -> c.keepBetweenRestarts, v -> c.keepBetweenRestarts = v));
		rows.add(Parts.closed("Prices"));
		rows.add(Parts.prices());
		Config.Prices p = Config.get().prices;
		rows.add(new Rows.Toggle("Load market prices", "Downloads the public SkyHelper price list. Nothing about you is sent", () -> p.online, v -> p.online = v));
		rows.add(new Rows.Slider("Refresh every", null, 5, 120, 5, () -> p.refreshMinutes, v -> p.refreshMinutes = v, v -> v + " min"));
		rows.add(new Rows.Slider("Selling fee", "Taken off everything you sell", 0, 50, 1, () -> p.taxTenths, v -> p.taxTenths = v, v -> v / 10.0 + "%"));
		rows.add(new Rows.Button("Refresh prices", null, "Refresh", Prices::refresh));
	}
}
