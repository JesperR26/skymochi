package dev.skymochi.leaderboard;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.core.Http;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;

/** Reads public leaderboards from Elite. Only asked for while the leaderboard page is open. */
public final class Boards {
	public static final String CREDIT_URL = "https://eliteskyblock.com/";
	public static final int PAGE = 20;
	private static final String API = "https://api.eliteskyblock.com";
	private static final Pattern PROFILE_ID = Pattern.compile("^Profile ID: ([0-9a-fA-F-]{32,36})$");
	private static final long FRESH_MS = 5 * 60_000;

	public record Board(String id, String title, String category) {
	}

	public record Entry(String name, String profile, double amount) {
	}

	public record Page(String id, int offset, List<Entry> entries, int total, double minimum) {
	}

	/** Someone's place on one leaderboard. {@code next} is the player right above, or null. */
	public record Spot(int rank, double amount, Entry next, double minimum) {
	}

	/** A player that was looked up, with their rank on every leaderboard. */
	public record Player(String uuid, String name, String profileId, Map<String, Integer> ranks) {
	}

	private record Cached<T>(T value, long at) {
	}

	private static volatile List<Board> boards = List.of();
	private static final Map<String, Cached<Page>> PAGES = new HashMap<>();
	private static final Map<String, Cached<Spot>> SPOTS = new HashMap<>();
	private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
	private static Player found;
	private static String searchStatus = "";
	private static volatile Map<String, Integer> ranks = Map.of();
	private static volatile long ranksAt;
	private static volatile String status = "";
	private static final Set<String> BUSY = java.util.concurrent.ConcurrentHashMap.newKeySet();

	private Boards() {
	}

	/** Hypixel prints the profile id when you join; it is needed to look up your own rank. */
	public static void onChat(String text) {
		Matcher m = PROFILE_ID.matcher(text);
		if (!m.matches()) return;
		String id = m.group(1).replace("-", "");
		if (id.equals(Config.get().boards.profileId)) return;
		Config.get().boards.profileId = id;
		ranks = Map.of();
		ranksAt = 0;
		SPOTS.clear();
		Config.save();
	}

	public static String status() {
		return status;
	}

	public static List<Board> boards() {
		return boards;
	}

	public static List<String> categories() {
		Set<String> out = new LinkedHashSet<>();
		for (Board b : boards) out.add(b.category);
		return new ArrayList<>(out);
	}

	public static List<Board> in(String category) {
		List<Board> out = new ArrayList<>();
		for (Board b : boards) {
			if (b.category.equals(category)) out.add(b);
		}
		return out;
	}

	public static Board find(String id) {
		for (Board b : boards) {
			if (b.id.equals(id)) return b;
		}
		return null;
	}

	private static void get(String key, String path, java.util.function.Consumer<String> use) {
		if (!Config.get().boards.elite || !BUSY.add(key)) return;
		status = "Loading...";
		Http.get(API + path).whenComplete((body, error) -> Minecraft.getInstance().execute(() -> {
			BUSY.remove(key);
			if (error != null) {
				status = "Could not reach the leaderboard server";
				Skymochi.LOGGER.warn("Leaderboard request failed", error);
				return;
			}
			try {
				use.accept(body);
				status = "";
			} catch (RuntimeException e) {
				status = "The leaderboard server sent something unexpected";
				Skymochi.LOGGER.warn("Could not read leaderboard", e);
			}
		}));
	}

	public static void loadBoards() {
		if (boards.isEmpty()) get("boards", "/leaderboards", body -> boards = parseBoards(body));
	}

	static List<Board> parseBoards(String body) {
		JsonObject o = new Gson().fromJson(body, JsonObject.class).getAsJsonObject("leaderboards");
		List<Board> out = new ArrayList<>();
		for (Map.Entry<String, JsonElement> e : o.entrySet()) {
			JsonObject b = e.getValue().getAsJsonObject();
			if (b.has("intervalType") && !b.get("intervalType").getAsString().equals("Current")) continue;
			out.add(new Board(e.getKey(), text(b, "title", e.getKey()), text(b, "category", "Other")));
		}
		// General first, then by name, so networth and SkyBlock level are on top.
		out.sort(Comparator.<Board, Boolean>comparing(b -> !b.category.equals("General")).thenComparing(Board::category).thenComparing(Board::title));
		return out;
	}

