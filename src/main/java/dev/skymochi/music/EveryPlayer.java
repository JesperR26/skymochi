package dev.skymochi.music;

import dev.skymochi.Skymochi;
import java.util.function.BooleanSupplier;

/** Follows the music on this PC, and with a {@link SpotifyKey} also what plays somewhere else. */
final class EveryPlayer implements Player {
	private static final long RETRY_MS = 15_000;

	/** Null where there is no way to ask the system. */
	private final Player here;
	private final WebPlayer web;
	/** Whether the web can be asked. */
	private final BooleanSupplier key;
	/** Where the song on the screen comes from, so the keys and the cover go to the same place. */
	private Player shown;
	private App shownFor;
	private long brokenUntil;

	EveryPlayer(Player here, WebPlayer web, BooleanSupplier key) {
		this.here = here;
		this.web = web;
		this.key = key;
	}

	@Override
	public Now now(Source from) throws Exception {
		boolean key = key(from);
		Source only = new Source(from.app(), false);
		shownFor = from.app();
		Now local = here(only, key);
		if (local != null && (local.playing() || !key)) {
			web.rest();
			return show(here, local);
		}
		Now remote = key ? web.now(from) : null;
		if (remote != null && remote.playing()) return show(web, remote);
		if (local != null) return show(here, local);
		Now other = from.others() ? here(from, key) : null;
		if (other != null && (other.playing() || remote == null)) return show(here, other);
		return remote != null ? show(web, remote) : null;
	}

	private Now show(Player p, Now n) {
		shown = p;
		return n;
	}

	/** The key is for Spotify only. */
	private boolean key(Source from) {
		return from.app() == App.SPOTIFY && key.getAsBoolean();
	}

	private Now here(Source from, boolean key) throws Exception {
		if (here == null || key && System.currentTimeMillis() < brokenUntil) return null;
		try {
			return here.now(from);
		} catch (Exception | LinkageError e) {
			if (!key) throw e;
			// The web still works then.
			Skymochi.LOGGER.warn("The media controls failed: {}", e.toString());
			brokenUntil = System.currentTimeMillis() + RETRY_MS;
			return null;
		}
	}

	@Override
	public byte[] cover(Source from) throws Exception {
		return shown == null ? null : shown.cover(from);
	}

	@Override
	public boolean press(Button button, Source from) throws Exception {
		if (shown == here && here != null && shownFor == from.app()) return here.press(button, from);
		if (key(from)) return web.press(button, from);
		return here != null && here.press(button, from);
	}
}
