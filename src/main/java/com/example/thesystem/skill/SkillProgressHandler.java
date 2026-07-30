package com.example.thesystem.skill;

import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Server-side glue awarding skill XP for successful use, mirroring
 * {@link com.example.thesystem.level.LevelUpHandler}'s total-XP/derived-level pattern: XP is
 * stored cumulatively on {@link SkillHolder}, level is always re-derived from it via
 * {@link SkillXpCurve#levelForTotalXp}, never tracked independently.
 *
 * <p>XP gained scales with the target's level — using a skill on a tougher target grants more,
 * the W System's proficiency-through-use mechanic the user asked for.
 */
public final class SkillProgressHandler {
	/** XP granted per use, multiplied by the target's level. */
	private static final int XP_PER_TARGET_LEVEL = 15;

	private SkillProgressHandler() {
	}

	public static void awardUseXp(ServerPlayer player, ResourceLocation skillId, LivingEntity target) {
		SkillDefinition definition = SkillRegistry.get(skillId.toString());
		if (definition == null) {
			return;
		}

		StatHolder targetStats = ModComponents.STATS.get(target);
		int gain = targetStats.getLevel() * XP_PER_TARGET_LEVEL;

		SkillHolder skills = ModComponents.SKILLS.get(player);
		int newXp = skills.getXp(skillId) + gain;
		skills.setXp(skillId, newXp);
		skills.setLevel(skillId, SkillXpCurve.levelForTotalXp(newXp, definition.maxLevel()));
	}
}
