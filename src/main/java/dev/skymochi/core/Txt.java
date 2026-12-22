package dev.skymochi.core;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Text and number helpers. No Minecraft classes, so everything here is unit tested. */
public final class Txt {
	private static final Pattern CODES = Pattern.compile("(?i)§[0-9a-fk-orx]");
	private static final Pattern NUMBER = Pattern.compile("^([\\d,]*\\.?\\d+)\\s*([kKmMbBtT]?)$");
	private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

	private Txt() {
	}

	/** Removes § colour codes and trims. Icons such as ❄ are kept. */
	public static String strip(String s) {
		return s == null ? "" : CODES.matcher(s).replaceAll("").trim();
	}

	/** Like {@link #strip} but also drops icons and private-use glyphs, leaving plain words. */
	public static String clean(String s) {
		if (s == null) return "";
		String t = CODES.matcher(s).replaceAll("");
		StringBuilder sb = new StringBuilder(t.length());
		t.codePoints().filter(cp -> cp >= 32 && cp < 0x2000).forEach(sb::appendCodePoint);
		return sb.toString().replaceAll("\\s+", " ").trim();
	}

	/** Parses "1,234.5", "1.9k", "2M". Returns {@code fallback} when it is not a number. */
	public static double num(String s, double fallback) {
		if (s == null) return fallback;
		Matcher m = NUMBER.matcher(s.trim());
		if (!m.matches()) return fallback;
		try {
			double v = Double.parseDouble(m.group(1).replace(",", ""));
			return switch (m.group(2).toLowerCase(Locale.ROOT)) {
				case "k" -> v * 1e3;
				case "m" -> v * 1e6;
				case "b" -> v * 1e9;
				case "t" -> v * 1e12;
				default -> v;
			};
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	public static double num(String s) {
		return num(s, 0);
	}

	/** 1234567 becomes 1.23M. */
	public static String compact(double v) {
		if (Double.isNaN(v) || Double.isInfinite(v)) return "?";
		double a = Math.abs(v);
		String sign = v < 0 ? "-" : "";
		// The .5 thresholds stop 999,999 from printing as "1000.0k".
		if (a >= 999.995e9) return sign + trim(a / 1e12, 2) + "T";
		if (a >= 999.995e6) return sign + trim(a / 1e9, 2) + "B";
		if (a >= 999.95e3) return sign + trim(a / 1e6, 2) + "M";
		if (a >= 1000) return sign + trim(a / 1e3, 1) + "k";
		return sign + (a == Math.rint(a) ? String.valueOf((long) a) : trim(a, 1));
	}

	private static String trim(double v, int decimals) {
		return String.format(Locale.ROOT, "%." + decimals + "f", v);
	}

	public static String commas(double v) {
		return String.format(Locale.ROOT, "%,d", Math.round(v));
	}

	/** 0.1234 becomes "12.3%". Very small chances keep enough digits to be useful. */
	public static String percent(double fraction) {
		double p = fraction * 100;
		if (p == 0) return "0%";
		if (p >= 10) return String.format(Locale.ROOT, "%.0f%%", p);
		if (p >= 1) return String.format(Locale.ROOT, "%.1f%%", p);
		if (p >= 0.01) return String.format(Locale.ROOT, "%.2f%%", p);
		return String.format(Locale.ROOT, "%.4f%%", p);
	}

	public static String duration(double seconds) {
		if (Double.isNaN(seconds) || Double.isInfinite(seconds) || seconds < 0) return "?";
		long s = Math.round(seconds);
		long d = s / 86400;
		long h = s % 86400 / 3600;
		long m = s % 3600 / 60;
		if (d >= 1000) return commas(d) + "d";
		if (d > 0) return d + "d " + h + "h";
		if (h > 0) return h + "h " + m + "m";
		if (m > 0) return m + "m " + s % 60 + "s";
		return s + "s";
	}

	/** For short times where tenths matter, such as boss kills. */
	public static String seconds(double seconds) {
		if (Double.isNaN(seconds) || Double.isInfinite(seconds) || seconds < 0) return "?";
		return seconds < 60 ? String.format(Locale.ROOT, "%.1fs", seconds) : duration(seconds);
	}

	public static String roman(int n) {
		return n > 0 && n < ROMAN.length ? ROMAN[n] : String.valueOf(n);
	}

	public static int fromRoman(String s) {
		for (int i = 1; i < ROMAN.length; i++) {
			if (ROMAN[i].equals(s)) return i;
		}
		return -1;
	}

	/** "SHARD_OF_THE_SHREDDED" becomes "Shard Of The Shredded". */
	public static String title(String id) {
		StringBuilder sb = new StringBuilder();
		for (String part : id.toLowerCase(Locale.ROOT).split("[_ ]+")) {
			if (part.isEmpty()) continue;
			if (!sb.isEmpty()) sb.append(' ');
			sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
		}
		return sb.toString();
	}
}
