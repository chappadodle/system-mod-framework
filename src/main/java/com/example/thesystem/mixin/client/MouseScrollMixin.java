package com.example.thesystem.mixin.client;

import com.example.thesystem.client.hud.StatsPanelState;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric API exposes no public scroll event, so this is the only way to both capture scroll-nav
 * for the stats panel and suppress vanilla hotbar-scroll/zoom while it's open.
 *
 * <p>Purely a scroll-event interception; it has nothing to do with cursor grab state. The panel
 * does release and re-grab the OS cursor, but that lives entirely in {@link StatsPanelState} (on
 * open/close, plus a per-tick reconcile) — see
 * {@link com.example.thesystem.mixin.client.MousePressMixin} for the one place a vanilla cursor
 * grab has to be intercepted.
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
