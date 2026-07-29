package com.example.thesystem.network;

import com.example.thesystem.TheSystem;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public final class DamagePopupNetworking {
    public static final ResourceLocation DAMAGE_POPUP = TheSystem.id("damage_popup");

    private DamagePopupNetworking() {
    }

    public static void sendDamagePopup(ServerPlayer attacker, LivingEntity target, float amount) {
        FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeVarInt(target.getId());
        buf.writeFloat(amount);
        ServerPlayNetworking.send(attacker, DAMAGE_POPUP, buf);
    }
}
