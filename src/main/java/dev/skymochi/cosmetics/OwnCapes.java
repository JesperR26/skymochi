package dev.skymochi.cosmetics;

import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import dev.skymochi.gui.Pictures;
import dev.skymochi.gui.Pictures.Picture;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;

/** Capes made from the player's own pictures, kept in config/skymochi/capes. */
public final class OwnCapes {
	/** What {@link Outfit#cape} says for such a cape. Which picture it is, is in {@link Outfit#picture}. */
	public static final String ID = "picture";
	public static final int W = 160;
	public static final int H = 256;
	static final int MAX_BYTES = 32 * 1024;
	private static final Set<Integer> CAPE_FILE_WIDTHS = Set.of(64, 128, 256, 512, 1024, 2048);

	/** How a picture is laid on the cape. */
	public static class Fit {
		/** 0 fills the cape, 1 shows the whole picture, 2 stretches it. */
		public int mode = 0;
		public int zoom = 100;
		public int x = 50;
		public int y = 50;
		public int around = 0x1B1724;
		/** Uses only the back of the cape when the picture is a cape file for Minecraft. */
		public boolean capeFile = true;

		public void clamp() {
			mode = Math.clamp(mode, 0, 2);
			zoom = Math.clamp(zoom, 50, 500);
			x = Math.clamp(x, 0, 100);
			y = Math.clamp(y, 0, 100);
			around &= 0xFFFFFF;
		}

		private String key() {
			return mode + "/" + zoom + "/" + x + "/" + y + "/" + around + "/" + capeFile;
		}
	}

	/** The picture read last, because someone who moves a slider needs the same one again and again. */
	private static String readName = "";
	private static Picture read;
	private static volatile String capeFileName = "";
	private static String preparing = "";

	private OwnCapes() {
	}

	public static Path dir() {
		return Config.dir().resolve("capes");
	}

	public static List<String> list() {
		return Pictures.in(dir());
	}

	public static Fit fit(String name) {
		return Config.get().cosmetics.pictures.computeIfAbsent(name, k -> new Fit());
	}

	/** Puts on a picture that is in the folder. */
	public static void wear(String name) {
		Config.Cosmetics c = Config.get().cosmetics;
		c.picture = name;
		c.own.cape = ID;
		preparing = "";
	}

	/** Copies a picture into the folder and puts it on. */
	public static boolean add(Path file) {
		String name = Pictures.copyInto(dir(), file);
		if (name == null) return false;
		synchronized (OwnCapes.class) {
			readName = "";
		}
		CapeArt.forget("own/" + name);
		wear(name);
		return true;
	}

	public static void remove(String name) {
		try {
			Files.deleteIfExists(dir().resolve(name));
		} catch (IOException e) {
			Skymochi.LOGGER.warn("Could not remove cape {}", name, e);
		}
		Config.Cosmetics c = Config.get().cosmetics;
		c.pictures.remove(name);
		if (!c.picture.equals(name)) return;
		c.picture = c.own.picture = "";
		if (c.own.cape.equals(ID)) c.own.cape = "";
	}

	/** Whether the picture in use turned out to be a cape file for Minecraft. */
	public static boolean isCapeFile(String name) {
		return capeFileName.equals(name);
	}

	private static synchronized Picture open(String name) throws IOException {
		if (!name.equals(readName)) {
			Picture p = Pictures.read(dir().resolve(name));
			// More detail than this never shows on a cape.
			double s = Math.max(p.w(), p.h()) / 1024.0;
			if (s > 1 && !looksLikeCape(p)) p = Pictures.cut(p, 0, 0, p.w(), p.h(), (int) (p.w() / s), (int) (p.h() / s), 0);
			read = p;
			readName = name;
		}
		if (looksLikeCape(read) && name.equals(Config.get().cosmetics.picture)) capeFileName = name;
		return read;
	}

	static boolean looksLikeCape(Picture p) {
		return CAPE_FILE_WIDTHS.contains(p.w()) && p.h() * 2 == p.w() || p.w() % 46 == 0 && p.h() * 46 == p.w() * 22;
	}

	/** Lays a picture on the cape. */
	static Picture lay(Picture p, Fit f) {
		int around = 0xFF000000 | f.around;
		if (f.capeFile && looksLikeCape(p)) {
			double s = p.w() % 64 == 0 ? p.w() / 64.0 : p.w() / 46.0;
			p = Pictures.cut(p, s, s, 10 * s, 16 * s, (int) (10 * s), (int) (16 * s), around);
		}
		double zoom = 100.0 / f.zoom;
		double w;
		double h;
		if (f.mode == 2) {
			w = p.w() * zoom;
			h = p.h() * zoom;
		} else {
			double sx = (double) p.w() / W;
			double sy = (double) p.h() / H;
			double s = (f.mode == 0 ? Math.min(sx, sy) : Math.max(sx, sy)) * zoom;
			w = W * s;
			h = H * s;
		}
		return Pictures.cut(p, (p.w() - w) * f.x / 100, (p.h() - h) * f.y / 100, w, h, W, H, around);
	}

	/** The texture of one of the player's own pictures. */
	public static CapeArt.Texture texture(String name) {
		if (name.isEmpty()) return null;
		Fit f = fit(name);
		return CapeArt.picture("own/" + name + "/" + f.key(), () -> lay(open(name), f));
	}

	/**
	 * Others need the finished cape as a small file. Its name is a fingerprint of what is in it, so nobody can swap the
	 * picture afterwards.
	 */
	static void prepare() {
		Config.Cosmetics c = Config.get().cosmetics;
		if (!c.own.cape.equals(ID) || c.picture.isEmpty()) return;
		String name = c.picture;
		Fit f = fit(name);
		String key = name + "/" + f.key();
		if (key.equals(preparing)) return;
		preparing = key;
		Pictures.later(() -> {
			try {
				byte[] data = pack(lay(open(name), f));
				String print = print(data);
				Files.createDirectories(dir());
				Files.write(upload(), data);
				net.minecraft.client.Minecraft.getInstance().execute(() -> {
					if (key.equals(preparing) && c.own.cape.equals(ID)) c.own.picture = print;
				});
			} catch (IOException | RuntimeException e) {
				Skymochi.LOGGER.warn("Could not prepare the cape {}: {}", name, e.toString());
			}
		});
	}

	/** Where the cape waits for the server. */
	static Path upload() {
		return dir().resolve("shared.bin");
	}

	static byte[] pack(Picture p) throws IOException {
		for (float q = 0.9F; ; q -= 0.15F) {
			byte[] data = Pictures.jpeg(p, q);
			if (data.length <= MAX_BYTES || q < 0.3F) return data;
		}
	}

	static String print(byte[] data) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Reads a cape of someone else. Anything that is not exactly a cape is refused. */
	static Picture unpack(byte[] data, String print) throws IOException {
		if (data.length > MAX_BYTES || !print(data).equals(print)) throw new IOException("This is not the cape that was asked for");
		Picture p = Pictures.read(data, W * H);
		if (p.w() != W || p.h() != H) throw new IOException("Wrong size");
		return p;
	}
}
