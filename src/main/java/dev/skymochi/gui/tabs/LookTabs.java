package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.gui.Backgrounds;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Tab;
import dev.skymochi.gui.Theme;
import dev.skymochi.hud.AlertHud;
import dev.skymochi.hud.Hud;
import dev.skymochi.hud.HudWidget;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.util.Util;

final class LookTabs {
	private LookTabs() {
	}

	static final class Zoom extends Tab {
		Zoom() {
			super("Zoom", "Zoom in while you aim an Etherwarp");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Zoom c = Config.get().zoom;
			rows.add(new Rows.Toggle("Etherwarp zoom", "With an Aspect of the Void or End that has Etherwarp, or the Conduit", () -> c.etherwarp, v -> c.etherwarp = v));
			rows.add(new Rows.Toggle("Only while sneaking", "Etherwarp needs sneaking, so normal teleports stay unzoomed", () -> c.requireSneak, v -> c.requireSneak = v));
			rows.add(new Rows.Slider("Zoom", null, 110, 1000, 10, () -> c.percent, v -> c.percent = v, v -> v / 100.0 + "x"));
			rows.add(new Rows.Toggle("Smooth", "Glides in and out", () -> c.smooth, v -> c.smooth = v));
			rows.add(new Rows.Toggle("Slower mouse", "Keeps aiming as easy as without zoom", () -> c.slowMouse, v -> c.slowMouse = v));
			rows.add(new Rows.KeyBind("Zoom key", "Zoom with any item while you hold this", () -> c.key, v -> c.key = v));
		}
	}

	static final class Panels extends Tab {
		Panels() {
			super("HUD & Alerts", "Every panel in one place");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			rows.add(Parts.layout(screen));
			rows.add(Parts.section("Panels"));
			for (HudWidget w : Hud.all()) {
				rows.add(new Rows.DropRow(w.name, () -> "Size " + Math.round(w.pos().scale * 100) + "%", () -> Hud.isOn(w.id), v -> Hud.setOn(w.id, v), w::reset));
			}
			Config.Alerts a = Config.get().alerts;
			rows.add(Parts.section("Alerts"));
			rows.add(new Rows.Toggle("On screen", null, () -> a.onScreen, v -> a.onScreen = v));
			rows.add(new Rows.Toggle("Sound", null, () -> a.sound, v -> a.sound = v));
			rows.add(new Rows.Toggle("Chat message", null, () -> a.chat, v -> a.chat = v));
			rows.add(new Rows.Slider("Stay for", null, 1, 15, 1, () -> a.seconds, v -> a.seconds = v, v -> v + "s"));
			rows.add(new Rows.Button("Try an alert", null, "Test", () -> AlertHud.good("Worth it", "Jasper shaft with 3 corpses")));
		}
	}

	static final class Appearance extends Tab {
		Appearance() {
			super("Appearance", "Colors, font, background and shapes");
		}

		private static void color(List<Rows.Row> rows, String name, IntSupplier get, IntConsumer set) {
			rows.add(new Rows.Color(name, get, v -> {
				set.accept(v);
				Theme.look().preset = "Custom";
			}));
		}

