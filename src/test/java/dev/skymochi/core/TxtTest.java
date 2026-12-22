package dev.skymochi.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TxtTest {
	@Test
	void parsesNumbers() {
		assertEquals(1234.5, Txt.num("1,234.5"));
		assertEquals(1900, Txt.num("1.9k"), 1e-9);
		assertEquals(250e6, Txt.num("250m"));
		assertEquals(-1, Txt.num("abc", -1));
		assertEquals(-1, Txt.num("", -1));
	}

	@Test
	void shortensNumbers() {
		assertEquals("999", Txt.compact(999));
		assertEquals("1.0k", Txt.compact(1000));
		assertEquals("1.00M", Txt.compact(999_999));
		assertEquals("-14.20M", Txt.compact(-14_200_000));
		assertEquals("1.50B", Txt.compact(1.5e9));
		assertEquals("2.00T", Txt.compact(2e12));
	}

	@Test
	void stripsColoursAndIcons() {
		assertEquals("Purse: 1,234", Txt.clean("§fPurse: §61,234 ⏣"));
		assertEquals("Cold: -34❄", Txt.strip("§bCold: -34❄"));
	}

	@Test
	void formatsTime() {
		assertEquals("45s", Txt.duration(45));
		assertEquals("1h 12m", Txt.duration(4320));
		assertEquals("2d 1h", Txt.duration(49 * 3600));
		assertEquals("9.5s", Txt.seconds(9.5));
	}
}
