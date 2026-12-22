package dev.skymochi.mixin;

import dev.skymochi.core.Items;
import dev.skymochi.dungeon.DungeonTracker;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public class MultiPlayerGameModeMixin {
	@Inject(method = "handleContainerInput", at = @At("HEAD"))
	private void skymochi$chestOpened(int containerId, int slot, int button, ContainerInput input, Player player, CallbackInfo ci) {
		if (slot < 0 || player.containerMenu.containerId != containerId || slot >= player.containerMenu.slots.size()) return;
		DungeonTracker.onClick(Items.name(player.containerMenu.getSlot(slot).getItem()));
	}
}
