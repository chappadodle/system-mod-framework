package com.example.thesystem.stat;

import com.example.thesystem.TheSystem;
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
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads {@code data/<namespace>/derived_stats/*.json} into live {@link DerivedStatDefinition}s —
 * scanned across every namespace (not just {@code thesystem}), same convention vanilla's own
 * recipe/loot-table reload listeners use, so addon mods can add new derived stats under their
 * own namespace without colliding with this mod's ids. Definition ids are the full
 * {@code namespace:path} (e.g. {@code thesystem:stealth}), never just the bare path, for exactly
 * that reason. See {@link DerivedStatFormula} for the actual evaluation.
 */
public final class DerivedStatRegistry extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {
	private static final Map<String, DerivedStatDefinition> DEFINITIONS = new ConcurrentHashMap<>();

	public DerivedStatRegistry() {
		super(new Gson(), "derived_stats");
	}

	public static void register() {
		ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new DerivedStatRegistry());
	}

	public static Collection<DerivedStatDefinition> all() {
		return DEFINITIONS.values();
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager resourceManager, ProfilerFiller profiler) {
		Map<String, DerivedStatDefinition> loaded = new ConcurrentHashMap<>();
		for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
			String id = entry.getKey().toString();
			try {
				loaded.put(id, parse(id, entry.getValue().getAsJsonObject()));
			} catch (RuntimeException e) {
				TheSystem.LOGGER.error("Skipping invalid derived stat '{}': {}", entry.getKey(), e.getMessage());
			}
		}
		DEFINITIONS.clear();
		DEFINITIONS.putAll(loaded);
		TheSystem.LOGGER.info("Loaded {} derived stat definitions", DEFINITIONS.size());
	}

	private static DerivedStatDefinition parse(String id, JsonObject json) {
		List<StatInput> inputs = new ArrayList<>();
		JsonArray inputsArray = json.getAsJsonArray("inputs");
		for (JsonElement inputElement : inputsArray) {
			JsonObject inputObject = inputElement.getAsJsonObject();
			PrimaryStat stat = PrimaryStat.byKey(inputObject.get("stat").getAsString());
			double baseWeight = inputObject.get("base_weight").getAsDouble();
			inputs.add(new StatInput(stat, baseWeight));
		}
		double scale = json.has("scale") ? json.get("scale").getAsDouble() : 1.0;
		String description = json.has("description") ? json.get("description").getAsString() : "No description available.";
		return new DerivedStatDefinition(id, inputs, scale, description);
	}

	@Override
	public ResourceLocation getFabricId() {
		return TheSystem.id("derived_stats");
	}
}
