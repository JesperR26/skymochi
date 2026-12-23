package dev.skymochi.config;

import java.util.LinkedHashSet;
import java.util.Set;

/** Everything about how SkyMochi looks. Colors are ARGB. */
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
	/** 0 fills the window, 1 shows the whole picture. */
	public int imageFit = 0;
	/** Which part of the picture is in view, or where it stands when all of it is. */
	public int imageX = 50;
	public int imageY = 50;
	/** How much of the picture shines through the cards on top of it, in percent. */
	public int seeThrough = 30;
	/** How dark the game gets behind the menu, 0 to 100. */
	public int backdrop = 60;
	/** 0 square, 1 soft, 2 round. */
	public int corners = 2;
	public boolean animations = true;
	public boolean menuBorder = true;
	public int menuWidth = 540;
	public int menuHeight = 330;

	/** Sections of the menu that are not the way they start out: opened ones that start closed, and the other way around. */
	public Set<String> flippedSections = new LinkedHashSet<>();

	public String font = "minecraft:default";
	public boolean menuShadow = false;
	public boolean hudShadow = true;
	public boolean hudBorder = false;
	public boolean hudStripe = true;
	public boolean hudBackgroundOn = true;
	public String prefix = "SkyMochi";

	/** Secondary text on the HUD, which follows the HUD text color so light menu themes stay readable. */
	public int subtextOnHud() {
		return 0xC0000000 | hudText & 0xFFFFFF;
	}

	public void clamp() {
		background = Math.clamp(background, 0, 2);
		imageDim = Math.clamp(imageDim, 0, 100);
		seeThrough = Math.clamp(seeThrough, 0, 90);
		imageFit = Math.clamp(imageFit, 0, 1);
		imageX = Math.clamp(imageX, 0, 100);
		imageY = Math.clamp(imageY, 0, 100);
		backdrop = Math.clamp(backdrop, 0, 100);
		corners = Math.clamp(corners, 0, 2);
		menuWidth = Math.clamp(menuWidth, 380, 900);
		menuHeight = Math.clamp(menuHeight, 220, 600);
		if (font == null || font.isBlank()) font = "minecraft:default";
		if (image == null) image = "";
		if (flippedSections == null) flippedSections = new LinkedHashSet<>();
		if (preset == null) preset = "Custom";
		if (prefix == null || prefix.isBlank()) prefix = "SkyMochi";
	}
}
