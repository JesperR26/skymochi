package dev.skymochi.mixin;

import dev.skymochi.config.Config;
import dev.skymochi.swap.SwapHandler;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public class GuiMixin {
	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
	private void skymochi$hideLoadoutsMenu(Screen screen, CallbackInfo ci) {
		if (SwapHandler.isActive() && Config.get().hideMenu) {
			if (screen instanceof AbstractContainerScreen<?> container && SwapHandler.isLoadoutsTitle(container.getTitle().getString())) {
				SwapHandler.onHiddenMenuOpened(container.getTitle().getString(), container.getMenu());
				ci.cancel();
			}
		}
	}
}
