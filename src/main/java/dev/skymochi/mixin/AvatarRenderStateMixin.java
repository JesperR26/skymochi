package dev.skymochi.mixin;

import dev.skymochi.cosmetics.Cosmetics;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public class AvatarRenderStateMixin implements Cosmetics.Wearer {
	@Unique
	private Cosmetics.Worn skymochi$worn;

	@Override
	public Cosmetics.Worn skymochi$worn() {
		return skymochi$worn;
	}

	@Override
	public void skymochi$wear(Cosmetics.Worn worn) {
		skymochi$worn = worn;
	}
}
