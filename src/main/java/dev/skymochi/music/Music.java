package dev.skymochi.music;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.core.Chat;
import dev.skymochi.gui.Pictures;
import dev.skymochi.gui.Pictures.Picture;
import dev.skymochi.hud.Hud;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** Follows what Spotify plays, with its cover and lyrics, and passes the keys on to it. */
public final class Music {
	private static final long POLL_MS = 400;
	private static final long RETRY_MS = 15_000;
	private static final int MAX_FAILS = 3;
	private static final long LENGTH_WAIT_MS = 2500;
	private static final long LYRICS_RETRY_MS = 30_000;
	private static final int KEEP_LYRICS = 40;
	private static final int COVER_SIZE = 160;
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
	private static volatile boolean wantCover;
	private static volatile boolean wantLyrics;
	private static volatile boolean others;

	// Written by the worker, read by the game thread.
	private static volatile View view;
	private static volatile String problem = "";
	/** Only used on the game thread. */
	private static Identifier cover;
	private static int covers;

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
		return pretending || Util.getPlatform() == Util.OS.WINDOWS;
	}

	/** What is on now, or null when there is nothing. */
	public static View view() {
		return view;
	}

	public static Identifier cover() {
		return cover;
	}

	/** Why nothing works, or an empty text. */
	public static String problem() {
		return supported() ? problem : "Only works on Windows";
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
		wantCover = c.cover;
		wantLyrics = c.lyrics;
		others = c.otherApps;
		wanted = supported() && (mc.player != null && Hud.isOn("music") || System.currentTimeMillis() - askedAt < 2000);
		if (wanted) worker();
	}

	public static void press(Player.Button b) {
		if (!supported()) {
			Chat.say(problem());
			return;
		}
		worker().execute(() -> {
			String wrong = others ? "There is no music app open" : "Spotify isn't open";
			try {
				if (player().press(b, others)) return;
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
		if (player == null) player = new WindowsPlayer();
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
			follow(player().now(others), time);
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
		if (wantCover && coverStep < COVER_AT.length && time - seenAt >= COVER_AT[coverStep]) {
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
		byte[] file = player().cover(others);
		int hash = Arrays.hashCode(file);
		if (file == null && !last || hash == coverHash) return;
		coverHash = hash;
		NativeImage image = null;
		if (file != null) {
			try {
				Picture p = Covers.trim(Pictures.read(file, MAX_COVER_PIXELS));
				int side = Math.min(p.w(), p.h());
				image = Pictures.cut(p, (p.w() - side) / 2.0, (p.h() - side) / 2.0, side, side, COVER_SIZE, COVER_SIZE, 0xFF000000).toNative();
			} catch (java.io.IOException | RuntimeException e) {
				Skymochi.LOGGER.warn("Could not read the cover: {}", e.toString());
			}
		}
		NativeImage ready = image;
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> {
			Identifier old = cover;
			cover = null;
			if (ready != null) {
				Identifier id = Identifier.fromNamespaceAndPath(Skymochi.MOD_ID, "music/cover/" + ++covers);
				mc.getTextureManager().register(id, new Pictures.Smooth("SkyMochi cover", ready));
				cover = id;
			}
			if (old != null) mc.getTextureManager().release(old);
		});
	}
}
