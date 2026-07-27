package com.example.thesystem.level;

/**
 * Pure XP curve math. One unified Level (1-99), not siloed per-activity skill bars — see
 * project spec. Escalating cost per level (roughly level^1.5) so early levels come fast and
 * 80-99 are a real achievement, without ever needing per-activity gating.
 */
public final class XpCurve {
	public static final int MAX_LEVEL = 99;

	private static final double BASE = 50.0;
	private static final double EXPONENT = 1.5;

	private XpCurve() {
	}

	/** XP cost to advance from {@code level} to {@code level + 1}. */
	public static long xpCost(int level) {
		return Math.round(BASE * Math.pow(level, EXPONENT));
	}

	/** Total cumulative XP required to reach {@code level} starting from level 1 (0 XP). */
	public static long xpToReach(int level) {
		if (level <= 1) {
			return 0;
		}
		long total = 0;
		for (int l = 1; l < level && l < MAX_LEVEL; l++) {
			total += xpCost(l);
		}
		return total;
	}

	/** The level corresponding to a total accumulated XP amount, capped at {@link #MAX_LEVEL}. */
	public static int levelForTotalXp(long totalXp) {
		int level = 1;
		long accumulated = 0;
		while (level < MAX_LEVEL) {
			long cost = xpCost(level);
			if (accumulated + cost > totalXp) {
				break;
			}
			accumulated += cost;
			level++;
		}
		return level;
	}
}
