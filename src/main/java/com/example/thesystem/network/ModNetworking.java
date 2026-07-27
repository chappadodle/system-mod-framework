package com.example.thesystem.network;

import com.example.thesystem.TheSystem;
import com.example.thesystem.classdef.CharacterClassDefinition;
import com.example.thesystem.classdef.CharacterCreation;
import com.example.thesystem.classdef.ClassRegistry;
import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import com.example.thesystem.stat.PrimaryStat;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;

/**
 * S2C {@code open_class_picker} / C2S {@code choose_class} channels — plain
 * {@link FriendlyByteBuf}-based Fabric Networking API v1 (pre-1.20.5, no codec/payload system
 * yet). Server-only logic lives here since {@code ServerPlayNetworking} is safe to reference from
 * common code (it also drives the integrated server in singleplayer); the client-side receiver
 * for {@link #OPEN_PICKER} lives in client-only code instead, since client networking classes
 * aren't present on a dedicated server's classpath.
 */
public final class ModNetworking {
	public static final ResourceLocation OPEN_PICKER = TheSystem.id("open_class_picker");
	public static final ResourceLocation CHOOSE_CLASS = TheSystem.id("choose_class");
	public static final ResourceLocation SPEND_POINT = TheSystem.id("spend_point");

	/** Flat amount added to a primary stat per spent point. */
	private static final double STAT_PER_POINT = 1.0;

	private ModNetworking() {
	}

	public static void registerServerReceivers() {
		ServerPlayNetworking.registerGlobalReceiver(CHOOSE_CLASS, (server, player, handler, buf, responseSender) -> {
			String id = buf.readUtf();
			server.execute(() -> {
				StatHolder stats = ModComponents.STATS.get(player);
				if (stats.hasChosenClass()) {
					return;
				}
				CharacterClassDefinition definition = ClassRegistry.get(id);
				if (definition == null) {
					TheSystem.LOGGER.warn("Player {} chose unknown class id '{}'", player.getGameProfile().getName(), id);
					return;
				}
				CharacterCreation.apply(player, definition);
			});
		});

		ServerPlayNetworking.registerGlobalReceiver(SPEND_POINT, (server, player, handler, buf, responseSender) -> {
			String statKey = buf.readUtf();
			server.execute(() -> {
				StatHolder stats = ModComponents.STATS.get(player);
				if (stats.getUnspentPoints() <= 0) {
					return;
				}
				PrimaryStat stat;
				try {
					stat = PrimaryStat.byKey(statKey);
				} catch (IllegalArgumentException e) {
					TheSystem.LOGGER.warn("Player {} tried to spend a point on unknown stat '{}'", player.getGameProfile().getName(), statKey);
					return;
				}
				stats.setStat(stat, stats.getStat(stat) + STAT_PER_POINT);
				stats.setUnspentPoints(stats.getUnspentPoints() - 1);
			});
		});
	}

	public static void sendOpenPicker(ServerPlayer player) {
		Map<String, CharacterClassDefinition> classes = ClassRegistry.all();

		FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		buf.writeVarInt(classes.size());
		for (CharacterClassDefinition definition : classes.values()) {
			buf.writeUtf(definition.id());
			buf.writeUtf(definition.name());
			buf.writeUtf(definition.description());
		}

		ServerPlayNetworking.send(player, OPEN_PICKER, buf);
	}
}
