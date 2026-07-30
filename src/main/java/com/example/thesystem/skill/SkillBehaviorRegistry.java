package com.example.thesystem.skill;

import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Java-level half of the Skills addon API: maps a skill id (matching a
 * {@link SkillDefinition#id()} from {@link SkillRegistry}) to the code that runs when it's used.
 * Call {@link #register} from any mod's own initializer — core and addon mods use the exact same
 * call.
 */
public final class SkillBehaviorRegistry {
	private static final Map<ResourceLocation, SkillBehavior> BEHAVIORS = new ConcurrentHashMap<>();

	private SkillBehaviorRegistry() {
	}

	public static void register(ResourceLocation skillId, SkillBehavior behavior) {
		BEHAVIORS.put(skillId, behavior);
	}

	public static SkillBehavior get(ResourceLocation skillId) {
		return BEHAVIORS.get(skillId);
	}
}
