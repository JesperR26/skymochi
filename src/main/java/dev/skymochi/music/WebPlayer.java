package dev.skymochi.music;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.skymochi.Skymochi;
import dev.skymochi.core.Http;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/** Spotify through its web service, with the player's own {@link SpotifyKey}. It sees what plays on any device. */
class WebPlayer implements Player {
	// Spotify does not say how often one may ask, so this asks as little as the panel can do with.
	private static final long PLAYING_MS = 5000;
	private static final long PAUSED_MS = 8000;
	private static final long NOTHING_MS = 15_000;
	private static final long ERROR_MS = 20_000;
	/** Older than this it says nothing about now. */
	private static final long OLD_MS = 25_000;
	/** Not 300, because the ones Windows gives at that size have a frame, which {@link Covers} takes off. */
	private static final int COVER_SIZE = 400;
	private static final Gson GSON = new Gson();

	/** @param cover the address of the cover, or an empty text */
	record Report(Now now, String cover) {
	}

	private volatile Report report;
	private volatile long reportAt;
	private volatile long askAt;
	private volatile boolean asking;
	private volatile String coverFrom = "";
	private volatile byte[] coverFile;

	/** Forgets what it knew, and leaves Spotify a moment to notice what happened on this PC. */
	void rest() {
		report = null;
		askAt = System.currentTimeMillis() + 2500;
	}

	@Override
	public Now now(Source from) {
		long time = System.currentTimeMillis();
		if (!asking && time >= askAt) ask();
		Report r = report;
		return r == null || time - reportAt > OLD_MS ? null : r.now;
	}

	private void ask() {
		asking = true;
		long from = System.currentTimeMillis();
		send("GET", "").whenComplete((r, e) -> {
			long time = System.currentTimeMillis();
			try {
				if (e != null) {
					Skymochi.LOGGER.warn("Could not ask Spotify: {}", e.toString());
					askAt = time + ERROR_MS;
				} else {
					// The answer is about the moment in between.
					take(r, (from + time) / 2, time);
				}
			} catch (RuntimeException bad) {
				Skymochi.LOGGER.warn("Did not understand Spotify", bad);
				askAt = time + ERROR_MS;
			} finally {
				asking = false;
			}
		});
	}

	private void take(HttpResponse<String> r, long measuredAt, long time) {
		switch (r.statusCode()) {
			case 200, 204 -> {
				Report found = r.statusCode() == 204 ? null : read(r.body(), measuredAt);
				SpotifyKey.message("");
				report = found;
				reportAt = time;
				askAt = time + (found == null ? NOTHING_MS : pause(found.now));
			}
			case 401 -> {
				SpotifyKey.stale();
				askAt = time + 1000;
			}
			case 403 -> {
				SpotifyKey.message("Spotify says no. The owner of the key needs Premium");
				askAt = time + ERROR_MS * 3;
			}
			case 429 -> {
				SpotifyKey.message("Spotify wants a break, so this waits a while");
				askAt = time + 1000 * Math.max(5, r.headers().firstValueAsLong("Retry-After").orElse(60));
			}
			default -> askAt = time + ERROR_MS;
		}
	}

	/** When there can be something new. */
	private static long pause(Now n) {
		if (!n.playing()) return PAUSED_MS;
		long rest = n.lengthMs() - n.positionMs() + 400;
		return n.lengthMs() > 0 ? Math.clamp(rest, 500, PLAYING_MS) : PLAYING_MS;
	}

	private static CompletableFuture<HttpResponse<String>> send(String method, String what) {
		return SpotifyKey.token().thenCompose(t -> Http.ask(method, SpotifyKey.api + "/v1/me/player" + what, "Authorization", "Bearer " + t, ""));
	}

	/** Reads what is on, or gives null when that is nothing with a name, such as an ad. */
	static Report read(String json, long measuredAt) {
		JsonObject o = GSON.fromJson(json, JsonObject.class);
		if (o == null || !(o.get("item") instanceof JsonObject item)) return null;
		List<String> artists = new ArrayList<>();
		if (item.get("artists") instanceof JsonArray a) {
			for (JsonElement e : a) artists.add(text(e.getAsJsonObject(), "name"));
		}
		JsonObject album = item.get("album") instanceof JsonObject a ? a : new JsonObject();
		// An episode of a podcast has a show instead.
		JsonObject show = item.get("show") instanceof JsonObject s ? s : new JsonObject();
		String artist = artists.isEmpty() ? text(show, "name") : String.join(", ", artists);
		boolean playing = o.has("is_playing") && o.get("is_playing").getAsBoolean();
		Now now = new Now(text(item, "name"), artist, text(album, "name"), playing, number(o, "progress_ms"), measuredAt, number(item, "duration_ms"));
		return new Report(now, image(album.has("images") ? album : item.has("images") ? item : show));
	}

	private static String text(JsonObject o, String name) {
		return o.get(name) == null || o.get(name).isJsonNull() ? "" : o.get(name).getAsString();
	}

	private static long number(JsonObject o, String name) {
		return o.get(name) == null || o.get(name).isJsonNull() ? 0 : o.get(name).getAsLong();
	}

	/** The smallest one that is large enough. They come with the largest first. */
	private static String image(JsonObject from) {
		String best = "";
		if (!(from.get("images") instanceof JsonArray all)) return best;
		for (JsonElement e : all) {
			JsonObject i = e.getAsJsonObject();
			if (best.isEmpty() || number(i, "width") >= COVER_SIZE) best = text(i, "url");
		}
		return best;
	}

	@Override
	public byte[] cover(Source from) {
		Report r = report;
		if (r == null || r.cover.isEmpty()) return null;
		if (r.cover.equals(coverFrom)) return coverFile;
		coverFrom = r.cover;
		coverFile = null;
		String address = r.cover;
		Http.getBytes(address).whenComplete((file, e) -> {
			if (!address.equals(coverFrom)) return;
			coverFile = file;
			if (e != null) Skymochi.LOGGER.warn("Could not load the cover: {}", e.toString());
		});
		return null;
	}

	@Override
	public boolean press(Button button, Source from) throws Exception {
		Report r = report;
		boolean playing = r != null && r.now.playing();
		HttpResponse<String> a = (switch (button) {
			case PREVIOUS -> send("POST", "/previous");
			case NEXT -> send("POST", "/next");
			case PLAY_PAUSE -> send("PUT", playing ? "/pause" : "/play");
		}).get(8, TimeUnit.SECONDS);
		// Asking right away still gives the old song.
		askAt = System.currentTimeMillis() + 350;
		if (a.statusCode() == 401) SpotifyKey.stale();
		if (a.statusCode() / 100 == 2) {
			if (button == Button.PLAY_PAUSE && r != null) turn(r, !playing);
			return true;
		}
		Skymochi.LOGGER.warn("Spotify did not do {}: HTTP {}", button, a.statusCode());
		return false;
	}

	/** Shows it before Spotify tells. */
	private void turn(Report r, boolean playing) {
		long time = System.currentTimeMillis();
		Now n = r.now;
		long at = n.playing() ? n.positionMs() + time - n.measuredAt() : n.positionMs();
		report = new Report(new Now(n.title(), n.artist(), n.album(), playing, at, time, n.lengthMs()), r.cover);
	}
}
