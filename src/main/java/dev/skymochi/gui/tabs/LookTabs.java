package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.config.View;
import dev.skymochi.gui.Backgrounds;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Pictures;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Tab;
import dev.skymochi.gui.Theme;
import dev.skymochi.hud.AlertHud;
import dev.skymochi.hud.Hud;
import dev.skymochi.hud.HudWidget;
import dev.skymochi.world.Limits;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

final class LookTabs {
	private LookTabs() {
	}

	static final class Camera extends Tab {
		Camera() {
			super("Camera", "Zoom, and where the camera is in F5");
		}

		@Override
		public boolean showsGame() {
			return true;
		}

		private static void thirdPerson(List<Rows.Row> rows, MainScreen screen) {
			View c = Config.get().view;
			rows.add(Parts.section("F5"));
			rows.add(new Rows.Slider("Distance", null, View.NEAR, View.FAR, 5, () -> c.distance, v -> c.distance = v, v -> v / 10.0 + " blocks"));
			rows.add(new Rows.Info(() -> Limits.shortCamera() ? List.of(Rows.InfoLine.of("On Hypixel it stops at 4 blocks, so you never see more than others", Parts.l().warn)) : List.of()));
			rows.add(new Rows.Toggle("Scroll to move it", "While you hold the key below. Going back to first person puts it back", () -> c.scroll, v -> {
				c.scroll = v;
				screen.refresh();
			}));
			if (c.scroll) rows.add(new Rows.KeyBind("Key to scroll with", null, () -> c.scrollKey, v -> c.scrollKey = v));
			rows.add(new Rows.Dropdown("F5 goes to", null, () -> List.of("Both views", "Only behind you", "Only the front"),
				() -> c.skipFront ? 1 : c.skipBehind ? 2 : 0, v -> {
					c.skipFront = v == 1;
					c.skipBehind = v == 2;
				}));
			rows.add(new Rows.Dropdown("Crosshair", null, () -> List.of("Only in first person", "Also from behind", "Always", "Never"), () -> c.crosshair, v -> c.crosshair = v));
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config.Zoom c = Config.get().zoom;
			rows.add(Parts.section("Zoom"));
			rows.add(new Rows.Toggle("Etherwarp zoom", "With an Aspect of the Void or End that has Etherwarp, or the Conduit", () -> c.etherwarp, v -> c.etherwarp = v));
			rows.add(new Rows.Toggle("Only while sneaking", "Etherwarp needs sneaking, so normal teleports stay unzoomed", () -> c.requireSneak, v -> c.requireSneak = v));
			rows.add(new Rows.Slider("Zoom", null, 110, 1000, 10, () -> c.percent, v -> c.percent = v, v -> v / 100.0 + "x"));
			rows.add(new Rows.Toggle("Smooth", "Glides in and out", () -> c.smooth, v -> c.smooth = v));
			rows.add(new Rows.Toggle("Slower mouse", "Keeps aiming as easy as without zoom", () -> c.slowMouse, v -> c.slowMouse = v));
			rows.add(new Rows.KeyBind("Zoom key", "Zoom with any item while you hold this", () -> c.key, v -> c.key = v));
			thirdPerson(rows, screen);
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
				rows.add(new Rows.DropRow(w.name, null, () -> Hud.isOn(w.id), v -> Hud.setOn(w.id, v), w::reset).onlyWhen(w::moved).half());
			}
			Config.Alerts a = Config.get().alerts;
			rows.add(Parts.section("Alerts"));
			rows.add(new Rows.Toggle("On screen", null, () -> a.onScreen, v -> a.onScreen = v).half());
			rows.add(new Rows.Toggle("Sound", null, () -> a.sound, v -> a.sound = v).half());
			rows.add(new Rows.Toggle("Chat message", null, () -> a.chat, v -> a.chat = v).half());
			rows.add(new Rows.Slider("Stay for", null, 1, 15, 1, () -> a.seconds, v -> a.seconds = v, v -> v + "s").half());
			rows.add(new Rows.Button("Try an alert", null, "Test", () -> AlertHud.good("Worth it", "Jasper shaft with 3 corpses")));
			rows.add(new Rows.Toggle("Tell me about updates", "When a new version of SkyMochi is on GitHub", () -> a.updates, v -> {
				a.updates = v;
				a.skippedUpdate = "";
			}));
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
			rows.add(new Rows.Dropdown("Background", null, () -> List.of("One color", "Gradient", "Picture"), () -> l.background, v -> {
				if (v == 2 && l.image.isEmpty()) Backgrounds.select(Backgrounds.list().getFirst());
				l.background = v;
				screen.refresh();
			}));
			if (l.background == 1) {
				color(rows, "Gradient top", () -> l.gradientTop, v -> l.gradientTop = v);
				color(rows, "Gradient bottom", () -> l.gradientBottom, v -> l.gradientBottom = v);
			}
			List<Rows.Tile> tiles = new ArrayList<>();
			for (String name : Backgrounds.list()) {
				tiles.add(new Rows.Tile(Backgrounds.title(name), () -> l.background == 2 && l.image.equals(name), (g, x, y, w, h) -> Backgrounds.thumbnail(g, name, x, y, w, h), b -> {
					Backgrounds.select(name);
					screen.refresh();
				}));
			}
			tiles.add(new Rows.Tile("Add your own picture", () -> false, null, b -> Pictures.choose("Choose a background picture", f -> {
				if (Backgrounds.use(f)) screen.refresh();
			})));
			rows.add(new Rows.Tiles(64, 40, false, tiles));
			if (l.background == 2) {
				rows.add(new Rows.Dropdown("Show", null, () -> List.of("Fill the window", "Whole picture"), () -> l.imageFit, v -> l.imageFit = v).half());
				rows.add(new Rows.Slider("Darken", null, 0, 100, 5, () -> l.imageDim, v -> l.imageDim = v, v -> v + "%").half());
				rows.add(new Rows.Slider("Left to right", null, 0, 100, 1, () -> l.imageX, v -> l.imageX = v, v -> v + "%").half());
				rows.add(new Rows.Slider("Up and down", null, 0, 100, 1, () -> l.imageY, v -> l.imageY = v, v -> v + "%").half());
				rows.add(new Rows.Slider("See-through cards", null, 0, 90, 5, () -> l.seeThrough, v -> l.seeThrough = v, v -> v + "%"));
				if (!Backgrounds.isPreset(l.image)) {
					rows.add(new Rows.Button("Remove " + l.image, null, "Remove", () -> {
						Backgrounds.remove(l.image);
						screen.refresh();
					}).confirm());
				}
			}
			rows.add(new Rows.Slider("Dim the game behind", null, 0, 100, 5, () -> l.backdrop, v -> l.backdrop = v, v -> v + "%"));
		}

