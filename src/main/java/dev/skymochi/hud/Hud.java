package dev.skymochi.hud;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;

/** Every HUD panel, in drawing order. */
public final class Hud {
	private static final List<HudWidget> WIDGETS = new ArrayList<>();

	private Hud() {
	}

	public static void add(HudWidget w) {
		WIDGETS.add(w);
	}

	public static List<HudWidget> all() {
		return WIDGETS;
	}

	public static HudWidget find(String id) {
		for (HudWidget w : WIDGETS) {
			if (w.id.equals(id)) return w;
		}
		return null;
	}

	public static boolean isOn(String id) {
		HudWidget w = find(id);
		return w != null && w.pos().on;
	}

	public static void setOn(String id, boolean on) {
		HudWidget w = find(id);
		if (w != null) w.pos().on = on;
	}

	public static void render(GuiGraphicsExtractor g, float partialTick) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Screen screen = mc.gui.screen();
		if (screen instanceof HudEditScreen) return;
		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();
		boolean covered = screen != null && !(screen instanceof ChatScreen);
		for (HudWidget w : WIDGETS) {
			if (!w.pos().on || covered && w.hideInScreens()) continue;
			if (w.active()) w.draw(g, sw, sh, false, partialTick);
		}
	}
}
