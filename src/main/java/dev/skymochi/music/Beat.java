package dev.skymochi.music;

/**
 * Where a song is between two reports of the music app: at {@code base} when the clock said {@code since}. Apps only
 * report a position now and then, and just after a skip some still give the one in the song before.
 */
public record Beat(long base, long since, boolean playing) {
	/** The title is only read a few times per second, so a position this much older than that can still belong to the new song. */
	static final long SLACK_MS = 1500;

	public long at(long time) {
		return playing ? base + Math.max(0, time - since) : base;
	}

	private static Beat of(Player.Now n, long time) {
		boolean known = n.measuredAt() > 0;
		return new Beat(n.positionMs(), known ? Math.min(n.measuredAt(), time) : time, n.playing());
	}

	/** Whether the position and length in a report are those of a song that was first seen at {@code seen}. */
	static boolean fresh(Player.Now n, long seen) {
		return n.measuredAt() >= seen - SLACK_MS;
	}

	/**
	 * @param last what this gave for {@code before}, the report before this one, or null for the first
	 * @param skipped whether another song is on now
	 */
	static Beat next(Beat last, Player.Now before, Player.Now now, boolean skipped, long time) {
		if (last == null || before == null) return of(now, time);
		if (skipped) return fresh(now, time) ? of(now, time) : new Beat(0, time, now.playing());
		if (now.positionMs() != before.positionMs() || now.measuredAt() != before.measuredAt()) return of(now, time);
		// Started or stopped without telling where.
		return now.playing() == last.playing ? last : new Beat(last.at(time), time, now.playing());
	}
}
