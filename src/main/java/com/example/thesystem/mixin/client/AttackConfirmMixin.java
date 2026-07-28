package com.example.thesystem.mixin.client;

import com.example.thesystem.client.hud.StatsPanelState;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses the vanilla attack while the stats panel is open, so a click meant for a stat row
 * doesn't also swing at whatever the crosshair happens to be on.
 *
 * <p>{@code Minecraft#startAttack} is the correct target (not {@code AttackBlockCallback}/
 * {@code AttackEntityCallback}): those callbacks only fire when the crosshair targets a block or an
 * entity, not when it targets neither — exactly the case while browsing the panel looking at open
 * sky.
 *
 * <p>Suppression only. The "which row did the click land on" hit-test lives in
 * {@link MousePressMixin}, on the GLFW press event itself, because {@code startAttack} runs a tick
 * later — {@code MouseHandler#onPress} only queues a click via {@code KeyMapping.click(...)}, which
 * {@code Minecraft#handleKeybinds} drains on the next client tick — by which point the tracked
 * cursor position is no longer the position that was clicked. See {@code MousePressMixin}'s class
 * doc for the decompiled evidence.
 */
@Mixin(Minecraft.class)
public class AttackConfirmMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void thesystem$startAttack(CallbackInfoReturnable<Boolean> cir) {
		if (StatsPanelState.isOpen()) {
			cir.setReturnValue(false);
		}
	}
}
