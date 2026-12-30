package dev.skymochi.mixin;

import dev.skymochi.zoom.ThirdPerson;
import dev.skymochi.zoom.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public class CameraMixin {
	@Inject(method = "calculateFov", at = @At("RETURN"), cancellable = true)
	private void skymochi$zoom(float partialTicks, CallbackInfoReturnable<Float> cir) {
		float fov = cir.getReturnValue();
		float zoomed = Zoom.apply(fov);
		if (zoomed != fov) cir.setReturnValue(zoomed);
	}

	/** Walls still stop the camera. */
	@ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
	private float skymochi$distance(float blocks) {
		return ThirdPerson.distance(blocks);
	}
}
