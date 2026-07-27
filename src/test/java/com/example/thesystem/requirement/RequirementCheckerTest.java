package com.example.thesystem.requirement;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequirementCheckerTest {
	private static RequirementDefinition diamondOreLike() {
		return new RequirementDefinition("test:diamond_ore",
				new net.minecraft.resources.ResourceLocation("minecraft", "diamond_ore"),
				List.of(new Condition("level", 80), new Condition("strength", 500)),
				new LuckBypass(true, 1000));
	}

	@Test
	void failsWhenNoConditionMet() {
		Map<String, Double> values = Map.of("level", 50.0, "strength", 100.0);
		assertFalse(RequirementChecker.check(values, diamondOreLike()));
	}

	@Test
	void passesViaLevelPathAlone() {
		Map<String, Double> values = Map.of("level", 80.0, "strength", 0.0);
		assertTrue(RequirementChecker.check(values, diamondOreLike()));
	}

	@Test
	void passesViaBruteForceStrengthPathAlone() {
		// The "brute force" path: overwhelming Strength substitutes for raw Level.
		Map<String, Double> values = Map.of("level", 1.0, "strength", 500.0);
		assertTrue(RequirementChecker.check(values, diamondOreLike()));
	}

	@Test
	void missingStatKeyIsTreatedAsNotMet() {
		Map<String, Double> values = Map.of("level", 1.0);
		assertFalse(RequirementChecker.check(values, diamondOreLike()));
	}

	@Test
	void bypassChanceBoundaries() {
		assertEquals(0.0, RequirementChecker.bypassChance(0, 1000));
		assertEquals(0.5, RequirementChecker.bypassChance(500, 1000), 1e-9);
		assertEquals(1.0, RequirementChecker.bypassChance(1000, 1000), 1e-9);
		// Above the threshold, chance caps at 1.0 rather than exceeding it.
		assertEquals(1.0, RequirementChecker.bypassChance(5000, 1000), 1e-9);
	}

	@Test
	void nonPositiveThresholdDisablesBypassInsteadOfDividingByZero() {
		assertEquals(0.0, RequirementChecker.bypassChance(9999, 0));
		assertEquals(0.0, RequirementChecker.bypassChance(9999, -5));
	}
}
