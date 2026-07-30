package com.example.thesystem.skill;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * What a skill actually does when used. Unlike {@link SkillDefinition}, this can't be expressed
 * as JSON data — it's registered directly in Java via {@link SkillBehaviorRegistry}, by core or
 * by any addon mod, from that mod's own initializer.
 */
public interface SkillBehavior {
	void onUse(ServerPlayer player, LivingEntity target, int level);
}
