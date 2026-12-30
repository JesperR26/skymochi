package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.skymochi.world.Shapes;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
public class EntityMixin {
	/** No dust from someone you do not see. */
	@ModifyReturnValue(method = "canSpawnSprintParticle", at = @At("RETURN"))
	private boolean skymochi$noDust(boolean dust) {
		return dust && !Shapes.hidden((Entity) (Object) this);
	}
}
