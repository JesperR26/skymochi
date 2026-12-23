package dev.skymochi.cosmetics;

import com.google.gson.Gson;
import java.util.ArrayList;
import java.util.List;

/** Everything one player wears. This is also what is shared with other players, so every value is checked on arrival. */
public class Outfit {
	public static final int MAX_NAME = 24;
	public static final int MAX_COLORS = 12;
	public static final List<String> MOTIONS = List.of("Still", "Slide", "Pulse", "Shine", "Sparkle", "Wave", "Flicker", "Blink");
	public static final List<String> LETTERS = List.of("Normal", "Small capitals", "Wide", "Bubbles");
	private static final Gson GSON = new Gson();

	/** Id of a cape design, or empty for the normal cape. */
	public String cape = "";
	public int capeColor1 = 0xFF7AA8;
	public int capeColor2 = 0x8B5CF6;

	/** Fingerprint of the player's own picture, for a cape of {@link OwnCapes#ID}. */
	public String picture = "";

	/** Shown instead of the real name. Empty keeps the real name. */
	public String name = "";
	/** The colors from left to right. Empty keeps the color the server gives. */
	public List<Integer> nameColors = new ArrayList<>();
	/** Clear steps instead of colors that flow into each other. */
	public boolean nameSteps = false;
	/** One of {@link #MOTIONS}. */
	public int nameMotion = 0;
	public int nameSpeed = 100;
	/** How much of the colors fits in the name while they slide, in percent. */
	public int nameSpread = 100;
	public boolean nameReverse = false;
	/** Colors for single letters, with -1 for letters that follow the rest. */
	public List<Integer> letterColors = new ArrayList<>();
	/** One of {@link #LETTERS}. */
	public int nameLetters = 0;
	public boolean bold = false;
	public boolean italic = false;
	public boolean underline = false;
	public boolean strike = false;
	public boolean magic = false;
	/** -1 is the normal shadow and -2 none. */
	public int nameShadow = -1;
	/** Small symbols in front of and behind the name. */
	public String badge = "";
	public String badgeAfter = "";
	/** -1 follows the name. */
	public int badgeColor = -1;

	/** Sizes in percent. */
	public int height = 100;
	public int width = 100;
	public int head = 100;
	public boolean upsideDown = false;
	public boolean spin = false;
	public String hat = "";
	public int hatColor = 0xFFD34D;
	public String wings = "";
	public int wingsColor = 0xFFFFFF;

	/** Whether any color was picked, for the whole name or for a letter. */
	public boolean colorsName() {
		return !nameColors.isEmpty() || letterColors.stream().anyMatch(c -> c >= 0);
	}

	public boolean changesName() {
		return !name.isEmpty() || !badge.isEmpty() || !badgeAfter.isEmpty() || colorsName() || bold || italic || underline || strike || magic || nameLetters != 0 || nameShadow != -1;
	}

	public boolean isEmpty() {
		return equals(new Outfit());
	}

	/** Puts every value back inside what the menu allows. */
	public Outfit clean() {
		picture = picture != null && picture.matches("[0-9a-f]{64}") ? picture : "";
		cape = OwnCapes.ID.equals(cape) ? cape : known(cape, Capes.ids());
		hat = known(hat, Extras.HATS);
		wings = known(wings, Extras.WINGS);
		name = cleanName(name);
		badge = known(badge, Names.BADGES);
		badgeAfter = known(badgeAfter, Names.BADGES);
		badgeColor = Math.clamp(badgeColor, -1, 0xFFFFFF);
		nameShadow = Math.clamp(nameShadow, -2, 0xFFFFFF);
		nameMotion = Math.clamp(nameMotion, 0, MOTIONS.size() - 1);
		nameLetters = Math.clamp(nameLetters, 0, LETTERS.size() - 1);
		nameSpeed = Math.clamp(nameSpeed, 10, 400);
		nameSpread = Math.clamp(nameSpread, 25, 400);
		nameColors = colors(nameColors, MAX_COLORS, 0);
		letterColors = colors(letterColors, MAX_NAME, -1);
		while (!letterColors.isEmpty() && letterColors.getLast() < 0) letterColors.removeLast();
		height = Math.clamp(height, 40, 160);
		width = Math.clamp(width, 40, 160);
		head = Math.clamp(head, 50, 200);
		capeColor1 &= 0xFFFFFF;
		capeColor2 &= 0xFFFFFF;
		hatColor &= 0xFFFFFF;
		wingsColor &= 0xFFFFFF;
		return this;
	}

	private static List<Integer> colors(List<Integer> given, int max, int lowest) {
		List<Integer> out = new ArrayList<>();
		if (given == null) return out;
		for (Integer c : given) {
			if (out.size() < max) out.add(Math.clamp(c == null ? lowest : c, lowest, 0xFFFFFF));
		}
		return out;
	}

	private static String known(String v, java.util.Collection<String> all) {
		return v != null && all.contains(v) ? v : "";
	}

	/** Only visible characters, so a name cannot hide, break lines or smuggle in formatting codes. */
	public static String cleanName(String s) {
		if (s == null) return "";
		StringBuilder out = new StringBuilder();
		int[] count = {0};
		s.codePoints().forEach(c -> {
			int type = Character.getType(c);
			boolean hidden = c == '§' || Character.isISOControl(c) || type == Character.FORMAT || type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR
				|| type == Character.SURROGATE || type == Character.PRIVATE_USE || type == Character.UNASSIGNED || type == Character.NON_SPACING_MARK
				|| type == Character.ENCLOSING_MARK || type == Character.COMBINING_SPACING_MARK;
			if (hidden || count[0] >= MAX_NAME) return;
			out.appendCodePoint(Character.isSpaceChar(c) ? ' ' : c);
			count[0]++;
		});
		return out.toString().isBlank() ? "" : out.toString();
	}

	public Outfit copy() {
		return GSON.fromJson(GSON.toJson(this), Outfit.class);
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof Outfit f && GSON.toJson(this).equals(GSON.toJson(f));
	}

	@Override
	public int hashCode() {
		return GSON.toJson(this).hashCode();
	}
}
