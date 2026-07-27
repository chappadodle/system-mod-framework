package com.example.thesystem.stat;

import java.util.List;
import java.util.Map;

/**
 * Pure evaluation of a {@link DerivedStatDefinition} against a set of primary-stat values.
 *
 * <p>Each input's effective weight is its own live share of the sum of all input values, not a
 * static fraction: {@code contribution(stat) = baseWeight(stat) * (value(stat) / sum(values))}.
 * A stat that's disproportionately larger than its siblings ends up dominating the result
 * automatically, with no extra tuning knobs — e.g. Dexterity=10 / Luck=1000 with base weights
 * 0.6/0.4 lets Luck supply ~98.5% of the final value despite its lower nominal weight.
 *
 * <p>v1 intentionally stays this simple (flat data, no composable formula tree). A future
 * upgrade path, if the framework outgrows this, is an Origins/Apoli-style extensible registry of
 * Java-registered formula "node types" that JSON composes — not needed yet.
 */
public final class DerivedStatFormula {
	private DerivedStatFormula() {
	}

	public static double evaluate(Map<PrimaryStat, Double> primaryValues, DerivedStatDefinition definition) {
		List<StatInput> inputs = definition.inputs();

		double sum = 0;
		for (StatInput input : inputs) {
			sum += primaryValues.getOrDefault(input.stat(), 0.0);
		}

		if (sum <= 0) {
			return 0.0;
		}

		double total = 0;
		for (StatInput input : inputs) {
			double value = primaryValues.getOrDefault(input.stat(), 0.0);
			double share = value / sum;
			total += input.baseWeight() * share;
		}

		return total * definition.scale();
	}
}
