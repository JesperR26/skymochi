package dev.skymochi.gui;

import java.util.List;

/** One page of the settings menu. */
public abstract class Tab {
	public final String name;
	public final String subtitle;

	protected Tab(String name, String subtitle) {
		this.name = name;
		this.subtitle = subtitle;
	}

	public abstract void build(List<Rows.Row> rows, MainScreen screen);

	/** Called when the page is opened, for tabs that load something. */
	public void opened() {
	}
}
