package dev.skymochi.cosmetics;

import dev.skymochi.config.Config;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;

/** Swaps player names in text for the edited, colored version. Only what you see changes, never what is sent. */
public final class Names {
	public static final List<String> BADGES = List.of("", "★", "✦", "❤", "♫", "☀", "☾", "❄", "✿", "⚡", "☠", "♛", "⚔", "☯", "✈", "♠", "♣", "♦", "☁", "☃");
	/** Real name to who that is, for everyone seen this session that wears something. */
	private static final Map<String, Outfit> KNOWN = new HashMap<>();
	private static int ticks;

	private Names() {
	}

	/** Names come from the player list of the server, so an outfit can only ever change the name of its own player. */
	static void tick(Minecraft mc) {
		if (ticks++ % 20 != 0) return;
		KNOWN.values().removeIf(o -> !o.changesName());
		if (mc.getConnection() != null) {
			for (PlayerInfo p : mc.getConnection().getOnlinePlayers()) learn(p.getProfile().id(), p.getProfile().name());
		}
		if (mc.player != null) learn(mc.player.getUUID(), mc.getUser().getName());
	}

	static void learn(UUID id, String name) {
		Outfit o = Cosmetics.of(id);
		if (o != null && o.changesName() && (Cosmetics.isSelf(id) || Config.get().cosmetics.otherNames)) {
			KNOWN.put(name, o);
		} else {
			KNOWN.remove(name);
		}
	}

	static void clear() {
		KNOWN.clear();
		ticks = 0;
	}

	public static Component apply(Component text) {
		if (KNOWN.isEmpty() || text == null || !mentions(text.getString())) return text;
		MutableComponent out = Component.empty();
		text.visit((style, s) -> {
			split(out, style, s);
			return Optional.empty();
		}, Style.EMPTY);
		return out;
	}

	private static boolean letter(char c) {
		return c == '_' || c >= '0' && c <= '9' || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z';
	}

	private static boolean mentions(String s) {
		return next(s, 0, KNOWN) != null;
	}

	record Found(int from, int to, String name) {
	}

	/** The first whole word from {@code start} on that is a known name. */
	static Found next(String s, int start, Map<String, Outfit> known) {
		int i = start;
		while (i < s.length()) {
			char c = s.charAt(i);
			if (c == '§') {
				i += 2;
				continue;
			}
			if (!letter(c)) {
				i++;
				continue;
			}
			int end = i;
			while (end < s.length() && letter(s.charAt(end))) end++;
			String word = s.substring(i, end);
			if (known.containsKey(word)) return new Found(i, end, word);
			i = end;
		}
		return null;
	}

	/** The formatting codes in effect at the end of a piece of text. */
	static String codes(String s) {
		StringBuilder out = new StringBuilder();
		for (int i = 0; i + 1 < s.length(); i++) {
			if (s.charAt(i) != '§') continue;
			char c = Character.toLowerCase(s.charAt(++i));
			if ("0123456789abcdefr".indexOf(c) >= 0) out.setLength(0);
			out.append('§').append(c);
		}
		return out.toString();
	}

	private static void split(MutableComponent out, Style style, String s) {
		int at = 0;
		String codes = "";
		Found f;
		while ((f = next(s, at, KNOWN)) != null) {
			if (f.from > at) out.append(Component.literal(codes + s.substring(at, f.from)).withStyle(style));
			codes = codes(codes + s.substring(at, f.from));
			out.append(styled(KNOWN.get(f.name), f.name, style, codes));
			at = f.to;
		}
		if (at < s.length()) out.append(Component.literal(codes + s.substring(at)).withStyle(style));
	}

	public static Component styled(Outfit o, String real, Style style, String codes) {
		String shown = o.name.isEmpty() ? real : o.name;
		if (!o.name.isEmpty() && style.getHoverEvent() == null) style = style.withHoverEvent(new HoverEvent.ShowText(Component.literal("Real name: " + real)));
		if (o.bold) style = style.withBold(true);
		if (o.italic) style = style.withItalic(true);
		String text = o.badge.isEmpty() ? shown : o.badge + " " + shown;
		if (o.nameStyle == 0) return Component.literal(codes + text).withStyle(style);
		if (o.nameStyle == 1) return Component.literal(text).withStyle(style.withColor(o.nameColor1));
		MutableComponent out = Component.empty();
		List<String> letters = new ArrayList<>();
		text.codePoints().forEach(c -> letters.add(Character.toString(c)));
		for (int i = 0; i < letters.size(); i++) {
			out.append(Component.literal(letters.get(i)).withStyle(style.withColor(color(o, i, letters.size(), System.currentTimeMillis()))));
		}
		return out;
	}

	static int color(Outfit o, int i, int n, long now) {
		float at = n < 2 ? 0 : (float) i / (n - 1);
		float time = (now % 3000) / 3000.0F;
		return switch (o.nameStyle) {
			case 2 -> mix(o.nameColor1, o.nameColor2, at);
			// There and back again, so the moving fade has no hard edge.
			case 3 -> mix(o.nameColor1, o.nameColor2, 0.5F - 0.5F * Mth.cos((at * 0.5F - time) * Mth.TWO_PI));
			case 4 -> Mth.hsvToRgb(at * 0.83F, 0.65F, 1) & 0xFFFFFF;
			case 5 -> Mth.hsvToRgb(((at * 0.6F - time) % 1 + 1) % 1, 0.65F, 1) & 0xFFFFFF;
			default -> o.nameColor1;
		};
	}

	static int mix(int a, int b, float t) {
		int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
		int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
		int l = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
		return r << 16 | g << 8 | l;
	}
}
