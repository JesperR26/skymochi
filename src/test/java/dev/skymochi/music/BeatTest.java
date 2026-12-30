package dev.skymochi.music;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BeatTest {
	private static Player.Now now(boolean playing, long position, long measuredAt) {
		return new Player.Now("Title", "Artist", "Album", playing, position, measuredAt, 200_000);
	}

	@Test
	void runsOnBetweenReports() {
		Player.Now n = now(true, 30_000, 100_000);
		Beat b = Beat.next(null, null, n, true, 105_000);
		assertEquals(35_000, b.at(105_000));
		b = Beat.next(b, n, n, false, 110_000);
		assertEquals(40_000, b.at(110_000));
	}

	@Test
	void anOldPositionDoesNotCountForANewSong() {
		Player.Now old = now(true, 180_000, 100_000);
		Beat b = Beat.next(null, null, old, true, 100_000);
		b = Beat.next(b, old, old, true, 120_000);
		assertEquals(0, b.at(120_000));
		assertEquals(2_000, b.at(122_000));
		b = Beat.next(b, old, now(true, 300, 119_900), false, 122_400);
		assertEquals(2_800, b.at(122_400));
	}

	@Test
	void pausingWithoutANewPositionStandsStill() {
		Player.Now playing = now(true, 10_000, 50_000);
		Beat b = Beat.next(null, null, playing, true, 50_000);
		Player.Now paused = now(false, 10_000, 50_000);
		b = Beat.next(b, playing, paused, false, 54_000);
		assertEquals(14_000, b.at(60_000));
		b = Beat.next(b, paused, playing, false, 70_000);
		assertEquals(15_000, b.at(71_000));
	}

	@Test
	void anAppThatNeverTellsThePositionStartsAtZero() {
		Player.Now n = now(true, 0, 0);
		Beat b = Beat.next(null, null, n, true, 1_000_000);
		assertEquals(0, b.at(1_000_000));
		b = Beat.next(b, n, n, false, 1_005_000);
		assertEquals(5_000, b.at(1_005_000));
	}
}
