package com.example.thesystem.mixin.client;

import com.example.thesystem.client.hud.StatsPanelState;
import com.example.thesystem.network.ModNetworking;
import com.example.thesystem.stat.PrimaryStat;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@code Minecraft#startAttack} (not {@code AttackBlockCallback}/{@code AttackEntityCallback}) is
 * the correct target for input suppression: those callbacks only fire when the crosshair targets
 * a block or entity, not when it targets neither — exactly the case while browsing the HUD
 * looking at open sky. While the panel is open, left-click confirms (spends a point into the
 * selected stat) instead of attacking/mining.
 */
@Mixin(Minecraft.class)
public class AttackConfirmMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void thesystem$startAttack(CallbackInfoReturnable<Boolean> cir) {
		if (StatsPanelState.isOpen()) {
			PrimaryStat stat = PrimaryStat.values()[StatsPanelState.selectedRow()];
			FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
			buf.writeUtf(stat.key());
			ClientPlayNetworking.send(ModNetworking.SPEND_POINT, buf);
			cir.setReturnValue(false);
		}
	}
}
