package com.example.thesystem.level;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XpCurveTest {
	@Test
	void level1RequiresNoXp() {
		assertEquals(0, XpCurve.xpToReach(1));
	}

	@Test
	void costEscalatesWithLevel() {
		assertTrue(XpCurve.xpCost(10) > XpCurve.xpCost(1));
		assertTrue(XpCurve.xpCost(50) > XpCurve.xpCost(10));
		assertTrue(XpCurve.xpCost(98) > XpCurve.xpCost(50));
	}

	@Test
	void levelForTotalXpRoundTripsWithXpToReach() {
		for (int level = 1; level <= XpCurve.MAX_LEVEL; level++) {
			long xpNeeded = XpCurve.xpToReach(level);
			assertEquals(level, XpCurve.levelForTotalXp(xpNeeded),
					"exact cumulative XP for level " + level + " should resolve back to that level");
		}
	}

	@Test
	void oneXpShortOfNextLevelStaysAtCurrentLevel() {
		long xpForLevel10 = XpCurve.xpToReach(10);
		assertEquals(9, XpCurve.levelForTotalXp(xpForLevel10 - 1));
	}

	@Test
	void levelCapsAtMaxLevel() {
		assertEquals(XpCurve.MAX_LEVEL, XpCurve.levelForTotalXp(Long.MAX_VALUE / 2));
	}

	@Test
	void zeroXpIsLevel1() {
		assertEquals(1, XpCurve.levelForTotalXp(0));
	}
}
