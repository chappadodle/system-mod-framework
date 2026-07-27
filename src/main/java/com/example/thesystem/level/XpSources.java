package com.example.thesystem.level;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * Wires the two example XP sources (combat kills, mining) into the relevant Fabric API events.
 * Deliberately flat/simple amounts — this proves the XP -> level -> points plumbing end-to-end,
 * not real game balance (that's future content, not this framework pass). Adding a new source
 * later (e.g. an exploration-milestone hook) just means calling {@link LevelUpHandler#awardXp}
 * from wherever that new source fires; nothing else in the level system needs to change.
 */
public final class XpSources {
	private static final int XP_PER_KILL = 10;
	private static final int XP_PER_BLOCK_MINED = 2;

	private XpSources() {
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
			if (damageSource.getEntity() instanceof ServerPlayer player && entity != player) {
				LevelUpHandler.awardXp(player, XP_PER_KILL);
			}
		});

		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
			if (player instanceof ServerPlayer serverPlayer) {
				LevelUpHandler.awardXp(serverPlayer, XP_PER_BLOCK_MINED);
			}
		});
	}
}
