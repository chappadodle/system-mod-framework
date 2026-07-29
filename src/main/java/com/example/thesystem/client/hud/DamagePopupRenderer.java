package com.example.thesystem.client.hud;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Draws Genshin-Impact-style floating damage numbers above a mob the local player just hit.
 * Client-side only: {@link DamagePopupManager} is only ever populated by this player's own
 * {@code damage_popup} packet receiver (see {@code TheSystemClient}), which the server only sends
 * to the attacking player (see {@code DamagePopupNetworking}) — so a bystander player never sees
 * another player's damage numbers.
 *
 * <p>Reuses the exact billboard pose sequence vanilla's own
 * {@code EntityRenderer#renderNameTag} uses (decompiled from the mapped jar): translate to the
 * target's camera-relative position, rotate to face the camera via the camera's own orientation
 * quaternion, then apply the fixed {@code -0.025F} text-to-world scale before drawing through
 * {@link Font#drawInBatch}. The base vertical offset ({@code entity.getNameTagOffsetY()}, i.e.
 * bounding-box height + 0.5) is the same one vanilla uses for name tags, confirmed by
 * decompilation rather than guessed.
 */
public final class DamagePopupRenderer {
	private static final int TEXT_COLOR_RGB = 0xFFFF55;

	private DamagePopupRenderer() {
	}

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(DamagePopupRenderer::render);
	}

	private static void render(WorldRenderContext context) {
		DamagePopupManager.removeExpired();
		List<DamagePopup> popups = DamagePopupManager.active();
		if (popups.isEmpty()) {
			return;
		}

		MultiBufferSource buffer = context.consumers();
		if (buffer == null) {
			return;
		}

		long now = System.currentTimeMillis();
		Camera camera = context.camera();
		Vec3 cameraPos = camera.getPosition();
		PoseStack poseStack = context.matrixStack();
		Font font = Minecraft.getInstance().font;
		float tickDelta = context.tickDelta();

		for (DamagePopup popup : popups) {
			Entity entity = context.world().getEntity(popup.entityId());
			if (entity == null) {
				// Target died or unloaded since the popup was spawned; skip silently.
				continue;
			}

			Vec3 renderPos = entity.getPosition(tickDelta);
			double x = renderPos.x - cameraPos.x + popup.jitterX();
			double y = renderPos.y - cameraPos.y + entity.getNameTagOffsetY() + popup.yOffset(now);
			double z = renderPos.z - cameraPos.z;

			String text = formatAmount(popup.amount());
			int alpha = Math.round(popup.alpha(now) * 255.0f);
			int color = (alpha << 24) | TEXT_COLOR_RGB;

			poseStack.pushPose();
			poseStack.translate(x, y, z);
			poseStack.mulPose(camera.rotation());
			poseStack.scale(-0.025f, -0.025f, 0.025f);
			Matrix4f matrix = poseStack.last().pose();
			font.drawInBatch(text, -font.width(text) / 2f, 0, color, false, matrix, buffer,
					Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
			poseStack.popPose();
		}
	}

	private static String formatAmount(float amount) {
		return String.format(java.util.Locale.ROOT, "%.1f", amount);
	}
}
