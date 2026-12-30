package dev.skymochi.gui;

import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Draws everything with the colors, font and shapes picked under Appearance. */
public final class Theme {
	public static final String DEFAULT_FONT = "minecraft:default";
	/** Font id to display name. Anything else a resource pack adds can be typed in by id. */
	public static final Map<String, String> FONTS = new LinkedHashMap<>();
	public static final Map<String, Consumer<Look>> PRESETS = new LinkedHashMap<>();

	/** Used instead of the font of the menu while it is not empty. */
	private static String otherFont = "";
	private static String styleFor;
	private static Style style = Style.EMPTY;

	static {
		FONTS.put(DEFAULT_FONT, "Minecraft");
		FONTS.put("minecraft:uniform", "Unicode");
		FONTS.put("skymochi:inter", "Inter");
		FONTS.put("skymochi:poppins", "Poppins");
		FONTS.put("skymochi:nunito", "Nunito");
		FONTS.put("skymochi:fredoka", "Fredoka");
		FONTS.put("skymochi:jetbrains_mono", "JetBrains Mono");

		PRESETS.put("Mochi", l -> copyColors(new Look(), l));
		PRESETS.put("Classic", l -> colors(l, 0xFF5AC8FA, 0xFFB18CFF, 0xF2141420, 0xF20F0E18, 0xFF1B1F29, 0xFF222836, 0xFF2A3040, 0xFF3A4150,
			0xFFE8ECF2, 0xFF8C96A8, 0xFF5A6474));
		PRESETS.put("Matcha", l -> colors(l, 0xFF9BD770, 0xFF5FB49C, 0xF2131A14, 0xF20E140F, 0xFF1C261D, 0xFF263328, 0xFF304034, 0xFF3A4B3E,
			0xFFF0F6EC, 0xFFA3B59F, 0xFF6F8070));
		PRESETS.put("Ocean", l -> colors(l, 0xFF4FC3F7, 0xFF7C8CFF, 0xF20D1724, 0xF209111C, 0xFF142234, 0xFF1C2E46, 0xFF24395A, 0xFF2D4566,
			0xFFEAF4FF, 0xFF93AAC4, 0xFF5F7690));
		PRESETS.put("Sunset", l -> colors(l, 0xFFFF9E5E, 0xFFFF5E7E, 0xF21F1318, 0xF2170E12, 0xFF2C1B21, 0xFF3A232B, 0xFF4A2D36, 0xFF553640,
			0xFFFFF1EA, 0xFFC4A39C, 0xFF8C6E6A));
		PRESETS.put("Midnight", l -> colors(l, 0xFFFFFFFF, 0xFF9AA0AA, 0xF20A0A0C, 0xF2060607, 0xFF141417, 0xFF1D1D22, 0xFF2A2A31, 0xFF34343D,
			0xFFF5F5F7, 0xFF9A9AA5, 0xFF666670));
		PRESETS.put("Milk", l -> {
			colors(l, 0xFFE0709A, 0xFF9B7BE0, 0xF7FAF5F2, 0xF7F1E9E6, 0xFFFFFFFF, 0xFFFBEFF3, 0xFFE3D7D6, 0xFFDCCFD2, 0xFF3A2E36, 0xFF7D6C77, 0xFFA5959E);
			l.good = 0xFF2E9E62;
			l.warn = 0xFFC98200;
			l.bad = 0xFFD64545;
		});
	}

	private Theme() {
	}

	public static Look look() {
		return Config.get().look;
	}

	private static void colors(Look l, int accent, int accent2, int panel, int sidebar, int card, int cardHover, int line, int control, int text, int subtext,
		int muted) {
		Look d = new Look();
		l.accent = accent;
		l.accent2 = accent2;
		l.panel = panel;
		l.sidebar = sidebar;
		l.card = card;
		l.cardHover = cardHover;
		l.line = line;
		l.control = control;
		l.text = text;
		l.subtext = subtext;
		l.muted = muted;
		l.good = d.good;
		l.warn = d.warn;
		l.bad = d.bad;
		l.hudTitle = accent;
		// The HUD sits on top of the world, so it stays dark with light text even for light menus.
		l.hudText = luminance(text) > 0.5 ? text : 0xFFF5F0F4;
		l.hudBackground = withAlpha(luminance(sidebar) < 0.5 ? sidebar : 0xFF1A1418, 0xB0);
		l.gradientTop = lerpColor(panel, withAlpha(accent, panel >>> 24), 0.14F);
		l.gradientBottom = sidebar;
	}

	private static void copyColors(Look from, Look to) {
		colors(to, from.accent, from.accent2, from.panel, from.sidebar, from.card, from.cardHover, from.line, from.control, from.text, from.subtext, from.muted);
		to.gradientTop = from.gradientTop;
		to.gradientBottom = from.gradientBottom;
		to.hudBackground = from.hudBackground;
	}

	public static void applyPreset(String name) {
		Consumer<Look> p = PRESETS.get(name);
		if (p == null) return;
		p.accept(look());
		look().preset = name;
	}

	public static double luminance(int c) {
		return (0.299 * (c >> 16 & 255) + 0.587 * (c >> 8 & 255) + 0.114 * (c & 255)) / 255;
	}

