package dev.skymochi.config;

/** Everything about how Skymochi looks. Colours are ARGB. */
public class Look {
	public String preset = "Mochi";
	public int accent = 0xFFFF8FB8;
	public int accent2 = 0xFFB18CFF;
	public int panel = 0xF2171320;
	public int sidebar = 0xF2120F1A;
	public int card = 0xFF201B2C;
	public int cardHover = 0xFF2B2439;
	public int line = 0xFF372F48;
	public int control = 0xFF3D3452;
	public int text = 0xFFF3ECF7;
	public int subtext = 0xFFA79BB8;
	public int muted = 0xFF776C8A;
	public int good = 0xFF6FE0A0;
	public int warn = 0xFFFFC857;
	public int bad = 0xFFFF6B6B;
	public int hudBackground = 0xB0110E18;
	public int hudTitle = 0xFFFF8FB8;
	public int hudText = 0xFFF3ECF7;

	/** 0 plain, 1 gradient, 2 image. */
	public int background = 1;
	public int gradientTop = 0xF22A1C35;
	public int gradientBottom = 0xF2120F1A;
	public String image = "";
	public int imageDim = 45;
	/** How dark the game gets behind the menu, 0 to 100. */
	public int backdrop = 60;
	/** 0 square, 1 soft, 2 round. */
	public int corners = 2;
	public boolean animations = true;
	public boolean menuBorder = true;
	public int menuWidth = 540;
	public int menuHeight = 330;

	public String font = "minecraft:default";
	public boolean menuShadow = false;
	public boolean hudShadow = true;
	public boolean hudBorder = false;
	public boolean hudStripe = true;
	public boolean hudBackgroundOn = true;
	public String prefix = "Skymochi";

	/** Secondary text on the HUD, which follows the HUD text colour so light menu themes stay readable. */
	public int subtextOnHud() {
		return 0xC0000000 | hudText & 0xFFFFFF;
	}

	public void clamp() {
		background = Math.clamp(background, 0, 2);
		imageDim = Math.clamp(imageDim, 0, 100);
		backdrop = Math.clamp(backdrop, 0, 100);
		corners = Math.clamp(corners, 0, 2);
		menuWidth = Math.clamp(menuWidth, 380, 900);
		menuHeight = Math.clamp(menuHeight, 220, 600);
		if (font == null || font.isBlank()) font = "minecraft:default";
		if (image == null) image = "";
		if (preset == null) preset = "Custom";
		if (prefix == null || prefix.isBlank()) prefix = "Skymochi";
	}
}
