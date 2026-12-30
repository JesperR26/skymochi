package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skymochi.cosmetics.Cosmetics;
import dev.skymochi.cosmetics.Outfit;
import dev.skymochi.held.Blocking;
import dev.skymochi.held.HeldItems;
import dev.skymochi.world.NameLook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void skymochi$dress(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		Cosmetics.extract(entity, state, partialTicks);
		if (entity == Minecraft.getInstance().player) state.swingAnimationType = HeldItems.style(state.swingAnimationType);
	}

	/** Your own name, which the game only shows to others. */
	@ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z", at = @At("RETURN"))
	private boolean skymochi$ownName(boolean shown, Avatar entity, double distance) {
		return shown || NameLook.showOwn(entity);
	}

	@ModifyReturnValue(
		method = "getArmPose(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
		at = @At("RETURN")
	)
	private static HumanoidModel.ArmPose skymochi$block(HumanoidModel.ArmPose own, Avatar entity, ItemStack stack, InteractionHand hand) {
		return hand == InteractionHand.MAIN_HAND && Blocking.now(entity) ? HumanoidModel.ArmPose.BLOCK : own;
	}

	@Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("TAIL"))
	private void skymochi$size(AvatarRenderState state, PoseStack poseStack, CallbackInfo ci) {
		Outfit o = Cosmetics.body(state);
		if (o == null) return;
		float height = o.height / 100.0F;
		float width = o.width / 100.0F;
		// Upside down the model hangs from its feet, so a small one has to come down to reach the ground.
		if (state.isUpsideDown) poseStack.translate(0, state.boundingBoxHeight / state.scale * (height - 1) / 0.9375F, 0);
		poseStack.scale(width, height, width);
	}
}
