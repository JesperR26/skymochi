package dev.skymochi.world;

import dev.skymochi.config.Config;
import dev.skymochi.config.View;
import net.minecraft.resources.Identifier;

/** What the game lays over your screen: pumpkins, snow, fire, water and the item of a totem. */
public final class Overlays {
	/** How long the item of a totem stays in the game, in ticks. */
	private static final int TOTEM = 40;

	private Overlays() {
	}

	public static View c() {
		return Config.get().view;
	}

	/** For pictures over the whole screen, which are powder snow or what you wear on your head. */
	public static float picture(Identifier id, float alpha) {
		if (Limits.keepsOverlays()) return alpha;
		return alpha * (id.getPath().contains("powder_snow") ? c().snow : c().pumpkin) / 100.0F;
	}

	/** The same color with a part of its transparency. */
	public static int fade(int color, int percent) {
		return Math.round((color >>> 24) * percent / 100.0F) << 24 | color & 0xFFFFFF;
	}

	public static int totemTicks() {
		return Math.max(4, TOTEM * c().totemTime / 100);
	}

	public static boolean noTotem() {
		return c().totemSize == 0 || c().totemTime == 0;
	}
}
