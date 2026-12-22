package dev.skymochi.core;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import java.util.HashMap;
import java.util.Map;

/** Item prices from the public SkyHelper price list (bazaar and lowest auctions in one file). */
public final class Prices {
	private static final String URL = "https://raw.githubusercontent.com/SkyHelperBot/Prices/main/pricesV2.json";
	private static volatile Map<String, Double> prices = Map.of();
	private static volatile String status = "Not loaded yet";
	private static volatile boolean loading;
	private static long loadedAt;
	private static long triedAt;

	private Prices() {
	}

	public static void tick() {
		if (!Config.get().prices.online || loading) return;
		long now = System.currentTimeMillis();
		long every = Config.get().prices.refreshMinutes * 60_000L;
		if (now - loadedAt < every || now - triedAt < 60_000) return;
		refresh();
	}

	public static void refresh() {
		if (loading) return;
		loading = true;
		triedAt = System.currentTimeMillis();
		status = "Loading...";
		Http.get(URL).thenApply(Prices::parse).whenComplete((map, error) -> {
			loading = false;
			if (error != null || map.isEmpty()) {
				status = "Could not load prices, trying again in a minute";
				Skymochi.LOGGER.warn("Could not load prices", error);
				return;
			}
			prices = map;
			loadedAt = System.currentTimeMillis();
			status = "";
		});
	}

	static Map<String, Double> parse(String json) {
		JsonObject o = new Gson().fromJson(json, JsonObject.class);
		Map<String, Double> out = new HashMap<>(o.size() * 2);
		for (Map.Entry<String, JsonElement> e : o.entrySet()) {
			if (e.getValue().isJsonPrimitive() && e.getValue().getAsJsonPrimitive().isNumber()) out.put(e.getKey(), e.getValue().getAsDouble());
		}
		return out;
	}

	public static void set(Map<String, Double> p) {
		prices = p;
		loadedAt = System.currentTimeMillis();
		status = "";
	}

	public static boolean ready() {
		return !prices.isEmpty();
	}

	/** Market price, or 0 when unknown. */
	public static double get(String id) {
		if (id == null || id.isEmpty()) return 0;
		if (id.equals("SKYBLOCK_COIN")) return 1;
		return prices.getOrDefault(id, 0.0);
	}

	/** What you keep after selling, with the tax from the settings taken off. */
	public static double sell(String id) {
		if ("SKYBLOCK_COIN".equals(id)) return 1;
		return get(id) * (1 - Config.get().prices.taxTenths / 1000.0);
	}

	public static String status() {
		if (!Config.get().prices.online) return "Prices are switched off";
		if (ready()) return prices.size() + " prices, updated " + Txt.duration((System.currentTimeMillis() - loadedAt) / 1000.0) + " ago";
		return status;
	}
}
