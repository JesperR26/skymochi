package dev.skymochi.world;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import dev.skymochi.config.Config;
import dev.skymochi.config.Sizes;
import dev.skymochi.config.Undo;
import dev.skymochi.config.View;
import dev.skymochi.held.HandLooks;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/** Turns how you see the world into one line of text, and back. */
public final class Share {
	public enum Part {
		HAND("Hand and swing", "hand"),
		ITEMS("Looks for single items", "items"),
		SIZES("Sizes and dropped items", "sizes"),
		NAMES("Name tags", "names"),
		RULES("Rules", "rules"),
		HIDING("Hide players", "hiding"),
		CAMERA("F5 camera", "camera"),
		SCREEN("Screen effects", "screen");

		public final String title;
		public final String id;

		Part(String title, String id) {
			this.title = title;
			this.id = id;
		}
	}

	/** What a code starts with. The number goes up when older versions can't read it any more. */
	private static final String START = "SM1:";
	private static final int LONGEST_CODE = 20_000;
	private static final int LONGEST_TEXT = 200_000;
	private static final Gson GSON = new Gson();
	private static final List<String> CAMERA = List.of("distance", "scroll", "scrollKey", "skipBehind", "skipFront", "crosshair");
	private static final List<String> SCREEN = List.of("pumpkin", "snow", "portal", "water", "spyglass", "fire", "fireHeight", "totemSize", "totemTime", "totemHeight");
	private static final List<String> DROPS = List.of("spin", "bob", "flat");

	private Share() {
	}

	// ---- making a code ----

	/** Only parts that differ from the game, or null when nothing is left to share. */
	public static String code(Config c, Collection<Part> parts) {
		JsonObject all = new JsonObject();
		for (Part p : parts) {
			JsonElement mine = read(c, p);
			if (!mine.equals(read(new Config(), p))) all.add(p.id, mine);
		}
		return all.isEmpty() ? null : START + pack(all.toString());
	}

	/** Whether there is anything of this part to share. */
	public static boolean changed(Config c, Part p) {
		return !read(c, p).equals(read(new Config(), p));
	}

	private static JsonElement read(Config c, Part p) {
		return switch (p) {
			case HAND -> {
				JsonObject o = GSON.toJsonTree(HandLooks.copy(c.held)).getAsJsonObject();
				o.addProperty("corner", c.heldItemInThirdPerson);
				o.remove("on");
				yield o;
			}
			case ITEMS -> GSON.toJsonTree(c.held.looks);
			case SIZES -> {
				c.sizes.clamp();
				JsonObject o = some(GSON.toJsonTree(c.sizes).getAsJsonObject(), DROPS);
				o.add("groups", GSON.toJsonTree(c.sizes.groups));
				yield o;
			}
			case NAMES -> GSON.toJsonTree(c.sizes.names);
			case RULES -> GSON.toJsonTree(c.sizes.rules);
			case HIDING -> GSON.toJsonTree(c.sizes.hiding);
			case CAMERA -> some(GSON.toJsonTree(c.view).getAsJsonObject(), CAMERA);
			case SCREEN -> some(GSON.toJsonTree(c.view).getAsJsonObject(), SCREEN);
		};
	}

	private static JsonObject some(JsonObject from, List<String> names) {
		JsonObject o = new JsonObject();
		for (String n : names) {
			if (from.has(n)) o.add(n, from.get(n));
		}
		return o;
	}

	// ---- reading a code ----

	/** What is in a code, or null when it is none of ours. Parts that make no sense are left out. */
	public static Map<Part, JsonElement> open(String text) {
		String code = text == null ? "" : text.strip();
		int at = code.indexOf(START);
		if (at < 0) return null;
		// Chat and messages often put something around it.
		code = code.substring(at + START.length()).split("[^A-Za-z0-9_-]", 2)[0];
		if (code.isEmpty() || code.length() > LONGEST_CODE) return null;
		String json = unpack(code);
		if (json == null) return null;
		Map<Part, JsonElement> out = new EnumMap<>(Part.class);
		try {
			JsonObject all = GSON.fromJson(json, JsonObject.class);
			if (all == null) return null;
			for (Part p : Part.values()) {
				JsonElement e = all.get(p.id);
				if (e != null && works(p, e)) out.put(p, e);
			}
		} catch (JsonParseException | IllegalStateException | StackOverflowError e) {
			return null;
		}
		return out.isEmpty() ? null : out;
	}

