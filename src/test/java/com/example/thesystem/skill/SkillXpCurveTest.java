package com.example.thesystem.skill;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillXpCurveTest {
	private static final int MAX_LEVEL = 10;

	@Test
	void level1RequiresNoXp() {
		assertEquals(0, SkillXpCurve.xpToReach(1));
	}

	@Test
	void costEscalatesWithLevel() {
		assertTrue(SkillXpCurve.xpCost(5) > SkillXpCurve.xpCost(1));
		assertTrue(SkillXpCurve.xpCost(9) > SkillXpCurve.xpCost(5));
	}

	@Test
	void levelForTotalXpRoundTripsWithXpToReach() {
		for (int level = 1; level <= MAX_LEVEL; level++) {
			int xpNeeded = SkillXpCurve.xpToReach(level);
			assertEquals(level, SkillXpCurve.levelForTotalXp(xpNeeded, MAX_LEVEL),
					"exact cumulative XP for level " + level + " should resolve back to that level");
		}
	}

	@Test
	void oneXpShortOfNextLevelStaysAtCurrentLevel() {
		int xpForLevel5 = SkillXpCurve.xpToReach(5);
		assertEquals(4, SkillXpCurve.levelForTotalXp(xpForLevel5 - 1, MAX_LEVEL));
	}

	@Test
	void levelCapsAtSkillMaxLevel() {
		assertEquals(MAX_LEVEL, SkillXpCurve.levelForTotalXp(Integer.MAX_VALUE / 2, MAX_LEVEL));
	}

	@Test
	void zeroXpIsLevel1() {
		assertEquals(1, SkillXpCurve.levelForTotalXp(0, MAX_LEVEL));
	}

	@Test
	void differentMaxLevelCapsDifferently() {
		assertEquals(3, SkillXpCurve.levelForTotalXp(Integer.MAX_VALUE / 2, 3));
	}
}
