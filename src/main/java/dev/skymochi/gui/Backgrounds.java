package dev.skymochi.gui;

import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.config.Look;
import dev.skymochi.cosmetics.CapeArt;
import dev.skymochi.gui.Pictures.Picture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Pictures behind the menu: the ones that come with the mod, and your own in config/skymochi/backgrounds. */
public final class Backgrounds {
	/** Marks the ones that come with the mod, because no file can be called this. */
	private static final String BUILT_IN = "preset:";
	private static final Map<String, String> PRESETS = new LinkedHashMap<>();
	private static final int MAX_SIZE = 1440;
	private static final int THUMB_W = 96;
	private static final int THUMB_H = 60;
	private static final int SOFT = 12;

	static {
		PRESETS.put(BUILT_IN + "wasbever", "Mokerdikke Wasbever");
		PRESETS.put(BUILT_IN + "galaxy", "Galaxy");
		PRESETS.put(BUILT_IN + "aurora", "Northern Lights");
		PRESETS.put(BUILT_IN + "mountains", "Misty Mountains");
		PRESETS.put(BUILT_IN + "sunset", "Sunset");
		PRESETS.put(BUILT_IN + "cherry", "Cherry Blossom");
		PRESETS.put(BUILT_IN + "ocean", "Ocean");
	}

	private record Loaded(Identifier id, int w, int h) {
	}

	private static final Map<String, Loaded> READY = new HashMap<>();
	private static final Map<String, Boolean> ASKED = new HashMap<>();
	/** The large picture in use. Only one is kept in memory. */
	private static String shown = "";

	private Backgrounds() {
	}

	public static Path dir() {
		return Config.dir().resolve("backgrounds");
	}

	/** Every picture there is, own ones first. */
	public static List<String> list() {
		List<String> out = new ArrayList<>(Pictures.in(dir()));
		out.addAll(PRESETS.keySet());
		return out;
	}

	public static boolean isPreset(String name) {
		return PRESETS.containsKey(name);
	}

	public static String title(String name) {
		return PRESETS.getOrDefault(name, name);
	}

	/** Shows a picture that is already in the list. */
	public static void select(String name) {
		Look l = Theme.look();
		l.image = name;
		l.background = 2;
		// The caption at the bottom belongs to it.
		l.imageFit = name.equals(BUILT_IN + "wasbever") ? 1 : 0;
		l.imageX = l.imageY = 50;
	}

	/** Adds a picture and shows it right away. */
	public static boolean use(Path file) {
		String name = Pictures.copyInto(dir(), file);
		if (name == null) return false;
		READY.keySet().removeIf(k -> k.endsWith("/" + name));
		ASKED.keySet().removeIf(k -> k.endsWith("/" + name));
		select(name);
		return true;
	}

	public static void remove(String name) {
		try {
			if (!isPreset(name)) Files.deleteIfExists(dir().resolve(name));
		} catch (IOException e) {
			Skymochi.LOGGER.warn("Could not remove background {}", name, e);
		}
		if (Theme.look().image.equals(name)) select(BUILT_IN + "wasbever");
	}

	private static Picture read(String name) throws IOException {
		if (!isPreset(name)) return Pictures.read(dir().resolve(name));
		if (name.endsWith("wasbever")) return Pictures.bundled("wasbever.jpg");
		return CapeArt.wide(name.substring(BUILT_IN.length()), 640, 400);
	}

