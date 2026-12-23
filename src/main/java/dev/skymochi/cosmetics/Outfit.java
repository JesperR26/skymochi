package dev.skymochi.cosmetics;

import java.util.List;
import java.util.Objects;

/** Everything one player wears. This is also what is shared with other players, so every value is checked on arrival. */
public class Outfit {
	public static final int MAX_NAME = 24;
	public static final List<String> NAME_STYLES = List.of("Normal", "One color", "Fade", "Moving fade", "Rainbow", "Moving rainbow");

	/** Id of a cape design, or empty for the normal cape. */
	public String cape = "";
	public int capeColor1 = 0xFF7AA8;
	public int capeColor2 = 0x8B5CF6;

	/** Shown instead of the real name. Empty keeps the real name. */
	public String name = "";
	public int nameStyle = 0;
	public int nameColor1 = 0xFF7AA8;
	public int nameColor2 = 0x7AD7FF;
	public boolean bold = false;
	public boolean italic = false;
	/** A small symbol in front of the name. */
	public String badge = "";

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

	public boolean changesName() {
		return !name.isEmpty() || !badge.isEmpty() || nameStyle != 0 || bold || italic;
	}

	public boolean isEmpty() {
		return equals(new Outfit());
	}

	/** Puts every value back inside what the menu allows. */
	public Outfit clean() {
		cape = known(cape, Capes.ids());
		hat = known(hat, Extras.HATS);
		wings = known(wings, Extras.WINGS);
		name = cleanName(name);
		badge = badge != null && Names.BADGES.contains(badge) ? badge : "";
		nameStyle = Math.clamp(nameStyle, 0, NAME_STYLES.size() - 1);
		height = Math.clamp(height, 40, 160);
		width = Math.clamp(width, 40, 160);
		head = Math.clamp(head, 50, 200);
		capeColor1 &= 0xFFFFFF;
		capeColor2 &= 0xFFFFFF;
		nameColor1 &= 0xFFFFFF;
		nameColor2 &= 0xFFFFFF;
		hatColor &= 0xFFFFFF;
		wingsColor &= 0xFFFFFF;
		return this;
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
		Outfit o = new Outfit();
		o.cape = cape;
		o.capeColor1 = capeColor1;
		o.capeColor2 = capeColor2;
		o.name = name;
		o.nameStyle = nameStyle;
		o.nameColor1 = nameColor1;
		o.nameColor2 = nameColor2;
		o.bold = bold;
		o.italic = italic;
		o.badge = badge;
		o.height = height;
		o.width = width;
		o.head = head;
		o.upsideDown = upsideDown;
		o.spin = spin;
		o.hat = hat;
		o.hatColor = hatColor;
		o.wings = wings;
		o.wingsColor = wingsColor;
		return o;
	}

	private List<Object> values() {
		return List.of(cape, capeColor1, capeColor2, name, nameStyle, nameColor1, nameColor2, bold, italic, badge, height, width, head, upsideDown, spin, hat, hatColor,
			wings, wingsColor);
	}

	@Override
	public boolean equals(Object o) {
		return o instanceof Outfit f && values().equals(f.values());
	}

	@Override
	public int hashCode() {
		return Objects.hash(values());
	}
}
