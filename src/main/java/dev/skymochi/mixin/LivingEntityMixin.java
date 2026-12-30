package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.skymochi.held.HeldItems;
import dev.skymochi.world.Shapes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** How you swing. First person and the body of your character both follow these. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Shadow
	public boolean swinging;
	@Shadow
	public int swingTime;
	@Shadow
	public float attackAnim;
	@Shadow
	public float oAttackAnim;

	@Shadow
	private int getCurrentSwingDuration() {
		return 0;
	}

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

	@ModifyExpressionValue(
		method = "swing(Lnet/minecraft/world/InteractionHand;Z)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getCurrentSwingDuration()I")
	)
	private int skymochi$again(int duration) {
		return HeldItems.again(skymochi$self(), duration);
	}

	@Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("RETURN"))
	private void skymochi$swung(InteractionHand hand, boolean self, CallbackInfo ci) {
		HeldItems.swung(skymochi$self());
		if (swingTime == -1 && HeldItems.startsOver(skymochi$self())) attackAnim = oAttackAnim = 0;
	}

	@Inject(method = "updateSwingTime", at = @At("HEAD"), cancellable = true)
	private void skymochi$stayDown(CallbackInfo ci) {
		if (!swinging) return;
		float at = HeldItems.waits(skymochi$self(), swingTime, getCurrentSwingDuration());
		if (at < 0) return;
		attackAnim = at;
		ci.cancel();
	}

	/** Potion bubbles of someone you do not see. */
	@Inject(
		method = "tickEffects",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"),
		cancellable = true
	)
	private void skymochi$noBubbles(CallbackInfo ci) {
		if (Shapes.hidden(skymochi$self())) ci.cancel();
	}

	@ModifyReturnValue(method = "getAttackAnim", at = @At("RETURN"))
	private float skymochi$noSwing(float attack) {
		return attack != 0 && HeldItems.still(skymochi$self()) ? 0 : attack;
	}
}
