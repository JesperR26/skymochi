package dev.skymochi.held;

import dev.skymochi.config.Config;
import dev.skymochi.config.Undo;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/** Ready-made hands, and the ones the player kept. */
public final class HandLooks {
	public static final List<String> READY = List.of("Normal", "Small", "Tiny", "Old 1.8", "Steady");
	private static final Map<String, Consumer<Config.Held>> MAKE = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

	static {
		MAKE.put("Normal", h -> {
		});
		MAKE.put("Small", h -> {
			h.hand.size = 70;
			h.hand.x = 4;
			h.hand.y = -4;
			h.empty.size = 80;
			h.swingFollowsSize = true;
			h.sameInHand = false;
		});
		MAKE.put("Tiny", h -> {
			h.hand.size = 45;
			h.hand.x = 8;
			h.hand.y = -8;
			h.empty.size = 60;
			h.swingFollowsSize = true;
			h.sameInHand = false;
		});
		MAKE.put("Old 1.8", h -> {
			h.hand.x = -3;
			h.hand.y = -10;
			h.hand.z = -3;
			h.noHitDip = true;
			h.block = true;
			h.sameInHand = false;
		});
		MAKE.put("Steady", h -> {
			h.sway = 0;
			h.bob = 0;
			h.noHitDip = true;
			h.noSwitch = true;
			h.ignoreHaste = true;
		});
	}

	private HandLooks() {
	}

	/** Everything {@link #find} knows. */
	public static List<String> names() {
		List<String> out = new ArrayList<>(READY);
		Config.get().held.kept.forEach(k -> out.add(k.name));
		return out;
	}

	/** A ready-made or kept hand, or null when there is none with this name. */
	public static Config.Held find(String name) {
		for (Config.KeptHand k : Config.get().held.kept) {
			if (k.name.equalsIgnoreCase(name)) return k.held;
		}
		Consumer<Config.Held> make = MAKE.get(name);
		if (make == null) return null;
		Config.Held h = new Config.Held();
		make.accept(h);
		return h;
	}

	/** Everything about a hand, without the looks for single items and the kept ones. */
	public static Config.Held copy(Config.Held from) {
		Config.Held h = Config.GSON.fromJson(Config.GSON.toJson(from), Config.Held.class);
		h.looks = new ArrayList<>();
		h.kept = new ArrayList<>();
		return h;
	}

	public static void use(Config.Held look) {
		Undo.remember("the hand you picked");
		Config all = Config.get();
		Config.Held h = copy(look);
		h.on = true;
		h.looks = all.held.looks;
		h.kept = all.held.kept;
		all.held = h;
	}

	/** Whether the hand looks exactly like this one. */
	public static boolean same(Config.Held look) {
		Config.Held a = copy(look);
		Config.Held b = copy(Config.get().held);
		a.on = b.on = true;
		return Config.GSON.toJson(a).equals(Config.GSON.toJson(b));
	}

	public static void keep() {
		List<Config.KeptHand> kept = Config.get().held.kept;
		int n = 1;
		while (named(kept, "Mine " + n)) n++;
		Config.KeptHand k = new Config.KeptHand();
		k.name = "Mine " + n;
		k.held = copy(Config.get().held);
		kept.add(k);
	}

	private static boolean named(List<Config.KeptHand> kept, String name) {
		return kept.stream().anyMatch(k -> k.name.equals(name));
	}
}
