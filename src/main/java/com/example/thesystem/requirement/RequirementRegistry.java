package com.example.thesystem.requirement;

import com.example.thesystem.TheSystem;
import com.example.thesystem.stat.PrimaryStat;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads {@code data/<namespace>/requirements/*.json}, indexed by target block id for fast lookup
 * during block-break events. v1 supports one requirement per block target (last-loaded wins on a
 * collision) — that's plenty for this pass's single example gate.
 */
public final class RequirementRegistry extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {
	private static final Map<ResourceLocation, RequirementDefinition> BY_BLOCK = new ConcurrentHashMap<>();

	public RequirementRegistry() {
		super(new Gson(), "requirements");
	}

	public static void register() {
		ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new RequirementRegistry());
	}

	public static RequirementDefinition forBlock(ResourceLocation blockId) {
		return BY_BLOCK.get(blockId);
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager resourceManager, ProfilerFiller profiler) {
		Map<ResourceLocation, RequirementDefinition> loaded = new ConcurrentHashMap<>();
		for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
			String id = entry.getKey().toString();
			try {
				RequirementDefinition definition = parse(id, entry.getValue().getAsJsonObject());
				loaded.put(definition.targetBlock(), definition);
			} catch (RuntimeException e) {
				TheSystem.LOGGER.error("Skipping invalid requirement '{}': {}", entry.getKey(), e.getMessage());
			}
		}
		BY_BLOCK.clear();
		BY_BLOCK.putAll(loaded);
		TheSystem.LOGGER.info("Loaded {} requirement definitions", BY_BLOCK.size());
	}

	static RequirementDefinition parse(String id, JsonObject json) {
		JsonObject targetJson = json.getAsJsonObject("target");
		ResourceLocation targetBlock = new ResourceLocation(targetJson.get("id").getAsString());

		List<Condition> conditions = new ArrayList<>();
		JsonArray conditionsArray = json.getAsJsonArray("conditions");
		for (JsonElement conditionElement : conditionsArray) {
			JsonObject conditionObject = conditionElement.getAsJsonObject();
			String statName = conditionObject.get("stat").getAsString();
			validateStatName(statName);
			conditions.add(new Condition(statName, conditionObject.get("min").getAsDouble()));
		}

		LuckBypass luckBypass = new LuckBypass(false, 0.0);
		if (json.has("luck_bypass")) {
			JsonObject luckBypassJson = json.getAsJsonObject("luck_bypass");
			luckBypass = new LuckBypass(
					luckBypassJson.has("enabled") && luckBypassJson.get("enabled").getAsBoolean(),
					luckBypassJson.has("luck_threshold") ? luckBypassJson.get("luck_threshold").getAsDouble() : 0.0);
		}

		return new RequirementDefinition(id, targetBlock, conditions, luckBypass);
	}

	/**
	 * A requirement's {@code stat} field must be either the special "level" key or a real
	 * {@link PrimaryStat} key — otherwise the condition would parse successfully but silently
	 * never match at runtime (the exact addon-hostile trap this validation exists to prevent).
	 */
	private static void validateStatName(String statName) {
		if (statName.equals("level")) {
			return;
		}
		PrimaryStat.byKey(statName);
	}

	@Override
	public ResourceLocation getFabricId() {
		return TheSystem.id("requirements");
	}
}
