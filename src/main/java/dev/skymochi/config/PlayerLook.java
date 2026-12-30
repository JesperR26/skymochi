package dev.skymochi.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Everything about how the music player looks. Colors are RRGGBB. */
public class PlayerLook {
	public static final int LEFT = 0;
	public static final int RIGHT = 1;
	public static final int TOP = 2;
	public static final int BEHIND = 3;
	public static final int LINE = 4;
	public static final List<String> LAYOUTS = List.of("Cover on the left", "Cover on the right", "Cover on top", "Text over the cover", "One line");

	public static final int FROM_COVER = 0;
	public static final int FROM_THEME = 1;
	public static final int OWN = 2;
	public static final List<String> COLORS = List.of("From the cover", "Same as the menu", "My own");

	public static final int NOTHING = 0;
	public static final int PLAIN = 1;
	public static final int BLEND = 2;
	public static final int BLURRED = 3;
	public static final List<String> BACKS = List.of("Nothing", "One color", "Two colors", "Blurred cover");

	public static final int SQUARE = 0;
	public static final int CIRCLE = 1;
	public static final int RECORD = 2;
	public static final int SLEEVE = 3;
	public static final List<String> SHAPES = List.of("Square", "Circle", "Record", "Record in its sleeve");

	public static final int BAR_FLAT = 0;
	public static final int BAR_ROUND = 1;
	public static final int BAR_KNOB = 2;
	public static final int BAR_BLOCKS = 3;
	public static final int BAR_WAVE = 4;
	public static final int BAR_SOUND = 5;
	public static final List<String> BARS = List.of("Straight", "Round", "Round with a dot", "Blocks", "Wave", "Sound bars");

	public static final int NO_BEATS = 0;
	public static final int BEATS_ON_COVER = 1;
	public static final int BEATS_AT_TITLE = 2;
	public static final int BEATS_BELOW = 3;
	public static final List<String> BEATS = List.of("Nowhere", "On the cover", "Next to the title", "Behind everything");

	private static final String ROUND = "skymochi:poppins";

	/** The look everything started from. */
	public String style = "Aurora";

	public int layout = LEFT;
	public int width = 210;
	public int padding = 8;
	/** 0 left, 1 middle, 2 right. */
	public int align = 0;
	/** Empty for the one everything else has. */
	public String font = ROUND;
	public boolean shadow = true;

	public int colors = FROM_COVER;
	public int titleColor = 0xFFFFFF;
	public int textColor = 0xB9B4C6;
	public int barColor = 0xFF8FB8;
	public int barColor2 = 0xB18CFF;
	public int lyricColor = 0xFFFFFF;
	public int backColor = 0x2A1C35;
	public int backColor2 = 0x120F1A;
	public int borderColor = 0xFF8FB8;
	public int glowColor = 0xFF8FB8;

	public int back = BLURRED;
	/** 0 down, 1 to the right, 2 both. */
	public int blend = 2;
	/** How solid it is, in percent. */
	public int solid = 100;
	/** How much darker the blurred cover gets, in percent. */
	public int dark = 45;
	/** Lets the blurred cover drift around. */
	public boolean drift = true;
	public int corners = 9;
	/** In tenths. */
	public int border = 0;
	public int glow = 10;
	public int glowStrength = 55;
	/** Lets the light around it breathe. */
	public boolean pulse = true;

	public boolean cover = true;
	public int coverSize = 50;
	public int shape = SQUARE;
	public int coverCorners = 6;
	public boolean spin = true;
	public boolean coverShadow = true;

	public int titleSize = 100;
	public int textSize = 100;
	public boolean bold = false;
	/** Gives the title the two colors of the progress bar. */
	public boolean titleBlend = false;
	public boolean artist = true;
	public boolean album = false;
	/** Slides titles that do not fit. Off cuts them. */
	public boolean slide = true;

	public boolean bar = true;
	public int barStyle = BAR_KNOB;
	public int barHeight = 3;
	/** Puts it along the bottom edge. */
	public boolean barAtEdge = false;
	/** 0 both, 1 only where it is, 2 how long is left, 3 none. */
	public int clock = 0;

	public int beats = NO_BEATS;

	public int lyricLines = 3;
	public int lyricSize = 100;
	public int lyricAlign = 0;
	/** 0 scroll, 1 fade, 2 at once. */
	public int lyricMotion = 0;
	/** How visible the lines are that are not sung now, in percent. */
	public int lyricOthers = 45;
	/** How much larger the line is that is sung now, in percent. */
	public int lyricZoom = 100;
	/** Colors the line from left to right while it is sung. */
	public boolean lyricFill = false;
	/** Makes the first and last line fainter. */
	public boolean lyricSoft = true;
	/** Only for lyrics in a panel of their own. */
	public int lyricWidth = 240;
	public boolean lyricBack = false;

	/** The ready-made ones, as changes to a new look. */
	public static final Map<String, Consumer<PlayerLook>> STYLES = new LinkedHashMap<>();

