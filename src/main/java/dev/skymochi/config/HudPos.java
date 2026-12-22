package dev.skymochi.config;

/** Where a HUD panel sits. x and y are fractions of the free screen space, so they survive resizing. */
public class HudPos {
	public boolean on = true;
	public float x;
	public float y;
	public float scale = 1.0F;

	public HudPos() {
	}

	public HudPos(boolean on, float x, float y) {
		this.on = on;
		this.x = x;
		this.y = y;
	}

	public void clamp() {
		x = Math.clamp(x, 0.0F, 1.0F);
		y = Math.clamp(y, 0.0F, 1.0F);
		scale = Math.clamp(scale, 0.3F, 4.0F);
	}
}
