package dev.skymochi.cosmetics;

import static dev.skymochi.cosmetics.Capes.Look.GATEWAY;
import static dev.skymochi.cosmetics.Capes.Look.GLOWING;
import static dev.skymochi.cosmetics.Capes.Look.PAINTED;
import static dev.skymochi.cosmetics.Capes.Look.PICTURE;
import static dev.skymochi.cosmetics.Capes.Look.PORTAL;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skymochi.Skymochi;
import dev.skymochi.gui.Pictures;
import dev.skymochi.gui.Pictures.Picture;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * Paints the capes. Every design is a small formula: a place on the cloth and a moment go in, a color comes out. Moving
 * designs are painted once as a strip of frames that loops without a jump.
 */
public final class CapeArt {
	public static final int W = 50;
	public static final int H = 80;
	public static final int FRAMES = 24;
	private static final int FPS = 10;
	private static final float TAU = (float) (Math.PI * 2);
	private static final int KEEP = 120;

	/** {@code x} runs from 0 to 1 and {@code y} from 0 to 1.6, so both use the same scale. {@code t} loops from 0 to 1. */
	public interface Paint {
		int at(float x, float y, float t, int color1, int color2);
	}

	public record Texture(Identifier id, int frames) {
		public int frame() {
			return frames == 1 ? 0 : (int) (System.currentTimeMillis() / (1000 / FPS) % frames);
		}
	}

	private record Done(String key, NativeImage image, int frames, boolean smooth) {
	}

	/** Makes a picture, away from the game. */
	interface Maker {
		Picture make() throws IOException;
	}

	private static final Map<String, Texture> READY = new HashMap<>();
	private static final Map<String, Boolean> ASKED = new HashMap<>();
	private static final Queue<Done> DONE = new ArrayDeque<>();
	private static final Queue<String> ORDER = new ArrayDeque<>();
	private static ExecutorService painter;
	private static int made;
	/** What the player wore a moment ago, shown until a new color or position is ready. */
	private static Texture lastOwn;
	private static String lastOwnCape = "";

	private CapeArt() {
	}

	/** The texture of the cape someone wears, or null while there is none yet. */
	public static Texture of(Outfit o, boolean own) {
		Texture t;
		if (!o.cape.equals(OwnCapes.ID)) t = get(Capes.get(o.cape), o.capeColor1, o.capeColor2);
		else if (own) t = OwnCapes.texture(dev.skymochi.config.Config.get().cosmetics.picture);
		else t = Sharing.picture(o.picture);
		if (!own) return t;
		if (t == null) return lastOwnCape.equals(o.cape) ? lastOwn : null;
		lastOwn = t;
		lastOwnCape = o.cape;
		return t;
	}

	static Texture ready(String key) {
		return READY.get(key);
	}

	/** A cape that is one still picture. */
	static Texture picture(String key, Maker maker) {
		Texture t = READY.get(key);
		if (t != null || ASKED.putIfAbsent(key, true) != null) return t;
		Pictures.later(() -> {
			try {
				finish(new Done(key, maker.make().toNative(), 1, true));
			} catch (IOException | RuntimeException e) {
				Skymochi.LOGGER.warn("Could not make cape {}: {}", key, e.toString());
			}
		});
		return null;
	}

	private static void finish(Done d) {
		synchronized (DONE) {
			DONE.add(d);
		}
	}

	/** Lets a picture be read again after it changed. */
	static void forget(String start) {
		ASKED.keySet().removeIf(k -> k.startsWith(start) && !READY.containsKey(k));
		for (String key : List.copyOf(READY.keySet())) {
			if (key.startsWith(start)) drop(key);
		}
	}

	private static void drop(String key) {
		ORDER.remove(key);
		ASKED.remove(key);
		Texture t = READY.remove(key);
		if (t == null) return;
		if (t == lastOwn) lastOwn = null;
		Minecraft.getInstance().getTextureManager().release(t.id());
	}

