package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.skymochi.config.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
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
}
