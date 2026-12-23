package dev.skymochi.hud;

import dev.skymochi.config.Config;
import dev.skymochi.config.HudPos;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** One movable thing on the HUD. */
public abstract class HudWidget {
	public final String id;
	public final String name;
	private final boolean defaultOn;
	private final float defaultX;
	private final float defaultY;

	protected HudWidget(String id, String name, boolean defaultOn, float defaultX, float defaultY) {
		this.id = id;
		this.name = name;
		this.defaultOn = defaultOn;
		this.defaultX = defaultX;
		this.defaultY = defaultY;
	}

	public HudPos pos() {
		return Config.get().hud.computeIfAbsent(id, k -> new HudPos(defaultOn, defaultX, defaultY));
	}

	/** Puts it back where it started. Whether it is switched on does not change. */
	public void reset() {
		HudPos p = pos();
		p.x = defaultX;
		p.y = defaultY;
		p.scale = 1.0F;
	}

	/** Whether its place or size was changed. */
	public boolean moved() {
		HudPos p = pos();
		return p.x != defaultX || p.y != defaultY || p.scale != 1.0F;
	}

	/** Whether there is anything to show at this moment. */
	public abstract boolean active();

	public boolean hideInScreens() {
		return true;
	}

	protected abstract int baseWidth(boolean preview);

	protected abstract int baseHeight(boolean preview);

	/** Draws at 0,0 in unscaled size. */
	protected abstract void paint(GuiGraphicsExtractor g, boolean preview, float partialTick);

	public int width(boolean preview) {
		return Math.round(baseWidth(preview) * pos().scale);
	}

	public int height(boolean preview) {
		return Math.round(baseHeight(preview) * pos().scale);
	}

	public int x(int screenW, boolean preview) {
		return Math.round(pos().x * Math.max(0, screenW - width(preview)));
	}

	public int y(int screenH, boolean preview) {
		return Math.round(pos().y * Math.max(0, screenH - height(preview)));
	}

	public void draw(GuiGraphicsExtractor g, int screenW, int screenH, boolean preview, float partialTick) {
		g.pose().pushMatrix();
		g.pose().translate(x(screenW, preview), y(screenH, preview));
		g.pose().scale(pos().scale, pos().scale);
		paint(g, preview, partialTick);
		g.pose().popMatrix();
	}
}
