package dev.skymochi.mining;

import dev.skymochi.config.Config;
import dev.skymochi.core.ItemNames;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import dev.skymochi.hud.AlertHud;
import dev.skymochi.session.Activity;
import dev.skymochi.session.SessionEngine;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/**
 * Crystal Nucleus runs. Structures and Automaton spawns are somewhere else in every lobby, so spots are learned as you see them and put
 * into the shortest order.
 */
public final class Nucleus {
	public static final List<String> CRYSTALS = List.of("Jade", "Amber", "Amethyst", "Sapphire", "Topaz");
	public static final Route.Point CENTRE = new Route.Point(513.5, 106, 551.5, "Crystal Nucleus");
	private static final Set<String> STRUCTURES = Set.of("Goblin Queen's Den", "Lost Precursor City", "Mines of Divan", "Jungle Temple", "Khazad-dûm", "Khazad-dum",
		"Fairy Grotto", "Dragon's Lair", "Goblin Holdout");
	private static final Pattern FOUND = Pattern.compile("(?:You found|You placed) the (\\w+) Crystal|(\\w+) Crystal$");
	private static final Pattern CRYSTAL_NAME = Pattern.compile("^(Jade|Amber|Amethyst|Sapphire|Topaz|Jasper|Ruby|Opal) Crystal$");
	private static final Pattern AUTOMATON = Pattern.compile("Automaton");
	/** Two sightings closer than this are the same spawn. */
	private static final double SAME_SPAWN = 12;

	private static final List<Route.Point> AUTOMATONS = new ArrayList<>();
	private static final Map<String, Route.Point> PLACES = new LinkedHashMap<>();
	private static final Set<String> HAVE = new LinkedHashSet<>();
	private static final Set<String> PLACED = new LinkedHashSet<>();
	private static List<Route.Point> custom = new ArrayList<>();
	private static List<Route.Point> route = new ArrayList<>();
	private static int at;
	private static Object lobby;
	private static int scan;
	private static boolean waitingForName;
	private static boolean loot;
	private static double lootValue;
	private static long runStart;
	private static final dev.skymochi.slayer.Averages RUN = new dev.skymochi.slayer.Averages();

	private static class Data {
		List<Route.Point> custom = new ArrayList<>();
	}

	private Nucleus() {
	}

	public static void load() {
		Data d = Config.readData("waypoints.json", Data.class);
		if (d != null && d.custom != null) {
			d.custom.removeIf(p -> p == null || p.name() == null);
			custom = d.custom;
		}
	}

	private static void save() {
		Data d = new Data();
		d.custom = custom;
		Config.write(Config.dir().resolve("waypoints.json"), d);
	}

	public static boolean here() {
		return Sky.inArea("Crystal Hollows");
	}

	public static List<Route.Point> route() {
		return route;
	}

	public static int index() {
		return at;
	}

	public static Map<String, Route.Point> places() {
		return PLACES;
	}

	public static int automatons() {
		return AUTOMATONS.size();
	}

	public static boolean has(String crystal) {
		return HAVE.contains(crystal);
	}

	public static boolean placed(String crystal) {
		return PLACED.contains(crystal);
	}

	public static double runSeconds() {
		return RUN.mean();
	}

	public static boolean customRoute() {
		return !custom.isEmpty();
	}

	/** Uses the coordinates on the clipboard as the route. Returns how many were found. */
	public static int importRoute(String text) {
		List<Route.Point> p = Route.parse(text);
		if (p.isEmpty()) return 0;
		custom = new ArrayList<>(p);
		route = new ArrayList<>(p);
		at = 0;
		save();
		return p.size();
	}

	public static void clearCustom() {
		custom = new ArrayList<>();
		route = new ArrayList<>();
		at = 0;
		save();
		reorder(Minecraft.getInstance());
	}

	public static String exportRoute() {
		return Route.export(route);
	}

	public static void next() {
		if (!route.isEmpty()) at = (at + 1) % route.size();
	}

	public static void previous() {
		if (!route.isEmpty()) at = Math.floorMod(at - 1, route.size());
	}

