package dev.skymochi.core;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Asks the keyboard and mouse directly, so a key can do its normal job as well. */
public final class Keys {
	private static final Map<String, InputConstants.Key> CACHE = new HashMap<>();

	private Keys() {
	}

	public static boolean isDown(Minecraft mc, String name) {
		InputConstants.Key key = CACHE.computeIfAbsent(name, n -> {
			try {
				return InputConstants.getKey(n);
			} catch (RuntimeException e) {
				return InputConstants.UNKNOWN;
			}
		});
		if (key == InputConstants.UNKNOWN || key.getValue() < 0) return false;
		long window = mc.getWindow().handle();
		return switch (key.getType()) {
			case MOUSE -> GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
			case KEYSYM -> GLFW.glfwGetKey(window, key.getValue()) == GLFW.GLFW_PRESS;
			default -> false;
		};
	}
}
