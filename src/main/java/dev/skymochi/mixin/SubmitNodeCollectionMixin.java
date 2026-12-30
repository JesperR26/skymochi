package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.skymochi.world.NameLook;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.renderer.feature.phase.TranslucentFeatureRenderPhase;
import net.minecraft.client.renderer.feature.submit.TranslucentSubmit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A name is drawn twice: bright where you can see it, and dim with a background through walls. */
@Mixin(SubmitNodeCollection.class)
public class SubmitNodeCollectionMixin {
	@ModifyExpressionValue(method = "submitNameTag", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;color(FI)I"))
	private int skymochi$background(int own) {
		return NameLook.background(own);
	}

	@WrapOperation(
		method = "submitNameTag",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/feature/phase/TranslucentFeatureRenderPhase;submit(Lnet/minecraft/client/renderer/feature/submit/TranslucentSubmit;)V"
		)
	)
	private void skymochi$notThroughWalls(TranslucentFeatureRenderPhase phase, TranslucentSubmit name, Operation<Void> original) {
		if (NameLook.throughWalls()) original.call(phase, name);
	}
}
