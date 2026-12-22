package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Txt;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import dev.skymochi.safari.Critters;
import dev.skymochi.safari.Safari;
import dev.skymochi.safari.SafariLog;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Items;

final class SafariTab extends Tab {
	SafariTab() {
		super("Safari", "Guaranteed catches, catch times and a checklist", Items.LEAD);
	}

	private static List<InfoLine> checklist(String biome) {
		List<InfoLine> out = new ArrayList<>();
		SafariLog log = Safari.log();
		for (Critters.Critter c : Critters.in(biome)) {
			int run = log.count(c.name());
			int all = Safari.totals().getOrDefault(c.name(), 0);
			String right = (run > 0 ? "this run at " + Txt.duration(log.caughtAt(c.name())) + ", " : "") + (all > 0 ? all + "x in total" : "not caught yet");
			out.add(InfoLine.of((all > 0 ? "+ " : "- ") + c.name(), all > 0 ? Parts.l().good : c.rarity().color == 0xFFFFFFFF ? Parts.l().text : c.rarity().color, right,
				all > 0 ? Parts.l().text : Parts.l().muted));
		}
		return out;
	}

	private static List<InfoLine> catches() {
		SafariLog log = Safari.log();
		List<InfoLine> out = new ArrayList<>();
		List<SafariLog.Catch> all = log.catches();
		for (int i = all.size() - 1; i >= Math.max(0, all.size() - 12); i--) {
			SafariLog.Catch c = all.get(i);
			out.add(Parts.line(c.critter() + (c.sparkling() ? " (sparkling)" : ""), "at " + Txt.duration((c.at() - log.started()) / 1000.0) + ", try " + c.tries()
				+ (c.afterThrow() > 0 ? ", took " + Txt.seconds(c.afterThrow()) : "")));
		}
		if (out.isEmpty()) out.add(Parts.quiet("Nothing caught this run"));
		return out;
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		Config.Safari c = Config.get().safari;
		rows.add(new Rows.Toggle("Catch widget", "Catch chance of the critter you look at, and when it is guaranteed", () -> c.widget, v -> c.widget = v));
		rows.add(new Rows.Toggle("Tell me when it is guaranteed", null, () -> c.alertGuaranteed, v -> c.alertGuaranteed = v));
		rows.add(new Rows.Toggle("Checklist panel", "Every critter of this run with its catch time", () -> c.checklist, v -> c.checklist = v));
		rows.add(new Rows.Toggle("Only list missing critters", null, () -> c.onlyMissing, v -> c.onlyMissing = v));
		rows.add(new Rows.Toggle("Always list every biome", "Off lists the biome you are in and counts the others", () -> c.allBiomes, v -> c.allBiomes = v));
		rows.add(Parts.layout(screen));
		rows.add(Parts.section("Catch chances"));
		rows.add(new Rows.Info(() -> {
			List<InfoLine> out = new ArrayList<>();
			for (Critters.Rarity r : Critters.Rarity.values()) {
				out.add(InfoLine.of(r.label, r.color == 0xFFFFFFFF ? Parts.l().text : r.color, Txt.percent(r.chance) + ", certain on hit " + r.guaranteed, Parts.l().text));
			}
			return out;
		}));
		rows.add(new Rows.Note("The mod works out failed tries from your capsules: one that does not come back without a catch was a failed try. Tries are counted per kind of critter and start over after a catch."));
		rows.add(Parts.section("This run"));
		rows.add(new Rows.Info(SafariTab::catches));
		for (String b : Critters.BIOMES) {
			rows.add(Parts.section(b));
			rows.add(new Rows.Info(() -> checklist(b)));
		}
	}
}
