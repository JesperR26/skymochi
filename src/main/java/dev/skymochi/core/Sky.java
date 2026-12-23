package dev.skymochi.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

/** What the sidebar and tab list currently say. Read four times a second and shared by every feature. */
public final class Sky {
	private static final Pattern PURSE = Pattern.compile("(?:Purse|Piggy): ([\\d,.]+)");
	private static final Pattern COLD = Pattern.compile("Cold: -?(\\d+)");
	private static final Pattern AREA = Pattern.compile("^(?:Area|Dungeon): (.+)$");
	/** " Mining Speed: ⸕2,431" and friends from the stats widget. */
	private static final Pattern STAT = Pattern.compile("^([A-Z][A-Za-z' ]+): [^\\dA-Za-z]*([\\d,]+(?:\\.\\d+)?)%?$");
	private static final Pattern PET = Pattern.compile("^\\[Lvl (\\d+)] (?:\\[[^]]*] )?(.+?)(?: ✦)?$");
	private static final Pattern PROFILE = Pattern.compile("^Profile: ([A-Za-z]+)");

	private static List<String> sidebar = List.of();
	private static List<String> tab = List.of();
	private static final Map<String, Double> STATS = new HashMap<>();
	private static boolean onSkyblock;
	private static String area = "";
	private static String location = "";
	private static String petName = "";
	private static int petLevel;
	private static double purse = -1;
	private static int cold;
	private static int cooldown;
	private static long areaSince;

	private Sky() {
	}

	public static void tick(Minecraft mc) {
		if (--cooldown > 0) return;
		cooldown = 5;
		update(mc);
	}

	public static void update(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			reset();
			return;
		}
		readSidebar(mc.level.getScoreboard());
		readTab(mc);
	}

	public static void reset() {
		sidebar = List.of();
		tab = List.of();
		STATS.clear();
		onSkyblock = false;
		area = location = petName = "";
		petLevel = 0;
		purse = -1;
		cold = 0;
	}

	private static void readSidebar(Scoreboard sb) {
		Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
		if (obj == null) {
			sidebar = List.of();
			onSkyblock = false;
			return;
		}
		String title = Txt.clean(obj.getDisplayName().getString());
		onSkyblock = title.contains("SKYBLOCK") || title.contains("SKIBLOCK");
		List<PlayerScoreEntry> entries = new ArrayList<>(sb.listPlayerScores(obj));
		entries.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());
		List<String> lines = new ArrayList<>();
		double newPurse = -1;
		int newCold = 0;
		String newLocation = "";
		for (PlayerScoreEntry e : entries) {
			if (e.isHidden()) continue;
			PlayerTeam team = sb.getPlayersTeam(e.owner());
			String line = Txt.strip(PlayerTeam.formatNameForTeam(team, e.ownerName()).getString());
			lines.add(line);
			String plain = Txt.clean(line);
			Matcher m = PURSE.matcher(plain);
			if (m.find()) newPurse = Txt.num(m.group(1), -1);
			m = COLD.matcher(plain);
			if (m.find()) newCold = Integer.parseInt(m.group(1));
			if (line.contains("⏣") || line.contains("ф")) newLocation = plain.replace("ф", "").trim();
		}
		sidebar = lines;
		purse = newPurse;
		cold = newCold;
		location = newLocation;
	}

	private static void readTab(Minecraft mc) {
		if (mc.getConnection() == null) return;
		List<PlayerInfo> infos = new ArrayList<>(mc.getConnection().getListedOnlinePlayers());
		// The same order the tab list itself uses, so a heading is followed by its own lines.
		infos.sort(Comparator.<PlayerInfo>comparingInt(p -> -p.getTabListOrder()).thenComparingInt(p -> p.getGameMode() == GameType.SPECTATOR ? 1 : 0)
			.thenComparing(p -> p.getTeam() == null ? "" : p.getTeam().getName()).thenComparing(p -> p.getProfile().name(), String::compareToIgnoreCase));
		List<String> lines = new ArrayList<>();
		for (PlayerInfo p : infos) {
			Component name = p.getTabListDisplayName();
			if (name != null) lines.add(Txt.strip(name.getString()));
		}
		applyTab(lines);
	}

	/** Split out so tests can feed lines directly. */
	public static void applyTab(List<String> lines) {
		tab = lines;
		STATS.clear();
		String newArea = "";
		petName = "";
		petLevel = 0;
		boolean petSection = false;
		for (String line : lines) {
			String plain = Txt.clean(line);
			Matcher m = AREA.matcher(plain);
			if (m.matches()) newArea = m.group(1).trim();
			m = STAT.matcher(line);
			if (m.matches()) STATS.put(m.group(1), Txt.num(m.group(2)));
			if (plain.equals("Pet:")) {
				petSection = true;
				continue;
			}
			m = PET.matcher(line);
			if (petSection && m.matches()) {
				petLevel = Integer.parseInt(m.group(1));
				petName = Txt.clean(m.group(2));
			}
			if (!line.isEmpty()) petSection = false;
		}
		if (!newArea.equals(area)) {
			area = newArea;
			areaSince = System.currentTimeMillis();
		}
	}

	public static List<String> sidebar() {
		return sidebar;
	}

	public static List<String> tab() {
		return tab;
	}

	/** Lines under a tab list heading such as "Frozen Corpses:", up to the next heading or gap. */
	public static List<String> tabSection(String heading) {
		List<String> out = new ArrayList<>();
		boolean in = false;
		for (String line : tab) {
			if (line.startsWith(heading)) {
				in = true;
				continue;
			}
			if (!in) continue;
			if (line.isBlank() || line.endsWith(":")) break;
			out.add(line);
		}
		return out;
	}

	public static boolean onSkyblock() {
		return onSkyblock;
	}

	/** The island, from the tab list: "Crystal Hollows", "Safari", "Catacombs". */
	public static String area() {
		return area;
	}

	public static boolean inArea(String... names) {
		for (String n : names) {
			if (area.equalsIgnoreCase(n)) return true;
		}
		return false;
	}

	public static boolean onMiningIsland() {
		return inArea("Dwarven Mines", "Crystal Hollows", "Mineshaft", "Glacite Tunnels", "Deep Caverns", "Gold Mine");
	}

	/** Seconds since the island last changed. */
	public static double secondsInArea() {
		return (System.currentTimeMillis() - areaSince) / 1000.0;
	}

	/** The smaller place name next to the ⏣ on the sidebar. */
	public static String location() {
		return location;
	}

	/** Coins in the purse, or -1 when the sidebar does not show it. */
	public static double purse() {
		return purse;
	}

	public static int cold() {
		return cold;
	}

	public static double stat(String name, double fallback) {
		return STATS.getOrDefault(name, fallback);
	}

	public static String petName() {
		return petName;
	}

	public static int petLevel() {
		return petLevel;
	}

	public static boolean sidebarContains(String text) {
		for (String s : sidebar) {
			if (s.contains(text)) return true;
		}
		return false;
	}

	public static String profileName() {
		for (String line : tab) {
			Matcher m = PROFILE.matcher(Txt.clean(line));
			if (m.find()) return m.group(1);
		}
		return "";
	}
}
