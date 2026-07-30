package com.example.thesystem.stat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DerivedStatRegistryTest {
	private static JsonObject json(String content) {
		return JsonParser.parseString(content).getAsJsonObject();
	}

	@Test
	void parsesAValidDerivedStat() {
		DerivedStatDefinition definition = DerivedStatRegistry.parse("test:stealth", json("""
				{
				  "inputs": [
				    { "stat": "dexterity", "base_weight": 0.6 },
				    { "stat": "luck",      "base_weight": 0.4 }
				  ],
				  "scale": 100,
				  "description": "Test."
				}
				"""));

		assertEquals(2, definition.inputs().size());
		assertEquals(100.0, definition.scale());
	}

	@Test
	void missingInputsArrayThrows() {
		assertThrows(RuntimeException.class, () -> DerivedStatRegistry.parse("test:bad", json("""
				{ "scale": 100 }
				""")));
	}

	@Test
	void unknownPrimaryStatKeyThrows() {
		assertThrows(IllegalArgumentException.class, () -> DerivedStatRegistry.parse("test:bad", json("""
				{
				  "inputs": [ { "stat": "wisdom", "base_weight": 1.0 } ],
				  "scale": 1
				}
				""")));
	}

	@Test
	void scaleDefaultsToOneWhenAbsent() {
		DerivedStatDefinition definition = DerivedStatRegistry.parse("test:ok", json("""
				{ "inputs": [ { "stat": "luck", "base_weight": 1.0 } ] }
				"""));
		assertEquals(1.0, definition.scale());
	}
}
