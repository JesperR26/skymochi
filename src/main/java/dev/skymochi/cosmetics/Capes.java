package dev.skymochi.cosmetics;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The list of cape designs. How they look is painted in {@link CapeArt}. */
public final class Capes {
	public enum Look {
		PAINTED,
		/** Painted, and as bright at night as by day. */
		GLOWING,
		/** Drawn with the game's own end portal and end gateway. */
		PORTAL,
		GATEWAY,
		/** A picture that comes with the mod, named after the cape. */
		PICTURE
	}

	/** {@code frames} is 1 for a still design. {@code colors} is how many colors the player picks. */
	public record Cape(String id, String name, String group, Look look, int frames, int colors, CapeArt.Paint paint) {
	}

	private static final Map<String, Cape> ALL = new LinkedHashMap<>();

	private Capes() {
	}

	static void add(String group, String id, String name, Look look, int frames, int colors, CapeArt.Paint paint) {
		ALL.put(id, new Cape(id, name, group, look, frames, colors, paint));
	}

	private static Map<String, Cape> all() {
		if (ALL.isEmpty()) CapeArt.register();
		return ALL;
	}

	public static Set<String> ids() {
		return all().keySet();
	}

	public static Cape get(String id) {
		return all().get(id);
	}

	public static List<Cape> in(String group) {
		List<Cape> out = new ArrayList<>();
		for (Cape c : all().values()) {
			if (group.isEmpty() || c.group.equals(group)) out.add(c);
		}
		return out;
	}

	public static List<String> groups() {
		return all().values().stream().map(Cape::group).distinct().toList();
	}
}
