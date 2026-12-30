package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skymochi.config.Config;
import dev.skymochi.held.HeldItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	/** The game's own drawing of the hand, so swings, blocking and eating look the same. An empty hand stays hidden. */
	@ModifyExpressionValue(method = "renderItemInHand", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/CameraType;isFirstPerson()Z"))
	private boolean skymochi$heldItemInThirdPerson(boolean firstPerson) {
		if (firstPerson || !Config.get().heldItemInThirdPerson) return firstPerson;
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && !mc.player.getMainHandItem().isEmpty();
	}

	/** How much your hands bob while you walk. The rest of the view keeps bobbing the way the game has it. */
	@WrapOperation(
		method = "renderItemInHand",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V"
		)
	)
	private void skymochi$handBob(GameRenderer self, CameraRenderState camera, PoseStack pose, Operation<Void> original) {
		float bob = camera.entityRenderState.bob;
		camera.entityRenderState.bob = bob * HeldItems.c().bob / 100.0F;
		original.call(self, camera, pose);
		camera.entityRenderState.bob = bob;
	}
}
