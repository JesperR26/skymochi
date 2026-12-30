package dev.skymochi.music;

import com.mojang.blaze3d.platform.InputConstants;
import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.core.Chat;
import dev.skymochi.gui.Pictures;
import dev.skymochi.hud.Hud;
import java.io.IOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

/** Follows what Spotify or YouTube Music plays, with its cover and lyrics, and passes the keys on to it. */
public final class Music {
	private static final long POLL_MS = 400;
	private static final long RETRY_MS = 15_000;
	private static final int MAX_FAILS = 3;
	private static final long LENGTH_WAIT_MS = 2500;
	private static final long LYRICS_RETRY_MS = 30_000;
	private static final int KEEP_LYRICS = 40;
	private static final long MAX_COVER_PIXELS = 16_000_000;
	/** When to look at the cover after the song changed. Apps often set it a moment later than the title. */
	private static final long[] COVER_AT = {0, 700, 2000, 5000};

	/**
	 * Everything the panel shows.
	 *
	 * @param seenAt when the song came on
	 * @param quietSince when it stopped playing, or 0 while it plays
	 * @param lyricsAt when the answer about the lyrics came
	 */
	public record View(Song song, Beat beat, long seenAt, long quietSince, Lyrics lyrics, long lyricsAt) {
		public long at(long time) {
			long at = beat.at(time);
			return song.lengthMs() > 0 ? Math.min(at, song.lengthMs()) : at;
		}
	}

	private static final Map<Player.Button, KeyMapping> KEYS = new EnumMap<>(Player.Button.class);
	private static ScheduledExecutorService worker;
	private static long askedAt;

	// Written by the game thread, read by the worker.
	private static volatile boolean wanted;
	private static volatile boolean wantLyrics;
	private static volatile Player.Source from = new Player.Source(App.SPOTIFY, false);

	// Written by the worker, read by the game thread.
	private static volatile View view;
	private static volatile String problem = "";
	private static volatile Art art;