	private static boolean works(Part p, JsonElement e) {
		try {
			Config c = new Config();
			write(c, p, e);
			c.clamp();
			return true;
		} catch (RuntimeException broken) {
			return false;
		}
	}

	/** Puts the parts in your settings. The rest stays as it was. */
	public static void use(Map<Part, JsonElement> parts, Collection<Part> chosen) {
		Undo.remember("the code");
		Config c = Config.get();
		for (Part p : chosen) {
			if (parts.containsKey(p)) write(c, p, parts.get(p));
		}
		c.clamp();
	}

	private static void write(Config c, Part p, JsonElement e) {
		switch (p) {
			case HAND -> {
				Config.Held h = GSON.fromJson(e, Config.Held.class);
				JsonElement corner = e.getAsJsonObject().get("corner");
				if (corner != null) c.heldItemInThirdPerson = corner.getAsBoolean();
				h.on = true;
				h.looks = c.held.looks;
				h.kept = c.held.kept;
				c.held = h;
			}
			case ITEMS -> c.held.looks = new ArrayList<>(Arrays.asList(GSON.fromJson(e, Config.ItemLook[].class)));
			case SIZES -> {
				Sizes s = GSON.fromJson(e, Sizes.class);
				c.sizes.groups = s.groups;
				c.sizes.spin = s.spin;
				c.sizes.bob = s.bob;
				c.sizes.flat = s.flat;
				c.sizes.on = true;
			}
			case NAMES -> {
				c.sizes.names = GSON.fromJson(e, Sizes.Names.class);
				c.sizes.on = true;
			}
			case RULES -> {
				c.sizes.rules = new ArrayList<>(Arrays.asList(GSON.fromJson(e, Sizes.Rule[].class)));
				c.sizes.on = true;
			}
			case HIDING -> {
				c.sizes.hiding = GSON.fromJson(e, Sizes.Hiding.class);
				c.sizes.on = true;
			}
			case CAMERA -> c.view = mix(c.view, e, CAMERA);
			case SCREEN -> c.view = mix(c.view, e, SCREEN);
		}
	}

	private static View mix(View mine, JsonElement theirs, List<String> names) {
		JsonObject o = GSON.toJsonTree(mine).getAsJsonObject();
		some(theirs.getAsJsonObject(), names).asMap().forEach(o::add);
		return GSON.fromJson(o, View.class);
	}

	/** A few words about a part, for the preview. */
	public static String about(Part p, JsonElement e) {
		if (p != Part.RULES && p != Part.ITEMS || !(e instanceof JsonArray a)) return "";
		String word = p == Part.RULES ? "rule" : "look";
		return a.size() == 1 ? "1 " + word : a.size() + " " + word + "s";
	}

	/** The part someone typed, or null. */
	public static Part named(String name) {
		for (Part p : Part.values()) {
			if (p.id.equalsIgnoreCase(name.strip())) return p;
		}
		return null;
	}

	// ---- text to code ----

	static String pack(String text) {
		Deflater d = new Deflater(Deflater.BEST_COMPRESSION, true);
		try {
			d.setInput(text.getBytes(StandardCharsets.UTF_8));
			d.finish();
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] part = new byte[4096];
			while (!d.finished()) out.write(part, 0, d.deflate(part));
			return Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
		} finally {
			d.end();
		}
	}

	/** Null when it is broken, or a small code that would grow huge. */
	static String unpack(String code) {
		Inflater i = new Inflater(true);
		try {
			i.setInput(Base64.getUrlDecoder().decode(code));
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] part = new byte[4096];
			while (!i.finished()) {
				int n = i.inflate(part);
				if (n == 0 && (i.needsInput() || i.needsDictionary())) return null;
				out.write(part, 0, n);
				if (out.size() > LONGEST_TEXT) return null;
			}
			return out.toString(StandardCharsets.UTF_8);
		} catch (DataFormatException | IllegalArgumentException e) {
			return null;
		} finally {
			i.end();
		}
	}
}
