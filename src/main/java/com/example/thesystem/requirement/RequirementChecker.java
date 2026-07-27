package com.example.thesystem.requirement;

import java.util.Map;

/**
 * Pure requirement-check math, deliberately decoupled from any Minecraft/StatHolder types so it's
 * directly unit-testable. {@link BlockRequirementBinding} adapts a real {@code StatHolder} into
 * the {@code Map<String, Double>} shape these methods expect.
 */
public final class RequirementChecker {
	private RequirementChecker() {
	}

	/** True if ANY listed condition is satisfied (OR semantics) — the "brute-force path" design. */
	public static boolean check(Map<String, Double> statValues, RequirementDefinition definition) {
		for (Condition condition : definition.conditions()) {
			Double value = statValues.get(condition.statName());
			if (value != null && value >= condition.min()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * D&D-style luck bypass chance: {@code min(1, luck / luckThreshold)}. A non-positive
	 * threshold is treated as a disabled/misconfigured bypass (chance 0) rather than dividing by
	 * zero.
	 */
	public static double bypassChance(double luck, double luckThreshold) {
		if (luckThreshold <= 0) {
			return 0.0;
		}
		return Math.min(1.0, luck / luckThreshold);
	}
}