		/** Every theme as a tiny menu in its own colors. */
		private static Rows.Row themes(MainScreen screen) {
			List<Rows.Tile> tiles = new ArrayList<>();
			for (String name : Theme.PRESETS.keySet()) {
				Look t = new Look();
				Theme.PRESETS.get(name).accept(t);
				tiles.add(new Rows.Tile(name, () -> Theme.look().preset.equals(name), (g, x, y, w, h) -> {
					g.fillGradient(x, y, x + w, y + h, t.gradientTop | 0xFF000000, t.gradientBottom | 0xFF000000);
					g.fill(x, y, x + 12, y + h, t.sidebar | 0xFF000000);
					g.fill(x + 3, y + 4, x + 9, y + 6, t.accent);
					for (int i = 0; i < 2; i++) {
						g.fill(x + 15, y + 4 + i * 10, x + w - 3, y + 12 + i * 10, t.card);
						g.fill(x + 17, y + 7 + i * 10, x + 28, y + 9 + i * 10, t.text);
						g.fill(x + w - 12, y + 6 + i * 10, x + w - 5, y + 10 + i * 10, i == 0 ? t.accent : t.control);
					}
				}, b -> {
					Theme.applyPreset(name);
					screen.refresh();
				}));
			}
			return new Rows.Tiles(48, 26, true, tiles);
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Look l = Theme.look();
			rows.add(Parts.section("Theme"));
			rows.add(themes(screen));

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
			rows.add(new Rows.Toggle("Shadow in the menu", null, () -> l.menuShadow, v -> l.menuShadow = v).half());
			rows.add(new Rows.Toggle("Shadow on the HUD", null, () -> l.hudShadow, v -> l.hudShadow = v).half());

			rows.add(Parts.closed("Menu colors"));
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

			rows.add(Parts.section("Panels on screen"));
			rows.add(new Rows.Toggle("Panel background", null, () -> l.hudBackgroundOn, v -> l.hudBackgroundOn = v));
			rows.add(new Rows.Toggle("Panel border", null, () -> l.hudBorder, v -> l.hudBorder = v).half());
			rows.add(new Rows.Toggle("Accent stripe", null, () -> l.hudStripe, v -> l.hudStripe = v).half());
			color(rows, "Panel background color", () -> l.hudBackground, v -> l.hudBackground = v);
			color(rows, "Panel title", () -> l.hudTitle, v -> l.hudTitle = v);
			color(rows, "Panel text", () -> l.hudText, v -> l.hudText = v);

			rows.add(Parts.section("Shape"));
			rows.add(new Rows.Dropdown("Corners", null, () -> List.of("Square", "Slightly round", "Round"), () -> l.corners, v -> l.corners = v));
			rows.add(new Rows.Toggle("Window border", null, () -> l.menuBorder, v -> l.menuBorder = v).half());
			rows.add(new Rows.Toggle("Animations", null, () -> l.animations, v -> l.animations = v).half());
			rows.add(new Rows.Slider("Menu width", null, 380, 900, 10, () -> l.menuWidth, v -> l.menuWidth = v, v -> "" + v));
			rows.add(new Rows.Slider("Menu height", null, 220, 600, 10, () -> l.menuHeight, v -> l.menuHeight = v, v -> "" + v));
			rows.add(new Rows.Text("Chat prefix", "In front of messages from the mod", "SkyMochi", 110, () -> l.prefix, v -> l.prefix = v));
		}
	}
}
