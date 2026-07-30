package com.example.thesystem.client;

import com.example.thesystem.network.SkillUseNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Client-side crosshair-target raytrace + C2S send for the generic "use skill" keybind. */
public final class SkillUseTrigger {
	private SkillUseTrigger() {
	}

	public static void trigger() {
		Minecraft client = Minecraft.getInstance();
		HitResult hitResult = client.hitResult;
		if (!(hitResult instanceof EntityHitResult entityHitResult)) {
			return;
		}
		if (!(entityHitResult.getEntity() instanceof LivingEntity target)) {
			return;
		}

		FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		buf.writeVarInt(target.getId());
		ClientPlayNetworking.send(SkillUseNetworking.USE_SKILL, buf);
	}
}
