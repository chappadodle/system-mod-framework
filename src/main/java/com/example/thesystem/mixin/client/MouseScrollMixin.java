package com.example.thesystem.mixin.client;

import com.example.thesystem.client.hud.StatsPanelState;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric API exposes no public scroll event, so this is the only way to both capture scroll-nav
 * for the stats panel and suppress vanilla hotbar-scroll/zoom while it's open. Deliberately never
 * touches cursor grab/release — see {@link StatsPanelState} and the design spec for why that
 * matters (movement/camera must stay live).
 */
@Mixin(MouseHandler.class)
public class MouseScrollMixin {
	@Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
	private void thesystem$onScroll(long window, double xOffset, double yOffset, CallbackInfo ci) {
		if (StatsPanelState.isOpen()) {
			StatsPanelState.moveSelection(yOffset > 0 ? -1 : 1);
			ci.cancel();
		}
	}
}
