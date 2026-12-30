package dev.skymochi.music;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class LyricsTest {
	@Test
	void readsTimes() {
		Lyrics l = Lyrics.timed("[ar:Someone]\n[00:12.50]First\n[01:02.5] Second\n[00:20.123][00:40]Twice\n[00:30.00]\nno time\n");
		assertEquals(Lyrics.State.READY, l.state());
		assertEquals(List.of(new Lyrics.Line(12_500, "First"), new Lyrics.Line(20_123, "Twice"), new Lyrics.Line(30_000, ""), new Lyrics.Line(40_000, "Twice"),
			new Lyrics.Line(62_500, "Second")), l.lines());
	}

	@Test
	void offsetAndWordTimes() {
		Lyrics l = Lyrics.timed("[offset:+500]\n[00:10.00] <00:10.00> Every <00:10.50> word");
		assertEquals(List.of(new Lyrics.Line(9_500, "Every word")), l.lines());
	}

	@Test
	void nothingToSing() {
		assertEquals(Lyrics.State.NONE, Lyrics.timed("[00:01.00]\n[00:05.00] ").state());
		assertEquals(Lyrics.State.NONE, Lyrics.timed("just words").state());
	}

	@Test
	void findsTheLine() {
		Lyrics l = Lyrics.timed("[00:10.00]a\n[00:20.00]b\n[00:30.00]c");
		assertEquals(-1, l.at(9_999));
		assertEquals(0, l.at(10_000));
		assertEquals(1, l.at(29_999));
		assertEquals(2, l.at(999_999));
	}

	@Test
	void namesForSearching() {
		assertEquals("Under Pressure", LyricsSource.plainTitle("Under Pressure - Remastered 2011"));
		assertEquals("Stay", LyricsSource.plainTitle("Stay (feat. Someone Else)"));
		assertEquals("Song 2", LyricsSource.plainTitle("Song 2"));
		assertEquals("Song 2", LyricsSource.plainTitle("Song 2 - Someone Remix"));
		assertEquals("Pearl Jam - Alive", LyricsSource.plainTitle("Pearl Jam - Alive"));
		assertEquals("Anti-Hero", LyricsSource.plainTitle("Anti-Hero"));
		assertEquals("Queen", LyricsSource.firstArtist("Queen, David Bowie"));
		assertEquals("Charli xcx", LyricsSource.firstArtist("Charli xcx"));
		assertEquals("Queen", LyricsSource.firstArtist("Queen Official"));
		assertEquals("Queen", LyricsSource.firstArtist("Queen - Topic"));
		assertEquals("Under Pressure", LyricsSource.plainTitle("Under Pressure (Official Video)"));
		assertEquals("Under Pressure", LyricsSource.plainTitle("Under Pressure [Lyrics] | Official Audio"));
		assertEquals("Video Killed the Radio Star", LyricsSource.plainTitle("Video Killed the Radio Star"));
	}

	private static Song video(String title) {
		return LyricsSource.fromVideo(new Song(title, "Some Channel", "", 200_000));
	}

	@Test
	void namesOfVideos() {
		assertEquals(new Song("Bohemian Rhapsody", "Queen", "", 200_000), video("Queen \u2013 Bohemian Rhapsody (Official Video Remastered)"));
		assertEquals(new Song("Alive", "Pearl Jam", "", 200_000), video("Pearl Jam - Alive [Official Music Video]"));
		assertEquals(new Song("Blue - Night", "A-ha", "", 200_000), video("A-ha - Blue - Night | Lyrics"));
		assertNull(video("Bohemian Rhapsody"));
		assertNull(video("Under Pressure - Remastered 2011"));
		assertNull(video("Under Pressure - Live at Wembley"));
		assertNull(video("Anti-Hero (Official Video)"));
	}

	private static LyricsSource.Found found(String artist, double duration, String lrc) {
		LyricsSource.Found f = new LyricsSource.Found();
		f.artistName = artist;
		f.duration = duration;
		f.syncedLyrics = lrc;
		return f;
	}

	@Test
	void picksTheSameRecording() {
		Song song = new Song("Title", "Beyoncé, Someone", "Album", 200_400);
		LyricsSource.Found close = found("Beyonce", 201, "[00:01]a");
		List<LyricsSource.Found> all = List.of(found("Beyoncé", 230, "[00:01]live"), found("Beyoncé", 200, null), found("Another", 200, "[00:01]cover"),
			found("Beyoncé", 203, "[00:01]b"), close);
		assertEquals(close, LyricsSource.pick(all, song));
		assertNull(LyricsSource.pick(all.subList(0, 3), song));
	}
}
