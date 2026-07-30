package com.example.thesystem.skill;

import com.example.thesystem.TheSystem;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads {@code data/<namespace>/skills/*.json} into live {@link SkillDefinition}s — same
 * cross-namespace scanning convention as {@link com.example.thesystem.stat.DerivedStatRegistry}.
 * Core ships this registry empty; addon mods (like {@code addon-example}) supply the actual
 * skill content. What a skill *does* is registered separately in Java via
 * {@link SkillBehaviorRegistry}, since behavior isn't expressible as data.
 */
public final class SkillRegistry extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {
	private static final Map<String, SkillDefinition> DEFINITIONS = new ConcurrentHashMap<>();

	public SkillRegistry() {
		super(new Gson(), "skills");
	}

	public static void register() {
		ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new SkillRegistry());
	}

	public static Collection<SkillDefinition> all() {
		return DEFINITIONS.values();
	}

	public static SkillDefinition get(String id) {
		return DEFINITIONS.get(id);
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager resourceManager, ProfilerFiller profiler) {
		Map<String, SkillDefinition> loaded = new ConcurrentHashMap<>();
		for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
			String id = entry.getKey().toString();
			try {
				loaded.put(id, parse(id, entry.getValue().getAsJsonObject()));
			} catch (RuntimeException e) {
				TheSystem.LOGGER.error("Skipping invalid skill '{}': {}", entry.getKey(), e.getMessage());
			}
		}
		DEFINITIONS.clear();
		DEFINITIONS.putAll(loaded);
		TheSystem.LOGGER.info("Loaded {} skill definitions", DEFINITIONS.size());
	}

	static SkillDefinition parse(String id, JsonObject json) {
		String name = json.get("name").getAsString();
		String description = json.has("description") ? json.get("description").getAsString() : "No description available.";
		int maxLevel = json.get("max_level").getAsInt();
		if (maxLevel < 1) {
			throw new IllegalArgumentException("max_level must be >= 1, got " + maxLevel);
		}
		return new SkillDefinition(id, name, description, maxLevel);
	}

	@Override
	public ResourceLocation getFabricId() {
		return TheSystem.id("skills");
	}
}
