package dev.skymochi.hud;

import dev.skymochi.config.Config;
import dev.skymochi.config.HudPos;
import dev.skymochi.config.Look;
import dev.skymochi.gui.Theme;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Drag panels around, scroll to resize them, right click to switch them on or off. */
public class HudEditScreen extends Screen {
	private static final int SNAP = 4;
	private final Screen parent;
	private HudWidget dragging;
	private HudWidget selected;
	private double grabDx;
	private double grabDy;
	private boolean snapX;
	private boolean snapY;
	private boolean showOff;
	private HudWidget hovered;

	public HudEditScreen(Screen parent) {
		super(Component.literal("Edit HUD Layout"));
		this.parent = parent;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
	}

	private boolean shown(HudWidget w) {
		return showOff || w.pos().on;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		Look l = Theme.look();
		g.fill(0, 0, width, height, 0x60000000);
		if (dragging != null) {
			g.fill(width / 2, 0, width / 2 + 1, height, snapX ? Theme.withAlpha(l.accent, 200) : 0x30FFFFFF);
			g.fill(0, height / 2, width, height / 2 + 1, snapY ? Theme.withAlpha(l.accent, 200) : 0x30FFFFFF);
		}
		HudWidget hover = dragging != null ? dragging : at(mouseX, mouseY);
		hovered = hover;
		for (HudWidget w : Hud.all()) {
			if (!shown(w)) continue;
			w.draw(g, width, height, true, delta);
			int x = w.x(width, true);
			int y = w.y(height, true);
			int color = !w.pos().on ? l.bad : w == hover || w == selected ? l.accent : Theme.withAlpha(l.accent, 90);
			Theme.border(g, x - 1, y - 1, w.width(true) + 2, w.height(true) + 2, color);
		}
		if (hover != null) {
			String label = hover.name + "  " + Math.round(hover.pos().scale * 100) + "%" + (hover.pos().on ? "" : "  (off)");
			int x = Math.clamp(hover.x(width, true), 0, Math.max(0, width - Theme.width(label)));
			int y = hover.y(height, true) - 11;
			Theme.hudText(g, label, x, y < 0 ? hover.y(height, true) + hover.height(true) + 3 : y, l.hudText);
		}
		List<String> hints = List.of("Drag to move, scroll to resize, right click for on or off",
			"R resets the panel under the mouse, H " + (showOff ? "hides" : "shows") + " switched-off panels, Esc when done");
		int hw = 0;
		for (String s : hints) hw = Math.max(hw, Theme.width(s));
		hw += 16;
		int hx = (width - hw) / 2;
		int hy = dragging != null || mouseY < 50 ? height - 38 : 8;
		Theme.panel(g, hx, hy, hw, 30, l.panel);
		Theme.text(g, hints.get(0), hx + 8, hy + 5, l.text);
		Theme.text(g, hints.get(1), hx + 8, hy + 17, l.subtext);
	}

	private HudWidget at(double mx, double my) {
		List<HudWidget> all = Hud.all();
		for (int i = all.size() - 1; i >= 0; i--) {
			HudWidget w = all.get(i);
			if (!shown(w)) continue;
			int x = w.x(width, true);
			int y = w.y(height, true);
			if (mx >= x && mx < x + w.width(true) && my >= y && my < y + w.height(true)) return w;
		}
		return null;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		HudWidget w = at(event.x(), event.y());
		selected = w;
		if (w == null) return super.mouseClicked(event, doubleClick);
		if (event.button() == 1) {
			w.pos().on = !w.pos().on;
			if (!w.pos().on) showOff = true;
			return true;
		}
		dragging = w;
		grabDx = event.x() - w.x(width, true);
		grabDy = event.y() - w.y(height, true);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging == null) return super.mouseDragged(event, dx, dy);
		HudPos p = dragging.pos();
		int w = dragging.width(true);
		int h = dragging.height(true);
		double nx = event.x() - grabDx;
		double ny = event.y() - grabDy;
		snapX = Math.abs(nx + w / 2.0 - width / 2.0) < SNAP;
		snapY = Math.abs(ny + h / 2.0 - height / 2.0) < SNAP;
		p.x = snapX ? 0.5F : frac(nx, width - w);
		p.y = snapY ? 0.5F : frac(ny, height - h);
		return true;
	}

	private static float frac(double pos, int range) {
		return range <= 0 ? 0.0F : (float) Math.clamp(pos / range, 0.0, 1.0);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		dragging = null;
		snapX = snapY = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		HudWidget w = dragging != null ? dragging : at(mx, my);
		if (w == null) return false;
		w.pos().scale = Math.clamp(w.pos().scale + (float) scrollY * 0.05F, 0.3F, 4.0F);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.key() == 82) {
			HudWidget w = hovered != null ? hovered : selected;
			if (w != null) w.reset();
			return true;
		}
		if (event.key() == 72) {
			showOff = !showOff;
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		Config.save();
		minecraft.gui.setScreen(parent);
	}
}
