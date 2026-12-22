package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Txt;
import dev.skymochi.fishing.Trophy;
import dev.skymochi.fishing.TrophyLog;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Items;

final class FishingTab extends Tab {
	private static final String[] TIERS = {"none", "bronze", "silver", "gold", "diamond"};
	private static boolean frog;

	FishingTab() {
		super("Trophy Fishing", "The spot that gives the most at once", Items.FISHING_ROD);
	}

	private static List<InfoLine> spots() {
		List<InfoLine> out = new ArrayList<>();
		int rank = 0;
		for (Trophy.Spot s : TrophyLog.spots(frog)) {
			if (++rank > 6) break;
			out.add(InfoLine.of(rank + ". " + s.place(), rank == 1 ? Parts.l().accent : Parts.l().text, s.fish().size() + (s.fish().size() == 1 ? " kind" : " kinds"),
				rank == 1 ? Parts.l().accent : Parts.l().subtext));
			out.add(Parts.quiet("    " + String.join(", ", Trophy.names(s.fish()))));
			if (!s.setup().isEmpty()) out.add(InfoLine.of("    Use: " + String.join(", ", s.setup()), Parts.l().warn));
		}
		if (out.isEmpty()) out.add(Parts.quiet("Nothing left to catch with these boxes"));
		return out;
	}

	private static List<InfoLine> log() {
		List<InfoLine> out = new ArrayList<>();
		int goal = Config.get().fishing.minTier - 1;
		for (Trophy.Fish f : frog ? Trophy.FROGS : Trophy.FISH) {
			int best = TrophyLog.best(f.name());
			int left = goal >= 2 ? TrophyLog.pityLeft(f.name(), goal, frog) : 0;
			String right = "best " + TIERS[best] + ", " + TrophyLog.total(f.name()) + " caught" + (left > 0 ? ", " + TIERS[goal + 1] + " in at most " + left : "");
			out.add(InfoLine.of(f.name(), best > goal ? Parts.l().good : Parts.l().text, right, Parts.l().subtext));
			out.add(Parts.quiet("    " + f.tip() + (f.chance() > 0 ? ", " + Txt.percent(f.chance() / 100) : "")));
		}
		return out;
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		Config.Fishing c = Config.get().fishing;
		rows.add(new Rows.Cycle("Show", null, () -> List.of("Trophy fish", "Trophy frogs"), () -> frog ? 1 : 0, v -> {
			frog = v == 1;
			screen.refresh();
		}));
		rows.add(Parts.section("Best spots"));
		rows.add(new Rows.Info(FishingTab::spots));
		rows.add(Parts.section("Narrow it down"));
		rows.add(new Rows.Chips(frog ? "Frogs you want" : "Fish you want", "Nothing ticked means all of them", Trophy.names(frog ? Trophy.FROGS : Trophy.FISH), s -> s,
			frog ? c.wantFrogs : c.wantFish, Config::save));
		rows.add(new Rows.Chips("What you have or can do", "Tick everything you are ready to use", frog ? Trophy.FROG_NEEDS : Trophy.FISH_NEEDS, s -> s, c.have, Config::save));
		rows.add(new Rows.Toggle("Only what I still miss", "Leaves out everything that reached the tier below", () -> c.onlyMissing, v -> c.onlyMissing = v));
		rows.add(new Rows.Cycle("Goal tier", null, () -> List.of("Bronze", "Silver", "Gold", "Diamond"), () -> c.minTier - 1, v -> c.minTier = v + 1));
		rows.add(Parts.section("Your log"));
		rows.add(new Rows.Note("Counts every trophy you catch. Open the trophy menu once to add what you caught before."));
		rows.add(new Rows.Info(FishingTab::log));
		rows.add(Parts.section("Panel"));
		rows.add(Parts.panel("fishing", "Trophy panel", "Best spot and what you can catch there, while you fish"));
		rows.add(new Rows.Toggle("Golden Fish timer", null, () -> c.goldenTimer, v -> c.goldenTimer = v));
	}
}
