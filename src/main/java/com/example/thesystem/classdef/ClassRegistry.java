package com.example.thesystem.classdef;

import com.example.thesystem.TheSystem;
import com.example.thesystem.stat.PrimaryStat;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.biome.Biome;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads {@code data/<namespace>/classes/*.json} into live {@link CharacterClassDefinition}s.
 * Same cross-namespace scanning convention as {@link com.example.thesystem.stat.DerivedStatRegistry}
 * — addon mods can add their own classes under their own namespace.
 */
public final class ClassRegistry extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {
	private static final Map<String, CharacterClassDefinition> DEFINITIONS = new ConcurrentHashMap<>();

	public ClassRegistry() {
		super(new Gson(), "classes");
	}

	public static void register() {
		ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new ClassRegistry());
	}

	public static Map<String, CharacterClassDefinition> all() {
		return DEFINITIONS;
	}

	public static CharacterClassDefinition get(String id) {
		return DEFINITIONS.get(id);
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager resourceManager, ProfilerFiller profiler) {
		Map<String, CharacterClassDefinition> loaded = new LinkedHashMap<>();
		for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
			String id = entry.getKey().toString();
			try {
				loaded.put(id, parse(id, entry.getValue().getAsJsonObject()));
			} catch (RuntimeException e) {
				TheSystem.LOGGER.error("Skipping invalid class '{}': {}", entry.getKey(), e.getMessage());
			}
		}
		DEFINITIONS.clear();
		DEFINITIONS.putAll(loaded);
		TheSystem.LOGGER.info("Loaded {} class definitions", DEFINITIONS.size());
	}

	private static CharacterClassDefinition parse(String id, JsonObject json) {
		String name = json.get("name").getAsString();
		String description = json.get("description").getAsString();

		Map<PrimaryStat, StatRange> primaryStats = new EnumMap<>(PrimaryStat.class);
		JsonObject primaryStatsJson = json.getAsJsonObject("primary_stats");
		for (PrimaryStat stat : PrimaryStat.values()) {
			JsonObject rangeJson = primaryStatsJson.getAsJsonObject(stat.key());
			double base = rangeJson.get("base").getAsDouble();
			double variance = rangeJson.get("variance").getAsDouble();
			primaryStats.put(stat, new StatRange(base, variance));
		}

		String biomeTagString = json.getAsJsonObject("spawn_biome").get("biome_tag").getAsString();
		ResourceLocation biomeTagId = new ResourceLocation(biomeTagString);
		TagKey<Biome> spawnBiomeTag = TagKey.create(Registries.BIOME, biomeTagId);

		return new CharacterClassDefinition(id, name, description, primaryStats, spawnBiomeTag);
	}

	@Override
	public ResourceLocation getFabricId() {
		return TheSystem.id("classes");
	}
}
