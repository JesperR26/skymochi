package dev.skymochi.mixin;

import dev.skymochi.zoom.ThirdPerson;
import dev.skymochi.zoom.Zoom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void skymochi$moveCamera(long window, double x, double y, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (window == mc.getWindow().handle() && ThirdPerson.scroll(mc, y)) ci.cancel();
	}

	@ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), index = 0)
	private double skymochi$slowX(double x) {
		return Zoom.mouse(x);
	}

	@ModifyArg(method = "turnPlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"), index = 1)
	private double skymochi$slowY(double y) {
		return Zoom.mouse(y);
	}
}
