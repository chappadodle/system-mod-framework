package com.example.thesystem.stat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatTierTest {
	private static final double MAX = 500.0;

	@Test
	void zeroValueIsLow() {
		assertEquals(StatTier.LOW, StatTier.forRatio(0.0, MAX));
	}

	@Test
	void justBelowTwentyPercentIsLow() {
		assertEquals(StatTier.LOW, StatTier.forRatio(MAX * 0.199, MAX));
	}

	@Test
	void exactlyTwentyPercentIsBelowAverage() {
		assertEquals(StatTier.BELOW_AVERAGE, StatTier.forRatio(MAX * 0.20, MAX));
	}

	@Test
	void exactlyFortyFivePercentIsAverage() {
		assertEquals(StatTier.AVERAGE, StatTier.forRatio(MAX * 0.45, MAX));
	}

	@Test
	void exactlySixtyFivePercentIsHigh() {
		assertEquals(StatTier.HIGH, StatTier.forRatio(MAX * 0.65, MAX));
	}

	@Test
	void exactlyEightyFivePercentIsExceptional() {
		assertEquals(StatTier.EXCEPTIONAL, StatTier.forRatio(MAX * 0.85, MAX));
	}

	@Test
	void justBelowOneHundredPercentIsExceptional() {
		assertEquals(StatTier.EXCEPTIONAL, StatTier.forRatio(MAX * 0.999, MAX));
	}

	@Test
	void exactlyOneHundredPercentIsLegendary() {
		assertEquals(StatTier.LEGENDARY, StatTier.forRatio(MAX, MAX));
	}

	@Test
	void wellPastReferenceMaxIsStillLegendary() {
		assertEquals(StatTier.LEGENDARY, StatTier.forRatio(MAX * 3, MAX));
	}

	@Test
	void nonPositiveReferenceMaxDegradesToLowInsteadOfNaNLegendary() {
		// value / 0.0 is +Infinity (or NaN when value is also 0), and NaN fails every band
		// comparison, which would otherwise fall through to LEGENDARY.
		assertEquals(StatTier.LOW, StatTier.forRatio(50.0, 0.0));
		assertEquals(StatTier.LOW, StatTier.forRatio(0.0, 0.0));
		assertEquals(StatTier.LOW, StatTier.forRatio(50.0, -10.0));
	}

	@Test
	void labelsAreHumanReadable() {
		assertEquals("Low", StatTier.LOW.label());
		assertEquals("Below Average", StatTier.BELOW_AVERAGE.label());
		assertEquals("Average", StatTier.AVERAGE.label());
		assertEquals("High", StatTier.HIGH.label());
		assertEquals("Exceptional", StatTier.EXCEPTIONAL.label());
		assertEquals("Legendary", StatTier.LEGENDARY.label());
	}
}
