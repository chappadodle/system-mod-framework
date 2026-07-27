package com.example.thesystem.classdef;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CharacterCreationTest {
	@Test
	void rollStaysWithinRangeAndAveragesNearBase() {
		Random random = new Random(42);
		double base = 100.0;
		double variance = 0.2;
		double min = base * (1 - variance);
		double max = base * (1 + variance);

		double sum = 0;
		int samples = 100_000;
		for (int i = 0; i < samples; i++) {
			double value = CharacterCreation.rollStat(base, variance, random::nextDouble);
			assertTrue(value >= min && value <= max,
					"roll " + value + " outside [" + min + ", " + max + "]");
			sum += value;
		}

		double mean = sum / samples;
		assertTrue(Math.abs(mean - base) < 1.0,
				"mean " + mean + " should be close to base " + base + " over " + samples + " samples");
	}

	@Test
	void zeroVarianceAlwaysReturnsBase() {
		double value = CharacterCreation.rollStat(50.0, 0.0, () -> 0.73);
		assertTrue(value == 50.0);
	}
}
