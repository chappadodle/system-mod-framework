package com.example.thesystem.mixin.client;

import com.example.thesystem.client.hud.StatsPanelGeometry;
import com.example.thesystem.client.hud.StatsPanelState;
import com.example.thesystem.client.hud.StatsRowLayout;
import com.example.thesystem.network.ModNetworking;
import com.example.thesystem.stat.PrimaryStat;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.network.FriendlyByteBuf;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Click-to-spend for the stats panel, plus the one vanilla behaviour that has to be suppressed for
 * it to work at all.
 *
 * <p><b>Why this lives in {@code onPress} and not in {@code Minecraft#startAttack}.</b> Decompiling
 * the mapped 1.20.1 jar shows {@code MouseHandler#onPress(long, int, int, int)} contains its own
 * cursor-recapture path:
 *
 * <pre>
 * if (this.minecraft.getOverlay() == null) {
 *     if (this.minecraft.screen == null) {
 *         if (!this.mouseGrabbed &amp;&amp; bl) {   // bl == (action == GLFW_PRESS)
 *             this.grabMouse();
 *         }
 *     } else { ... route to Screen#mouseClicked ... }
 * }
 * ... later: KeyMapping.set(...); KeyMapping.click(...);
 * </pre>
 *
 * and {@code grabMouse()} resets the tracked cursor position to the window centre:
 *
 * <pre>
 * this.mouseGrabbed = true;
 * this.xpos = this.minecraft.getWindow().getScreenWidth() / 2;
 * this.ypos = this.minecraft.getWindow().getScreenHeight() / 2;
 * InputConstants.grabOrReleaseMouse(..., 212995, this.xpos, this.ypos);
 * this.minecraft.setScreen(null);
 * this.minecraft.missTime = 10000;
 * this.ignoreFirstMove = true;
 * </pre>
 *
 * <p>The stats panel is deliberately never a {@code Screen} (so movement stays live) and
 * deliberately releases the cursor while open — so {@code screen == null} plus ungrabbed is exactly
 * the state a player is in when clicking inside the panel, and vanilla re-grabs on that very first
 * press. Worse, {@code startAttack} is not part of this GLFW callback at all: {@code onPress} only
 * queues a click via {@code KeyMapping.click(...)}, which {@code Minecraft#handleKeybinds} drains
 * on the next client tick (<code>while (this.options.keyAttack.consumeClick()) bl3 |=
 * this.startAttack();</code>). Hit-testing from a {@code startAttack} injection therefore read
 * {@code xpos()/ypos()} <em>after</em> {@code grabMouse()} had already overwritten them with the
 * window centre — spending the point on whichever row happens to sit at screen centre, and leaving
 * the cursor in GLFW's disabled/virtual-position mode so every later click was worse still.
 *
 * <p>Reading {@code xpos()/ypos()} at {@code onPress} HEAD is correct: the only writer of those
 * fields, besides {@code grabMouse()}/{@code releaseMouse()}, is {@code onMove} — the GLFW
 * cursor-position callback — which ends with an unconditional {@code this.xpos = d; this.ypos = e;}
 * regardless of grab state. So at HEAD they still hold the true window-space position from the last
 * cursor movement, i.e. where the player actually clicked.
 *
 * <p>{@code AttackConfirmMixin} keeps only the attack suppression; no coordinate handling remains
 * there.
 */
@Mixin(MouseHandler.class)
public class MousePressMixin {
	/**
	 * Vanilla re-grabs the cursor on any press while {@code screen == null} and ungrabbed, which is
	 * permanently true while the panel is open. Redirected to a no-op in that case.
	 *
	 * <p>A {@code @Redirect} on this one call rather than a cancelling {@code @Inject} at HEAD
	 * deliberately: cancelling {@code onPress} outright would also skip the button bookkeeping
	 * further down the method ({@code isLeftPressed}/{@code isRightPressed} and the
	 * {@code KeyMapping.set(..., false)} on release), which would leave key state stuck.
	 */
	@Redirect(
			method = "onPress",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MouseHandler;grabMouse()V"))
	private void thesystem$suppressGrabWhilePanelOpen(MouseHandler handler) {
		if (StatsPanelState.isOpen()) {
			return;
		}
		handler.grabMouse();
	}

	/**
	 * Hit-tests the press against the panel's primary-stat rows and sends {@code spend_point}.
	 * At HEAD, before any of vanilla's own state changes in this method — see the class doc for why
	 * that timing is load-bearing. Non-cancellable: vanilla's remaining {@code onPress} work still
	 * needs to run (and the resulting attack is suppressed separately by
	 * {@link AttackConfirmMixin}).
	 */
	@Inject(method = "onPress", at = @At("HEAD"))
	private void thesystem$spendPointOnPress(long window, int button, int action, int mods, CallbackInfo ci) {
		if (!StatsPanelState.isOpen() || action != GLFW.GLFW_PRESS || button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		// Mirror vanilla's own first guard in onPress: ignore events for any other window.
		if (window != client.getWindow().getWindow()) {
			return;
		}
		// A Screen or Overlay on top owns the click (and would consume it below); and if the cursor
		// is somehow still grabbed, xpos/ypos are the window centre rather than a real click point,
		// so there is nothing meaningful to hit-test against.
		if (client.screen != null || client.getOverlay() != null
				|| ((MouseHandler) (Object) this).isMouseGrabbed()) {
			return;
		}

		int screenWidth = client.getWindow().getGuiScaledWidth();
		int screenHeight = client.getWindow().getGuiScaledHeight();
		double mouseX = client.mouseHandler.xpos() * screenWidth / client.getWindow().getScreenWidth();
		double mouseY = client.mouseHandler.ypos() * screenHeight / client.getWindow().getScreenHeight();

		int primaryStatCount = PrimaryStat.values().length;
		int panelY = StatsPanelGeometry.panelY(screenHeight);

		StatsRowLayout.primaryRowAt(mouseX, mouseY, panelY, primaryStatCount).ifPresent(index -> {
			PrimaryStat stat = PrimaryStat.values()[index];
			FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
			buf.writeUtf(stat.key());
			ClientPlayNetworking.send(ModNetworking.SPEND_POINT, buf);
		});
	}
}
