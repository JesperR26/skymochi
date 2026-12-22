package dev.skymochi.session;

import dev.skymochi.config.Config;
import dev.skymochi.core.Prices;
import dev.skymochi.core.Sky;
import dev.skymochi.core.Txt;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;

/** The one tracker everything reports to: time, profit, kills, drops and XP per activity. */
public final class SessionEngine {
	private static class Data {
		Map<String, Session> sessions = new LinkedHashMap<>();
	}

	private static final Map<Activity, Session> SESSIONS = new EnumMap<>(Activity.class);
	private static final SessionClock CLOCK = new SessionClock();
	private static Activity current = Activity.OTHER;
	private static long dianaUntil;
	private static long fishingUntil;
	private static long combatUntil;
	private static long lastSave;
	private static boolean dirty;

	private SessionEngine() {
	}

	public static void load() {
		SESSIONS.clear();
		if (!Config.get().session.keepBetweenRestarts) return;
		Data d = Config.readData("sessions.json", Data.class);
		if (d == null || d.sessions == null) return;
		d.sessions.forEach((k, s) -> {
			Activity a = Activity.parse(k);
			if (a == null || s == null) return;
			s.fix();
			SESSIONS.put(a, s);
		});
	}

	public static void save() {
		Data d = new Data();
		SESSIONS.forEach((a, s) -> {
			if (!s.isEmpty()) d.sessions.put(a.name(), s);
		});
		Config.write(Config.dir().resolve("sessions.json"), d);
		dirty = false;
		lastSave = System.currentTimeMillis();
	}

	public static Activity activity() {
		return current;
	}

	public static Session session() {
		return session(current);
	}

	public static Session session(Activity a) {
		return SESSIONS.computeIfAbsent(a, k -> new Session());
	}

	public static void reset(Activity a) {
		SESSIONS.remove(a);
		dirty = true;
	}

	public static void resetAll() {
		SESSIONS.clear();
		dirty = true;
	}

	public static boolean paused() {
		return CLOCK.paused();
	}

	public static void touch() {
		CLOCK.touch();
		dirty = true;
	}

	public static void noteDiana() {
		dianaUntil = System.currentTimeMillis() + 5 * 60_000;
	}

	public static void noteFishing() {
		fishingUntil = System.currentTimeMillis() + 60_000;
	}

	public static void noteCombat() {
		combatUntil = System.currentTimeMillis() + 60_000;
	}

	static Activity detect() {
		Activity pinned = Activity.parse(Config.get().session.pinned);
		if (pinned != null) return pinned;
		long now = System.currentTimeMillis();
		String loc = Sky.location();
		if (Sky.inArea("Catacombs") || loc.startsWith("The Catacombs")) return Activity.DUNGEON;
		if (Sky.inArea("Kuudra") || loc.startsWith("Kuudra's Hollow")) return Activity.KUUDRA;
		if (Sky.inArea("Safari", "Critter Safari")) return Activity.SAFARI;
		if (Sky.sidebarContains("Slayer Quest")) return Activity.SLAYER;
		if (now < dianaUntil) return Activity.DIANA;
		if (now < fishingUntil) return Activity.FISHING;
		if (Sky.inArea("Crystal Hollows", "Dwarven Mines", "Mineshaft", "Glacite Tunnels", "Gold Mine", "Deep Caverns")) return Activity.MINING;
		if (Sky.inArea("Garden", "The Farming Islands")) return Activity.FARMING;
		if (Sky.inArea("The Park", "Galatea", "Lotus Atoll")) return Activity.FORAGING;
		if (now < combatUntil) return Activity.COMBAT;
		return Activity.OTHER;
	}

	public static void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		if (mc.player == null || !Sky.onSkyblock()) {
			CLOCK.switched();
			return;
		}
		Activity next = detect();
		if (next != current) {
			current = next;
			CLOCK.switched();
		}
		// Standing still in a dungeon or Kuudra run is still part of the run.
		if (current == Activity.DUNGEON || current == Activity.KUUDRA) CLOCK.touch();
		Config.Session c = Config.get().session;
		CLOCK.tick(session(), now, c.pauseWhenIdle ? c.idleSeconds * 1000L : 0);
		if (dirty && now - lastSave > 30_000) save();
	}

	public static void addItem(String id, int n) {
		session().addItem(id, n);
		if (n > 0) touch();
	}

	public static void addCoins(double n) {
		session().coins += n;
		touch();
	}

	public static void addCost(Activity a, double n) {
		session(a).costs += n;
		dirty = true;
	}

	public static void addKills(Activity a, int n) {
		session(a).kills += n;
		touch();
	}

	public static void addXp(String skill, double xp) {
		session().xp.merge(skill, xp, Double::sum);
		touch();
	}

	public static void addDrop(Activity a, String name, double value, int after) {
		session(a).addDrop(new Session.Drop(name, value, after, System.currentTimeMillis()));
		touch();
	}

	public static double profitPerHour() {
		Session s = session();
		return s.perHour(s.profit(Prices::sell));
	}

	/** Coins per hour for goals: the average-luck figure when there is one, because one lucky drop says little about tomorrow. */
	public static double steadyPerHour() {
		Session s = session();
		return s.perHour(s.averageLuck > 0 ? s.averageProfit(Prices::sell) : s.profit(Prices::sell));
	}

	public static String summary(Activity a) {
		Session s = session(a);
		return Txt.compact(s.perHour(s.profit(Prices::sell))) + "/h over " + Txt.duration(s.activeMs / 1000.0);
	}
}
