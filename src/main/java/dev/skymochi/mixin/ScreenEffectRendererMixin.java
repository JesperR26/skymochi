package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skymochi.world.Overlays;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ScreenEffectRenderer.class)
public class ScreenEffectRendererMixin {
	/** How far the flames come up from the edge of the screen. */
	@Unique
	private static final float TOP = 0.36F;
	/** Half the height of the screen, a block away from the camera. */
	@Unique
	private static final float HALF = 0.7F;

	@ModifyArg(method = "submitWater", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;colorFromFloat(FFFF)I"), index = 0)
	private static float skymochi$water(float alpha) {
		return alpha * Overlays.c().water / 100.0F;
	}

	@Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
	private static void skymochi$fire(PoseStack pose, SubmitNodeCollector out, TextureAtlasSprite sprite, CallbackInfo ci) {
		if (Overlays.c().fire == 0 || Overlays.c().fireHeight == 0) {
			ci.cancel();
			return;
		}
		pose.pushPose();
		pose.translate(0, (Overlays.c().fireHeight - 100) / 100.0F * TOP, 0);
	}

	@Inject(method = "submitFire", at = @At("RETURN"))
	private static void skymochi$fireDone(PoseStack pose, SubmitNodeCollector out, TextureAtlasSprite sprite, CallbackInfo ci) {
		pose.popPose();
	}

	@ModifyExpressionValue(method = "buildFireQuad", at = @At(value = "CONSTANT", args = "intValue=-436207617"))
	private static int skymochi$fireColor(int color) {
		return Overlays.fade(color, Overlays.c().fire);
	}

	// ---- the item of a totem ----

	@Inject(method = "displayItemActivation", at = @At("HEAD"), cancellable = true)
	private void skymochi$noTotem(ItemStack stack, RandomSource random, CallbackInfo ci) {
		if (Overlays.noTotem()) ci.cancel();
	}

	@ModifyExpressionValue(method = {"displayItemActivation", "renderItemActivationAnimation"}, at = @At(value = "CONSTANT", args = "intValue=40"))
	private int skymochi$totemTime(int ticks) {
		return Overlays.totemTicks();
	}

	@ModifyExpressionValue(method = "renderItemActivationAnimation", at = @At(value = "CONSTANT", args = "floatValue=40.0"))
	private float skymochi$totemLength(float ticks) {
		return Overlays.totemTicks();
	}

	/** The item comes closer and goes away again, but stays at the same height on the screen. */
	@WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V"))
	private void skymochi$totemHeight(PoseStack pose, float x, float y, float z, Operation<Void> original) {
		original.call(pose, x, y - z * HALF * Overlays.c().totemHeight / 50.0F, z);
	}

	@Inject(method = "renderItemActivationAnimation", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V", shift = At.Shift.AFTER))
	private void skymochi$totemSize(PoseStack pose, float partialTicks, SubmitNodeCollector out, CallbackInfo ci) {
		float k = Overlays.c().totemSize / 100.0F;
		pose.scale(k, k, k);
	}
}
