package com.example.thesystem.stat;

/** One primary-stat input to a derived-stat formula, with its base weight. */
public record StatInput(PrimaryStat stat, double baseWeight) {
}
