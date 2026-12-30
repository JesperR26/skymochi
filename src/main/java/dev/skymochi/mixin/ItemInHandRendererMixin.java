package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skymochi.config.Config;
import dev.skymochi.held.Blocking;
import dev.skymochi.held.HeldItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.SwingAnimationType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
	@Shadow
	@Final
	private Minecraft minecraft;
	@Shadow
	private ItemStack mainHandItem;
	@Shadow
	private ItemStack offHandItem;
	@Shadow
	private float mainHandHeight;
	@Shadow
	private float oMainHandHeight;
	@Shadow
	private float offHandHeight;
	@Shadow
	private float oOffHandHeight;

	@Inject(method = "submitHandsWithItems", at = @At("HEAD"))
	private void skymochi$view(float partialTicks, PoseStack pose, SubmitNodeCollector out, LocalPlayer player, int light, CallbackInfo ci) {
		pose.pushPose();
		HeldItems.view(pose);
	}

	@Inject(method = "submitHandsWithItems", at = @At("RETURN"))
	private void skymochi$viewDone(float partialTicks, PoseStack pose, SubmitNodeCollector out, LocalPlayer player, int light, CallbackInfo ci) {
		pose.popPose();
	}

	/** Hands lag behind a bit when you look around. */
	@ModifyExpressionValue(method = "submitHandsWithItems", at = @At(value = "CONSTANT", args = "floatValue=0.1"))
	private float skymochi$sway(float sway) {
		return sway * HeldItems.c().sway / 100.0F;
	}

	@Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
	private void skymochi$hide(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack stack, float height,
		PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
		if (HeldItems.hidden(hand)) ci.cancel();
	}

	/** How far the item is down while you switch. */
	@ModifyVariable(method = "submitArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private float skymochi$dip(float height) {
		return height * HeldItems.c().dip / 100.0F;
	}

	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
	private void skymochi$place(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack stack, float height,
		PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
		HeldItems.place(pose, player, stack, hand);
	}

	@Inject(
		method = "submitArmWithItem",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"
		)
	)
	private void skymochi$turn(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack stack, float height,
		PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
		HeldItems.turn(pose, player, stack, hand);
	}

	@WrapOperation(
		method = "submitArmWithItem",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderPlayerArm(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IFFLnet/minecraft/world/entity/HumanoidArm;)V"
		)
	)
	private void skymochi$emptyHand(ItemInHandRenderer self, PoseStack pose, SubmitNodeCollector out, int light, float height, float attack, HumanoidArm arm, Operation<Void> original) {
		if (!HeldItems.c().hideEmpty) original.call(self, pose, out, light, height, attack, arm);
	}

	// ---- swinging ----

	@ModifyExpressionValue(
		method = "submitArmWithItem",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/component/SwingAnimation;type()Lnet/minecraft/world/item/SwingAnimationType;")
	)
	private SwingAnimationType skymochi$style(SwingAnimationType own) {
		return HeldItems.style(own);
	}

	@Inject(method = "swingArm", at = @At("HEAD"), cancellable = true)
	private void skymochi$hit(float attack, PoseStack pose, int side, HumanoidArm arm, CallbackInfo ci) {
		if (HeldItems.hit(pose, attack, side)) ci.cancel();
	}

	@WrapOperation(
		method = "submitArmWithItem",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/model/effects/SpearAnimations;firstPersonAttack(FLcom/mojang/blaze3d/vertex/PoseStack;ILnet/minecraft/world/entity/HumanoidArm;)V"
		)
	)
	private void skymochi$stab(float attack, PoseStack pose, int side, HumanoidArm arm, Operation<Void> original) {
		if (!HeldItems.stab(pose, attack, side)) original.call(attack, pose, side, arm);
	}

	// ---- blocking with a sword ----

	@ModifyExpressionValue(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;isUsingItem()Z"))
	private boolean skymochi$blocks(boolean using, @Local(argsOnly = true) AbstractClientPlayer player) {
		return using || Blocking.now(player);
	}

	@ModifyExpressionValue(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;getUseItemRemainingTicks()I"))
	private int skymochi$blocksOn(int ticks, @Local(argsOnly = true) AbstractClientPlayer player) {
		return ticks <= 0 && Blocking.now(player) ? 1 : ticks;
	}

	@ModifyExpressionValue(
		method = "submitArmWithItem",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;getUsedItemHand()Lnet/minecraft/world/InteractionHand;")
	)
	private InteractionHand skymochi$blocksWith(InteractionHand hand, @Local(argsOnly = true) AbstractClientPlayer player) {
		return Blocking.now(player) ? InteractionHand.MAIN_HAND : hand;
	}

	@ModifyExpressionValue(
		method = "submitArmWithItem",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getUseAnimation()Lnet/minecraft/world/item/ItemUseAnimation;")
	)
	private ItemUseAnimation skymochi$blockPose(ItemUseAnimation own, @Local(argsOnly = true) AbstractClientPlayer player) {
		return Blocking.now(player) ? ItemUseAnimation.BLOCK : own;
	}

	/** Right before the sword is held up, so that it swings along the screen. */
	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getItem()Lnet/minecraft/world/item/Item;"))
	private void skymochi$blockSwing(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack stack, float height,
		PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
		if (attack <= 0 || !HeldItems.c().blockSwing || !Blocking.now(player)) return;
		HeldItems.blockHit(pose, attack, player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1);
	}

	// ---- going down and up ----

	/** Without the switch animation the new item is simply there. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void skymochi$noSwitch(CallbackInfo ci) {
		if (!HeldItems.c().noSwitch || minecraft.player == null) return;
		mainHandItem = minecraft.player.getMainHandItem();
		offHandItem = minecraft.player.getOffhandItem();
		mainHandHeight = oMainHandHeight = offHandHeight = oOffHandHeight = 1;
	}

	/** After a hit the item goes down until you are ready for the next one. */
	@ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getItemSwapScale(F)F"))
	private float skymochi$noHitDip(float ready) {
		return HeldItems.c().noHitDip ? 1 : ready;
	}

	@Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
	private void skymochi$noDip(InteractionHand hand, CallbackInfo ci) {
		Config.Held c = HeldItems.c();
		if (c.noSwitch || c.noHitDip) ci.cancel();
	}
}
