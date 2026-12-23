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
	public static final List<String> BADGES = List.of("", "★", "☆", "✦", "✧", "✪", "❤", "♡", "♫", "♪", "☀", "☾", "❄", "✿", "❀", "☘", "⚡", "☠", "♛", "♚", "⚔", "🏹", "⛏", "🎣", "⚓", "☯", "✈", "♠", "♣", "♦", "☁", "☃", "☂", "◆", "●", "▲", "»", "«", "✔", "∞");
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

	/** A place where names show up. Each has its own switch. */
	public enum Place {
		ABOVE_HEAD,
		PLAYER_LIST,
		CHAT;

		private boolean on() {
			Config.Cosmetics c = Config.get().cosmetics;
			return switch (this) {
				case ABOVE_HEAD -> c.nameAboveHead;
				case PLAYER_LIST -> c.nameInList;
				case CHAT -> c.nameInChat;
			};
		}
	}

	public static Component apply(Component text, Place place) {
		if (!place.on()) return text;
		return apply(text);
	}

	private static Component apply(Component text) {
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
		if (o.nameShadow != -1) style = style.withShadowColor(o.nameShadow == -2 ? 0 : 0xFF000000 | o.nameShadow);
		Style around = o.badgeColor < 0 ? style : style.withColor(o.badgeColor);
		if (o.bold) style = style.withBold(true);
		if (o.italic) style = style.withItalic(true);
		if (o.underline) style = style.withUnderlined(true);
		if (o.strike) style = style.withStrikethrough(true);
		if (o.magic) style = style.withObfuscated(true);
		int[] letters = shown.codePoints().toArray();
		long now = System.currentTimeMillis();
		MutableComponent out = Component.empty();
		if (!o.badge.isEmpty()) out.append(badge(o, o.badge + " ", around, codes, 0, letters.length, now));
		if (!o.colorsName() && o.nameMotion == 0) {
			StringBuilder all = new StringBuilder(codes);
			for (int c : letters) all.appendCodePoint(letter(c, o.nameLetters));
			out.append(Component.literal(all.toString()).withStyle(style));
		} else {
			// Neighbours with the same color go together, which draws a lot faster than letter by letter.
			StringBuilder run = new StringBuilder();
			int color = 0;
			for (int i = 0; i < letters.length; i++) {
				int c = color(o, i, letters.length, now);
				if (c != color && !run.isEmpty()) {
					out.append(Component.literal(run.toString()).withStyle(style.withColor(color)));
					run.setLength(0);
				}
				color = c;
				run.appendCodePoint(letter(letters[i], o.nameLetters));
			}
			if (!run.isEmpty()) out.append(Component.literal(run.toString()).withStyle(style.withColor(color)));
		}
		if (!o.badgeAfter.isEmpty()) out.append(badge(o, " " + o.badgeAfter, around, codes, letters.length - 1, letters.length, now));
		return out;
	}

	private static Component badge(Outfit o, String text, Style style, String codes, int i, int n, long now) {
		if (o.badgeColor >= 0) return Component.literal(text).withStyle(style);
		return o.colorsName() ? Component.literal(text).withStyle(style.withColor(color(o, i, n, now))) : Component.literal(codes + text).withStyle(style);
	}

	private static final String SMALL = "ᴀʙᴄᴅᴇғɢʜɪᴊᴋʟᴍɴᴏᴘǫʀsᴛᴜᴠᴡxʏᴢ";

	/** The same letter in another alphabet. Letters without one stay as they are. */
	static int letter(int c, int alphabet) {
		int lower = c >= 'A' && c <= 'Z' ? c + 32 : c;
		return switch (alphabet) {
			case 1 -> lower >= 'a' && lower <= 'z' ? SMALL.charAt(lower - 'a') : c;
			case 2 -> c > ' ' && c < 127 ? c - 0x21 + 0xFF01 : c;
			case 3 -> c >= 'A' && c <= 'Z' ? c - 'A' + 0x24B6 : c >= 'a' && c <= 'z' ? c - 'a' + 0x24D0 : c >= '1' && c <= '9' ? c - '1' + 0x2460 : c == '0' ? 0x24EA : c;
			default -> c;
		};
	}

	/** The color of letter {@code i} out of {@code n} at a moment. */
	public static int color(Outfit o, int i, int n, long now) {
		float at = n < 2 ? 0 : (float) i / (n - 1);
		// At normal speed everything takes three seconds.
		float time = (float) (now * o.nameSpeed / 100.0 % 3000 / 3000);
		if (o.nameReverse) time = 1 - time;
		int c;
		if (i < o.letterColors.size() && o.letterColors.get(i) >= 0) {
			c = o.letterColors.get(i);
		} else if (o.nameColors.isEmpty()) {
			c = 0xFFFFFF;
		} else {
			c = switch (o.nameMotion) {
				case 1 -> loop(o, at * o.nameSpread / 100.0F * (n < 2 ? 0 : (n - 1.0F) / n) - time);
				case 2 -> loop(o, time);
				default -> line(o, at);
			};
		}
		return switch (o.nameMotion) {
			// A bright streak that passes by, with a pause in between.
			case 3 -> mix(c, 0xFFFFFF, 0.9F * Math.max(0, 1 - Math.abs(at - (time * 1.8F - 0.4F)) * 4));
			case 4 -> {
				int beat = (int) (now * o.nameSpeed / 100 / 250);
				yield CapeArt.hash(i, beat, 7) < 0.18F ? mix(c, 0xFFFFFF, 0.85F) : c;
			}
			case 5 -> mix(0, c, 0.7F + 0.3F * Mth.sin((at * o.nameSpread / 100.0F - time) * Mth.TWO_PI));
			case 6 -> mix(0, c, 0.55F + 0.45F * CapeArt.hash((int) (now * o.nameSpeed / 100 / 90), 0, 3));
			case 7 -> time < 0.5F ? c : mix(0, c, 0.35F);
			default -> c;
		};
	}

	/** The colors from first to last. */
	private static int line(Outfit o, float at) {
		int n = o.nameColors.size();
		if (o.nameSteps) return o.nameColors.get(Math.min(n - 1, (int) (at * n)));
		float p = at * (n - 1);
		int i = Math.min((int) p, Math.max(0, n - 2));
		return mix(o.nameColors.get(i), o.nameColors.get(Math.min(n - 1, i + 1)), p - i);
	}

	/** The colors in a circle, so a moving name has no hard edge where the last color meets the first. */
	private static int loop(Outfit o, float at) {
		int n = o.nameColors.size();
		float p = (at - (float) Math.floor(at)) * n;
		int i = Math.min((int) p, n - 1);
		return o.nameSteps ? o.nameColors.get(i) : mix(o.nameColors.get(i), o.nameColors.get((i + 1) % n), p - i);
	}

	/** A ready-made look for a name. */
	public record Preset(String name, int motion, int speed, int spread, boolean steps, Integer... colors) {
		public void apply(Outfit o) {
			o.nameColors = new ArrayList<>(List.of(colors));
			o.letterColors = new ArrayList<>();
			o.nameMotion = motion;
			o.nameSpeed = speed;
			o.nameSpread = spread;
			o.nameSteps = steps;
			o.nameReverse = false;
		}
	}

	public static final List<Preset> PRESETS = List.of(
		new Preset("Rainbow", 1, 100, 100, false, 0xFF5A5A, 0xFFB03A, 0xFFF05A, 0x5AF078, 0x5AC8FF, 0xA97AFF, 0xFF7AD0),
		new Preset("Pastel", 1, 60, 100, false, 0xFFB3C7, 0xFFE0B3, 0xFBFFB3, 0xB9FFC9, 0xB3E5FF, 0xD9B8FF),
		new Preset("Mochi", 3, 80, 100, false, 0xFF8FB8, 0xFFC9DC, 0xB18CFF),
		new Preset("Fire", 1, 160, 80, false, 0xFF3B1F, 0xFF8A1F, 0xFFE14D, 0xFF8A1F),
		new Preset("Ice", 3, 80, 100, false, 0xE8FBFF, 0x8FE3FF, 0x4AA8FF),
		new Preset("Gold", 3, 100, 100, false, 0xFFE680, 0xFFC629, 0xD9901A),
		new Preset("Silver", 3, 100, 100, false, 0xF5F7FA, 0xB9C2CC, 0xE3E8EE),
		new Preset("Ocean", 1, 60, 80, false, 0x0E5FA8, 0x23B5D3, 0x9FF3E6, 0x23B5D3),
		new Preset("Toxic", 5, 120, 100, false, 0xB6FF3A, 0x3ADB52),
		new Preset("Galaxy", 4, 80, 100, false, 0x5B4BD6, 0xB45CFF, 0xFF7AC8),
		new Preset("Sunset", 0, 100, 100, false, 0xFFD36B, 0xFF7E5F, 0xC04A8C),
		new Preset("Candy", 1, 80, 200, true, 0xFF4D6D, 0xFFFFFF),
		new Preset("Blood", 5, 70, 60, false, 0xFF2A2A, 0x8E0B0B),
		new Preset("Neon", 6, 60, 100, false, 0x39FFEA, 0xFF3AF2),
		new Preset("Forest", 0, 100, 100, false, 0xC7E86B, 0x4FA84A, 0x1F6B45),
		new Preset("Siren", 2, 200, 100, true, 0xFF3B3B, 0x3B6BFF));

	static int mix(int a, int b, float t) {
		int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * t);
		int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * t);
		int l = Math.round((a & 255) + ((b & 255) - (a & 255)) * t);
		return r << 16 | g << 8 | l;
	}
}
