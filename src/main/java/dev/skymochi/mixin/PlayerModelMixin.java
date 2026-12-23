package dev.skymochi.mixin;

import dev.skymochi.cosmetics.Cosmetics;
import dev.skymochi.cosmetics.Outfit;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
public class PlayerModelMixin {
	/** Armor uses the same model class, so helmets grow along with the head. */
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void skymochi$headSize(AvatarRenderState state, CallbackInfo ci) {
		Outfit o = Cosmetics.body(state);
		if (o == null || o.head == 100) return;
		ModelPart head = ((PlayerModel) (Object) this).head;
		head.xScale = head.yScale = head.zScale = o.head / 100.0F;
	}
}