	/** The color of a card. On top of a picture it lets some of that picture through. */
	public static int card(int color) {
		Look l = look();
		return l.background == 2 ? withAlpha(color, (color >>> 24) * (100 - l.seeThrough) / 100) : color;
	}

	/** Text color that stays readable on top of {@code background}. */
	public static int on(int background) {
		return luminance(background) > 0.55 ? 0xFF15101A : 0xFFFFFFFF;
	}

	public static int withAlpha(int color, int alpha) {
		return Math.clamp(alpha, 0, 255) << 24 | color & 0xFFFFFF;
	}

	public static int lerpColor(int a, int b, float t) {
		t = Math.clamp(t, 0.0F, 1.0F);
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) {
			int ca = a >>> shift & 255;
			int cb = b >>> shift & 255;
			out |= (int) (ca + (cb - ca) * t) << shift;
		}
		return out;
	}

	/** Red to green as t goes from 0 to 1. */
	public static int heat(double t) {
		Look l = look();
		return t < 0.5 ? lerpColor(l.good, l.warn, (float) (t * 2)) : lerpColor(l.warn, l.bad, (float) (t * 2 - 1));
	}

	public static float approach(float current, float target, float speed, float dt) {
		if (!look().animations) return target;
		float next = current + (target - current) * (1.0F - (float) Math.exp(-speed * dt));
		return Math.abs(target - next) < 0.001F ? target : next;
	}

	// ---- text ----

	/** Which font text gets now. */
	public static String fontId() {
		return otherFont.isEmpty() ? look().font : otherFont;
	}

	/** Gives everything that {@code draw} writes and measures another font, or the usual one when it is empty. */
	public static void withFont(String font, Runnable draw) {
		String before = otherFont;
		otherFont = font;
		try {
			draw.run();
		} finally {
			otherFont = before;
		}
	}

	public static Style style() {
		String id = fontId();
		if (!id.equals(styleFor)) {
			styleFor = id;
			Identifier parsed = Identifier.tryParse(id);
			style = parsed == null || id.equals(DEFAULT_FONT) ? Style.EMPTY : Style.EMPTY.withFont(new FontDescription.Resource(parsed));
		}
		return style;
	}

	public static Font font() {
		return Minecraft.getInstance().font;
	}

	public static Component styled(String s) {
		return Component.literal(s).setStyle(style());
	}

	public static int width(String s) {
		return font().width(styled(s));
	}

	public static void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
		g.text(font(), styled(s), x, y, color, look().menuShadow);
	}

	public static void hudText(GuiGraphicsExtractor g, String s, int x, int y, int color) {
		g.text(font(), styled(s), x, y, color, look().hudShadow);
	}

	public static void centered(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
		text(g, s, cx - width(s) / 2, y, color);
	}

	/** Shortens with an ellipsis so the text fits in {@code max} pixels. */
	public static String cut(String s, int max) {
		if (width(s) <= max) return s;
		int room = Math.max(0, max - width("…"));
		int lo = 0;
		int hi = s.length();
		while (lo < hi) {
			int mid = (lo + hi + 1) / 2;
			if (width(s.substring(0, mid)) <= room) {
				lo = mid;
			} else {
				hi = mid - 1;
			}
		}
		return s.substring(0, lo).stripTrailing() + "…";
	}

	/** Greedy word wrap. */
	public static List<String> wrap(String s, int max) {
		List<String> out = new java.util.ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : s.split(" ")) {
			String next = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && width(next) > max) {
				out.add(line.toString());
				line.setLength(0);
				line.append(word);
			} else {
				line.setLength(0);
				line.append(next);
			}
		}
		if (!line.isEmpty()) out.add(line.toString());
		return out;
	}

	// ---- shapes ----

	public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		int c = w < 4 || h < 4 ? 0 : look().corners;
		if (c == 0) {
			g.fill(x, y, x + w, y + h, color);
			return;
		}
		for (int i = 0; i < c; i++) {
			int inset = c - i;
			g.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
			g.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, color);
		}
		g.fill(x, y + c, x + w, y + h - c, color);
	}

	public static void border(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
		int c = w < 4 || h < 4 ? 0 : look().corners;
		g.fill(x + c, y, x + w - c, y + 1, color);
		g.fill(x + c, y + h - 1, x + w - c, y + h, color);
		g.fill(x, y + Math.max(1, c), x + 1, y + h - Math.max(1, c), color);
		g.fill(x + w - 1, y + Math.max(1, c), x + w, y + h - Math.max(1, c), color);
		if (c == 2) {
			g.fill(x + 1, y + 1, x + 2, y + 2, color);
			g.fill(x + w - 2, y + 1, x + w - 1, y + 2, color);
			g.fill(x + 1, y + h - 2, x + 2, y + h - 1, color);
			g.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, color);
		}
	}

	public static void bar(GuiGraphicsExtractor g, int x, int y, int w, int h, double fraction, int color, int track) {
		g.fill(x, y, x + w, y + h, track);
		int f = (int) Math.round(w * Math.clamp(fraction, 0.0, 1.0));
		if (f > 0) g.fill(x, y, x + f, y + h, color);
	}
}
