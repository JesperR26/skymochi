package dev.skymochi.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import dev.skymochi.Skymochi;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/** Reading, scaling and choosing the player's own pictures. */
public final class Pictures {
	public static final List<String> TYPES = List.of("png", "jpg", "jpeg", "gif", "bmp");
	private static final long MAX_PIXELS = 64_000_000;
	private static ExecutorService worker;
	private static volatile boolean choosing;

	private Pictures() {
	}

	/** Pixels as ARGB, row by row. */
	public record Picture(int w, int h, int[] argb) {
		/** The color at a place, also a bit outside of the picture. */
		int at(int x, int y) {
			return argb[Math.clamp(y, 0, h - 1) * w + Math.clamp(x, 0, w - 1)];
		}

		public NativeImage toNative() {
			NativeImage out = new NativeImage(w, h, false);
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) out.setPixel(x, y, argb[y * w + x]);
			}
			return out;
		}
	}

	/** Blends its pixels when it is drawn larger than it is, which the textures of the game do not do. */
	public static final class Smooth extends DynamicTexture {
		public Smooth(String label, NativeImage image) {
			super(() -> label, image);
			sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
		}
	}

	/** Runs something slow, such as reading a picture, away from the game. */
	public static synchronized void later(Runnable work) {
		if (worker == null) {
			worker = Executors.newSingleThreadExecutor(r -> {
				Thread t = new Thread(r, "SkyMochi pictures");
				t.setDaemon(true);
				t.setPriority(Thread.MIN_PRIORITY);
				return t;
			});
		}
		worker.execute(work);
	}

	// Reading

	public static Picture read(Path file) throws IOException {
		return read(Files.readAllBytes(file), MAX_PIXELS);
	}

	/** Reads a picture that comes with the mod. */
	public static Picture bundled(String name) throws IOException {
		try (InputStream in = Pictures.class.getResourceAsStream("/assets/skymochi/pictures/" + name)) {
			if (in == null) throw new IOException("Missing picture " + name);
			return read(in.readAllBytes(), MAX_PIXELS);
		}
	}

	/** Looks at the size before reading the rest, so a tiny file cannot ask for all the memory there is. */
	public static Picture read(byte[] data, long maxPixels) throws IOException {
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
			Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
			if (!readers.hasNext()) throw new IOException("Not a picture this mod can read");
			ImageReader reader = readers.next();
			try {
				reader.setInput(in, true, true);
				int w = reader.getWidth(0);
				int h = reader.getHeight(0);
				if (w < 1 || h < 1 || (long) w * h > maxPixels) throw new IOException("Picture of " + w + "x" + h + " is too large");
				BufferedImage img = reader.read(0);
				return new Picture(img.getWidth(), img.getHeight(), img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth()));
			} catch (RuntimeException e) {
				throw new IOException("Damaged picture", e);
			} finally {
				reader.dispose();
			}
		}
	}

	public static byte[] jpeg(Picture p, float quality) throws IOException {
		BufferedImage img = new BufferedImage(p.w, p.h, BufferedImage.TYPE_INT_RGB);
		img.setRGB(0, 0, p.w, p.h, p.argb, 0, p.w);
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (ImageOutputStream to = ImageIO.createImageOutputStream(out)) {
			ImageWriteParam how = writer.getDefaultWriteParam();
			how.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
			how.setCompressionQuality(quality);
			writer.setOutput(to);
			writer.write(null, new IIOImage(img, null, null), how);
		} finally {
			writer.dispose();
		}
		return out.toByteArray();
	}

	// Scaling

	/**
	 * Cuts a rectangle out of a picture and gives it a new size. Parts outside of the picture get the {@code around} color,
	 * and see-through parts let it shine through.
	 */
	public static Picture cut(Picture p, double x, double y, double w, double h, int outW, int outH, int around) {
		int[] out = new int[outW * outH];
		double sx = w / outW;
		double sy = h / outH;
		// Small pixel art keeps its sharp pixels.
		boolean pixels = sx < 1 && p.w <= 64 && p.h <= 64;
		for (int j = 0; j < outH; j++) {
			for (int i = 0; i < outW; i++) {
				double cx = x + (i + 0.5) * sx;
				double cy = y + (j + 0.5) * sy;
				int c;
				if (cx < 0 || cy < 0 || cx >= p.w || cy >= p.h) c = around;
				else if (pixels) c = p.at((int) cx, (int) cy);
				else if (sx > 1 || sy > 1) c = average(p, cx - sx / 2, cy - sy / 2, Math.max(1, sx), Math.max(1, sy));
				else c = between(p, cx - 0.5, cy - 0.5);
				out[j * outW + i] = over(c, around);
			}
		}
		return new Picture(outW, outH, out);
	}

	private static int average(Picture p, double x, double y, double w, double h) {
		int x0 = (int) Math.floor(x);
		int y0 = (int) Math.floor(y);
		int x1 = Math.max(x0 + 1, (int) Math.round(x + w));
		int y1 = Math.max(y0 + 1, (int) Math.round(y + h));
		// A few samples per direction are plenty for very large pictures.
		int stepX = Math.max(1, (x1 - x0) / 6);
		int stepY = Math.max(1, (y1 - y0) / 6);
		long a = 0;
		long r = 0;
		long g = 0;
		long b = 0;
		int n = 0;
		for (int j = y0; j < y1; j += stepY) {
			for (int i = x0; i < x1; i += stepX) {
				int c = p.at(i, j);
				int alpha = c >>> 24;
				a += alpha;
				r += (long) (c >> 16 & 255) * alpha;
				g += (long) (c >> 8 & 255) * alpha;
				b += (long) (c & 255) * alpha;
				n++;
			}
		}
		if (a == 0) return 0;
		return (int) (a / n) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
	}

	private static int between(Picture p, double x, double y) {
		int x0 = (int) Math.floor(x);
		int y0 = (int) Math.floor(y);
		float fx = (float) (x - x0);
		float fy = (float) (y - y0);
		return Theme.lerpColor(Theme.lerpColor(p.at(x0, y0), p.at(x0 + 1, y0), fx), Theme.lerpColor(p.at(x0, y0 + 1), p.at(x0 + 1, y0 + 1), fx), fy);
	}

	private static int over(int c, int back) {
		int a = c >>> 24;
		return a == 255 ? c : Theme.lerpColor(back | 0xFF000000, c | 0xFF000000, a / 255.0F);
	}

	// Files

	public static boolean isPicture(Path p) {
		String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
		return TYPES.stream().anyMatch(t -> n.endsWith("." + t));
	}

	/** Names of the pictures in a folder. */
	public static List<String> in(Path dir) {
		List<String> out = new ArrayList<>();
		if (!Files.isDirectory(dir)) return out;
		try (Stream<Path> s = Files.list(dir)) {
			s.filter(Pictures::isPicture).map(p -> p.getFileName().toString()).sorted(String.CASE_INSENSITIVE_ORDER).forEach(out::add);
		} catch (IOException e) {
			Skymochi.LOGGER.warn("Could not list {}", dir, e);
		}
		return out;
	}

	/** Copies a picture into a folder and returns its name there, or null when it is not a picture. */
	public static String copyInto(Path dir, Path file) {
		if (!isPicture(file) || !Files.isRegularFile(file)) return null;
		try {
			Files.createDirectories(dir);
			Path target = dir.resolve(file.getFileName().toString());
			if (!file.toAbsolutePath().equals(target.toAbsolutePath())) Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
			return target.getFileName().toString();
		} catch (IOException e) {
			Skymochi.LOGGER.warn("Could not add picture {}", file, e);
			return null;
		}
	}

	/** Opens the file window of the system. It blocks until it is closed, so only macOS, which insists on it, gets it on the game thread. */
	public static void choose(String title, Consumer<Path> use) {
		if (choosing) return;
		choosing = true;
		Runnable ask = () -> {
			String picked = null;
			try (MemoryStack stack = MemoryStack.stackPush()) {
				PointerBuffer types = stack.mallocPointer(TYPES.size());
				for (String t : TYPES) types.put(stack.UTF8("*." + t));
				types.flip();
				picked = TinyFileDialogs.tinyfd_openFileDialog(title, null, types, "Pictures", false);
			} catch (RuntimeException | LinkageError e) {
				Skymochi.LOGGER.warn("Could not open the file window", e);
			}
			String file = picked;
			Minecraft.getInstance().execute(() -> {
				choosing = false;
				if (file != null) use.accept(Path.of(file));
			});
		};
		if (Util.getPlatform() == Util.OS.OSX) {
			ask.run();
		} else {
			Thread t = new Thread(ask, "SkyMochi file window");
			t.setDaemon(true);
			t.start();
		}
	}
}
