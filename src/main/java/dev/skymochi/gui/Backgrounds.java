package dev.skymochi.gui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.skymochi.Skymochi;
import dev.skymochi.config.Config;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

/** Custom menu background pictures, kept in config/skymochi/backgrounds. */
public final class Backgrounds {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("skymochi", "menu_background");
	private static String loaded = "";
	private static boolean ok;
	private static volatile boolean choosing;
	private static int w;
	private static int h;

	private Backgrounds() {
	}

	public static Path dir() {
		return Config.dir().resolve("backgrounds");
	}

	private static boolean isImage(Path p) {
		String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
		return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg");
	}

	public static List<String> list() {
		List<String> out = new ArrayList<>();
		if (Files.isDirectory(dir())) {
			try (Stream<Path> s = Files.list(dir())) {
				s.filter(Backgrounds::isImage).map(p -> p.getFileName().toString()).sorted().forEach(out::add);
			} catch (IOException e) {
				Skymochi.LOGGER.warn("Could not list backgrounds", e);
			}
		}
		return out;
	}

	/** Copies a dropped picture into the folder and returns its name, or null when it is not a picture. */
	public static String add(Path file) {
		if (!isImage(file) || !Files.isRegularFile(file)) return null;
		try {
			Files.createDirectories(dir());
			Path target = dir().resolve(file.getFileName().toString());
			if (!file.toAbsolutePath().equals(target.toAbsolutePath())) Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
			loaded = "";
			return target.getFileName().toString();
		} catch (IOException e) {
			Skymochi.LOGGER.warn("Could not add background {}", file, e);
			return null;
		}
	}

	/** Adds a picture and shows it right away. */
	public static boolean use(Path file) {
		String name = add(file);
		if (name == null) return false;
		Theme.look().image = name;
		Theme.look().background = 2;
		return true;
	}

	/** Opens the file window of the system. It blocks until it is closed, so only macOS, which insists on it, gets it on the game thread. */
	public static void choose(MainScreen screen) {
		if (choosing) return;
		choosing = true;
		Runnable ask = () -> {
			String picked = null;
			try (MemoryStack stack = MemoryStack.stackPush()) {
				PointerBuffer types = stack.mallocPointer(3);
				for (String t : List.of("*.png", "*.jpg", "*.jpeg")) types.put(stack.UTF8(t));
				types.flip();
				picked = TinyFileDialogs.tinyfd_openFileDialog("Choose a background picture", null, types, "Pictures", false);
			} catch (RuntimeException | LinkageError e) {
				Skymochi.LOGGER.warn("Could not open the file window", e);
			}
			String file = picked;
			Minecraft.getInstance().execute(() -> {
				choosing = false;
				if (file != null && use(Path.of(file))) screen.refresh();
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

	private static NativeImage read(Path p) throws IOException {
		if (p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
			try (InputStream in = Files.newInputStream(p)) {
				return NativeImage.read(in);
			}
		}
		BufferedImage img = ImageIO.read(p.toFile());
		if (img == null) throw new IOException("Not a readable picture");
		NativeImage out = new NativeImage(img.getWidth(), img.getHeight(), false);
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) out.setPixel(x, y, img.getRGB(x, y));
		}
		return out;
	}

	private static void ensure(String name) {
		if (name.equals(loaded)) return;
		loaded = name;
		ok = false;
		Path p = dir().resolve(name);
		if (name.isEmpty() || !Files.exists(p)) return;
		try {
			NativeImage img = read(p);
			w = img.getWidth();
			h = img.getHeight();
			Minecraft.getInstance().getTextureManager().register(TEXTURE, new DynamicTexture(() -> "SkyMochi background", img));
			ok = true;
		} catch (Exception e) {
			Skymochi.LOGGER.warn("Could not load background {}", name, e);
		}
	}

	/** Fills the rectangle with the picture, cropping instead of stretching. Returns false when there is no picture. */
	public static boolean draw(GuiGraphicsExtractor g, String name, int x, int y, int width, int height, int alpha) {
		ensure(name);
		if (!ok) return false;
		float scale = Math.max((float) width / w, (float) height / h);
		int srcW = Math.max(1, Math.round(width / scale));
		int srcH = Math.max(1, Math.round(height / scale));
		g.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, (w - srcW) / 2.0F, (h - srcH) / 2.0F, width, height, srcW, srcH, w, h, Theme.withAlpha(-1, alpha));
		return true;
	}
}
