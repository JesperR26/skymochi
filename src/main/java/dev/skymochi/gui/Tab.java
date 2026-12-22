package dev.skymochi.gui;

import java.util.List;
import net.minecraft.world.item.Item;

/** One page of the settings menu. */
public abstract class Tab {
	public final String name;
	public final String subtitle;
	public final Item icon;

	protected Tab(String name, String subtitle, Item icon) {
		this.name = name;
		this.subtitle = subtitle;
		this.icon = icon;
	}

	public abstract void build(List<Rows.Row> rows, MainScreen screen);

	/** Called when the page is opened, for tabs that load something. */
	public void opened() {
	}
}
