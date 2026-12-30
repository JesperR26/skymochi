package dev.skymochi.hud;

import dev.skymochi.config.Config;
import dev.skymochi.gui.Theme;
import dev.skymochi.music.Lyrics;
import dev.skymochi.music.Music;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** The song that is on, or only its words in a panel of their own. */
public final class MusicHud extends HudWidget {
	public static final String PLAYER = "music";
	public static final String LYRICS = "lyrics";
	private static final long HIDE_AFTER_MS = 5000;
	private static final long NEW_SONG_MS = 10_000;

	private final PlayerPainter painter = new PlayerPainter(() -> cfg().look);
	private final boolean words;
	/** Stays for the moment in which the panel fades away. */
	private Music.View last;
	private float seen;
	private long lastFrame;

	private MusicHud(String id, String name, boolean on, float x, float y, boolean words) {
		super(id, name, on, x, y);
		this.words = words;
	}

	static MusicHud player() {
		return new MusicHud(PLAYER, "Spotify", true, 0.01F, 0.5F, false);
	}

	/** Off until it is wanted. Until then the words are in the player. */
	static MusicHud lyrics() {
		return new MusicHud(LYRICS, "Spotify Lyrics", false, 0.5F, 0.8F, true);
	}

	private static Config.Music cfg() {
		return Config.get().music;
	}

	private static boolean wordsInPlayer() {
		return cfg().lyrics && !Hud.isOn(LYRICS);
	}

	private boolean wanted(Music.View v) {
		if (v == null || words && (!cfg().lyrics || v.lyrics().state() != Lyrics.State.READY)) return false;
		long time = System.currentTimeMillis();
		return switch (cfg().show) {
			case Config.Music.SHOW_PLAYING -> v.quietSince() == 0 || time - v.quietSince() < HIDE_AFTER_MS;
			// The words are of no use for just a moment.
			case Config.Music.SHOW_NEW_SONG -> words || time - v.seenAt() < NEW_SONG_MS;
			default -> true;
		};
	}

	@Override
	public boolean active() {
		Music.View v = Music.view();
		boolean on = wanted(v);
		if (v != null) last = v;
		long now = System.nanoTime();
		// After a while without being drawn it starts over.
		float dt = (now - lastFrame) / 1.0E9F;
		seen = dt > 1 ? on ? 1 : 0 : Theme.approach(seen, on ? 1 : 0, 9, dt);
		lastFrame = now;
		return seen > 0.02F && last != null;
	}

	@Override
	protected int baseWidth(boolean preview) {
		return words ? painter.lyricsWidth() : painter.width();
	}

	@Override
	protected int baseHeight(boolean preview) {
		return words ? painter.lyricsHeight() : painter.height(shown(preview), wordsInPlayer());
	}

	private Music.View shown(boolean preview) {
		return preview ? Music.view() : last;
	}

	@Override
	protected void paint(GuiGraphicsExtractor g, boolean preview, float partialTick) {
		if (words) painter.paintLyrics(g, shown(preview), preview ? 1 : seen);
		else painter.paint(g, shown(preview), wordsInPlayer(), preview ? 1 : seen);
	}
}
