package com.example.thesystem.mixin.client;

import com.example.thesystem.client.hud.StatsPanelState;
import com.example.thesystem.client.hud.StatsRowLayout;
import com.example.thesystem.network.ModNetworking;
import com.example.thesystem.stat.DerivedStatRegistry;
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
 * looking at open sky. While the panel is open, left-click spends a point into whichever primary
 * stat row the free cursor is currently over (no-op, but still suppressing the attack, if the
 * click doesn't land on a row).
 */
@Mixin(Minecraft.class)
public class AttackConfirmMixin {
	// Must match StatsHudOverlay's STEALTH_ID exactly — both need to agree on whether the
	// derived-stat section is present, since that affects panelHeight and therefore panelY.
	private static final String STEALTH_ID = "thesystem:stealth";

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void thesystem$startAttack(CallbackInfoReturnable<Boolean> cir) {
		if (!StatsPanelState.isOpen()) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		int screenWidth = client.getWindow().getGuiScaledWidth();
		int screenHeight = client.getWindow().getGuiScaledHeight();
		double mouseX = client.mouseHandler.xpos() * screenWidth / client.getWindow().getScreenWidth();
		double mouseY = client.mouseHandler.ypos() * screenHeight / client.getWindow().getScreenHeight();

		int primaryStatCount = PrimaryStat.values().length;
		boolean stealthLoaded = DerivedStatRegistry.all().stream().anyMatch(def -> def.id().equals(STEALTH_ID));
		int derivedCount = stealthLoaded ? 1 : 0;
		int panelHeight = StatsRowLayout.panelHeight(primaryStatCount, derivedCount);
		int panelY = StatsRowLayout.panelY(screenHeight, panelHeight);

		StatsRowLayout.primaryRowAt(mouseX, mouseY, panelY, primaryStatCount).ifPresent(index -> {
			PrimaryStat stat = PrimaryStat.values()[index];
			FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
			buf.writeUtf(stat.key());
			ClientPlayNetworking.send(ModNetworking.SPEND_POINT, buf);
		});

		cir.setReturnValue(false);
	}
}