	private static String text(JsonObject o, String key, String fallback) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : fallback;
	}

	private static double number(JsonObject o, String key) {
		return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsDouble() : 0;
	}

	/** Returns the page when loaded, otherwise starts loading it and returns null. */
	public static Page page(String id, int offset) {
		String key = id + "@" + offset;
		Cached<Page> c = PAGES.get(key);
		if (c != null && System.currentTimeMillis() - c.at < FRESH_MS) return c.value;
		if (!status.startsWith("Could not") && !status.startsWith("The leaderboard")) {
			get(key, "/leaderboard/" + URLEncoder.encode(id, StandardCharsets.UTF_8) + "?limit=" + PAGE + "&offset=" + offset,
				body -> PAGES.put(key, new Cached<>(parsePage(id, offset, body), System.currentTimeMillis())));
		}
		return c == null ? null : c.value;
	}

	static Page parsePage(String id, int offset, String body) {
		JsonObject o = new Gson().fromJson(body, JsonObject.class);
		List<Entry> entries = new ArrayList<>();
		for (JsonElement e : o.getAsJsonArray("entries")) {
			JsonObject x = e.getAsJsonObject();
			entries.add(new Entry(text(x, "ign", "?"), text(x, "profile", ""), number(x, "amount")));
		}
		return new Page(id, offset, entries, (int) number(o, "maxEntries"), number(o, "minimumScore"));
	}

	public static void retry() {
		status = "";
		loadBoards();
	}

	/** Own ranks, or an empty map. This is the one request that contains your public player and profile id. */
	public static Map<String, Integer> ranks() {
		Config.Boards c = Config.get().boards;
		if (!c.elite || !c.showOwnRank || c.profileId.isEmpty()) return Map.of();
		long now = System.currentTimeMillis();
		if (now - ranksAt > FRESH_MS) {
			ranksAt = now;
			String uuid = ownUuid();
			get("ranks", "/leaderboards/" + uuid + "/" + c.profileId, body -> ranks = parseRanks(body));
		}
		return ranks;
	}

	public static String ownUuid() {
		return Minecraft.getInstance().getUser().getProfileId().toString().replace("-", "");
	}

	/** A player's exact place on a board, or null while it loads. A rank of 0 or less means they are not on it. */
	public static Spot spot(String board, String uuid, String profile) {
		if (!Config.get().boards.elite || uuid.isEmpty() || profile.isEmpty()) return null;
		String key = board + "@" + uuid;
		Cached<Spot> c = SPOTS.get(key);
		long now = System.currentTimeMillis();
		if (c == null || now - c.at > FRESH_MS) {
			// Remember the attempt, so a failing request is not repeated every frame.
			SPOTS.put(key, new Cached<>(c == null ? null : c.value, now));
			get("spot " + key, "/leaderboard/" + URLEncoder.encode(board, StandardCharsets.UTF_8) + "/" + uuid + "/" + profile + "?upcoming=1",
				body -> SPOTS.put(key, new Cached<>(parseSpot(body), System.currentTimeMillis())));
		}
		return c == null ? null : c.value;
	}

	static Spot parseSpot(String body) {
		JsonObject o = new Gson().fromJson(body, JsonObject.class);
		Entry next = null;
		if (o.has("upcomingPlayers") && o.get("upcomingPlayers").isJsonArray() && !o.getAsJsonArray("upcomingPlayers").isEmpty()) {
			JsonObject n = o.getAsJsonArray("upcomingPlayers").get(0).getAsJsonObject();
			next = new Entry(text(n, "ign", "?"), text(n, "profile", ""), number(n, "amount"));
		}
		return new Spot((int) number(o, "rank"), number(o, "amount"), next, number(o, "minAmount"));
	}

	public static Player found() {
		return found;
	}

	public static String searchStatus() {
		return searchStatus;
	}

	/** Looks a player up by name: Mojang knows the id, Elite the profile and its ranks. */
	public static void search(String name) {
		found = null;
		String n = name.trim();
		if (!NAME.matcher(n).matches()) {
			searchStatus = "That is not a Minecraft name";
			return;
		}
		searchStatus = "Looking for " + n + "...";
		Http.get("https://api.mojang.com/users/profiles/minecraft/" + n).thenCompose(body -> {
			JsonObject o = new Gson().fromJson(body, JsonObject.class);
			String uuid = text(o, "id", "");
			String exact = text(o, "name", n);
			if (!uuid.matches("[0-9a-f]{32}")) throw new IllegalStateException("No such player");
			return Http.get(API + "/weight/" + uuid).thenCompose(w -> {
				String profile = text(new Gson().fromJson(w, JsonObject.class), "selectedProfileId", "");
				if (!profile.matches("[0-9a-fA-F-]{32,36}")) throw new IllegalStateException("No profile");
				String id = profile.replace("-", "");
				return Http.get(API + "/leaderboards/" + uuid + "/" + id).thenApply(ranks -> new Player(uuid, exact, id, parseRanks(ranks)));
			});
		}).whenComplete((p, error) -> Minecraft.getInstance().execute(() -> {
			if (error != null) {
				Skymochi.LOGGER.warn("Player lookup failed", error);
				searchStatus = "Could not find " + n + " on the leaderboards";
				return;
			}
			found = p;
			searchStatus = "";
		}));
	}

	static Map<String, Integer> parseRanks(String body) {
		Map<String, Integer> out = new HashMap<>();
		JsonObject o = new Gson().fromJson(body, JsonObject.class);
		if (!o.has("ranks") || !o.get("ranks").isJsonObject()) return out;
		for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("ranks").entrySet()) {
			if (!e.getValue().isJsonObject()) continue;
			int rank = (int) number(e.getValue().getAsJsonObject(), "rank");
			if (rank > 0) out.put(e.getKey(), rank);
		}
		return out;
	}
}
