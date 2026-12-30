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
	private long brokenUntil;

	EveryPlayer(Player here, WebPlayer web, BooleanSupplier key) {
		this.here = here;
		this.web = web;
		this.key = key;
	}

	@Override
	public Now now(boolean others) throws Exception {
		boolean key = this.key.getAsBoolean();
		Now local = here(false, key);
		if (local != null && (local.playing() || !key)) {
			web.rest();
			return show(here, local);
		}
		Now remote = key ? web.now(others) : null;
		if (remote != null && remote.playing()) return show(web, remote);
		if (local != null) return show(here, local);
		Now other = others ? here(true, key) : null;
		if (other != null && (other.playing() || remote == null)) return show(here, other);
		return remote != null ? show(web, remote) : null;
	}

	private Now show(Player p, Now n) {
		shown = p;
		return n;
	}

	private Now here(boolean others, boolean key) throws Exception {
		if (here == null || key && System.currentTimeMillis() < brokenUntil) return null;
		try {
			return here.now(others);
		} catch (Exception | LinkageError e) {
			if (!key) throw e;
			// The web still works then.
			Skymochi.LOGGER.warn("The media controls failed: {}", e.toString());
			brokenUntil = System.currentTimeMillis() + RETRY_MS;
			return null;
		}
	}

	@Override
	public byte[] cover(boolean others) throws Exception {
		return shown == null ? null : shown.cover(others);
	}

	@Override
	public boolean press(Button button, boolean others) throws Exception {
		if (shown != null && shown != web) return shown.press(button, others);
		if (key.getAsBoolean()) return web.press(button, others);
		return here != null && here.press(button, others);
	}
}
