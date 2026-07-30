package com.example.thesystem.skill;

/**
 * A skill's static metadata: display name, flavor text, and how many levels it has. Unlike
 * {@code PrimaryStat}, {@code max_level} is per-skill data, not a shared constant — different
 * skills can have different level scales.
 */
public record SkillDefinition(String id, String name, String description, int maxLevel) {
}
