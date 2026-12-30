package dev.skymochi.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.skymochi.world.NameLook;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NameTagFeatureRenderer.class)
public class NameTagFeatureRendererMixin {
	@WrapOperation(
		method = "prepareText",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;")
	)
	private static Font.PreparedText skymochi$shadow(Font font, FormattedCharSequence text, float x, float y, int color, boolean shadow, boolean empty, int background,
		Operation<Font.PreparedText> original, @Local(argsOnly = true) NameTagFeatureRenderer.Submit name) {
		// The dim half of a name gets none, or it would show double.
		boolean bright = name.displayMode() == Font.DisplayMode.NORMAL;
		int back = bright ? NameLook.brightBackground(color, background) : background;
		return original.call(font, text, x, y, color, shadow || bright && NameLook.shadow(), empty, back);
	}
}
