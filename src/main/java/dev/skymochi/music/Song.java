package dev.skymochi.music;

/** @param lengthMs 0 when unknown */
public record Song(String title, String artist, String album, long lengthMs) {
	/** The length can arrive a moment after the rest. */
	boolean same(Song o) {
		return o != null && title.equals(o.title) && artist.equals(o.artist) && album.equals(o.album);
	}
}
