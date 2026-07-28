package com.example.thesystem.stat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class PrimaryStatTest {
	@Test
	void everyPrimaryStatHasANonBlankDescription() {
		for (PrimaryStat stat : PrimaryStat.values()) {
			assertFalse(stat.description().isBlank(), stat + " has no description");
		}
	}
}
