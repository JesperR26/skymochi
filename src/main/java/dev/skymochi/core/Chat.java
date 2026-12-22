package dev.skymochi.core;

import dev.skymochi.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** Messages only this player sees. */
public final class Chat {
	private Chat() {
	}

	public static void say(String text) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		mc.gui.hud.getChat().addClientSystemMessage(Component.literal("[" + Config.get().look.prefix + "] ")
			.withStyle(Style.EMPTY.withColor(Config.get().look.accent & 0xFFFFFF)).append(Component.literal(text).withStyle(Style.EMPTY.withColor(0xD0D0D8))));
	}
}