	public static void addHere(String name) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		Route.Point p = new Route.Point(Math.floor(mc.player.getX()) + 0.5, Math.floor(mc.player.getY()), Math.floor(mc.player.getZ()) + 0.5,
			name.isBlank() ? "" + (custom.size() + 1) : name);
		custom.add(p);
		route = new ArrayList<>(custom);
		save();
	}

	private static Route.Point player(Minecraft mc) {
		return new Route.Point(mc.player.getX(), mc.player.getY(), mc.player.getZ(), "You");
	}

	/** Automaton spots in the shortest order from where you stand. */
	public static void reorder(Minecraft mc) {
		if (!custom.isEmpty() || mc.player == null) return;
		Route.Point target = at < route.size() ? route.get(at) : null;
		route = Route.order(AUTOMATONS, target == null ? player(mc) : target);
		at = 0;
	}

	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) return;
		if (mc.level != lobby) {
			lobby = mc.level;
			AUTOMATONS.clear();
			PLACES.clear();
			HAVE.clear();
			PLACED.clear();
			route = new ArrayList<>(custom);
			at = 0;
			runStart = 0;
		}
		if (!Config.get().mining.nucleus) return;
		if (here()) {
			if (runStart == 0) runStart = System.currentTimeMillis();
			String loc = Sky.location();
			if (STRUCTURES.contains(loc) && !PLACES.containsKey(loc)) {
				Route.Point p = player(mc);
				PLACES.put(loc, new Route.Point(p.x(), p.y(), p.z(), loc));
			}
			if (--scan <= 0) {
				scan = 10;
				boolean added = false;
				for (Entity e : mc.level.entitiesForRendering()) {
					if (e.getCustomName() == null || !AUTOMATON.matcher(e.getCustomName().getString()).find()) continue;
					added |= sighted(e.getX(), e.getY(), e.getZ());
				}
				if (added) reorder(mc);
			}
		}
		if (!route.isEmpty() && at < route.size() && (here() || customRoute())) {
			Route.Point t = route.get(at);
			if (t.distance(mc.player.getX(), mc.player.getY(), mc.player.getZ()) <= Config.get().mining.waypointReach) {
				if (at + 1 < route.size() || Config.get().mining.waypointsLoop) next();
			}
		}
	}

	/** Remembers a spawn unless it is already known. */
	static boolean sighted(double x, double y, double z) {
		for (Route.Point p : AUTOMATONS) {
			if (p.distance(x, y, z) < SAME_SPAWN) return false;
		}
		AUTOMATONS.add(new Route.Point(x, y, z, "Automaton " + (AUTOMATONS.size() + 1)));
		return true;
	}

	public static void onChat(String raw, String text) {
		if (text.startsWith("CRYSTAL FOUND")) {
			waitingForName = true;
			SessionEngine.touch();
			return;
		}
		if (waitingForName) {
			Matcher m = CRYSTAL_NAME.matcher(text);
			if (m.matches()) {
				HAVE.add(m.group(1));
				waitingForName = false;
				List<String> missing = missing();
				if (Config.get().mining.nucleusAlert && CRYSTALS.contains(m.group(1))) {
					AlertHud.good(m.group(1) + " Crystal", missing.isEmpty() ? "All five found, head to the nucleus" : "Still missing " + String.join(", ", missing));
				}
			}
			return;
		}
		if (text.startsWith("You placed the ")) {
			Matcher m = FOUND.matcher(text);
			if (m.find() && m.group(1) != null) PLACED.add(m.group(1));
			return;
		}
		if (text.contains("CRYSTAL NUCLEUS LOOT BUNDLE")) {
			loot = true;
			lootValue = 0;
			return;
		}
		if (!loot) return;
		if (raw.contains("▬")) {
			loot = false;
			SessionEngine.addDrop(Activity.MINING, "Nucleus bundle", lootValue, -1);
			SessionEngine.addKills(Activity.MINING, 1);
			if (runStart > 0) RUN.add((System.currentTimeMillis() - runStart) / 1000.0, 20);
			runStart = System.currentTimeMillis();
			HAVE.clear();
			PLACED.clear();
			return;
		}
		Matcher m = Pattern.compile("^(.+?)(?: x([\\d,]+))?$").matcher(text);
		if (!text.isEmpty() && m.matches()) {
			String id = ItemNames.id(m.group(1));
			if (!id.isEmpty()) lootValue += Prices.sell(id) * (m.group(2) == null ? 1 : Txt.num(m.group(2)));
		}
	}

	public static List<String> missing() {
		List<String> out = new ArrayList<>();
		for (String c : CRYSTALS) {
			if (!HAVE.contains(c) && !PLACED.contains(c)) out.add(c);
		}
		return out;
	}
}
