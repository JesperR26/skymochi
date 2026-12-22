package dev.skymochi.hud;

import dev.skymochi.config.Look;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.dungeon.ChestValue;
import dev.skymochi.dungeon.DungeonTracker;
import dev.skymochi.gui.Theme;
import dev.skymochi.mixin.ContainerScreenAccessor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/** Profit list beside dungeon and Kuudra reward chests. */
public final class ChestOverlay {
	private ChestOverlay() {
	}

	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g) {
		List<ChestValue.Chest> chests = DungeonTracker.shown();
		if (chests.isEmpty()) return;
		Look l = Theme.look();
		record Line(String left, int color, String right, int rightColor) {
		}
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
		int w = 90;
		for (Line x : lines) w = Math.max(w, Theme.width(x.left) + Theme.width(x.right) + 20);
		w = Math.min(w, 190);
		int h = lines.size() * 11 + 20;
		ContainerScreenAccessor pos = (ContainerScreenAccessor) screen;
		int x = pos.skymochi$left() + pos.skymochi$width() + 6;
		// No room on the right: use the left side.
		if (x + w > screen.width) x = Math.max(2, pos.skymochi$left() - w - 6);
		int y = pos.skymochi$top();
		Theme.panel(g, x, y, w, h, l.hudBackground | 0xE0000000);
		Theme.hudText(g, "Chest Profit", x + 6, y + 5, l.hudTitle);
		int yy = y + 17;
		for (Line n : lines) {
			int rw = Theme.width(n.right);
			Theme.hudText(g, Theme.cut(n.left, w - 18 - rw), x + 6, yy, n.color);
			if (rw > 0) Theme.hudText(g, n.right, x + w - 6 - rw, yy, n.rightColor);
			yy += 11;
		}
	}
}
