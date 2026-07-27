package com.example.thesystem.stat;

/**
 * Qualitative read on a stat's value relative to a reference max — e.g. "Stealth 46 (Below
 * Average)" instead of a bare, meaningless number. Bands are non-overlapping half-open intervals
 * on [ratio, next) except the last, which is [1.0, +inf).
 */
public enum StatTier {
	LOW, BELOW_AVERAGE, AVERAGE, HIGH, EXCEPTIONAL, LEGENDARY;

	public static StatTier forRatio(double value, double referenceMax) {
		double ratio = value / referenceMax;
		if (ratio < 0.20) {
			return LOW;
		}
		if (ratio < 0.45) {
			return BELOW_AVERAGE;
		}
		if (ratio < 0.65) {
			return AVERAGE;
		}
		if (ratio < 0.85) {
			return HIGH;
		}
		if (ratio < 1.00) {
			return EXCEPTIONAL;
		}
		return LEGENDARY;
	}

	public String label() {
		return switch (this) {
			case LOW -> "Low";
			case BELOW_AVERAGE -> "Below Average";
			case AVERAGE -> "Average";
			case HIGH -> "High";
			case EXCEPTIONAL -> "Exceptional";
			case LEGENDARY -> "Legendary";
		};
	}
}
