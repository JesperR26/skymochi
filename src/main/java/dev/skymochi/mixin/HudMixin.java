package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.skymochi.world.Overlays;
import dev.skymochi.zoom.ThirdPerson;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Hud.class)
public class HudMixin {
	@ModifyExpressionValue(method = "extractCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
	private boolean skymochi$crosshair(boolean firstPerson) {
		return ThirdPerson.crosshair(firstPerson);
	}

	@ModifyVariable(method = "extractTextureOverlay", at = @At("HEAD"), argsOnly = true)
	private float skymochi$picture(float alpha, GuiGraphicsExtractor g, Identifier id) {
		return Overlays.picture(id, alpha);
	}

	@ModifyArg(method = "extractPortalOverlay", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;white(F)I"))
	private float skymochi$portal(float alpha) {
		return alpha * Overlays.c().portal / 100.0F;
	}

	@WrapOperation(
		method = "extractSpyglassOverlay",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"
		)
	)
	private void skymochi$scope(GuiGraphicsExtractor g, RenderPipeline how, Identifier id, int x, int y, float u, float v, int w, int h, int tw, int th, Operation<Void> original) {
		if (Overlays.c().spyglass == 100) original.call(g, how, id, x, y, u, v, w, h, tw, th);
		else g.blit(how, id, x, y, u, v, w, h, tw, th, Overlays.fade(-1, Overlays.c().spyglass));
	}

	@ModifyExpressionValue(method = "extractSpyglassOverlay", at = @At(value = "CONSTANT", args = "intValue=-16777216"))
	private int skymochi$aroundScope(int black) {
		return Overlays.fade(black, Overlays.c().spyglass);
	}
}
