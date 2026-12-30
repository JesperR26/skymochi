package dev.skymochi.gui.tabs;

import dev.skymochi.gui.Tab;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class Tabs {
	private Tabs() {
	}

	/** One entry of the sidebar with the pages under it. */
	public record Group(String name, Item icon, List<Tab> tabs) {
	}

	public static List<Group> groups() {
		return List.of(
			new Group("Overview", Items.CLOCK, List.of(new HomeTab(), new SessionTab(), new GoalsTab())),
			new Group("Combat", Items.IRON_SWORD, List.of(new CombatTabs.Slayers(), new OverdueTab(), new CombatTabs.Dungeons(), new CrimsonTab())),
			new Group("Mining", Items.DIAMOND_PICKAXE, MiningTabs.all()),
			new Group("Fishing & Safari", Items.FISHING_ROD, List.of(new FishingTab(), new SafariTab())),
			new Group("Progress", Items.EXPERIENCE_BOTTLE, List.of(new SkillsTab(), new PetsTab(), new BoardsTab())),
			new Group("Gear", Items.NETHERITE_CHESTPLATE, List.of(new LoadoutTabs.Loadouts(), new LoadoutTabs.Armor(), new HeldItemTab(), new LookTabs.Camera())),
			new Group("World", Items.SPYGLASS, WorldTabs.all()),
			new Group("Music", Items.JUKEBOX, List.of(new MusicTab())),
			new Group("Look", Items.PAINTING, List.of(new LookTabs.Panels(), new LookTabs.Appearance())),
			new Group("Cosmetics", Items.ELYTRA, CosmeticTabs.all()));
	}

	public static List<Tab> all(List<Group> groups) {
		List<Tab> out = new ArrayList<>();
		for (Group g : groups) out.addAll(g.tabs());
		return out;
	}

	public static List<Tab> all() {
		return all(groups());
	}
}
