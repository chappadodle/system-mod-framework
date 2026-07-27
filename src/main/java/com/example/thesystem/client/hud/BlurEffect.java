package com.example.thesystem.client.hud;

import com.example.thesystem.mixin.client.GameRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;

/**
 * Drives the stats panel's blurred background using vanilla's own already-shipped
 * {@code shaders/post/blur.json} PostChain (the same two-pass separable gaussian blur used for
 * e.g. the Creeper/Spider/Enderman spectator-camera effects) via {@link GameRendererAccessor},
 * rather than bundling untested custom GLSL. Milestone 8's flat {@code GuiGraphics.fill} panel
 * background is unchanged underneath — this only adds the blurred backdrop behind it.
 *
 * <p><b>Known limitation:</b> {@code GameRenderer} has exactly one global post-effect slot,
 * the same one vanilla uses for spectator camera effects (e.g. the green tint from spectating a
 * Creeper). Opening the panel while such an effect is already active will replace it, and closing
 * the panel clears the slot outright rather than restoring whatever was there before. Acceptable
 * for this proof-of-concept pass; a future revision could snapshot/restore the prior effect if
 * this turns out to matter in practice.
 */
public final class BlurEffect {
	private static final ResourceLocation BLUR_EFFECT = new ResourceLocation("shaders/post/blur.json");

	private static boolean active = false;

	private BlurEffect() {
	}

	/** Call once per client tick; only touches the post-effect slot when open-state changes. */
	public static void update() {
		boolean shouldBeActive = StatsPanelState.isOpen();
		if (shouldBeActive == active) {
			return;
		}
		active = shouldBeActive;

		GameRenderer gameRenderer = Minecraft.getInstance().gameRenderer;
		GameRendererAccessor accessor = (GameRendererAccessor) gameRenderer;

		if (shouldBeActive) {
			accessor.thesystem$loadEffect(BLUR_EFFECT);
		} else {
			PostChain current = accessor.thesystem$getPostEffect();
			if (current != null) {
				current.close();
			}
			accessor.thesystem$setPostEffect(null);
		}
	}
}
