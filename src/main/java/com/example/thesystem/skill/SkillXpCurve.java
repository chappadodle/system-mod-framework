package com.example.thesystem.skill;

/**
 * Pure skill-XP curve math, mirroring {@link com.example.thesystem.level.XpCurve}'s
 * total-XP/derived-level shape but parameterized by a per-skill {@code maxLevel} (skills don't
 * share one fixed cap like the player level's 99). Escalating cost per level, same
 * {@code base * level^exponent} shape as the player curve, independently tuned since the
 * practical range here is 1-10, not 1-99.
 */
public final class SkillXpCurve {
	private static final double BASE = 20.0;
	private static final double EXPONENT = 1.4;

	private SkillXpCurve() {
	}

	/** XP cost to advance from {@code level} to {@code level + 1}. */
	public static int xpCost(int level) {
		return (int) Math.round(BASE * Math.pow(level, EXPONENT));
	}

	/** Total cumulative XP required to reach {@code level} starting from level 1 (0 XP). */
	public static int xpToReach(int level) {
		if (level <= 1) {
			return 0;
		}
		int total = 0;
		for (int l = 1; l < level; l++) {
			total += xpCost(l);
		}
		return total;
	}

	/** The level corresponding to a total accumulated XP amount, capped at {@code maxLevel}. */
	public static int levelForTotalXp(int totalXp, int maxLevel) {
		int level = 1;
		int accumulated = 0;
		while (level < maxLevel) {
			int cost = xpCost(level);
			if (accumulated + cost > totalXp) {
				break;
			}
			accumulated += cost;
			level++;
		}
		return level;
	}
}
