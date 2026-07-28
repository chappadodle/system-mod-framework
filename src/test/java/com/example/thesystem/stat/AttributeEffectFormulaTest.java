package com.example.thesystem.stat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AttributeEffectFormulaTest {
	@Test
	void zeroStatValueProducesZeroBonusForAllStats() {
		assertEquals(0.0, AttributeEffectFormula.bonusFor(PrimaryStat.VITALITY, 0.0));
		assertEquals(0.0, AttributeEffectFormula.bonusFor(PrimaryStat.STRENGTH, 0.0));
		assertEquals(0.0, AttributeEffectFormula.bonusFor(PrimaryStat.DEFENSE, 0.0));
		assertEquals(0.0, AttributeEffectFormula.bonusFor(PrimaryStat.DEXTERITY, 0.0));
	}

	@Test
	void knownStatValuesProduceExpectedBonuses() {
		// VITALITY: 500 * 0.04 = 20
		assertEquals(20.0, AttributeEffectFormula.bonusFor(PrimaryStat.VITALITY, 500.0), 1e-9);

		// STRENGTH: 500 * 0.02 = 10
		assertEquals(10.0, AttributeEffectFormula.bonusFor(PrimaryStat.STRENGTH, 500.0), 1e-9);

		// DEFENSE: 500 * 0.02 = 10
		assertEquals(10.0, AttributeEffectFormula.bonusFor(PrimaryStat.DEFENSE, 500.0), 1e-9);

		// DEXTERITY: 500 * 0.002 = 1.0
		assertEquals(1.0, AttributeEffectFormula.bonusFor(PrimaryStat.DEXTERITY, 500.0), 1e-9);
	}

	@Test
	void bonusIsMonotonicallyIncreasingForAllStats() {
		// Test VITALITY
		double vit1 = AttributeEffectFormula.bonusFor(PrimaryStat.VITALITY, 100.0);
		double vit2 = AttributeEffectFormula.bonusFor(PrimaryStat.VITALITY, 200.0);
		assertTrue(vit2 > vit1);

		// Test STRENGTH
		double str1 = AttributeEffectFormula.bonusFor(PrimaryStat.STRENGTH, 100.0);
		double str2 = AttributeEffectFormula.bonusFor(PrimaryStat.STRENGTH, 200.0);
		assertTrue(str2 > str1);

		// Test DEFENSE
		double def1 = AttributeEffectFormula.bonusFor(PrimaryStat.DEFENSE, 100.0);
		double def2 = AttributeEffectFormula.bonusFor(PrimaryStat.DEFENSE, 200.0);
		assertTrue(def2 > def1);

		// Test DEXTERITY
		double dex1 = AttributeEffectFormula.bonusFor(PrimaryStat.DEXTERITY, 100.0);
		double dex2 = AttributeEffectFormula.bonusFor(PrimaryStat.DEXTERITY, 200.0);
		assertTrue(dex2 > dex1);
	}
}
