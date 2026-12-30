package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.fishing.TrophyLog;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import dev.skymochi.hud.Hud;
import dev.skymochi.rng.RngMeters;
import dev.skymochi.session.Session;
import dev.skymochi.session.SessionEngine;
import dev.skymochi.skills.Skills;
import dev.skymochi.update.UpdateScreen;
import dev.skymochi.update.Updates;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;

/** The first page: what is going on, what still needs a click, and the panels most people use. */
final class HomeTab extends Tab {
	HomeTab() {
		super("Home", "Type anywhere to search every setting");
	}

	private static List<InfoLine> now(MainScreen screen) {
		Session s = SessionEngine.session();
		double profit = s.profit(Prices::sell);
		List<InfoLine> out = new ArrayList<>();
		out.add(link("Now tracking", SessionEngine.activity().label + (SessionEngine.paused() ? " (paused)" : ""), Parts.l().text, "Session", screen));
		out.add(Parts.line("Time", Txt.duration(s.activeMs / 1000.0)));
		out.add(Parts.money("Profit per hour", s.perHour(profit)));
		return out;
	}

	/** Takes no room while this is the newest version. */
	private static List<InfoLine> update(MainScreen screen) {
		Updates.Release r = Updates.available();
		return r == null ? List.of() : List.of(new InfoLine(null, "Update available", Parts.l().accent, "SkyMochi " + r.version() + ", click to get it", Parts.l().text,
			() -> Minecraft.getInstance().gui.setScreen(new UpdateScreen(screen, r))));
	}

	private static InfoLine link(String left, String right, int color, String page, MainScreen screen) {
		return new InfoLine(null, left, Parts.l().subtext, right, color, () -> screen.open(page));
	}

	private static void step(List<InfoLine> out, boolean done, String what, String how, String page, MainScreen screen) {
		if (!done) out.add(new InfoLine(null, what, Parts.l().text, how, Parts.l().warn, () -> screen.open(page)));
	}

	/** Only what is still missing, so the list gets shorter until it is gone. */
	private static List<InfoLine> setup(MainScreen screen) {
		List<InfoLine> out = new ArrayList<>();
		Config c = Config.get();
		step(out, !c.enabled || !c.swapKey.equals("key.keyboard.unknown"), "Swap loadouts with one key", "Pick a key", "Loadouts", screen);
		step(out, Sky.stat("Magic Find", -1) >= 0, "Live Magic Find", "Stats widget in /tab", "Overdue", screen);
		step(out, Sky.stat("Mining Speed", -1) >= 0, "Live Mining Speed", "Stats widget in /tab", "Tick Speed", screen);
		step(out, Skills.all().values().stream().anyMatch(p -> p.level >= 0), "Skill levels", "Open /skills once", "Skills", screen);
		step(out, RngMeters.all().values().stream().anyMatch(m -> !m.selected.isEmpty()), "RNG meter item", "Open your RNG meter once", "Dungeons", screen);
		step(out, !TrophyLog.empty(), "Trophy fish log", "Open Odger's menu once", "Trophy Fishing", screen);
		if (out.isEmpty()) out.add(Parts.quiet("All done"));
		return out;
	}

	@Override
	public void build(List<Rows.Row> rows, MainScreen screen) {
		rows.add(new Rows.Info(() -> update(screen)));
		rows.add(new Rows.Info(() -> now(screen)));
		rows.add(Parts.priceWarning());
		rows.add(Parts.section("Panels on screen"));
		for (String id : List.of("session", "goals", "rng", "overdue", "armor", "pet")) {
			rows.add(new Rows.Toggle(Hud.find(id).name, null, () -> Hud.isOn(id), v -> Hud.setOn(id, v)).half());
		}
		rows.add(Parts.layout(screen));
		rows.add(Parts.section("Get more out of it"));
		rows.add(new Rows.Info(() -> setup(screen)));
		rows.add(Parts.section("Good to know"));
		rows.add(new Rows.Note("Every setting you changed has a small round arrow behind its name that puts it back to normal. Click a heading to fold it away. "
			+ "While the mouse is on a slider, the arrow keys move it one step."));
	}
}
