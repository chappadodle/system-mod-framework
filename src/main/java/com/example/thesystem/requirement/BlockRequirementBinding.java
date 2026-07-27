package com.example.thesystem.requirement;

import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import com.example.thesystem.stat.PrimaryStat;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;

/**
 * Wires {@link RequirementChecker} into block breaking. {@code PlayerBlockBreakEvents.BEFORE}
 * fires exactly once per completed break attempt (not once per tick while mining), so a fresh
 * independent luck-bypass roll here already satisfies "don't re-roll every tick" by construction
 * — no manual per-(player,pos) cache is needed on top of that.
 */
public final class BlockRequirementBinding {
	private BlockRequirementBinding() {
	}

	public static void register() {
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) -> {
			if (!(player instanceof ServerPlayer serverPlayer)) {
				return true;
			}

			ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
			RequirementDefinition definition = RequirementRegistry.forBlock(blockId);
			if (definition == null) {
				return true;
			}

			StatHolder stats = ModComponents.STATS.get(serverPlayer);
			if (RequirementChecker.check(statValues(stats), definition)) {
				return true;
			}

			LuckBypass luckBypass = definition.luckBypass();
			if (luckBypass.enabled()) {
				double chance = RequirementChecker.bypassChance(stats.getStat(PrimaryStat.LUCK), luckBypass.luckThreshold());
				return world.getRandom().nextDouble() < chance;
			}

			return false;
		});
	}

	private static Map<String, Double> statValues(StatHolder stats) {
		Map<String, Double> values = new HashMap<>();
		values.put("level", (double) stats.getLevel());
		for (PrimaryStat stat : PrimaryStat.values()) {
			values.put(stat.key(), stats.getStat(stat));
		}
		return values;
	}
}
