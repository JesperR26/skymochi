package dev.skymochi.mixin;

import dev.skymochi.world.Shape;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public class EntityRenderStateMixin implements Shape.Shaped {
	@Unique
	private Shape skymochi$shape;

	@Override
	public Shape skymochi$shape() {
		return skymochi$shape;
	}

	@Override
	public void skymochi$shape(Shape shape) {
		skymochi$shape = shape;
	}
}
