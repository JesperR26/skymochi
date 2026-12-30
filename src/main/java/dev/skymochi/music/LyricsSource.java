package dev.skymochi.music;

import com.google.gson.Gson;
import dev.skymochi.core.Http;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Finds lyrics at lrclib.net, a free and open collection. It only gets to see the song: title, artist, album and length. */
final class LyricsSource {
	private static final Gson GSON = new Gson();
	private static final int MAX_OFF_SECONDS = 4;
	/** They ask to leave some time between two requests. */
	private static final Executor SOON = CompletableFuture.delayedExecutor(400, TimeUnit.MILLISECONDS);
	/** "- Remastered 2011", "- Radio Edit" and what else Spotify adds after a dash, and "(feat. Someone)". */
	private static final Pattern EXTRA = Pattern.compile("\\s+-\\s+.*?(remaster|version|edit|mono|stereo|mix|live|bonus|from ).*$|\\s*[(\\[](feat\\.?|ft\\.?|with|remaster).*?[)\\]]",
		Pattern.CASE_INSENSITIVE);
	private static final Pattern NEXT_ARTIST = Pattern.compile("\\s*(,|;|&| feat\\.? | ft\\.? | x )\\s*", Pattern.CASE_INSENSITIVE);
	static volatile String server = "https://lrclib.net";

	private LyricsSource() {
	}

	/** One entry of their collection. The names are theirs. */
	static final class Found {
		String artistName;
		double duration;
		boolean instrumental;
		String plainLyrics;
		String syncedLyrics;

		boolean timed() {
			return syncedLyrics != null && !syncedLyrics.isBlank();
		}
	}

	static CompletableFuture<Lyrics> find(Song song) {
		String exact = "/api/get?track_name=" + encode(song.title()) + "&artist_name=" + encode(song.artist())
			+ (song.album().isBlank() ? "" : "&album_name=" + encode(song.album())) + (song.lengthMs() < 1000 ? "" : "&duration=" + Math.round(song.lengthMs() / 1000.0));
		return get(exact, Found.class).thenCompose(hit -> {
			if (hit != null && (hit.timed() || hit.instrumental)) return CompletableFuture.completedFuture(read(hit));
			// Often there is an entry with a slightly other title, album or list of artists.
			String wider = "/api/search?track_name=" + encode(plainTitle(song.title())) + "&artist_name=" + encode(firstArtist(song.artist()));
			return CompletableFuture.supplyAsync(() -> get(wider, Found[].class), SOON).thenCompose(f -> f).thenApply(all -> {
				Found best = pick(all == null ? List.of() : List.of(all), song);
				return read(best != null ? best : hit);
			});
		});
	}

	private static Lyrics read(Found f) {
		if (f == null) return Lyrics.of(Lyrics.State.NONE);
		if (f.timed()) return Lyrics.timed(f.syncedLyrics);
		if (f.instrumental) return Lyrics.of(Lyrics.State.INSTRUMENTAL);
		return Lyrics.of(f.plainLyrics == null || f.plainLyrics.isBlank() ? Lyrics.State.NONE : Lyrics.State.NOT_TIMED);
	}

	/** The timed one by this artist whose length is closest, so the lines stay in step with this recording. */
	static Found pick(List<Found> all, Song song) {
		Found best = null;
		double bestOff = Double.MAX_VALUE;
		String artist = simple(firstArtist(song.artist()));
		for (Found f : all) {
			if (f == null || !f.timed() || f.artistName == null || !simple(f.artistName).contains(artist)) continue;
			double off = song.lengthMs() == 0 ? 0 : Math.abs(f.duration - song.lengthMs() / 1000.0);
			if (off <= MAX_OFF_SECONDS && off < bestOff) {
				best = f;
				bestOff = off;
			}
		}
		return best;
	}

	static String plainTitle(String title) {
		String s = EXTRA.matcher(title).replaceAll("").strip();
		return s.isEmpty() ? title : s;
	}

	static String firstArtist(String artist) {
		String s = NEXT_ARTIST.split(artist.strip())[0].strip();
		return s.isEmpty() ? artist : s;
	}

	private static String simple(String s) {
		return Normalizer.normalize(s, Normalizer.Form.NFKD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).strip();
	}

	private static String encode(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8);
	}

	private static <T> CompletableFuture<T> get(String path, Class<T> type) {
		return Http.getBytes(server + path).thenApply(b -> b == null ? null : GSON.fromJson(new String(b, StandardCharsets.UTF_8), type));
	}
}
