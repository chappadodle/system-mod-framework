package com.example.thesystem.stat;

import java.util.List;

/**
 * A derived stat, e.g. Stealth: a weighted combination of primary stats where each input's
 * effective weight is its own live proportional share of the total, not a static fraction.
 * See {@link DerivedStatFormula} for the evaluation itself.
 */
public record DerivedStatDefinition(String id, List<StatInput> inputs, double scale, String description) {
}
