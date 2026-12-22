package dev.skymochi.session;

/** Adds playing time to a session and takes idle time back out. */
public final class SessionClock {
	private long lastTick = -1;
	private long sinceEvent;
	private boolean paused = true;

	/** Something happened: loot, a kill, XP. Starts the clock again when it was paused. */
	public void touch() {
		sinceEvent = 0;
		paused = false;
	}

	public boolean paused() {
		return paused;
	}

	/**
	 * Call once per tick.
	 *
	 * @param idleMs pause after this long without an event, or 0 to never pause
	 */
	public void tick(Session s, long now, long idleMs) {
		long dt = lastTick < 0 ? 0 : now - lastTick;
		lastTick = now;
		// A long gap means the game was frozen or loading, not that anyone was playing.
		if (dt <= 0 || dt > 5000 || paused) return;
		s.activeMs += dt;
		sinceEvent += dt;
		if (idleMs > 0 && sinceEvent >= idleMs) {
			s.activeMs = Math.max(0, s.activeMs - sinceEvent);
			sinceEvent = 0;
			paused = true;
		}
	}

	/** Switching activity: whatever has not been confirmed by an event stays with the old one. */
	public void switched() {
		sinceEvent = 0;
	}
}
