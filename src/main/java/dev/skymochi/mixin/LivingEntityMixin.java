package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.skymochi.held.HeldItems;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** How you swing. First person and the body of your character both follow these. */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	@Unique
	private LivingEntity skymochi$self() {
		return (LivingEntity) (Object) this;
	}

	@ModifyReturnValue(method = "getCurrentSwingDuration", at = @At("RETURN"))
	private int skymochi$swingSpeed(int ticks) {
		return HeldItems.swingTicks(skymochi$self(), ticks);
	}

	@ModifyExpressionValue(
		method = "getCurrentSwingDuration",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/effect/MobEffectUtil;hasDigSpeed(Lnet/minecraft/world/entity/LivingEntity;)Z")
	)
	private boolean skymochi$noHaste(boolean haste) {
		return haste && !HeldItems.steady(skymochi$self());
	}

	@ModifyExpressionValue(
		method = "getCurrentSwingDuration",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z")
	)
	private boolean skymochi$noFatigue(boolean fatigue) {
		return fatigue && !HeldItems.steady(skymochi$self());
	}

	@ModifyReturnValue(method = "getAttackAnim", at = @At("RETURN"))
	private float skymochi$noSwing(float attack) {
		return attack != 0 && HeldItems.still(skymochi$self()) ? 0 : attack;
	}
}
