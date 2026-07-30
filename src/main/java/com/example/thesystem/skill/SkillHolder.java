package com.example.thesystem.skill;

import dev.onyxstudios.cca.api.v3.component.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Per-player skill progress, attached only to {@code Player} (unlike {@code StatHolder}, there's
 * no mob use case yet, so no generic {@code LivingEntity} registration this time). Every skill in
 * {@link SkillRegistry} is implicitly available starting at level 1, 0 XP — acquiring a skill in
 * the first place is out of scope for this pass (deferred to a future Skill Points economy); this
 * only tracks a known skill growing stronger through use.
 */
public interface SkillHolder extends Component {
	int getLevel(ResourceLocation skillId);

	int getXp(ResourceLocation skillId);

	void setLevel(ResourceLocation skillId, int level);

	void setXp(ResourceLocation skillId, int xp);
}
