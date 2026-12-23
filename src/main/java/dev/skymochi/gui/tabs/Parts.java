package dev.skymochi.gui.tabs;

import dev.skymochi.config.HudPos;
import dev.skymochi.config.Look;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Theme;
import dev.skymochi.hud.Hud;
import dev.skymochi.hud.HudEditScreen;
import java.util.List;
import net.minecraft.client.Minecraft;

/** Rows that several pages share. */
final class Parts {
	private Parts() {
	}

	static Look l() {
		return Theme.look();
	}

	static Rows.Row section(String s) {
		return new Rows.Section(s);
	}

	/** A section that starts folded, for what most people never need. */
	static Rows.Row closed(String s) {
		return new Rows.Section(s, true);
	}

	/** Shows or hides one HUD panel. */
	static Rows.Row panel(String id, String label, String desc) {
		return new Rows.Toggle(label, desc, () -> Hud.isOn(id), v -> Hud.setOn(id, v));
	}

	static Rows.Row layout(MainScreen screen) {
		return new Rows.Button("Position and size", "Drag to move, scroll to resize", "Edit layout", () -> Minecraft.getInstance().gui.setScreen(new HudEditScreen(screen)));
	}

	static Rows.Row size(String id) {
		HudPos p = Hud.find(id).pos();
		return new Rows.Slider("Size", null, 30, 400, 5, () -> Math.round(p.scale * 100), v -> p.scale = v / 100.0F, v -> v + "%");
	}

	/** Says why values are missing. Takes no room once there are prices. */
	static Rows.Row priceWarning() {
		return new Rows.Info(() -> Prices.ready() ? List.of() : List.of(Rows.InfoLine.of("Prices", l().warn, Prices.status(), l().warn)));
	}

	static Rows.Row prices() {
		return new Rows.Info(() -> List.of(Rows.InfoLine.of("Prices", Prices.status())));
	}

	static Rows.InfoLine money(String label, double v) {
		return Rows.InfoLine.of(label, l().subtext, Txt.compact(v), v < 0 ? l().bad : v > 0 ? l().good : l().text);
	}

	static Rows.InfoLine line(String label, String value) {
		return Rows.InfoLine.of(label, value);
	}

	static Rows.InfoLine quiet(String s) {
		return Rows.InfoLine.of(s, l().muted);
	}

	static String hours(double h) {
		return Double.isInfinite(h) || Double.isNaN(h) ? "-" : Txt.duration(h * 3600);
	}
}
