package com.example.thesystem.level;

import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Server-side glue between raw XP awards and the {@link StatHolder}. {@link StatHolder#getXp()}
 * stores total lifetime XP; level is derived from it via {@link XpCurve#levelForTotalXp}, not
 * tracked independently, so the two can never drift apart.
 *
 * <p>Deliberately player-only for this pass: mob XP-awarding/leveling is a documented seam for
 * the (out-of-scope) future mob-leveling sub-project — {@link com.example.thesystem.component.StatHolderImpl}
 * already attaches to every {@code LivingEntity} generically, this method just never calls into
 * it for anything but a {@code ServerPlayer}.
 */
public final class LevelUpHandler {
	/** Attribute points granted per level gained. */
	public static final int POINTS_PER_LEVEL = 3;

	private LevelUpHandler() {
	}

	public static void awardXp(LivingEntity entity, int amount) {
		if (amount <= 0 || !(entity instanceof ServerPlayer player)) {
			return;
		}

		StatHolder stats = ModComponents.STATS.get(player);
		int oldLevel = stats.getLevel();
		int newTotalXp = stats.getXp() + amount;
		int newLevel = XpCurve.levelForTotalXp(newTotalXp);

		stats.setXp(newTotalXp);
		if (newLevel != oldLevel) {
			stats.setLevel(newLevel);
			if (newLevel > oldLevel) {
				stats.setUnspentPoints(stats.getUnspentPoints() + (newLevel - oldLevel) * POINTS_PER_LEVEL);
			}
		}
	}
}
