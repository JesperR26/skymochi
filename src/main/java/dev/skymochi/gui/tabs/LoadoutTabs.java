package dev.skymochi.gui.tabs;

import dev.skymochi.config.Config;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Txt;
import dev.skymochi.drops.DropTracker;
import dev.skymochi.drops.SlayerData;
import dev.skymochi.gui.MainScreen;
import dev.skymochi.gui.Rows;
import dev.skymochi.gui.Rows.InfoLine;
import dev.skymochi.gui.Tab;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The pages Loadout Swapper already had. */
final class LoadoutTabs {
	private LoadoutTabs() {
	}

	static final class Loadouts extends Tab {
		Loadouts() {
			super("Loadouts", "Swap between two loadouts with one key");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config c = Config.get();
			rows.add(new Rows.Toggle("Enabled", "Turns the swap key on or off", () -> c.enabled, v -> c.enabled = v));
			rows.add(new Rows.KeyBind("Swap key", "Click, then press a key or mouse button. Esc clears it", () -> c.swapKey, v -> c.swapKey = v));
			rows.add(new Rows.Slider("Set 1", "First loadout of the pair", 1, Config.MAX_LOADOUT, 1, () -> c.setA, v -> c.setA = v, v -> "Loadout " + v));
			rows.add(new Rows.Slider("Set 2", "Second loadout of the pair", 1, Config.MAX_LOADOUT, 1, () -> c.setB, v -> c.setB = v, v -> "Loadout " + v));
			rows.add(Parts.section("Timing"));
			rows.add(new Rows.Slider("Ping", "Wait before clicking and before closing. Raise it if swaps fail", 0, 600, 5, () -> c.ping, v -> c.ping = v, v -> v + " ms"));
			rows.add(new Rows.Slider("Give up after", "How long to wait for the menu", 500, 10000, 250, () -> c.timeout, v -> c.timeout = v, v -> v / 1000.0 + "s"));
			rows.add(Parts.section("Menu"));
			rows.add(new Rows.Toggle("Hide menu while swapping", "Swaps in the background, so you can keep moving", () -> c.hideMenu, v -> c.hideMenu = v));
			rows.add(new Rows.Toggle("Close menu after swap", "Only matters when the menu is shown", () -> c.closeAfterSwap, v -> c.closeAfterSwap = v));
			rows.add(new Rows.Toggle("Chat message", "Say which loadout was equipped", () -> c.chatFeedback, v -> c.chatFeedback = v));
		}
	}

	static final class Armor extends Tab {
		Armor() {
			super("Armor HUD", "Your character in its current armor");
		}

		@Override
		public void build(List<Rows.Row> rows, MainScreen screen) {
			Config c = Config.get();
			rows.add(Parts.panel("armor", "Show 3D armor", "Your character in its current armor, on the HUD"));
			rows.add(Parts.layout(screen));
			rows.add(Parts.size("armor"));
			rows.add(new Rows.Dropdown("Rotation", "How the model faces", () -> List.of("Fixed angle", "Slow spin", "Follow your view"), () -> c.armorHudRotation,
				v -> c.armorHudRotation = v));
			rows.add(new Rows.Slider("Angle", "Used by Fixed angle and Follow your view", -180, 180, 5, () -> c.armorHudAngle, v -> c.armorHudAngle = v, v -> v + "°"));
			rows.add(Parts.section("Style"));
			rows.add(new Rows.Toggle("Background", null, () -> c.armorHudBackground, v -> c.armorHudBackground = v));
			rows.add(new Rows.Toggle("Flash on swap", "Glow and loadout number when a swap finishes", () -> c.armorHudFlash, v -> c.armorHudFlash = v));
			rows.add(new Rows.Toggle("Hide in menus", "Hide while a menu or chat is open", () -> c.armorHudHideInScreens, v -> c.armorHudHideInScreens = v));
		}
	}
}
