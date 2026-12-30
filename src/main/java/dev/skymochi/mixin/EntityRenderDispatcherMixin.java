package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.skymochi.world.Shape;
import dev.skymochi.world.Shapes;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Everything in the world goes through here, your character in the inventory does not. */
@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
	@ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
	private boolean skymochi$hide(boolean shown, Entity entity, Frustum frustum, double x, double y, double z) {
		return shown && !Shapes.hidden(entity);
	}

	@WrapOperation(
		method = "extractEntity",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;createRenderState(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
		)
	)
	private EntityRenderState skymochi$look(EntityRenderer<?, ?> renderer, Entity entity, float partialTicks, Operation<EntityRenderState> original) {
		Shapes.begin(entity);
		EntityRenderState state;
		try {
			state = original.call(renderer, entity, partialTicks);
		} finally {
			Shapes.end();
		}
		Shapes.dress(entity, state);
		return state;
	}

	@WrapOperation(
		method = "submit",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"
		)
	)
	private void skymochi$size(EntityRenderer<?, ?> renderer, EntityRenderState state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera, Operation<Void> original) {
		Shape shape = Shapes.shape(state);
		if (shape == null) {
			original.call(renderer, state, pose, out, camera);
			return;
		}
		pose.pushPose();
		Shapes.size(pose, shape);
		original.call(renderer, state, pose, out, camera);
		pose.popPose();
	}

	@WrapOperation(
		method = "submit",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitFlame(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lorg/joml/Quaternionf;)V"
		)
	)
	private void skymochi$fire(SubmitNodeCollector out, PoseStack pose, EntityRenderState state, Quaternionf turn, Operation<Void> original) {
		Shape shape = Shapes.shape(state);
		if (shape == null) {
			original.call(out, pose, state, turn);
			return;
		}
		pose.pushPose();
		Shapes.size(pose, shape);
		original.call(out, pose, state, turn);
		pose.popPose();
	}
}
