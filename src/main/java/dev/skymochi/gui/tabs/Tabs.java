package dev.skymochi.gui.tabs;

import dev.skymochi.gui.Tab;
import java.util.List;

public final class Tabs {
	private Tabs() {
	}

	public static List<Tab> all() {
		return List.of(new SessionTab(), new LoadoutTabs.Loadouts(), new LoadoutTabs.Armor(), new LoadoutTabs.Overdue(), new CombatTabs.Slayers(), new CombatTabs.Dungeons(),
			new MiningTab(), new SkillsTab(), new PetsTab(), new GoalsTab(), new BoardsTab(), new CrimsonTab(), new SafariTab(), new FishingTab(), new LookTabs.Zoom(),
			new LookTabs.Panels(), new LookTabs.Appearance());
	}
}
