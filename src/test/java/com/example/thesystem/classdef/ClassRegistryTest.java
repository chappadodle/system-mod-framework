package com.example.thesystem.classdef;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class ClassRegistryTest {
	private static JsonObject json(String content) {
		return JsonParser.parseString(content).getAsJsonObject();
	}

	@Test
	void missingPrimaryStatEntryThrows() {
		assertThrows(RuntimeException.class, () -> ClassRegistry.parse("test:bad", json("""
				{
				  "name": "Incomplete",
				  "description": "Missing luck.",
				  "primary_stats": {
				    "vitality":  { "base": 14, "variance": 0.20 },
				    "strength":  { "base": 16, "variance": 0.20 },
				    "dexterity": { "base": 8,  "variance": 0.15 },
				    "defense":   { "base": 14, "variance": 0.20 }
				  },
				  "spawn_biome": { "biome_tag": "minecraft:is_mountain" }
				}
				""")));
	}

	@Test
	void missingNameFieldThrows() {
		assertThrows(RuntimeException.class, () -> ClassRegistry.parse("test:bad", json("""
				{
				  "description": "No name.",
				  "primary_stats": {
				    "vitality":  { "base": 14, "variance": 0.20 },
				    "strength":  { "base": 16, "variance": 0.20 },
				    "dexterity": { "base": 8,  "variance": 0.15 },
				    "defense":   { "base": 14, "variance": 0.20 },
				    "luck":      { "base": 8,  "variance": 0.15 }
				  },
				  "spawn_biome": { "biome_tag": "minecraft:is_mountain" }
				}
				""")));
	}
}
