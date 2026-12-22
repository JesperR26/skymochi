package dev.skymochi.mixin;

import dev.skymochi.swap.SwapHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftMixin {
	@Inject(method = "renderFrame", at = @At("HEAD"))
	private void skymochi$frame(boolean advanceGameTime, CallbackInfo ci) {
		SwapHandler.pump();
	}
}
