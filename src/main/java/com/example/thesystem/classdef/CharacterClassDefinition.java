package com.example.thesystem.classdef;

import com.example.thesystem.stat.PrimaryStat;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;

import java.util.Map;

/**
 * A class/species: biases (not locks) starting stats via {@link StatRange} per primary attribute,
 * and picks a spawn biome tag. Names/flavor here are placeholders proving the bias/roll system,
 * not final content.
 */
public record CharacterClassDefinition(
		String id,
		String name,
		String description,
		Map<PrimaryStat, StatRange> primaryStats,
		TagKey<Biome> spawnBiomeTag
) {
}
