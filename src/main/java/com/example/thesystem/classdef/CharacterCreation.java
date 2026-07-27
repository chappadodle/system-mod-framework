package com.example.thesystem.classdef;

import com.example.thesystem.TheSystem;
import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import com.example.thesystem.stat.PrimaryStat;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;

import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * Server-side character creation: biased random roll within a class's {@link StatRange}s, then
 * teleport to a biome tagged by the class. The roll math is a separable pure function
 * ({@link #rollStat}) precisely so it's unit-testable without touching Minecraft classes.
 */
public final class CharacterCreation {
	/** Search radius (blocks) / horizontal step / vertical step for the spawn-biome search. */
	private static final int BIOME_SEARCH_RADIUS = 6400;
	private static final int BIOME_SEARCH_H_STEP = 32;
	private static final int BIOME_SEARCH_V_STEP = 64;

	private CharacterCreation() {
	}

	/** Rolls a value uniformly within {@code base*(1-variance)} to {@code base*(1+variance)}. */
	public static double rollStat(double base, double variance, DoubleSupplier randomUnit) {
		double factor = 1.0 - variance + randomUnit.getAsDouble() * (2 * variance);
		return base * factor;
	}

	public static void apply(ServerPlayer player, CharacterClassDefinition definition) {
		StatHolder stats = ModComponents.STATS.get(player);

		for (Map.Entry<PrimaryStat, StatRange> entry : definition.primaryStats().entrySet()) {
			StatRange range = entry.getValue();
			double value = rollStat(range.base(), range.variance(), player.level().getRandom()::nextDouble);
			stats.setStat(entry.getKey(), value);
		}
		stats.setHasChosenClass(true);

		teleportToSpawnBiome(player, definition);
	}

	private static void teleportToSpawnBiome(ServerPlayer player, CharacterClassDefinition definition) {
		ServerLevel level = player.serverLevel();
		BlockPos origin = player.blockPosition();

		Pair<BlockPos, Holder<Biome>> found = level.findClosestBiome3d(
				biomeHolder -> biomeHolder.is(definition.spawnBiomeTag()),
				origin, BIOME_SEARCH_RADIUS, BIOME_SEARCH_H_STEP, BIOME_SEARCH_V_STEP);

		if (found == null) {
			TheSystem.LOGGER.warn("No biome tagged {} found near spawn for class {}; leaving player at current position",
					definition.spawnBiomeTag().location(), definition.id());
			return;
		}

		BlockPos target = found.getFirst();
		int surfaceY = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, target.getX(), target.getZ());
		player.teleportTo(level, target.getX() + 0.5, surfaceY, target.getZ() + 0.5, player.getYRot(), player.getXRot());
	}
}
