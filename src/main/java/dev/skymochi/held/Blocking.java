package dev.skymochi.held;

import dev.skymochi.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Holding a sword up while you hold right click, like in 1.8. The server hears nothing of it. */
public final class Blocking {
	private Blocking() {
	}

	/** Whether you block with this item in your main hand right now. */
	public static boolean now(LivingEntity entity) {
		Minecraft mc = Minecraft.getInstance();
		if (entity == null || entity != mc.player || !mc.options.keyUse.isDown() || mc.gui.screen() != null || entity.isUsingItem()) return false;
		return blocks(entity.getMainHandItem());
	}

	static boolean blocks(ItemStack stack) {
		Config.Held c = Config.get().held;
		if (!c.on || stack.isEmpty()) return false;
		Config.ItemLook look = ItemKinds.look(stack);
		if (look != null && look.block != Config.ItemLook.BLOCK_LIKE_THE_REST) return look.block == Config.ItemLook.BLOCK_ALWAYS;
		return c.block && ItemKinds.of(stack).kind().equals("SWORD");
	}
}
