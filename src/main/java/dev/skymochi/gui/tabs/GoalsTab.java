package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.goals.Goals;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import java.util.ArrayList;
import java.util.List;

final class GoalsTab extends Tab {
	private static String query = "";

	GoalsTab() {
		super("Goals", "Can I afford it? Hours left at your own income");
	}

	private static List<InfoLine> results(MainScreen screen) {
		List<InfoLine> out = new ArrayList<>();
		if (query.length() < 2) return List.of(Parts.quiet("Type at least two letters above, then click an item"));
		for (String id : ItemNames.search(query, 10)) {
			double price = Prices.get(id);
			out.add(new InfoLine(null, ItemNames.name(id), Parts.l().text, price > 0 ? Txt.compact(price) : "no price", Parts.l().subtext, () -> {
				Config.Goal g = new Config.Goal();
				g.id = id;
				g.name = ItemNames.name(id);
				Config.get().goals.list.add(g);
				query = "";
				Config.save();
				screen.refresh();
			}));
		}
		if (out.isEmpty()) out.add(Parts.quiet("Nothing found"));
		return out;
	}

	private static List<InfoLine> status(int i) {
		List<Goals.Status> all = Goals.statuses();
		if (i >= all.size()) return List.of();
		Goals.Status s = all.get(i);
		String time = s.affordable() ? "you can buy it now" : Double.isNaN(s.hours()) ? "no price known" : Double.isInfinite(s.hours()) ? "no income measured yet" : Txt.duration(s.hours() * 3600) + " left";
		return List.of(InfoLine.of(s.goal().name, Parts.l().text, time, s.affordable() ? Parts.l().good : Parts.l().accent),
			Parts.line("Price", Txt.compact(s.cost())), Parts.line("Saved", Txt.compact(s.saved()) + " (" + Txt.percent(s.fraction()) + ")"));
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		Config.Goals c = Config.get().goals;
		rows.add(new Rows.Info(() -> List.of(Parts.line("Money that counts", Txt.compact(Goals.money())),
			Parts.line("Coins per hour", Goals.perHour() > 0 ? Txt.compact(Goals.perHour()) + (c.manualPerHour > 0 ? " (typed)" : " (from your session)") : "not measured yet"))));
		for (int i = 0; i < c.list.size(); i++) {
			int n = i;
			Config.Goal g = c.list.get(i);
			rows.add(Parts.section(g.name == null ? "Goal " + (i + 1) : g.name));
			rows.add(new Rows.Info(() -> status(n)));
			rows.add(new Rows.Number("Amount", null, "x", () -> g.amount, v -> g.amount = Math.max(1, (int) v)).input());
			rows.add(new Rows.Number("Your own price", "0 uses the market price", "coins", () -> g.customPrice, v -> g.customPrice = v).input());
			List<Rows.Action> actions = new ArrayList<>();
			if (i > 0) {
				actions.add(new Rows.Action("Save for this first", () -> {
					c.list.remove(n);
					c.list.add(n - 1, g);
					screen.refresh();
				}));
			}
			actions.add(new Rows.Action("Remove", () -> {
				c.list.remove(g);
				screen.refresh();
			}));
			rows.add(new Rows.Buttons("This goal", null, actions));
		}
		rows.add(Parts.section("Add a goal"));
		rows.add(new Rows.Text("Search an item", "Any item with a market price", "Hyperion", 160, () -> query, v -> query = v).input());
		rows.add(new Rows.Info(() -> results(screen)));
		rows.add(Parts.priceWarning());
		rows.add(Parts.section("Money"));
		rows.add(new Rows.Toggle("Count your purse", null, () -> c.countPurse, v -> c.countPurse = v));
		rows.add(new Rows.Number("Bank and other savings", "Type it in, for example 250m", "coins", () -> c.bank, v -> c.bank = (long) v));
		rows.add(new Rows.Number("Coins per hour", "0 uses your measured profit", "/h", () -> c.manualPerHour, v -> c.manualPerHour = (int) Math.min(Integer.MAX_VALUE, v)));
		rows.add(Parts.panel("goals", "Goals panel", "Every goal with a progress bar"));
	}
}