	static {
		STYLES.put("Aurora", l -> {
		});
		STYLES.put("Vinyl", l -> {
			l.shape = SLEEVE;
			l.coverCorners = 3;
			l.back = BLEND;
			l.corners = 8;
			l.barStyle = BAR_ROUND;
			l.glow = 0;
			l.border = 0;
			l.width = 230;
		});
		STYLES.put("Card", l -> {
			l.layout = TOP;
			l.width = 136;
			l.coverSize = 120;
			l.coverCorners = 8;
			l.align = 1;
			l.lyricAlign = 1;
			l.corners = 12;
			l.barStyle = BAR_WAVE;
			l.barHeight = 2;
			l.clock = 3;
			l.dark = 40;
		});
		STYLES.put("Poster", l -> {
			l.layout = BEHIND;
			l.width = 150;
			l.coverSize = 84;
			l.corners = 10;
			l.barStyle = BAR_ROUND;
			l.barHeight = 2;
			l.clock = 3;
			l.border = 0;
			l.dark = 10;
		});
		STYLES.put("Island", l -> {
			l.layout = LINE;
			l.width = 230;
			l.padding = 5;
			l.coverSize = 20;
			l.shape = CIRCLE;
			l.corners = 30;
			l.back = PLAIN;
			l.colors = OWN;
			l.backColor = 0x08070B;
			l.titleColor = 0xFFFFFF;
			l.textColor = 0x9C97A8;
			l.barColor = 0xFF8FB8;
			l.barColor2 = 0xB18CFF;
			l.glow = 0;
			l.beats = BEATS_AT_TITLE;
			l.barStyle = BAR_ROUND;
			l.barHeight = 2;
			l.clock = 3;
			l.lyricLines = 1;
			l.lyricAlign = 1;
		});
		STYLES.put("Neon", l -> {
			l.colors = OWN;
			l.back = PLAIN;
			l.backColor = 0x07060F;
			l.solid = 90;
			l.titleColor = 0x5CF6FF;
			l.textColor = 0xFF5CE1;
			l.barColor = 0x5CF6FF;
			l.barColor2 = 0xFF5CE1;
			l.lyricColor = 0xF4FDFF;
			l.borderColor = 0x5CF6FF;
			l.glowColor = 0xFF5CE1;
			l.border = 10;
			l.glow = 14;
			l.glowStrength = 80;
			l.corners = 4;
			l.coverCorners = 2;
			l.barStyle = BAR_BLOCKS;
			l.barHeight = 4;
			l.titleBlend = true;
			l.font = "";
		});
		STYLES.put("Glass", l -> {
			l.colors = OWN;
			l.back = PLAIN;
			l.backColor = 0x141A2A;
			l.solid = 38;
			l.titleColor = 0xFFFFFF;
			l.textColor = 0xE6E9F2;
			l.barColor = 0xFFFFFF;
			l.barColor2 = 0xFFFFFF;
			l.borderColor = 0xFFFFFF;
			l.border = 5;
			l.glow = 0;
			l.corners = 12;
			l.coverCorners = 8;
			l.barStyle = BAR_ROUND;
		});
		STYLES.put("Sound", l -> {
			l.back = BLEND;
			l.barStyle = BAR_SOUND;
			l.barHeight = 12;
			l.shape = CIRCLE;
			l.coverSize = 56;
			l.width = 230;
			l.corners = 12;
			l.glow = 6;
			l.clock = 1;
		});
		STYLES.put("Karaoke", l -> {
			l.back = NOTHING;
			l.cover = false;
			l.bar = false;
			l.glow = 0;
			l.width = 280;
			l.align = 1;
			l.lyricAlign = 1;
			l.lyricSize = 150;
			l.lyricFill = true;
			l.lyricOthers = 35;
		});
		STYLES.put("Simple", l -> {
			l.colors = FROM_THEME;
			l.back = PLAIN;
			l.solid = 69;
			l.width = 200;
			l.padding = 6;
			l.corners = 2;
			l.coverCorners = 0;
			l.coverSize = 40;
			l.coverShadow = false;
			l.glow = 0;
			l.barStyle = BAR_FLAT;
			l.barHeight = 2;
			l.slide = false;
			l.lyricSoft = false;
			l.font = "";
		});
	}

	public static PlayerLook of(String style) {
		PlayerLook l = new PlayerLook();
		Consumer<PlayerLook> change = STYLES.get(style);
		if (change != null) {
			change.accept(l);
			l.style = style;
		}
		return l;
	}

	public PlayerLook copy() {
		return Config.GSON.fromJson(Config.GSON.toJson(this), PlayerLook.class);
	}

	void clamp() {
		if (style == null) style = "";
		if (font == null) font = "";
		layout = Math.clamp(layout, 0, LAYOUTS.size() - 1);
		width = Math.clamp(width, 80, 400);
		padding = Math.clamp(padding, 0, 24);
		align = Math.clamp(align, 0, 2);
		colors = Math.clamp(colors, 0, COLORS.size() - 1);
		back = Math.clamp(back, 0, BACKS.size() - 1);
		blend = Math.clamp(blend, 0, 2);
		solid = Math.clamp(solid, 5, 100);
		dark = Math.clamp(dark, 0, 90);
		corners = Math.clamp(corners, 0, 30);
		border = Math.clamp(border, 0, 40);
		glow = Math.clamp(glow, 0, 30);
		glowStrength = Math.clamp(glowStrength, 5, 100);
		coverSize = Math.clamp(coverSize, 12, 200);
		shape = Math.clamp(shape, 0, SHAPES.size() - 1);
		coverCorners = Math.clamp(coverCorners, 0, 40);
		titleSize = Math.clamp(titleSize, 50, 250);
		textSize = Math.clamp(textSize, 50, 250);
		barStyle = Math.clamp(barStyle, 0, BARS.size() - 1);
		barHeight = Math.clamp(barHeight, 1, 20);
		clock = Math.clamp(clock, 0, 3);
		beats = Math.clamp(beats, 0, BEATS.size() - 1);
		lyricLines = Math.clamp(lyricLines, 1, 9);
		lyricSize = Math.clamp(lyricSize, 50, 300);
		lyricAlign = Math.clamp(lyricAlign, 0, 2);
		lyricMotion = Math.clamp(lyricMotion, 0, 2);
		lyricOthers = Math.clamp(lyricOthers, 0, 100);
		lyricZoom = Math.clamp(lyricZoom, 100, 160);
		lyricWidth = Math.clamp(lyricWidth, 100, 500);
	}
}
