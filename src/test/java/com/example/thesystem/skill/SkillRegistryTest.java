package com.example.thesystem.skill;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SkillRegistryTest {
	private static JsonObject json(String content) {
		return JsonParser.parseString(content).getAsJsonObject();
	}

	@Test
	void parsesAValidSkill() {
		SkillDefinition definition = SkillRegistry.parse("exampleaddon:appraisal", json("""
				{ "name": "Appraisal", "description": "Reveals mob info.", "max_level": 10 }
				"""));

		assertEquals("exampleaddon:appraisal", definition.id());
		assertEquals("Appraisal", definition.name());
		assertEquals(10, definition.maxLevel());
	}

	@Test
	void descriptionDefaultsWhenAbsent() {
		SkillDefinition definition = SkillRegistry.parse("test:skill", json("""
				{ "name": "Bare", "max_level": 5 }
				"""));
		assertEquals("No description available.", definition.description());
	}

	@Test
	void missingNameThrows() {
		assertThrows(RuntimeException.class, () -> SkillRegistry.parse("test:bad", json("""
				{ "max_level": 5 }
				""")));
	}

	@Test
	void missingMaxLevelThrows() {
		assertThrows(RuntimeException.class, () -> SkillRegistry.parse("test:bad", json("""
				{ "name": "NoMaxLevel" }
				""")));
	}

	@Test
	void nonPositiveMaxLevelThrows() {
		assertThrows(IllegalArgumentException.class, () -> SkillRegistry.parse("test:bad", json("""
				{ "name": "Bad", "max_level": 0 }
				""")));
	}
}
