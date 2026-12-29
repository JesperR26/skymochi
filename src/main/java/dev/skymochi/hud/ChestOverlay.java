package dev.skymochi.hud;

import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.dungeon.ChestValue;
import dev.skymochi.dungeon.DungeonTracker;
import dev.skymochi.gui.Theme;
import dev.skymochi.mixin.ContainerScreenAccessor;
import dev.skymochi.rng.MeterProfit;
import dev.skymochi.rng.RngMeters;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Profit list beside reward chests and RNG meters. */
public final class ChestOverlay {
	private static final int MOST = 16;

	private record Line(String left, int color, String right, int rightColor) {
	}

	private ChestOverlay() {
	}

	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
		List<ChestValue.Chest> chests = DungeonTracker.shown();
		if (!chests.isEmpty()) {
			draw(screen, g, "Chest Profit", chests(chests));
		} else if (Config.get().rng.menu && !RngMeters.open().isEmpty()) {
			MeterProfit m = MeterProfit.of(RngMeters.open());
			if (m != null) draw(screen, g, m.runsPerHour() > 0 ? "Profit per hour, time to get it" : "Profit per " + m.unit(), meter(m));
		}
	}

	/** What you earn with each item selected, best first. The selected one is always in the list. */
	private static List<Line> meter(MeterProfit m) {
		Look l = Theme.look();
		if (!Prices.ready()) return List.of(new Line("Waiting for prices", l.muted, "", 0));
		List<Line> lines = new ArrayList<>();
		int rank = 0;
		for (RngMeters.Choice c : m.choices()) {
			boolean selected = c.name().equals(m.meter().selected);
			if (++rank > MOST && !selected) continue;
			double v = m.perRun(c);
			lines.add(new Line(c.name(), selected ? l.accent : l.hudText, m.text(c).replaceFirst("/h$| per .*", "") + (m.units().isEmpty() ? "" : "  " + m.time(c)), v >= 0 ? l.good : l.bad));
		}
		return lines;
	}

	private static List<Line> chests(List<ChestValue.Chest> chests) {
		Look l = Theme.look();
		List<Line> lines = new ArrayList<>();
		if (!Prices.ready()) lines.add(new Line("Waiting for prices", l.muted, "", 0));
		if (chests.size() == 1) {
			ChestValue.Chest c = chests.getFirst();
			for (ChestValue.Item i : c.items) {
				lines.add(new Line((i.count() > 1 ? i.count() + "x " : "") + i.name(), l.hudText, i.id().isEmpty() ? "?" : Txt.compact(i.value()), l.subtextOnHud()));
			}
			lines.add(new Line("Cost", l.subtextOnHud(), "-" + Txt.compact(c.coins + c.extraCost), l.bad));
			lines.add(new Line("Profit", l.hudText, Txt.compact(c.profit()), c.profit() >= 0 ? l.good : l.bad));
		} else {
			boolean first = true;
			for (ChestValue.Chest c : chests) {
				boolean best = first && !c.opened && c.profit() > 0;
				lines.add(new Line(c.name + (c.opened ? " (opened)" : best ? " (best)" : ""), best ? l.good : l.hudText, Txt.compact(c.profit()) + (c.unknown ? "?" : ""),
					c.profit() >= 0 ? l.good : l.bad));
				first = false;
			}
		}
		return lines;
	}

	private static void draw(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, String title, List<Line> lines) {
		Look l = Theme.look();
		int w = Math.max(90, Theme.width(title) + 12);
		for (Line x : lines) w = Math.max(w, Theme.width(x.left) + Theme.width(x.right) + 20);
		int h = lines.size() * 11 + 20;
		ContainerScreenAccessor pos = (ContainerScreenAccessor) screen;
		int x = pos.skymochi$left() + pos.skymochi$width() + 6;
		w = Math.min(w, Math.clamp(screen.width - x - 2, 190, 240));
		// No room on the right: use the left side.
		if (x + w > screen.width) x = Math.max(2, pos.skymochi$left() - w - 6);
		int y = Math.max(2, Math.min(pos.skymochi$top(), screen.height - h - 2));
		Theme.panel(g, x, y, w, h, l.hudBackground | 0xE0000000);
		Theme.hudText(g, title, x + 6, y + 5, l.hudTitle);
		int yy = y + 17;
		for (Line n : lines) {
			int rw = Theme.width(n.right);
			Theme.hudText(g, Theme.cut(n.left, w - 18 - rw), x + 6, yy, n.color);
			if (rw > 0) Theme.hudText(g, n.right, x + w - 6 - rw, yy, n.rightColor);
			yy += 11;
		}
	}
}
