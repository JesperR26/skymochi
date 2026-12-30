package dev.skymochi.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.skymochi.config.Config;
import dev.skymochi.held.HeldItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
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

	@Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", shift = At.Shift.AFTER))
	private void skymochi$place(AbstractClientPlayer player, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack stack, float height,
		PoseStack pose, SubmitNodeCollector out, int light, CallbackInfo ci) {
		HeldItems.place(pose, stack, hand);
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
		HeldItems.turn(pose, hand);
	}

	/** Without the switch animation the new item is simply there. */
	@Inject(method = "tick", at = @At("TAIL"))
	private void skymochi$noSwitch(CallbackInfo ci) {
		if (!Config.get().held.noSwitch || minecraft.player == null) return;
		mainHandItem = minecraft.player.getMainHandItem();
		offHandItem = minecraft.player.getOffhandItem();
		mainHandHeight = oMainHandHeight = offHandHeight = oOffHandHeight = 1;
	}

	@Inject(method = "itemUsed", at = @At("HEAD"), cancellable = true)
	private void skymochi$noDip(InteractionHand hand, CallbackInfo ci) {
		if (Config.get().held.noSwitch) ci.cancel();
	}
}
