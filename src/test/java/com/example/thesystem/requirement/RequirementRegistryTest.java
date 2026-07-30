package com.example.thesystem.requirement;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RequirementRegistryTest {
	private static JsonObject json(String content) {
		return JsonParser.parseString(content).getAsJsonObject();
	}

	@Test
	void parsesAValidRequirement() {
		RequirementDefinition definition = RequirementRegistry.parse("test:diamond_ore", json("""
				{
				  "target": { "type": "block", "id": "minecraft:diamond_ore" },
				  "conditions": [
				    { "stat": "level", "min": 80 },
				    { "stat": "strength", "min": 500 }
				  ],
				  "luck_bypass": { "enabled": true, "luck_threshold": 1000 }
				}
				"""));

		assertEquals("test:diamond_ore", definition.id());
		assertEquals(2, definition.conditions().size());
	}

	@Test
	void missingConditionsArrayThrows() {
		assertThrows(RuntimeException.class, () -> RequirementRegistry.parse("test:bad", json("""
				{ "target": { "type": "block", "id": "minecraft:diamond_ore" } }
				""")));
	}

	@Test
	void unknownStatNameThrows() {
		assertThrows(IllegalArgumentException.class, () -> RequirementRegistry.parse("test:bad", json("""
				{
				  "target": { "type": "block", "id": "minecraft:diamond_ore" },
				  "conditions": [ { "stat": "strenght", "min": 500 } ]
				}
				""")));
	}

	@Test
	void levelIsAlwaysAValidStatName() {
		RequirementDefinition definition = RequirementRegistry.parse("test:ok", json("""
				{
				  "target": { "type": "block", "id": "minecraft:diamond_ore" },
				  "conditions": [ { "stat": "level", "min": 10 } ]
				}
				"""));
		assertEquals("level", definition.conditions().get(0).statName());
	}
}