	/** Paints a cape design in the shape of a window, for behind the menu. */
	public static Picture wide(String cape, int w, int h) {
		Paint paint = Capes.get(cape).paint();
		int[] out = new int[w * h];
		float scale = 1.6F / h;
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) out[y * w + x] = 0xFF000000 | paint.at(0.5F + (x - w / 2.0F) * scale, y * scale, 0, 0, 0);
		}
		return new Picture(w, h, out);
	}

	/** The texture of a cape, or null while it is still being painted. */
	public static Texture get(Capes.Cape cape, int color1, int color2) {
		if (cape.look() == Capes.Look.PICTURE) return picture(cape.id(), () -> Pictures.bundled(cape.id() + "_cape.png"));
		String key = cape.id() + (cape.colors() > 0 ? "/" + color1 : "") + (cape.colors() > 1 ? "/" + color2 : "");
		Texture t = READY.get(key);
		if (t != null || ASKED.putIfAbsent(key, true) != null) return t;
		if (painter == null) {
			painter = Executors.newSingleThreadExecutor(r -> {
				Thread th = new Thread(r, "SkyMochi cape painter");
				th.setDaemon(true);
				return th;
			});
		}
		painter.execute(() -> {
			try {
				NativeImage img = new NativeImage(W, H * cape.frames(), false);
				for (int f = 0; f < cape.frames(); f++) {
					for (int y = 0; y < H; y++) {
						for (int x = 0; x < W; x++) img.setPixel(x, f * H + y, pixel(cape, x, y, f, color1, color2));
					}
				}
				finish(new Done(key, img, cape.frames(), false));
			} catch (RuntimeException e) {
				Skymochi.LOGGER.warn("Could not paint cape {}", cape.id(), e);
			}
		});
		return null;
	}

	static int pixel(Capes.Cape cape, int x, int y, int frame, int color1, int color2) {
		return 0xFF000000 | cape.paint().at((x + 0.5F) / W, (y + 0.5F) / W, (float) frame / cape.frames(), color1, color2);
	}

	/** Hands finished paintings to the graphics card, a few at a time. */
	static void tick() {
		for (int i = 0; i < 3; i++) {
			Done d;
			synchronized (DONE) {
				d = DONE.poll();
			}
			if (d == null) return;
			Identifier id = Identifier.fromNamespaceAndPath("skymochi", "cape/" + made++);
			Minecraft.getInstance().getTextureManager().register(id, d.smooth ? new Pictures.Smooth("SkyMochi cape", d.image) : new DynamicTexture(() -> "SkyMochi cape " + d.key, d.image));
			READY.put(d.key, new Texture(id, d.frames));
			ORDER.add(d.key);
			// Dragging through colors makes many textures, so the oldest ones go again.
			if (ORDER.size() > KEEP) drop(ORDER.peek());
		}
	}

	// Building blocks

	private static float sin(float v) {
		return (float) Math.sin(v);
	}

	private static float clamp(float v) {
		return Math.clamp(v, 0, 1);
	}

	/** 0 below {@code a}, 1 above {@code b}, smooth in between. */
	private static float step(float a, float b, float v) {
		float t = clamp((v - a) / (b - a));
		return t * t * (3 - 2 * t);
	}

	private static float wrap(float v) {
		return v - (float) Math.floor(v);
	}

	private static int mix(int a, int b, float t) {
		return Names.mix(a, b, clamp(t));
	}

	private static int ramp(float t, int... colors) {
		float at = clamp(t) * (colors.length - 1);
		int i = Math.min((int) at, colors.length - 2);
		return Names.mix(colors[i], colors[i + 1], at - i);
	}

	private static int add(int a, int b, float amount) {
		int r = Math.min(255, (a >> 16 & 255) + Math.round((b >> 16 & 255) * amount));
		int g = Math.min(255, (a >> 8 & 255) + Math.round((b >> 8 & 255) * amount));
		int l = Math.min(255, (a & 255) + Math.round((b & 255) * amount));
		return r << 16 | g << 8 | l;
	}

	private static int shade(int c, float f) {
		return f <= 1 ? mix(0, c, f) : mix(c, 0xFFFFFF, f - 1);
	}

	private static int hue(float h, float s, float v) {
		float[] c = new float[3];
		for (int i = 0; i < 3; i++) c[i] = v * (1 - s + s * clamp(Math.abs(wrap(h + i * -1 / 3.0F + 1) * 6 - 3) - 1));
		return Math.round(c[0] * 255) << 16 | Math.round(c[1] * 255) << 8 | Math.round(c[2] * 255);
	}

	static float hash(int x, int y, int seed) {
		int h = x * 374761393 + y * 668265263 + seed * 1274126177;
		h = (h ^ h >>> 13) * 1103515245;
		h ^= h >>> 16;
		return (h & 0xFFFFFF) / (float) 0x1000000;
	}

	/** Smooth noise. A {@code repeat} above zero makes it tile downwards after that many cells. */
	private static float noise(float x, float y, int seed, int repeat) {
		int ix = (int) Math.floor(x);
		int iy = (int) Math.floor(y);
		float fx = x - ix;
		float fy = y - iy;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		int y0 = repeat > 0 ? Math.floorMod(iy, repeat) : iy;
		int y1 = repeat > 0 ? Math.floorMod(iy + 1, repeat) : iy + 1;
		float a = hash(ix, y0, seed) + (hash(ix + 1, y0, seed) - hash(ix, y0, seed)) * fx;
		float b = hash(ix, y1, seed) + (hash(ix + 1, y1, seed) - hash(ix, y1, seed)) * fx;
		return a + (b - a) * fy;
	}

	private static float fog(float x, float y, int seed) {
		return noise(x, y, seed, 0) * 0.55F + noise(x * 2.1F, y * 2.1F, seed + 1, 0) * 0.3F + noise(x * 4.3F, y * 4.3F, seed + 2, 0) * 0.15F;
	}

	/** Noise that drifts and ends where it began: two layers fade over into each other. */
	private static float drift(float x, float y, float dx, float dy, float t, int seed) {
		float a = fog(x + dx * t, y + dy * t, seed);
		float b = fog(x + dx * (t - 1), y + dy * (t - 1), seed);
		return a + (b - a) * t;
	}

	/** Little stars that twinkle. Returns their brightness. */
	private static float stars(float x, float y, float t, float cells, float share, int seed) {
		int cx = (int) Math.floor(x * cells);
		int cy = (int) Math.floor(y * cells);
		if (hash(cx, cy, seed) > share) return 0;
		float px = cx + 0.2F + 0.6F * hash(cx, cy, seed + 1);
		float py = cy + 0.2F + 0.6F * hash(cx, cy, seed + 2);
		float d = (float) Math.hypot(x * cells - px, y * cells - py);
		float size = 0.12F + 0.22F * hash(cx, cy, seed + 3);
		return clamp(1 - d / size) * (0.65F + 0.35F * sin(TAU * (t + hash(cx, cy, seed + 4))));
	}

	private static float disc(float x, float y, float cx, float cy, float r) {
		return clamp((r - (float) Math.hypot(x - cx, y - cy)) * 60);
	}

	private static boolean heart(float x, float y) {
		float a = x * x + y * y - 1;
		return a * a * a - x * x * y * y * y < 0;
	}

	/** A falling thing per cell: returns the distance to it in cells and its number, for petals, leaves and snow. */
	private static float falling(float x, float y, float t, float cells, int speed, int seed, float sway) {
		float best = 9;
		int col = (int) Math.floor(x * cells);
		int rows = Math.round(1.6F * cells);
		for (int c = col - 1; c <= col + 1; c++) {
			for (int i = 0; i < 2; i++) {
				float px = c + hash(c, i, seed) + sway * sin(TAU * (t + hash(c, i, seed + 1)));
				float py = wrap(hash(c, i, seed + 2) + t * speed) * (rows + 2) - 1;
				best = Math.min(best, (float) Math.hypot(x * cells - px, y * cells - py));
			}
		}
		return best;
	}

	private static float bolt(float x, float y, int seed) {
		float at = 0.5F + (noise(y * 5, 0, seed, 0) - 0.5F) * 0.9F + (noise(y * 17, 0, seed + 1, 0) - 0.5F) * 0.22F;
		return Math.abs(x - at);
	}

	private static int blackHole(float x, float y, float t, int inner, int outer) {
		float dx = x - 0.5F;
		float dy = (y - 0.75F) * 1.5F;
		float r = (float) Math.hypot(dx, dy);
		float a = (float) Math.atan2(dy, dx);
		int c = add(0x05030C, 0xFFFFFF, stars(x, y, t, 14, 0.22F, 5));
		float arms = 0.5F + 0.5F * sin(a * 3 + 9 * (float) Math.log(r + 0.05F) + TAU * t * 2);
		float disk = step(0.15F, 0.2F, r) * (1 - step(0.24F, 0.62F, r));
		c = add(c, ramp(step(0.17F, 0.5F, r), 0xFFFFFF, inner, outer), disk * (0.35F + 0.65F * arms));
		return r < 0.155F ? 0 : c;
	}

	private static int portal(float x, float y, float t, int base, int glow) {
		float v = drift(x * 5, y * 5, 0, 2, t, 71);
		float w = drift(x * 9, y * 9, 1, -2, t, 83);
		int c = mix(base, glow, step(0.42F, 0.75F, v) * 0.7F);
		c = add(c, 0x36C9B4, step(0.6F, 0.8F, w) * 0.6F);
		return add(c, 0xD9FFF6, stars(x, y, t, 18, 0.35F, 9));
	}

	private static int mochi(float x, float y, int body, int blush, int back, int dots, float t) {
		int c = wrap(x * 5 + (int) Math.floor(y * 5) * 0.5F) < 0.2F && wrap(y * 5) < 0.2F ? dots : back;
		float bounce = 0.02F * sin(TAU * t);
		float dx = (x - 0.5F) / 0.36F;
		float dy = (y - 0.86F - bounce) / (0.27F - bounce);
		// Flat at the bottom and round on top.
		float r = dy > 0 ? (float) Math.pow(Math.pow(Math.abs(dx), 3.2) + Math.pow(dy * 1.25F, 3.2), 1 / 3.2) : (float) Math.hypot(dx, dy);
		if (r < 1.08F) c = shade(body, 0.72F);
		if (r < 1) c = mix(shade(body, 1.25F), body, step(-0.9F, 0.3F, dy));
		if (r < 1) {
			boolean blink = t > 0.9F;
			for (int side = -1; side <= 1; side += 2) {
				float ex = x - 0.5F - side * 0.13F;
				float ey = y - 0.84F - bounce;
				if (blink ? Math.abs(ex) < 0.035F && Math.abs(ey) < 0.012F : Math.hypot(ex, ey * 0.8F) < 0.035F) c = 0x3A2433;
				if (!blink && Math.hypot(ex + 0.012F, ey + 0.016F) < 0.012F) c = 0xFFFFFF;
				if (Math.hypot(x - 0.5F - side * 0.22F, (y - 0.91F - bounce) * 1.6F) < 0.045F) c = mix(c, blush, 0.75F);
				float mx = x - 0.5F - side * 0.025F;
				float my = y - 0.89F - bounce;
				if (Math.abs((float) Math.hypot(mx, my) - 0.025F) < 0.009F && my > 0) c = 0x3A2433;
			}
		}
		return c;
	}

	private static float scales(float x, float y, float size) {
		float best = 0;
		int row = (int) Math.floor(y / size);
		for (int r = row; r >= row - 1; r--) {
			float cx = wrap(x / size / 1.2F + (r & 1) * 0.5F) - 0.5F;
			float cy = y / size - r - 0.1F;
			float d = (float) Math.hypot(cx * 1.2F, cy * 0.72F);
			if (d < 0.66F) return 1 - d / 0.66F;
		}
		return best;
	}

	static void register() {
		String g = "Memes";
		Capes.add(g, "wasbever", "Mokerdikke Wasbever", PICTURE, 1, 0, (x, y, t, a, b) -> 0x8A7F86);
		g = "Portals and space";
		Capes.add(g, "portal", "Black Portal", PORTAL, FRAMES, 0, (x, y, t, a, b) -> portal(x, y, t, 0x04090D, 0x0D4A4A));
		Capes.add(g, "gateway", "Gateway", GATEWAY, FRAMES, 0, (x, y, t, a, b) -> portal(x, y, t, 0x0B0718, 0x3B1C6B));
		Capes.add(g, "black_hole", "Black Hole", GLOWING, FRAMES, 0, (x, y, t, a, b) -> blackHole(x, y, t, 0xFFB347, 0xC2321B));
		Capes.add(g, "quasar", "Quasar", GLOWING, FRAMES, 0, (x, y, t, a, b) -> blackHole(x, y, t, 0x6FE3FF, 0x6A2BE0));
		Capes.add(g, "void_tunnel", "Void Tunnel", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			float r = Math.max(Math.abs(x - 0.5F), Math.abs(y - 0.8F) * 0.625F) + 0.015F;
			float ring = wrap(1.9F * (float) Math.log(r) - t);
			int c = mix(0x1A0830, 0xB05CFF, step(0.55F, 1, ring));
			return mix(0, add(c, 0xFFFFFF, step(0.93F, 1, ring) * 0.5F), step(0.02F, 0.42F, r));
		});
		Capes.add(g, "rift", "Rift", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			float crack = Math.abs(x - 0.5F - (noise(y * 4, 1, 3, 0) - 0.5F) * 0.5F);
			float open = 0.1F + 0.03F * sin(TAU * t) + 0.05F * noise(y * 9, 4, 8, 0);
			int c = mix(0x1B1024, 0x2B1838, fog(x * 6, y * 6, 12));
			if (crack < open) return portal(x, y, t, 0x190033, 0x8A2BE2);
			return add(c, 0xE36BFF, clamp(1 - (crack - open) * 12));
		});
		Capes.add(g, "galaxy", "Galaxy", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			float dx = x - 0.5F;
			float dy = (y - 0.8F) * 1.3F + dx * 0.5F;
			float r = (float) Math.hypot(dx, dy);
			float arm = 0.5F + 0.5F * sin((float) Math.atan2(dy, dx) * 2 + 8 * (float) Math.sqrt(r) * 1.6F - TAU * t);
			int c = mix(0x070512, 0x1B1140, fog(x * 4, y * 4, 2));
			c = add(c, ramp(r * 1.8F, 0xFFF2D0, 0xD07BFF, 0x3F5BFF), arm * clamp(1 - r * 1.5F) + clamp(1 - r * 7));
			return add(c, 0xFFFFFF, stars(x, y, t, 20, 0.35F, 21));
		});
		Capes.add(g, "nebula", "Nebula", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			float v = drift(x * 3, y * 3, 0.6F, 0.3F, t, 31);
			float w = drift(x * 4, y * 4, -0.4F, 0.5F, t, 41);
			int c = add(ramp(v * 1.3F, 0x080416, 0x3A1261, 0xC0397F, 0xFFB36B), 0x2F7BFF, step(0.5F, 0.8F, w) * 0.6F);
			return add(c, 0xFFFFFF, stars(x, y, t, 22, 0.3F, 51));
		});
		Capes.add(g, "starfall", "Falling Stars", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			int c = add(ramp(y / 1.6F, 0x060818, 0x141B47, 0x3B2A6B), 0xFFFFFF, stars(x, y, t, 20, 0.3F, 61));
			for (int i = 0; i < 4; i++) {
				float p = wrap(t + i * 0.27F) * 2.6F - 0.4F;
				float along = (y - p) * 0.8F + (x - (1.1F - p * 0.55F + i * 0.13F - 0.2F)) * -0.6F;
				float off = Math.abs((y - p) * 0.6F + (x - (1.1F - p * 0.55F + i * 0.13F - 0.2F)) * 0.8F);
				if (along < 0 && along > -0.45F) c = add(c, 0xCFE6FF, clamp(1 - off * 60) * (1 + along / 0.45F));
			}
			return c;
		});
		Capes.add(g, "eclipse", "Eclipse", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			float dx = x - 0.5F;
			float dy = y - 0.62F;
			float r = (float) Math.hypot(dx, dy);
			if (r < 0.24F) return 0x030205;
			float ray = noise((float) Math.atan2(dy, dx) * 5 + 20, sin(TAU * t) * 0.7F + 3, 77, 0);
			int c = add(0x0A0610, 0xFF7A2E, (float) Math.exp(-(r - 0.24F) * (9 - 5 * ray)));
			c = add(c, 0xFFF3D6, clamp(1 - (r - 0.24F) * 22));
			return add(c, 0xFFFFFF, stars(x, y, t, 18, 0.2F, 78) * step(0.35F, 0.6F, r));
		});
		Capes.add(g, "planet", "Ringed Planet", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int c = add(ramp(y / 1.6F, 0x0A0A22, 0x1A1140), 0xFFFFFF, stars(x, y, t, 18, 0.3F, 91));
			float dx = x - 0.5F;
			float dy = y - 0.8F;
			float ry = dy + dx * 0.35F;
			float ring = (float) Math.hypot(dx, ry * 4.2F);
			boolean onRing = ring > 0.33F && ring < 0.46F && Math.abs(ring - 0.4F) > 0.008F;
			float r = (float) Math.hypot(dx, dy);
			if (r < 0.25F) {
				c = ramp(0.5F + 0.5F * sin(ry * 38 + 2 * noise(x * 8, y * 8, 5, 0)), 0xE8A25C, 0xF6D79A);
				c = shade(c, clamp(1.15F - (dx + dy + 0.25F) * 1.6F));
			}
			return onRing && (r >= 0.25F || ry > 0) ? mix(0xB9A3E8, 0xEFE3FF, wrap(ring * 30)) : c;
		});
		Capes.add(g, "moon", "Moonlit Night", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int c = add(ramp(y / 1.6F, 0x0B1030, 0x26336B, 0x5B5F9E), 0xFFFFFF, stars(x, y, t, 18, 0.28F, 15));
			float moon = disc(x, y, 0.62F, 0.4F, 0.17F) * (1 - disc(x, y, 0.54F, 0.36F, 0.15F));
			c = mix(c, 0xFFF4CF, moon);
			c = add(c, 0xFFF4CF, 0.25F * clamp(1 - (float) Math.hypot(x - 0.62F, y - 0.4F) * 2.4F));
			float cloud = drift(x * 3, y * 6, 1, 0, t, 19);
			return mix(c, 0xAEB6E6, step(0.55F, 0.75F, cloud) * step(0.7F, 1.3F, y) * 0.7F);
		});

		g = "Elements";
		Capes.add(g, "lava", "Lava", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			float v = drift(x * 5, y * 5, 0, -1.2F, t, 101);
			float crust = drift(x * 9, y * 9, 0, -0.8F, t, 111);
			return ramp(v * 1.35F - crust * 0.25F, 0x1A0500, 0x5E1200, 0xD93A00, 0xFF9A1F, 0xFFF1A8);
		});
		Capes.add(g, "fire", "Fire", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			float v = drift(x * 6, y * 3.5F, 0, 3, t, 121);
			return ramp((y / 1.6F) * 1.25F + (v - 0.5F) * 1.1F - 0.25F, 0x120304, 0x4A0A06, 0xD8360B, 0xFFA02B, 0xFFF3B0);
		});
		Capes.add(g, "soul_fire", "Soul Fire", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			float v = drift(x * 6, y * 3.5F, 0, 3, t, 131);
			return ramp((y / 1.6F) * 1.25F + (v - 0.5F) * 1.1F - 0.25F, 0x03080F, 0x062B45, 0x0D86A8, 0x4FE3E8, 0xE9FFFF);
		});
		Capes.add(g, "lightning", "Lightning", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			int f = Math.round(t * FRAMES);
			int strike = f / 6;
			float power = new float[]{1, 0.5F, 0.9F, 0.35F, 0.15F, 0}[f % 6];
			int c = mix(0x0B0E1F, 0x2A3157, drift(x * 3, y * 4, 1, 0, t, 141));
			float d = bolt(x, y, 150 + strike * 7);
			c = add(c, 0x7FA8FF, power * clamp(1 - d * 5));
			return add(c, 0xFFFFFF, power * clamp(1.6F - d * 45));
		});
		Capes.add(g, "ocean", "Ocean", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int c = ramp(y / 1.6F, 0x7FE0E8, 0x2AA5CE, 0x12609E, 0x0A2F63);
			for (int i = 0; i < 6; i++) {
				float wave = 0.2F + i * 0.26F + 0.025F * sin(TAU * (x * 2 + (i % 2 == 0 ? t : -t) + i * 0.3F));
				if (Math.abs(y - wave) < 0.012F) c = mix(c, 0xFFFFFF, 0.75F - i * 0.1F);
				else if (y > wave && y < wave + 0.09F) c = mix(c, 0xFFFFFF, 0.12F);
			}
			return c;
		});
		Capes.add(g, "ice", "Frozen", PAINTED, 1, 0, (x, y, t, a, b) -> {
			float best = 9;
			float second = 9;
			int cell = 0;
			int cx = (int) Math.floor(x * 5);
			int cy = (int) Math.floor(y * 5);
			for (int i = cx - 1; i <= cx + 1; i++) {
				for (int k = cy - 1; k <= cy + 1; k++) {
					float d = (float) Math.hypot(x * 5 - i - hash(i, k, 3), y * 5 - k - hash(i, k, 4));
					if (d < best) {
						second = best;
						best = d;
						cell = i * 31 + k;
					} else if (d < second) {
						second = d;
					}
				}
			}
			int c = ramp(hash(cell, 0, 9), 0x8ED3F4, 0xB9E8FB, 0x6FB9E6);
			return second - best < 0.07F ? 0xF2FCFF : shade(c, 1.15F - best * 0.25F);
		});
		Capes.add(g, "storm", "Thunder Clouds", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int c = ramp(drift(x * 3, y * 4, 1.5F, 0, t, 161) * 1.2F, 0x20242F, 0x454C5E, 0x8A93A8);
			float rain = wrap(x * 25 + y * 4);
			float drop = wrap(y * 2 + hash((int) Math.floor(x * 25 + y * 4), 0, 6) - t * 3);
			return rain < 0.3F && drop < 0.25F && y > 0.5F ? mix(c, 0x9CC8FF, 0.7F) : c;
		});

		g = "Nature";
		Capes.add(g, "cherry", "Cherry Blossom", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int c = ramp(y / 1.6F, 0xBFE3FF, 0xFFE3F0, 0xFFC4DD);
			float branch = Math.abs(y - 0.18F - x * 0.25F - 0.04F * sin(x * 14));
			if (branch < 0.022F) c = 0x5B3A3A;
			float blossom = noise(x * 9, y * 9, 7, 0) - (y - x * 0.25F) * 1.4F;
			if (blossom > 0.3F) c = blossom > 0.55F ? 0xFF9CC5 : 0xFFC0DA;
			float p = falling(x, y, t, 5, 1, 17, 0.35F);
			return p < 0.17F ? p < 0.08F ? 0xFFF0F7 : 0xFF8FBC : c;
		});
		Capes.add(g, "autumn", "Autumn Leaves", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int c = ramp(y / 1.6F, 0xF7D9A0, 0xE79A55, 0x8C4528);
			if (falling(x, y, t, 4, 1, 27, 0.4F) < 0.2F) c = 0xC8321F;
			if (falling(x, y, t, 5, 1, 37, 0.4F) < 0.17F) c = 0xFFC23C;
			return falling(x, y, t, 6, 1, 47, 0.3F) < 0.14F ? 0x7A2F1A : c;
		});
		Capes.add(g, "snow", "Snowfall", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int c = ramp(y / 1.6F, 0x1D2B52, 0x3C5C93, 0x8FB4DA);
			for (int i = 0; i < 2; i++) {
				float tree = Math.abs(x - 0.25F - i * 0.5F) - (y - 0.85F - i * 0.12F) * 0.32F * (0.7F + 0.3F * wrap(y * 6));
				if (tree < 0 && y > 0.85F + i * 0.12F) c = i == 0 ? 0x1F3F4A : 0x2C5560;
			}
			if (y > 1.4F + 0.03F * sin(x * 9)) c = 0xF4FAFF;
			return Math.min(falling(x, y, t, 6, 1, 57, 0.2F) * 1.2F, falling(x, y, t, 9, 1, 67, 0.2F)) < 0.17F ? 0xFFFFFF : c;
		});
		Capes.add(g, "sunset", "Sunset", PAINTED, 1, 0, (x, y, t, a, b) -> {
			int c = ramp(y / 1.05F, 0x2B1B5A, 0x8E3B8C, 0xF26B6B, 0xFFC46B);
			c = mix(c, 0xFFF0B8, disc(x, y, 0.5F, 0.85F, 0.18F));
			if (y > 0.8F + 0.16F * noise(x * 4, 0, 5, 0)) c = 0x6B2B5E;
			if (y > 0.98F + 0.2F * noise(x * 5 + 7, 0, 6, 0)) c = 0x44204D;
			return y > 1.2F + 0.18F * noise(x * 6 + 3, 0, 7, 0) ? 0x1F1230 : c;
		});
		Capes.add(g, "mountains", "Misty Mountains", PAINTED, 1, 0, (x, y, t, a, b) -> {
			int c = ramp(y / 1.6F, 0xDDF3F2, 0xF7E7C9);
			int[] layers = {0xA9CFD2, 0x74A9B0, 0x43798A, 0x234A5E, 0x122B3B};
			for (int i = 0; i < layers.length; i++) {
				float top = 0.45F + i * 0.21F + 0.26F * (Math.abs(wrap(x * (1.3F + i * 0.45F) + i * 0.37F) - 0.5F) - 0.25F) + 0.05F * noise(x * 14, i, 8, 0);
				if (y > top) c = mix(layers[i], c, clamp((y - top) * 0.8F) * 0.35F);
			}
			return c;
		});
		Capes.add(g, "aurora", "Northern Lights", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			int c = add(ramp(y / 1.6F, 0x030816, 0x081B33, 0x0C2430), 0xFFFFFF, stars(x, y, t, 20, 0.25F, 71));
			for (int i = 0; i < 3; i++) {
				float line = 0.55F + i * 0.18F + 0.12F * sin(TAU * (x * 0.8F + (i == 1 ? -t : t) + i * 0.35F));
				float up = line - y;
				float glow = up > 0 ? (float) Math.exp(-up * 3.6F) : (float) Math.exp(up * 30);
				c = add(c, i == 1 ? 0x8F5BFF : 0x33F2A1, glow * (0.35F + 0.35F * noise(x * 16 + i * 9, 0, 81, 0)));
			}
			return c;
		});
		Capes.add(g, "butterflies", "Butterfly Meadow", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int c = ramp(y / 1.6F, 0xBCE7FF, 0xE6F7D9, 0x8CCB6B, 0x4E9A4B);
			for (int i = 0; i < 7; i++) {
				float px = 0.15F + 0.7F * hash(i, 1, 5) + 0.06F * sin(TAU * (t + i * 0.2F));
				float py = 0.15F + i * 0.2F + 0.03F * sin(TAU * (2 * t + i * 0.3F));
				float flap = 0.35F + 0.65F * Math.abs(sin(TAU * (3 * t + i * 0.13F)));
				float dx = Math.abs(x - px) / flap;
				if (Math.hypot(dx - 0.05F, y - py + 0.02F) < 0.045F || Math.hypot(dx - 0.035F, y - py - 0.03F) < 0.03F) c = hue(i / 7.0F, 0.6F, 1);
				if (Math.abs(x - px) < 0.01F && Math.abs(y - py) < 0.05F) c = 0x3A2B2B;
			}
			return c;
		});

		g = "Neon and tech";
		Capes.add(g, "code_rain", "Code Rain", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			int col = (int) (x * 12);
			int row = (int) (y * 12);
			float head = wrap(row / 19.0F - t * (1 + col % 2) - hash(col, 0, 4));
			int gx = (int) (wrap(x * 12) * 4);
			int gy = (int) (wrap(y * 12) * 4);
			boolean on = gx < 3 && gy < 3 && hash(gx + col * 5, gy + row * 7, 11) > 0.42F;
			return !on ? 0x020A04 : head > 0.95F ? 0xD8FFE0 : mix(0x04180A, 0x29F06B, (head - 0.35F) * 1.6F);
		});
		Capes.add(g, "synthwave", "Synthwave", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			if (y < 0.95F) {
				int c = add(ramp(y / 0.95F, 0x12062E, 0x3D0F5E, 0xB0247E), 0xFFFFFF, stars(x, y, t, 20, 0.2F, 25) * (y < 0.5F ? 1 : 0));
				float sun = disc(x, y, 0.5F, 0.7F, 0.26F);
				boolean cut = y > 0.66F && wrap((y - 0.66F) * 16) < 0.35F;
				return cut ? c : mix(c, ramp((y - 0.44F) / 0.5F, 0xFFE66B, 0xFF7A5C, 0xFF2E93), sun);
			}
			float depth = 0.12F / (y - 0.93F);
			float line = Math.min(Math.abs(wrap(depth * 2 + t) - 0.5F) / (depth * 1.1F + 0.35F), Math.abs(wrap((x - 0.5F) * depth * 6 + 0.5F) - 0.5F) / (depth + 0.3F));
			return add(0x16052F, 0x32E6FF, clamp(1 - line * 5));
		});
		Capes.add(g, "circuit", "Circuit", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			int col = (int) (x * 10);
			float mx = Math.abs(wrap(x * 10) - 0.5F);
			int row = (int) (y * 10);
			boolean wire = mx < 0.12F && hash(col, row / 4, 6) > 0.3F;
			boolean bridge = Math.abs(wrap(y * 10) - 0.5F) < 0.12F && hash(col, row, 7) > 0.72F;
			boolean pad = Math.hypot(wrap(x * 10) - 0.5F, wrap(y * 10) - 0.5F) < 0.33F && hash(col, row, 8) > 0.86F;
			if (!wire && !bridge && !pad) return 0x06161A;
			float pulse = wrap(y / 1.6F - t - hash(col, 1, 9));
			return mix(0x0D4F4A, 0x5CFFE0, pad ? 0.8F : (float) Math.pow(pulse, 5));
		});
		Capes.add(g, "glitch", "Glitch", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			int f = Math.round(t * FRAMES);
			int band = (int) (y * 14);
			float shift = hash(band, f / 2, 3) > 0.75F ? (hash(band, f, 4) - 0.5F) * 0.35F : 0;
			int c = 0x0C0C14;
			for (int i = 0; i < 3; i++) {
				float sx = x + shift + (i - 1) * 0.03F;
				boolean shape = Math.abs(sx - 0.5F) + Math.abs(y - 0.8F) * 0.7F < 0.33F && Math.abs(sx - 0.5F) + Math.abs(y - 0.8F) * 0.7F > 0.2F;
				if (shape) c = add(c, new int[]{0xFF1F5A, 0x20FF9C, 0x2B6BFF}[i], 1);
			}
			return (int) (y * 80) % 3 == 0 ? shade(c, 0.7F) : c;
		});
		Capes.add(g, "hologram", "Hologram", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			float v = wrap(x * 0.8F + y * 0.6F + 0.15F * sin(y * 7) + t);
			return shade(hue(v, 0.38F, 1), wrap(x * 6 - y * 6) < 0.06F ? 1.6F : 1);
		});
		Capes.add(g, "equalizer", "Equalizer", GLOWING, FRAMES, 0, (x, y, t, a, b) -> {
			int bar = (int) (x * 8);
			float level = 0.5F + 0.35F * sin(TAU * (t * (1 + bar % 3) + hash(bar, 0, 2))) + 0.15F * sin(TAU * (t * 4 + hash(bar, 1, 2)));
			float up = 1 - y / 1.6F;
			boolean gap = wrap(x * 8) < 0.18F || wrap(y * 15) < 0.25F;
			return gap || up > level ? 0x0B0B16 : ramp(up, 0x2BE8FF, 0x7A5CFF, 0xFF3D9A);
		});
		Capes.add(g, "blocks", "Falling Blocks", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int col = (int) (x * 8);
			int row = (int) (y * 8);
			float ex = Math.min(wrap(x * 8), wrap(y * 8));
			float ey = Math.max(wrap(x * 8), wrap(y * 8));
			int stack = 13 - 2 - (int) (hash(col, 0, 14) * 4);
			int fall = (int) (t * 13);
			boolean piece = (row == fall && col >= 2 && col <= 4 || row == fall - 1 && col == 3) && fall < 9;
			if (row < stack && !piece) return ex < 0.1F ? 0x1B1E35 : 0x12142A;
			int c = piece ? 0xB55CFF : new int[]{0xFFC93C, 0x3DD6FF, 0xFF5C5C, 0x57E36B, 0xFF9A3D}[(int) (hash(col / 2, row, 15) * 5)];
			return ex < 0.16F ? shade(c, 1.45F) : ey > 0.85F ? shade(c, 0.6F) : c;
		});

		g = "Patterns";
		Capes.add(g, "rainbow", "Moving Rainbow", PAINTED, FRAMES, 0, (x, y, t, a, b) -> hue(y / 1.6F + x * 0.2F - t, 0.62F, 1));
		Capes.add(g, "hearts", "Hearts", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			float yy = y + t * 0.5F;
			int row = (int) Math.floor(yy * 4);
			float hx = (wrap(x * 4 + (row & 1) * 0.5F) - 0.5F) * 3.4F;
			float hy = (0.5F - wrap(yy * 4)) * 3.4F;
			return heart(hx, hy) ? (row & 1) == 0 ? 0xFF4F81 : 0xFFFFFF : mix(0xFFC2D6, 0xFF9DBD, y / 1.6F);
		});
		Capes.add(g, "dragon", "Dragon Scales", PAINTED, 1, 0, (x, y, t, a, b) -> {
			float s = scales(x, y, 0.13F);
			return ramp(s, 0x1C0B2E, 0x5B2A9A, 0xA46BEB, 0xE0C2FF);
		});
		Capes.add(g, "emerald_scales", "Serpent Scales", PAINTED, 1, 0, (x, y, t, a, b) -> ramp(scales(x, y, 0.11F), 0x04200F, 0x157A3D, 0x4FD67A, 0xD8FFD9));
		Capes.add(g, "gold", "Royal Gold", PAINTED, 1, 0, (x, y, t, a, b) -> {
			boolean edge = x < 0.09F || x > 0.91F || y < 0.09F || y > 1.51F;
			if (edge) return ramp(0.5F + 0.5F * sin((x + y) * 16), 0xB9801C, 0xFFE07A);
			float dx = Math.abs(wrap(x * 3) - 0.5F);
			float dy = Math.abs(wrap(y * 3) - 0.5F);
			return dx + dy < 0.2F ? 0xF5C84B : dx + dy < 0.26F ? 0x8C5A12 : mix(0x7A1230, 0x4A0A20, y / 1.6F);
		});
		Capes.add(g, "marble", "Marble", PAINTED, 1, 0, (x, y, t, a, b) -> {
			float v = Math.abs(sin((x * 1.4F + y + fog(x * 3, y * 3, 61) * 2.4F) * 5));
			return v < 0.07F ? 0xC9A227 : ramp(v * 1.4F, 0x9A9AA6, 0xE4E4EA, 0xFAFAFC);
		});
		Capes.add(g, "honeycomb", "Honeycomb", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			float sx = x * 5;
			float sy = y * 5 / 0.866F;
			int row = Math.round(sy);
			float best = 9;
			float second = 9;
			int id = 0;
			for (int r = row - 1; r <= row + 1; r++) {
				float off = (r & 1) * 0.5F;
				for (int c = Math.round(sx - off) - 1; c <= Math.round(sx - off) + 1; c++) {
					float d = (float) Math.hypot(sx - c - off, (sy - r) * 0.866F);
					if (d < best) {
						second = best;
						best = d;
						id = c * 57 + r;
					} else if (d < second) {
						second = d;
					}
				}
			}
			return second - best < 0.12F ? 0x7A4306 : shade(0xFFB520, 0.88F + 0.3F * (0.5F + 0.5F * sin(TAU * (t + hash(id, 0, 3)))));
		});
		Capes.add(g, "camo", "Camo", PAINTED, 1, 0, (x, y, t, a, b) -> {
			float v = noise(x * 6, y * 6, 91, 0) + 0.35F * noise(x * 13, y * 13, 92, 0);
			return v < 0.45F ? 0x2F3B22 : v < 0.65F ? 0x55683A : v < 0.9F ? 0x7E8B56 : 0x3D2F1F;
		});
		Capes.add(g, "tartan", "Tartan", PAINTED, 1, 0, (x, y, t, a, b) -> {
			float u = wrap(x * 2.5F);
			float v = wrap(y * 2.5F);
			int c = add(0x3A0A12, 0xB01E33, (u < 0.45F ? 0.45F : 0) + (v < 0.45F ? 0.45F : 0));
			if (Math.abs(u - 0.72F) < 0.03F || Math.abs(v - 0.72F) < 0.03F) c = 0xF2D27A;
			return Math.abs(u - 0.22F) < 0.03F || Math.abs(v - 0.22F) < 0.03F ? 0x14090D : c;
		});
		Capes.add(g, "checker", "Moving Checkers", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int k = (int) Math.floor(x * 5 + t * 2) + (int) Math.floor(y * 5 + t * 2);
			return (k & 1) == 0 ? 0x16161C : 0xF1F1F5;
		});

		g = "Mochi";
		Capes.add(g, "mochi", "Mochi", PAINTED, FRAMES, 0, (x, y, t, a, b) -> mochi(x, y, 0xFFF6F0, 0xFF9DB8, 0xFFB9CF, 0xFFD3E1, t));
		Capes.add(g, "matcha", "Matcha Mochi", PAINTED, FRAMES, 0, (x, y, t, a, b) -> mochi(x, y, 0xBFE08F, 0xF59AA8, 0x5E8F4E, 0x79AB66, t));
		Capes.add(g, "blueberry", "Blueberry Mochi", PAINTED, FRAMES, 0, (x, y, t, a, b) -> mochi(x, y, 0xB9C2FF, 0xFF9DDA, 0x454C9C, 0x5D65BD, t));
		Capes.add(g, "sky", "Sky Mochi", PAINTED, FRAMES, 0, (x, y, t, a, b) -> {
			int c = ramp(y / 1.6F, 0x7CC7FF, 0xC9ECFF);
			c = mix(c, 0xFFFFFF, step(0.55F, 0.68F, drift(x * 3, y * 5, 1.4F, 0, t, 201)));
			int m = mochi(x, y, 0xFFFFFF, 0xFFA9C6, -1, -1, t);
			return m == -1 ? c : m;
		});

		g = "Your colors";
		Capes.add(g, "plain", "Plain", PAINTED, 1, 1, (x, y, t, a, b) -> shade(a, 1.06F - 0.12F * y / 1.6F));
		Capes.add(g, "fade", "Fade", PAINTED, 1, 2, (x, y, t, a, b) -> mix(a, b, y / 1.6F));
		Capes.add(g, "flow", "Moving Fade", PAINTED, FRAMES, 2, (x, y, t, a, b) -> mix(a, b, 0.5F + 0.5F * sin(TAU * (y / 1.6F + x * 0.25F - t))));
		Capes.add(g, "stripes", "Stripes", PAINTED, 1, 2, (x, y, t, a, b) -> wrap(x * 2.5F + 0.25F) < 0.5F ? a : b);
		Capes.add(g, "slash", "Slash", PAINTED, 1, 2, (x, y, t, a, b) -> {
			float d = y - 0.3F - x * 0.9F;
			return d < 0 ? a : d < 0.05F ? 0xFFFFFF : b;
		});
		Capes.add(g, "trim", "Trimmed", PAINTED, 1, 2, (x, y, t, a, b) -> x < 0.1F || x > 0.9F || y < 0.1F || y > 1.5F ? b : x < 0.12F || x > 0.88F || y < 0.12F || y > 1.48F ? shade(a, 0.6F) : a);
		Capes.add(g, "emblem", "Star Emblem", PAINTED, 1, 2, (x, y, t, a, b) -> {
			float dx = x - 0.5F;
			float dy = y - 0.7F;
			float r = (float) Math.hypot(dx, dy);
			float k = Math.abs(wrap((float) Math.atan2(dx, -dy) / TAU * 5 + 0.5F) - 0.5F) * 2;
			return r < 0.3F - 0.17F * k ? b : r > 0.36F && r < 0.4F ? b : shade(a, 1.05F - 0.15F * y);
		});
		Capes.add(g, "smoke", "Smoke", PAINTED, FRAMES, 2, (x, y, t, a, b) -> mix(a, b, step(0.3F, 0.7F, drift(x * 4, y * 4, 0, 1.5F, t, 211))));
		Capes.add(g, "sparkle", "Sparkles", GLOWING, FRAMES, 2, (x, y, t, a, b) -> add(shade(a, 0.9F), b, Math.min(1, 1.3F * stars(x, y, t, 11, 0.7F, 221))));
	}
}
