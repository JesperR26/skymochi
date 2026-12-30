package dev.skymochi.gui;

import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** One page of the settings menu. */
public abstract class Tab {
	public final String name;
	public final String subtitle;

	protected Tab(String name, String subtitle) {
		this.name = name;
		this.subtitle = subtitle;
	}

	/** Whether this is the page that someone asks for by name. */
	public boolean called(String s) {
		return name.equalsIgnoreCase(s);
	}

	public abstract void build(List<Rows.Row> rows, MainScreen screen);

	/** Height of a strip above the settings that does not scroll, or 0 for none. */
	public int head() {
		return 0;
	}

	public void drawHead(GuiGraphicsExtractor g, int x, int y, int w, int h) {
	}

	/** Width of a column on the right that does not scroll, or 0 for none. */
	public int side() {
		return 0;
	}

	public void drawSide(GuiGraphicsExtractor g, int x, int y, int w, int h) {
	}

	public void dragSide(double dx) {
	}

	/** Whether the menu steps aside while a slider is dragged, for settings you see in the world. */
	public boolean showsGame() {
		return false;
	}

	/** Takes a file that was dropped on the menu. Returns false when it is of no use. */
	public boolean dropped(Path file) {
		return Backgrounds.use(file);
	}

	/** Called when the page is opened, for tabs that load something. */
	public void opened() {
	}
}
