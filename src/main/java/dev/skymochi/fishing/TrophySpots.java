package dev.skymochi.fishing;

import dev.skymochi.config.Config;
import dev.skymochi.core.Sky;
import dev.skymochi.mining.Route.Point;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;

/** Where to stand for each trophy place. Your own catches and saved spots go before the built-in ones. */
public final class TrophySpots {
	private static final int SHOWN = 3;
	private static final Point ODGER = new Point(-374, 208, -807, "Odger");

	private static final Map<String, List<Point>> KNOWN = Map.of(
		"Blazing Volcano", at("Blazing Volcano", -389, 132, -709, -337, 124, -704, -309, 118, -720),
		"Dojo", at("Dojo", -220, 108, -568, -245, 109, -598),
		"Mystic Marsh", at("Mystic Marsh", -238, 76, -726, -252, 78, -779),
		"Scarleton", at("Scarleton", -17, 93, -819, -24, 95, -846),
		"Burning Desert", at("Burning Desert", -478, 84, -886, -461, 87, -851, -516, 88, -892),
		"Dragontail", at("Dragontail", -607, 158, -782, -556, 96, -824),
		"Stronghold", at("Stronghold", -313, 114, -471, -285, 114, -483, -250, 114, -508, -451, 114, -436, -469, 114, -454, -492, 114, -472, -416, 46, -442, -364, 46, -423),
		"Lotus Eater's Cave", at("Lotus Eater's Cave", 84, 92, -5, 97, 80, -7, 70, 71, -3),
		"Lotus Highlands", at("Lotus Highlands", 25, 112, -56),
		"Wormholes", at("Wormhole", 45, 66, -10, 36, 66, 6, 79, 91, 2, 68, 61, -7, 13, 66, -2, 42, 66, 19, 37, 70, -34, 92, 79, -4, 84, 91, -4, 14, 74, 29, 26, 66, -10, 25, 66, 4,
			17, 66, -13, 73, 61, 7, 79, 61, -19, 99, 79, -4, 36, 66, -20, 63, 66, -29, 67, 66, 20, 54, 66, -20, 25, 66, 20, 52, 66, 5, 18, 66, 4));

	/** A place picked by hand, or empty for the best spot of the moment. */
	private static String goal = "";
	private static boolean odger;
	private static List<Point> shown = List.of();
	private static long shownAt;

	private TrophySpots() {
	}

	private static List<Point> at(String name, int... xyz) {
		List<Point> out = new ArrayList<>();
		for (int i = 0; i + 2 < xyz.length; i += 3) out.add(new Point(xyz[i], xyz[i + 1], xyz[i + 2], name));
		return out;
	}

	public static String goal() {
		return goal;
	}

	/** Clicking the same place again goes back to the best spot. */
	public static void go(String place) {
		goal = goal.equals(place) ? "" : place;
		odger = false;
	}

	public static void toOdger() {
		odger = !odger;
	}

	public static boolean showsOdger() {
		return odger;
	}

	public static boolean known(String place) {
		return KNOWN.containsKey(place);
	}

	/** The place the waypoints lead to. */
	public static String place(boolean frog) {
		List<Trophy.Spot> spots = TrophyLog.spots(frog);
		for (Trophy.Spot s : spots) {
			if (s.place().equals(goal)) return goal;
		}
		return spots.isEmpty() ? "" : spots.getFirst().place();
	}

	/** All points for a place, best source first. */
	public static List<Point> points(String place, boolean frog) {
		List<Point> own = new ArrayList<>();
		double[] saved = TrophyLog.savedSpot(place);
		if (saved != null) own.add(new Point(saved[0], saved[1], saved[2], place + " (yours)"));
		for (Trophy.Fish f : frog ? Trophy.FROGS : Trophy.FISH) {
			if (!f.places().contains(place)) continue;
			double[] caught = TrophyLog.caughtAt(f.name());
			if (caught != null) own.add(new Point(caught[0], caught[1], caught[2], f.name() + " (caught here)"));
		}
		return own.isEmpty() ? KNOWN.getOrDefault(place, List.of()) : own;
	}

	/** What to draw now, nearest first. Worked out a few times a second, because the waypoints ask every frame. */
	public static List<Point> shown() {
		long now = System.currentTimeMillis();
		if (now - shownAt > 250) {
			shown = find();
			shownAt = now;
		}
		return shown;
	}

	private static List<Point> find() {
		var player = Minecraft.getInstance().player;
		if (player == null || !Config.get().fishing.waypoints || !Sky.inArea("Crimson Isle", "Lotus Atoll")) return List.of();
		boolean frog = TrophyLog.frogs();
		if (odger && !frog) return List.of(ODGER);
		// Someone who is fishing has arrived.
		if (player.fishing != null) return List.of();
		// Not everybody on the isle is there to fish: without a picked place this needs a rod in hand.
		if (goal.isEmpty() && !player.getMainHandItem().is(net.minecraft.world.item.Items.FISHING_ROD)) return List.of();
		return points(place(frog), frog).stream().sorted(Comparator.comparingDouble(p -> p.distance(player.getX(), player.getY(), player.getZ()))).limit(SHOWN).toList();
	}
}