	/** The picture under a key once it is there. The first letter tells the size: b big, t thumbnail, s soft. */
	private static Loaded get(char size, String name) {
		String key = size + "/" + name;
		Loaded l = READY.get(key);
		if (l != null || name.isEmpty() || ASKED.putIfAbsent(key, true) != null) return l;
		Pictures.later(() -> {
			try {
				Picture p = read(name);
				double all = Math.max(p.w(), p.h());
				Picture out = switch (size) {
					case 't' -> {
						double s = Math.min((double) p.w() / THUMB_W, (double) p.h() / THUMB_H);
						yield Pictures.cut(p, (p.w() - THUMB_W * s) / 2, (p.h() - THUMB_H * s) / 2, THUMB_W * s, THUMB_H * s, THUMB_W, THUMB_H, 0xFF000000);
					}
					case 's' -> soft(p);
					default -> all <= MAX_SIZE ? p : Pictures.cut(p, 0, 0, p.w(), p.h(), (int) (p.w() * MAX_SIZE / all), (int) (p.h() * MAX_SIZE / all), 0xFF000000);
				};
				var image = out.toNative();
				Minecraft.getInstance().execute(() -> {
					Identifier id = Identifier.fromNamespaceAndPath("skymochi", "background/" + size + "/" + Integer.toHexString(name.hashCode()));
					Minecraft.getInstance().getTextureManager().register(id, new Pictures.Smooth("SkyMochi background", image));
					READY.put(key, new Loaded(id, out.w(), out.h()));
				});
			} catch (IOException | RuntimeException e) {
				Skymochi.LOGGER.warn("Could not load background {}: {}", name, e.toString());
			}
		});
		return null;
	}

	/** A tiny copy, which stretches into a soft backdrop. */
	private static Picture soft(Picture p) {
		return Pictures.cut(p, 0, 0, p.w(), p.h(), SOFT, SOFT, 0xFF000000);
	}

	/** Fills the rectangle with a picture, cropped around the chosen spot. */
	private static void fill(GuiGraphicsExtractor g, Loaded p, int x, int y, int width, int height, int color) {
		Look l = Theme.look();
		float scale = Math.max((float) width / p.w, (float) height / p.h);
		int srcW = Math.max(1, Math.round(width / scale));
		int srcH = Math.max(1, Math.round(height / scale));
		g.blit(RenderPipelines.GUI_TEXTURED, p.id, x, y, (p.w - srcW) * l.imageX / 100.0F, (p.h - srcH) * l.imageY / 100.0F, width, height, srcW, srcH, p.w, p.h, color);
	}

	/**
	 * Draws the chosen picture. With "whole picture" it stands in the part right of {@code left}, on a blurred copy of
	 * itself. Returns false when there is nothing to draw yet.
	 */
	public static boolean draw(GuiGraphicsExtractor g, String name, int x, int y, int width, int height, int left, int alpha) {
		Loaded p = get('b', name);
		if (p == null) return false;
		if (!name.equals(shown)) {
			forget('b', shown);
			forget('s', shown);
			shown = name;
		}
		int color = Theme.withAlpha(-1, alpha);
		if (Theme.look().imageFit == 0) {
			fill(g, p, x, y, width, height, color);
			return true;
		}
		Loaded soft = get('s', name);
		if (soft != null) g.blit(RenderPipelines.GUI_TEXTURED, soft.id, x, y, 0, 0, width, height, soft.w, soft.h, soft.w, soft.h, color);
		int room = width - left;
		float scale = Math.min((float) room / p.w, (float) height / p.h);
		int w = Math.round(p.w * scale);
		int h = Math.round(p.h * scale);
		g.blit(RenderPipelines.GUI_TEXTURED, p.id, x + left + (room - w) * Theme.look().imageX / 100, y + (height - h) * Theme.look().imageY / 100, 0, 0, w, h, p.w, p.h, p.w, p.h, color);
		return true;
	}

	private static void forget(char size, String name) {
		ASKED.remove(size + "/" + name);
		Loaded old = READY.remove(size + "/" + name);
		if (old != null) Minecraft.getInstance().getTextureManager().release(old.id);
	}

	/** Draws a small version, for in a list. */
	public static void thumbnail(GuiGraphicsExtractor g, String name, int x, int y, int w, int h) {
		Loaded t = get('t', name);
		if (t != null) g.blit(RenderPipelines.GUI_TEXTURED, t.id, x, y, 0, 0, w, h, t.w, t.h, t.w, t.h, -1);
	}
}
