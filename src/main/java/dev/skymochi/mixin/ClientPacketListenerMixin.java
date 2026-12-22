package dev.skymochi.mixin;

import dev.skymochi.config.Config;
import dev.skymochi.swap.SwapHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
	@Inject(
		method = "handleOpenScreen",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/screens/MenuScreens;create(Lnet/minecraft/world/inventory/MenuType;Lnet/minecraft/client/Minecraft;ILnet/minecraft/network/chat/Component;)V"
		),
		cancellable = true
	)
	private void skymochi$openHidden(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
		if (SwapHandler.isActive() && Config.get().hideMenu) {
			String title = packet.getTitle().getString();
			if (SwapHandler.isLoadoutsTitle(title)) {
				Minecraft mc = Minecraft.getInstance();
				if (mc.player != null) {
					AbstractContainerMenu menu = packet.getType().create(packet.getContainerId(), mc.player.getInventory());
					mc.player.containerMenu = menu;
					SwapHandler.onHiddenMenuOpened(title, menu);
					ci.cancel();
				}
			}
		}
	}

	@Inject(method = "handleContainerContent", at = @At("TAIL"))
	private void skymochi$contentArrived(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
		SwapHandler.pump();
	}

	@Inject(method = "handleContainerSetSlot", at = @At("TAIL"))
	private void skymochi$slotArrived(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
		SwapHandler.pump();
	}
}