	// Only used by the worker.
	private static Player player;
	private static int fails;
	private static long brokenUntil;
	private static String logged = "";
	private static Player.Now before;
	private static boolean fresh;
	private static int coverStep;
	private static int coverHash;
	private static Lyrics lyrics = Lyrics.of(Lyrics.State.LOADING);
	private static long lyricsAt;
	private static boolean lyricsAsked;
	private static final Map<String, Lyrics> KNOWN = new LinkedHashMap<>(16, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Lyrics> e) {
			return size() > KEEP_LYRICS;
		}
	};

	private static volatile boolean pretending;

	private Music() {
	}

	// The game's side

	public static void keys(KeyMapping previous, KeyMapping playPause, KeyMapping next) {
		KEYS.put(Player.Button.PREVIOUS, previous);
		KEYS.put(Player.Button.PLAY_PAUSE, playPause);
		KEYS.put(Player.Button.NEXT, next);
	}

	/** The name of the key for a button, the way the controls of the game write it down. */
	public static String key(Player.Button b) {
		KeyMapping k = KEYS.get(b);
		return Config.showingDefaults() ? k.getDefaultKey().getName() : k.saveString();
	}

	/** Changes the same key as the controls screen of the game does. */
	public static void key(Player.Button b, String name) {
		KEYS.get(b).setKey(InputConstants.getKey(name));
		KeyMapping.resetMapping();
		Minecraft.getInstance().options.save();
	}

	public static boolean supported() {
		return pretending || windows() || app() == App.SPOTIFY && SpotifyKey.on();
	}

	static boolean windows() {
		return Util.getPlatform() == Util.OS.WINDOWS;
	}

	/** The app that was chosen. */
	public static App app() {
		return App.values()[Config.get().music.app];
	}

	/** What is on now, or null when there is nothing. */
	public static View view() {
		return view;
	}

	/** The cover, or null when the song has none. */
	public static Art art() {
		return art;
	}

	/** Why nothing works, or an empty text. */
	public static String problem() {
		return supported() ? problem : app() == App.SPOTIFY ? "Only works on Windows, or with your own Spotify key" : app().title + " only works on Windows";
	}

	/** Keeps following the music for a moment, also when the panel is switched off. */
	public static void look() {
		askedAt = System.currentTimeMillis();
	}

	public static void tick(Minecraft mc) {
		for (Map.Entry<Player.Button, KeyMapping> e : KEYS.entrySet()) {
			while (e.getValue().consumeClick()) press(e.getKey());
		}
		Config.Music c = Config.get().music;
		wantLyrics = c.lyrics;
		source();
		wanted = supported() && (mc.player != null && (Hud.isOn("music") || Hud.isOn("lyrics")) || System.currentTimeMillis() - askedAt < 2000);
		if (wanted) worker();
	}

	private static Player.Source source() {
		return from = new Player.Source(app(), Config.get().music.otherApps);
	}

	public static void press(Player.Button b) {
		if (!supported()) {
			Chat.say(problem());
			return;
		}
		Player.Source to = source();
		worker().execute(() -> {
			String wrong = to.others() ? "There is no music app open" : to.app() == App.SPOTIFY && SpotifyKey.on() ? "Spotify isn't playing anywhere" : to.app().title + " isn't open";
			try {
				if (player().press(b, to)) return;
			} catch (Exception | LinkageError e) {
				log(e);
				wrong = "The music app does not listen";
			}
			String say = wrong;
			Minecraft.getInstance().execute(() -> Chat.say(say));
		});
		// Show what it did right away.
		worker().schedule(Music::poll, 150, TimeUnit.MILLISECONDS);
	}

	/** For the tests: another app, and another place to get lyrics from. */
	public static void use(Player pretend, String lyricsServer) {
		pretending = true;
		LyricsSource.server = lyricsServer;
		worker().execute(() -> {
			player = pretend;
			brokenUntil = 0;
		});
	}

	/** For the tests: another Spotify on the web, and another browser to log in with. */
	public static void useWeb(String server, Consumer<String> browser) {
		SpotifyKey.accounts = SpotifyKey.api = server;
		SpotifyKey.browser = browser;
		worker().execute(() -> player = new EveryPlayer(null, new WebPlayer(), SpotifyKey::on));
	}

	// The worker's side

	private static synchronized ScheduledExecutorService worker() {
		if (worker == null) {
			worker = Executors.newSingleThreadScheduledExecutor(r -> {
				Thread t = new Thread(r, "SkyMochi music");
				t.setDaemon(true);
				t.setPriority(Thread.MIN_PRIORITY);
				return t;
			});
			worker.scheduleWithFixedDelay(Music::poll, 0, POLL_MS, TimeUnit.MILLISECONDS);
		}
		return worker;
	}

	private static Player player() throws Exception {
		if (player == null) player = new EveryPlayer(windows() ? new WindowsPlayer() : null, new WebPlayer(), SpotifyKey::on);
		return player;
	}

	private static void log(Throwable t) {
		String s = t.toString();
		if (!s.equals(logged)) Skymochi.LOGGER.warn("The media controls failed", t);
		logged = s;
	}

	private static void poll() {
		long time = System.currentTimeMillis();
		if (!wanted || time < brokenUntil) return;
		try {
			follow(player().now(from), time);
			fails = 0;
			problem = "";
		} catch (Exception | LinkageError e) {
			log(e);
			// One missed answer is no reason to hide everything.
			if (++fails < MAX_FAILS) return;
			fails = 0;
			view = null;
			before = null;
			if (!pretending) player = null;
			brokenUntil = time + RETRY_MS;
			problem = "Windows gives no access to its media controls";
		}
	}

	private static void follow(Player.Now n, long time) throws Exception {
		if (n == null || n.title().isBlank()) {
			view = null;
			before = null;
			return;
		}
		View old = view;
		Song song = new Song(n.title(), n.artist(), n.album(), 0);
		boolean skipped = old == null || !song.same(old.song);
		long seenAt = skipped ? time : old.seenAt;
		if (skipped) {
			// The first song that is seen can have been on for a while.
			fresh = before == null || Beat.fresh(n, time);
			coverStep = 0;
			lyrics = Lyrics.of(Lyrics.State.LOADING);
			lyricsAsked = false;
			lyricsAt = time;
		} else if (before != null && n.measuredAt() != before.measuredAt()) {
			fresh = true;
		}
		song = new Song(song.title(), song.artist(), song.album(), fresh ? n.lengthMs() : 0);
		Beat beat = Beat.next(old == null ? null : old.beat, before, n, skipped, time);
		before = n;
		if (wantLyrics && !lyricsAsked && (fresh || time - seenAt > LENGTH_WAIT_MS)) findLyrics(song);
		long quietSince = n.playing() ? 0 : skipped || old.quietSince == 0 ? time : old.quietSince;
		view = new View(song, beat, seenAt, quietSince, lyrics, lyricsAt);
		if (coverStep < COVER_AT.length && time - seenAt >= COVER_AT[coverStep]) {
			coverStep++;
			findCover(coverStep == COVER_AT.length);
		}
	}

	private static void findLyrics(Song song) {
		lyricsAsked = true;
		String key = song.title() + "\n" + song.artist() + "\n" + song.album();
		Lyrics known = KNOWN.get(key);
		if (known != null || song.artist().isBlank()) {
			lyrics = known != null ? known : Lyrics.of(Lyrics.State.NONE);
			lyricsAt = System.currentTimeMillis();
			return;
		}
		LyricsSource.find(song).whenCompleteAsync((found, error) -> {
			if (found != null) KNOWN.put(key, found);
			else Skymochi.LOGGER.warn("Could not load lyrics: {}", String.valueOf(error));
			View v = view;
			if (v == null || !song.same(v.song)) return;
			lyrics = found != null ? found : Lyrics.of(Lyrics.State.FAILED);
			lyricsAt = System.currentTimeMillis();
			view = new View(v.song, v.beat, v.seenAt, v.quietSince, lyrics, lyricsAt);
			if (found == null) worker.schedule(() -> {
				if (view != null && song.same(view.song)) lyricsAsked = false;
			}, LYRICS_RETRY_MS, TimeUnit.MILLISECONDS);
		}, worker);
	}

	private static void findCover(boolean last) throws Exception {
		byte[] file = player().cover(from);
		int hash = Arrays.hashCode(file);
		if (file == null && !last || hash == coverHash) return;
		coverHash = hash;
		Art found = null;
		if (file != null) {
			try {
				found = Art.of(Covers.trim(Pictures.read(file, MAX_COVER_PIXELS)));
			} catch (IOException | RuntimeException e) {
				Skymochi.LOGGER.warn("Could not read the cover: {}", e.toString());
			}
		}
		art = found;
	}
}
