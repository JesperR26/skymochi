package dev.skymochi.mixin;

import dev.skymochi.cosmetics.Names;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {
	@Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
	private void skymochi$names(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
		cir.setReturnValue(Names.apply(cir.getReturnValue(), Names.Place.PLAYER_LIST));
	}
}
