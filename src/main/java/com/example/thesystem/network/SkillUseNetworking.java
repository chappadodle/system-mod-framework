package com.example.thesystem.network;

import com.example.thesystem.TheSystem;
import com.example.thesystem.component.ModComponents;
import com.example.thesystem.skill.SkillBehavior;
import com.example.thesystem.skill.SkillBehaviorRegistry;
import com.example.thesystem.skill.SkillDefinition;
import com.example.thesystem.skill.SkillHolder;
import com.example.thesystem.skill.SkillProgressHandler;
import com.example.thesystem.skill.SkillRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/**
 * C2S {@code use_skill}: the generic trigger pipeline any registered skill runs through — resolve
 * the active skill, run its {@link SkillBehavior}, then award proficiency XP via
 * {@link SkillProgressHandler}. No S2C packet exists for this; a skill's own behavior (e.g. the
 * addon-example's Appraisal) is responsible for messaging the player back, typically via a plain
 * chat message.
 */
public final class SkillUseNetworking {
	public static final ResourceLocation USE_SKILL = TheSystem.id("use_skill");

	private SkillUseNetworking() {
	}

	public static void registerServerReceiver() {
		ServerPlayNetworking.registerGlobalReceiver(USE_SKILL, (server, player, handler, buf, responseSender) -> {
			int targetEntityId = buf.readVarInt();
			server.execute(() -> {
				if (!(player.level().getEntity(targetEntityId) instanceof LivingEntity target)) {
					return;
				}
				if (!target.isAlive() || target.level() != player.level()) {
					return;
				}
				double maxDistanceSq = 36.0; // 6 blocks, generous interaction-reach margin
				if (player.distanceToSqr(target) > maxDistanceSq) {
					return;
				}
				ResourceLocation skillId = resolveActiveSkill();
				if (skillId == null) {
					return;
				}
				SkillBehavior behavior = SkillBehaviorRegistry.get(skillId);
				if (behavior == null) {
					return;
				}
				SkillHolder skills = ModComponents.SKILLS.get(player);
				behavior.onUse(player, target, skills.getLevel(skillId));
				SkillProgressHandler.awardUseXp(player, skillId, target);
			});
		});
	}

	/**
	 * v1 limitation: there is no skill-selection UI. With exactly one skill expected to be
	 * registered (the addon-example's Appraisal), this resolves to it directly. Behavior with more
	 * than one registered skill is unspecified — a real selector is future scope.
	 */
	private static ResourceLocation resolveActiveSkill() {
		for (SkillDefinition definition : SkillRegistry.all()) {
			return new ResourceLocation(definition.id());
		}
		return null;
	}
}