		private static void background(List<Rows.Row> rows, MainScreen screen, Look l) {
			rows.add(Parts.section("Background"));
			rows.add(new Rows.Buttons("Your own picture", () -> "Any PNG or JPG. You can also drop one on this window",
				List.of(new Rows.Action("Choose picture", () -> Backgrounds.choose(screen)), new Rows.Action("Folder", () -> Util.getPlatform().openPath(Backgrounds.dir())))));
			rows.add(new Rows.Dropdown("Background", null, () -> List.of("One color", "Gradient", "Picture"), () -> l.background, v -> {
				l.background = v;
				screen.refresh();
			}));
			if (l.background == 1) {
				color(rows, "Gradient top", () -> l.gradientTop, v -> l.gradientTop = v);
				color(rows, "Gradient bottom", () -> l.gradientBottom, v -> l.gradientBottom = v);
			} else if (l.background == 2) {
				List<String> images = Backgrounds.list();
				if (images.isEmpty()) rows.add(new Rows.Note("There are no pictures yet. Choose one above."));
				else rows.add(new Rows.Dropdown("Picture", null, () -> images, () -> Math.max(0, images.indexOf(l.image)), v -> l.image = images.get(v)));
				rows.add(new Rows.Slider("Darken picture", "Keeps text readable", 0, 100, 5, () -> l.imageDim, v -> l.imageDim = v, v -> v + "%"));
			}
			rows.add(new Rows.Slider("Dim the game behind", null, 0, 100, 5, () -> l.backdrop, v -> l.backdrop = v, v -> v + "%"));
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Look l = Theme.look();
			List<String> presets = new ArrayList<>(Theme.PRESETS.keySet());
			rows.add(new Rows.Dropdown("Theme", "A starting point. Change anything below", () -> {
				List<String> o = new ArrayList<>(presets);
				if (!presets.contains(l.preset)) o.add("Custom");
				return o;
			}, () -> presets.contains(l.preset) ? presets.indexOf(l.preset) : presets.size(), v -> {
				if (v < presets.size()) Theme.applyPreset(presets.get(v));
				screen.refresh();
			}));

			background(rows, screen, l);

			rows.add(Parts.section("Font"));
			List<String> fonts = new ArrayList<>(Theme.FONTS.keySet());
			rows.add(new Rows.Dropdown("Font", "Used in the menu and on the HUD", () -> {
				List<String> o = new ArrayList<>(Theme.FONTS.values());
				if (!fonts.contains(l.font)) o.add("Custom");
				return o;
			}, () -> fonts.contains(l.font) ? fonts.indexOf(l.font) : fonts.size(), v -> {
				if (v < fonts.size()) l.font = fonts.get(v);
			}));
			rows.add(new Rows.Text("Font from a resource pack", "Its id, for example mypack:myfont", "minecraft:default", 150, () -> l.font, v -> l.font = v));
			rows.add(new Rows.Toggle("Text shadow in the menu", null, () -> l.menuShadow, v -> l.menuShadow = v));
			rows.add(new Rows.Toggle("Text shadow on the HUD", null, () -> l.hudShadow, v -> l.hudShadow = v));

			rows.add(Parts.section("Menu colors"));
			color(rows, "Accent", () -> l.accent, v -> l.accent = v);
			color(rows, "Second accent", () -> l.accent2, v -> l.accent2 = v);
			color(rows, "Window", () -> l.panel, v -> l.panel = v);
			color(rows, "Sidebar", () -> l.sidebar, v -> l.sidebar = v);
			color(rows, "Cards", () -> l.card, v -> l.card = v);
			color(rows, "Cards under the mouse", () -> l.cardHover, v -> l.cardHover = v);
			color(rows, "Lines", () -> l.line, v -> l.line = v);
			color(rows, "Controls", () -> l.control, v -> l.control = v);
			color(rows, "Text", () -> l.text, v -> l.text = v);
			color(rows, "Descriptions", () -> l.subtext, v -> l.subtext = v);
			color(rows, "Faint text", () -> l.muted, v -> l.muted = v);
			color(rows, "Good", () -> l.good, v -> l.good = v);
			color(rows, "Careful", () -> l.warn, v -> l.warn = v);
			color(rows, "Bad", () -> l.bad, v -> l.bad = v);

			rows.add(Parts.section("HUD"));
			rows.add(new Rows.Toggle("Panel background", null, () -> l.hudBackgroundOn, v -> l.hudBackgroundOn = v));
			rows.add(new Rows.Toggle("Panel border", null, () -> l.hudBorder, v -> l.hudBorder = v));
			rows.add(new Rows.Toggle("Accent stripe", null, () -> l.hudStripe, v -> l.hudStripe = v));
			color(rows, "Panel background color", () -> l.hudBackground, v -> l.hudBackground = v);
			color(rows, "Panel title", () -> l.hudTitle, v -> l.hudTitle = v);
			color(rows, "Panel text", () -> l.hudText, v -> l.hudText = v);

			rows.add(Parts.section("Shape"));
			rows.add(new Rows.Dropdown("Corners", null, () -> List.of("Square", "Slightly round", "Round"), () -> l.corners, v -> l.corners = v));
			rows.add(new Rows.Toggle("Window border", null, () -> l.menuBorder, v -> l.menuBorder = v));
			rows.add(new Rows.Toggle("Animations", null, () -> l.animations, v -> l.animations = v));
			rows.add(new Rows.Slider("Menu width", null, 380, 900, 10, () -> l.menuWidth, v -> l.menuWidth = v, v -> "" + v));
			rows.add(new Rows.Slider("Menu height", null, 220, 600, 10, () -> l.menuHeight, v -> l.menuHeight = v, v -> "" + v));
			rows.add(new Rows.Text("Chat prefix", "In front of messages from the mod", "SkyMochi", 110, () -> l.prefix, v -> l.prefix = v));
		}
	}
}
