package com.example.thesystem.stat;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DerivedStatFormulaTest {
	@Test
	void disproportionateStatDominatesDespiteLowerBaseWeight() {
		// The motivating example from the design spec: Dexterity=10, Luck=1000, with Dexterity
		// nominally weighted HIGHER (0.6) than Luck (0.4) — Luck should still dominate the
		// result because its live proportional share of the total swamps the base weight.
		Map<PrimaryStat, Double> values = new EnumMap<>(PrimaryStat.class);
		values.put(PrimaryStat.DEXTERITY, 10.0);
		values.put(PrimaryStat.LUCK, 1000.0);

		DerivedStatDefinition stealth = new DerivedStatDefinition("stealth", List.of(
				new StatInput(PrimaryStat.DEXTERITY, 0.6),
				new StatInput(PrimaryStat.LUCK, 0.4)
		), 100.0, "test description");

		double dexShare = 10.0 / 1010.0;
		double luckShare = 1000.0 / 1010.0;
		double dexContribution = 0.6 * dexShare;
		double luckContribution = 0.4 * luckShare;
		double expected = (dexContribution + luckContribution) * 100.0;

		double result = DerivedStatFormula.evaluate(values, stealth);

		assertEquals(expected, result, 1e-9);
		// Luck supplies the overwhelming majority of the total despite the lower base weight.
		assertTrue(luckContribution / (dexContribution + luckContribution) > 0.98);
	}

	@Test
	void equalInputsSplitByBaseWeightAlone() {
		Map<PrimaryStat, Double> values = new EnumMap<>(PrimaryStat.class);
		values.put(PrimaryStat.DEXTERITY, 50.0);
		values.put(PrimaryStat.LUCK, 50.0);

		DerivedStatDefinition def = new DerivedStatDefinition("test", List.of(
				new StatInput(PrimaryStat.DEXTERITY, 0.6),
				new StatInput(PrimaryStat.LUCK, 0.4)
		), 100.0, "test description");

		// Equal shares (0.5/0.5), so the result reduces to (0.6*0.5 + 0.4*0.5) * 100 = 50.
		assertEquals(50.0, DerivedStatFormula.evaluate(values, def), 1e-9);
	}

	@Test
	void allZeroInputsProduceZeroNotNaN() {
		Map<PrimaryStat, Double> values = new EnumMap<>(PrimaryStat.class);
		values.put(PrimaryStat.DEXTERITY, 0.0);
		values.put(PrimaryStat.LUCK, 0.0);

		DerivedStatDefinition def = new DerivedStatDefinition("test", List.of(
				new StatInput(PrimaryStat.DEXTERITY, 0.6),
				new StatInput(PrimaryStat.LUCK, 0.4)
		), 100.0, "test description");

		assertEquals(0.0, DerivedStatFormula.evaluate(values, def));
	}

	@Test
	void missingInputStatDefaultsToZero() {
		// DEXTERITY is absent from the map entirely, not just zero.
		Map<PrimaryStat, Double> values = new EnumMap<>(PrimaryStat.class);
		values.put(PrimaryStat.LUCK, 20.0);

		DerivedStatDefinition def = new DerivedStatDefinition("test", List.of(
				new StatInput(PrimaryStat.DEXTERITY, 0.6),
				new StatInput(PrimaryStat.LUCK, 0.4)
		), 100.0, "test description");

		assertEquals(40.0, DerivedStatFormula.evaluate(values, def), 1e-9);
	}
}
