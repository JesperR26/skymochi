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

	private record Cached<T>(T value, long at) {
	}

	private static volatile List<Board> boards = List.of();
	private static final Map<String, Cached<Page>> PAGES = new HashMap<>();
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
		if (!Config.get().boards.online || !BUSY.add(key)) return;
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
		if (!c.online || !c.showOwnRank || c.profileId.isEmpty()) return Map.of();
		long now = System.currentTimeMillis();
		if (now - ranksAt > FRESH_MS) {
			ranksAt = now;
			String uuid = Minecraft.getInstance().getUser().getProfileId().toString().replace("-", "");
			get("ranks", "/leaderboards/" + uuid + "/" + c.profileId, body -> ranks = parseRanks(body));
		}
		return ranks;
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
