# Addon Extensibility & Skills Framework Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Harden the three existing data-driven extension points, add a minimal Skills framework
(a new, code+data extension point with real usage-based leveling), build a standalone example
addon mod ("Appraisal") that proves the whole pattern end-to-end, and document both patterns for
third-party addon authors.

**Architecture:** `thesystem` core gets a fourth extension point (`skill/` package: JSON metadata
+ a new Java `SkillBehaviorRegistry` API + a `SkillHolder` Cardinal Component storing per-skill
level/XP) alongside the three existing JSON-only registries (now hardened). A brand-new sibling
Gradle project, `addon-example/`, depends on the built `thesystem` jar via `mavenLocal()` and
registers one real skill (Appraisal) to prove the addon pattern works from outside the core repo.
`docs/ADDONS.md` documents both extension patterns using Appraisal as the worked reference.

**Tech Stack:** Minecraft 1.20.1 / Fabric Loom, Mojang official mappings, Cardinal Components API
5.2.2, JUnit 5, Gradle (multi-project via `mavenLocal()`, not a Gradle subproject).

## Global Constraints

- Mappings are Mojang official (`loom.officialMojangMappings()`) throughout, including in
  `addon-example`.
- JDK 21 to run Gradle, compiles for Java 17 (`options.release = 17`) — use
  `JAVA_HOME=~/.local/jdks/temurin-21` for every Gradle invocation in this environment.
- `runClient` is not available in this environment (no display) — every task's automated
  verification is `./gradlew build`/`./gradlew test` only. Manual in-game verification steps get
  added to `TODO.md` in the final task, not attempted here.
- Only commit when a task step explicitly says to (every task ends with an explicit commit step —
  don't commit outside of that).
- New/changed JSON data files must pass the project's JSON-lint convention:
  `python3 -c "import json,glob;[json.load(open(f)) for f in glob.glob('src/main/resources/**/*.json', recursive=True)]"`
  (run from the relevant project root — `the-system/` or `addon-example/`).
- Definition ids are always the full `namespace:path`, never a bare path.
- All new pure-logic classes (curves, formulas, tiered-description logic) must stay free of
  Minecraft classes in their method signatures so they're headlessly unit-testable, matching this
  codebase's established convention.

---

## Task 1: Harden `RequirementRegistry` — validate stat names, add tests

**Files:**
- Modify: `src/main/java/com/example/thesystem/requirement/RequirementRegistry.java`
- Create: `src/test/java/com/example/thesystem/requirement/RequirementRegistryTest.java`

**Interfaces:**
- Consumes: `com.example.thesystem.stat.PrimaryStat.byKey(String)` (existing, throws
  `IllegalArgumentException` on an unknown key).
- Produces: `RequirementRegistry.parse(String id, JsonObject json)` becomes package-private
  (was `private`), so `RequirementRegistryTest` (same package) can call it directly. Signature
  and return type (`RequirementDefinition`) unchanged.

- [ ] **Step 1: Write the failing tests**

Create `src/test/java/com/example/thesystem/requirement/RequirementRegistryTest.java`:

```java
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
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.requirement.RequirementRegistryTest"`
Expected: FAIL to compile (`parse` is `private`, not visible from the test class) or the
`unknownStatNameThrows` test fails because no validation exists yet.

- [ ] **Step 3: Loosen visibility and add stat-name validation**

In `src/main/java/com/example/thesystem/requirement/RequirementRegistry.java`, change:

```java
	private static RequirementDefinition parse(String id, JsonObject json) {
```

to:

```java
	static RequirementDefinition parse(String id, JsonObject json) {
```

Add the import:

```java
import com.example.thesystem.stat.PrimaryStat;
```

Change the conditions-parsing loop from:

```java
		List<Condition> conditions = new ArrayList<>();
		JsonArray conditionsArray = json.getAsJsonArray("conditions");
		for (JsonElement conditionElement : conditionsArray) {
			JsonObject conditionObject = conditionElement.getAsJsonObject();
			conditions.add(new Condition(conditionObject.get("stat").getAsString(), conditionObject.get("min").getAsDouble()));
		}
```

to:

```java
		List<Condition> conditions = new ArrayList<>();
		JsonArray conditionsArray = json.getAsJsonArray("conditions");
		for (JsonElement conditionElement : conditionsArray) {
			JsonObject conditionObject = conditionElement.getAsJsonObject();
			String statName = conditionObject.get("stat").getAsString();
			validateStatName(statName);
			conditions.add(new Condition(statName, conditionObject.get("min").getAsDouble()));
		}
```

Add a new private method (anywhere in the class, e.g. right after `parse`):

```java
	/**
	 * A requirement's {@code stat} field must be either the special "level" key or a real
	 * {@link PrimaryStat} key — otherwise the condition would parse successfully but silently
	 * never match at runtime (the exact addon-hostile trap this validation exists to prevent).
	 */
	private static void validateStatName(String statName) {
		if (statName.equals("level")) {
			return;
		}
		PrimaryStat.byKey(statName);
	}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.requirement.RequirementRegistryTest"`
Expected: PASS (4 tests)

- [ ] **Step 5: Run the full test suite to confirm no regression**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test`
Expected: PASS (all existing tests plus the 4 new ones)

- [ ] **Step 6: Commit**

```bash
cd "the-system"
git add src/main/java/com/example/thesystem/requirement/RequirementRegistry.java src/test/java/com/example/thesystem/requirement/RequirementRegistryTest.java
git commit -m "$(cat <<'EOF'
Validate requirement stat names at load time instead of failing silently

A typo'd stat name in a requirement JSON used to parse successfully and
then just never match at runtime, with no error anywhere. Now it fails
loudly and gets skipped at reload, matching ClassRegistry/DerivedStatRegistry.
EOF
)"
```

---

## Task 2: Make `ClassRegistry.parse` testable, add coverage

**Files:**
- Modify: `src/main/java/com/example/thesystem/classdef/ClassRegistry.java`
- Create: `src/test/java/com/example/thesystem/classdef/ClassRegistryTest.java`

**Interfaces:**
- Produces: `ClassRegistry.parse(String id, JsonObject json)` becomes package-private (was
  `private`). Signature and return type (`CharacterClassDefinition`) unchanged.

- [ ] **Step 1: Write the failing tests**

Create `src/test/java/com/example/thesystem/classdef/ClassRegistryTest.java`:

```java
package com.example.thesystem.classdef;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClassRegistryTest {
	private static JsonObject json(String content) {
		return JsonParser.parseString(content).getAsJsonObject();
	}

	@Test
	void parsesAValidClass() {
		CharacterClassDefinition definition = ClassRegistry.parse("test:vanguard", json("""
				{
				  "name": "Vanguard",
				  "description": "A frontline bruiser.",
				  "primary_stats": {
				    "vitality":  { "base": 14, "variance": 0.20 },
				    "strength":  { "base": 16, "variance": 0.20 },
				    "dexterity": { "base": 8,  "variance": 0.15 },
				    "defense":   { "base": 14, "variance": 0.20 },
				    "luck":      { "base": 8,  "variance": 0.15 }
				  },
				  "spawn_biome": { "biome_tag": "minecraft:is_mountain" }
				}
				"""));

		assertEquals("Vanguard", definition.name());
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
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.classdef.ClassRegistryTest"`
Expected: FAIL to compile — `parse` is `private`.

- [ ] **Step 3: Loosen visibility**

In `src/main/java/com/example/thesystem/classdef/ClassRegistry.java`, change:

```java
	private static CharacterClassDefinition parse(String id, JsonObject json) {
```

to:

```java
	static CharacterClassDefinition parse(String id, JsonObject json) {
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.classdef.ClassRegistryTest"`
Expected: PASS (3 tests)

- [ ] **Step 5: Run the full test suite to confirm no regression**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
cd "the-system"
git add src/main/java/com/example/thesystem/classdef/ClassRegistry.java src/test/java/com/example/thesystem/classdef/ClassRegistryTest.java
git commit -m "$(cat <<'EOF'
Add direct unit test coverage for ClassRegistry's already-safe parse behavior

Confirms (rather than assumes) that a missing required field throws and
gets caught by the per-entry try/catch in apply(), same as the other
data-driven registries.
EOF
)"
```

---

## Task 3: Make `DerivedStatRegistry.parse` testable, add coverage

**Files:**
- Modify: `src/main/java/com/example/thesystem/stat/DerivedStatRegistry.java`
- Create: `src/test/java/com/example/thesystem/stat/DerivedStatRegistryTest.java`

**Interfaces:**
- Produces: `DerivedStatRegistry.parse(String id, JsonObject json)` becomes package-private (was
  `private`). Signature and return type (`DerivedStatDefinition`) unchanged.

- [ ] **Step 1: Write the failing tests**

Create `src/test/java/com/example/thesystem/stat/DerivedStatRegistryTest.java`:

```java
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
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.stat.DerivedStatRegistryTest"`
Expected: FAIL to compile — `parse` is `private`.

- [ ] **Step 3: Loosen visibility**

In `src/main/java/com/example/thesystem/stat/DerivedStatRegistry.java`, change:

```java
	private static DerivedStatDefinition parse(String id, JsonObject json) {
```

to:

```java
	static DerivedStatDefinition parse(String id, JsonObject json) {
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.stat.DerivedStatRegistryTest"`
Expected: PASS (4 tests)

- [ ] **Step 5: Run the full test suite to confirm no regression**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
cd "the-system"
git add src/main/java/com/example/thesystem/stat/DerivedStatRegistry.java src/test/java/com/example/thesystem/stat/DerivedStatRegistryTest.java
git commit -m "$(cat <<'EOF'
Add direct unit test coverage for DerivedStatRegistry's already-safe parse behavior

Confirms a missing inputs array and an unknown PrimaryStat key both throw
and get caught by the per-entry try/catch in apply(), same as the other
data-driven registries.
EOF
)"
```

---

## Task 4: Skill data layer — `SkillDefinition` + `SkillRegistry`

**Files:**
- Create: `src/main/java/com/example/thesystem/skill/SkillDefinition.java`
- Create: `src/main/java/com/example/thesystem/skill/SkillRegistry.java`
- Create: `src/test/java/com/example/thesystem/skill/SkillRegistryTest.java`

**Interfaces:**
- Produces: `record SkillDefinition(String id, String name, String description, int maxLevel)`.
  `SkillRegistry.register()` (call from `TheSystem.onInitialize`, wired in Task 9).
  `SkillRegistry.all()` returns `Collection<SkillDefinition>`.
  `SkillRegistry.get(String id)` returns `SkillDefinition` or `null`.
  `SkillRegistry.parse(String id, JsonObject json)` (package-private, for tests).

- [ ] **Step 1: Write the failing tests**

Create `src/test/java/com/example/thesystem/skill/SkillRegistryTest.java`:

```java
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
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.skill.SkillRegistryTest"`
Expected: FAIL to compile — `SkillDefinition`/`SkillRegistry` don't exist yet.

- [ ] **Step 3: Create `SkillDefinition`**

Create `src/main/java/com/example/thesystem/skill/SkillDefinition.java`:

```java
package com.example.thesystem.skill;

/**
 * A skill's static metadata: display name, flavor text, and how many levels it has. Unlike
 * {@code PrimaryStat}, {@code max_level} is per-skill data, not a shared constant — different
 * skills can have different level scales.
 */
public record SkillDefinition(String id, String name, String description, int maxLevel) {
}
```

- [ ] **Step 4: Create `SkillRegistry`**

Create `src/main/java/com/example/thesystem/skill/SkillRegistry.java`:

```java
package com.example.thesystem.skill;

import com.example.thesystem.TheSystem;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Loads {@code data/<namespace>/skills/*.json} into live {@link SkillDefinition}s — same
 * cross-namespace scanning convention as {@link com.example.thesystem.stat.DerivedStatRegistry}.
 * Core ships this registry empty; addon mods (like {@code addon-example}) supply the actual
 * skill content. What a skill *does* is registered separately in Java via
 * {@link SkillBehaviorRegistry}, since behavior isn't expressible as data.
 */
public final class SkillRegistry extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {
	private static final Map<String, SkillDefinition> DEFINITIONS = new ConcurrentHashMap<>();

	public SkillRegistry() {
		super(new Gson(), "skills");
	}

	public static void register() {
		ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new SkillRegistry());
	}

	public static Collection<SkillDefinition> all() {
		return DEFINITIONS.values();
	}

	public static SkillDefinition get(String id) {
		return DEFINITIONS.get(id);
	}

	@Override
	protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager resourceManager, ProfilerFiller profiler) {
		Map<String, SkillDefinition> loaded = new ConcurrentHashMap<>();
		for (Map.Entry<ResourceLocation, JsonElement> entry : resources.entrySet()) {
			String id = entry.getKey().toString();
			try {
				loaded.put(id, parse(id, entry.getValue().getAsJsonObject()));
			} catch (RuntimeException e) {
				TheSystem.LOGGER.error("Skipping invalid skill '{}': {}", entry.getKey(), e.getMessage());
			}
		}
		DEFINITIONS.clear();
		DEFINITIONS.putAll(loaded);
		TheSystem.LOGGER.info("Loaded {} skill definitions", DEFINITIONS.size());
	}

	static SkillDefinition parse(String id, JsonObject json) {
		String name = json.get("name").getAsString();
		String description = json.has("description") ? json.get("description").getAsString() : "No description available.";
		int maxLevel = json.get("max_level").getAsInt();
		return new SkillDefinition(id, name, description, maxLevel);
	}

	@Override
	public ResourceLocation getFabricId() {
		return TheSystem.id("skills");
	}
}
```

- [ ] **Step 5: Run tests to verify they pass**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.skill.SkillRegistryTest"`
Expected: PASS (4 tests)

- [ ] **Step 6: Run the full test suite to confirm no regression**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test`
Expected: PASS

- [ ] **Step 7: Commit**

```bash
cd "the-system"
git add src/main/java/com/example/thesystem/skill/SkillDefinition.java src/main/java/com/example/thesystem/skill/SkillRegistry.java src/test/java/com/example/thesystem/skill/SkillRegistryTest.java
git commit -m "$(cat <<'EOF'
Add SkillDefinition and SkillRegistry: the data half of the new Skills extension point

Same cross-namespace JSON-scanning convention as classes/derived_stats/
requirements. Core ships this empty; addon mods supply real skills.
EOF
)"
```

---

## Task 5: `SkillXpCurve` — pure escalating-cost XP curve

**Files:**
- Create: `src/main/java/com/example/thesystem/skill/SkillXpCurve.java`
- Create: `src/test/java/com/example/thesystem/skill/SkillXpCurveTest.java`

**Interfaces:**
- Produces: `SkillXpCurve.xpCost(int level) -> int`, `SkillXpCurve.xpToReach(int level) -> int`,
  `SkillXpCurve.levelForTotalXp(int totalXp, int maxLevel) -> int`. Used by
  `SkillProgressHandler` (Task 7) and `DebugCommand` (Task 8).

- [ ] **Step 1: Write the failing tests**

Create `src/test/java/com/example/thesystem/skill/SkillXpCurveTest.java`:

```java
package com.example.thesystem.skill;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillXpCurveTest {
	private static final int MAX_LEVEL = 10;

	@Test
	void level1RequiresNoXp() {
		assertEquals(0, SkillXpCurve.xpToReach(1));
	}

	@Test
	void costEscalatesWithLevel() {
		assertTrue(SkillXpCurve.xpCost(5) > SkillXpCurve.xpCost(1));
		assertTrue(SkillXpCurve.xpCost(9) > SkillXpCurve.xpCost(5));
	}

	@Test
	void levelForTotalXpRoundTripsWithXpToReach() {
		for (int level = 1; level <= MAX_LEVEL; level++) {
			int xpNeeded = SkillXpCurve.xpToReach(level);
			assertEquals(level, SkillXpCurve.levelForTotalXp(xpNeeded, MAX_LEVEL),
					"exact cumulative XP for level " + level + " should resolve back to that level");
		}
	}

	@Test
	void oneXpShortOfNextLevelStaysAtCurrentLevel() {
		int xpForLevel5 = SkillXpCurve.xpToReach(5);
		assertEquals(4, SkillXpCurve.levelForTotalXp(xpForLevel5 - 1, MAX_LEVEL));
	}

	@Test
	void levelCapsAtSkillMaxLevel() {
		assertEquals(MAX_LEVEL, SkillXpCurve.levelForTotalXp(Integer.MAX_VALUE / 2, MAX_LEVEL));
	}

	@Test
	void zeroXpIsLevel1() {
		assertEquals(1, SkillXpCurve.levelForTotalXp(0, MAX_LEVEL));
	}

	@Test
	void differentMaxLevelCapsDifferently() {
		assertEquals(3, SkillXpCurve.levelForTotalXp(Integer.MAX_VALUE / 2, 3));
	}
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.skill.SkillXpCurveTest"`
Expected: FAIL to compile — `SkillXpCurve` doesn't exist yet.

- [ ] **Step 3: Create `SkillXpCurve`**

Create `src/main/java/com/example/thesystem/skill/SkillXpCurve.java`:

```java
package com.example.thesystem.skill;

/**
 * Pure skill-XP curve math, mirroring {@link com.example.thesystem.level.XpCurve}'s
 * total-XP/derived-level shape but parameterized by a per-skill {@code maxLevel} (skills don't
 * share one fixed cap like the player level's 99). Escalating cost per level, same
 * {@code base * level^exponent} shape as the player curve, independently tuned since the
 * practical range here is 1-10, not 1-99.
 */
public final class SkillXpCurve {
	private static final double BASE = 20.0;
	private static final double EXPONENT = 1.4;

	private SkillXpCurve() {
	}

	/** XP cost to advance from {@code level} to {@code level + 1}. */
	public static int xpCost(int level) {
		return (int) Math.round(BASE * Math.pow(level, EXPONENT));
	}

	/** Total cumulative XP required to reach {@code level} starting from level 1 (0 XP). */
	public static int xpToReach(int level) {
		if (level <= 1) {
			return 0;
		}
		int total = 0;
		for (int l = 1; l < level; l++) {
			total += xpCost(l);
		}
		return total;
	}

	/** The level corresponding to a total accumulated XP amount, capped at {@code maxLevel}. */
	public static int levelForTotalXp(int totalXp, int maxLevel) {
		int level = 1;
		int accumulated = 0;
		while (level < maxLevel) {
			int cost = xpCost(level);
			if (accumulated + cost > totalXp) {
				break;
			}
			accumulated += cost;
			level++;
		}
		return level;
	}
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.skill.SkillXpCurveTest"`
Expected: PASS (7 tests)

- [ ] **Step 5: Run the full test suite to confirm no regression**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
cd "the-system"
git add src/main/java/com/example/thesystem/skill/SkillXpCurve.java src/test/java/com/example/thesystem/skill/SkillXpCurveTest.java
git commit -m "$(cat <<'EOF'
Add SkillXpCurve: pure per-skill XP-to-level math

Mirrors XpCurve's total-XP/derived-level shape, parameterized by a
per-skill max level instead of one shared cap.
EOF
)"
```

---

## Task 6: Skill behavior + storage — `SkillBehavior`, `SkillBehaviorRegistry`, `SkillHolder`

**Files:**
- Create: `src/main/java/com/example/thesystem/skill/SkillBehavior.java`
- Create: `src/main/java/com/example/thesystem/skill/SkillBehaviorRegistry.java`
- Create: `src/main/java/com/example/thesystem/skill/SkillHolder.java`
- Create: `src/main/java/com/example/thesystem/skill/SkillHolderImpl.java`
- Modify: `src/main/java/com/example/thesystem/component/ModComponents.java`
- Modify: `src/main/resources/fabric.mod.json`

**Interfaces:**
- Consumes: `dev.onyxstudios.cca.api.v3.component.Component` (existing library interface,
  already used by `StatHolder`).
- Produces: `interface SkillBehavior { void onUse(ServerPlayer player, LivingEntity target, int level); }`.
  `SkillBehaviorRegistry.register(ResourceLocation skillId, SkillBehavior behavior)` and
  `SkillBehaviorRegistry.get(ResourceLocation skillId) -> SkillBehavior` (nullable) — the addon
  Java API surface. `interface SkillHolder` with
  `getLevel(ResourceLocation)/getXp(ResourceLocation)/setLevel(ResourceLocation,int)/setXp(ResourceLocation,int)`.
  `ModComponents.SKILLS` — a new `ComponentKey<SkillHolder>`, consumed by
  `SkillProgressHandler` (Task 7), `DebugCommand` (Task 8), and `SkillUseNetworking` (Task 9).

This task has no automated test — component storage needs a live Cardinal Components/Minecraft
context, same as the existing `StatHolderImpl`/`ModComponents`, which also have no direct unit
test. Verify by compiling and running the full suite (nothing should break).

- [ ] **Step 1: Create `SkillBehavior`**

Create `src/main/java/com/example/thesystem/skill/SkillBehavior.java`:

```java
package com.example.thesystem.skill;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * What a skill actually does when used. Unlike {@link SkillDefinition}, this can't be expressed
 * as JSON data — it's registered directly in Java via {@link SkillBehaviorRegistry}, by core or
 * by any addon mod, from that mod's own initializer.
 */
public interface SkillBehavior {
	void onUse(ServerPlayer player, LivingEntity target, int level);
}
```

- [ ] **Step 2: Create `SkillBehaviorRegistry`**

Create `src/main/java/com/example/thesystem/skill/SkillBehaviorRegistry.java`:

```java
package com.example.thesystem.skill;

import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Java-level half of the Skills addon API: maps a skill id (matching a
 * {@link SkillDefinition#id()} from {@link SkillRegistry}) to the code that runs when it's used.
 * Call {@link #register} from any mod's own initializer — core and addon mods use the exact same
 * call.
 */
public final class SkillBehaviorRegistry {
	private static final Map<ResourceLocation, SkillBehavior> BEHAVIORS = new ConcurrentHashMap<>();

	private SkillBehaviorRegistry() {
	}

	public static void register(ResourceLocation skillId, SkillBehavior behavior) {
		BEHAVIORS.put(skillId, behavior);
	}

	public static SkillBehavior get(ResourceLocation skillId) {
		return BEHAVIORS.get(skillId);
	}
}
```

- [ ] **Step 3: Create `SkillHolder`**

Create `src/main/java/com/example/thesystem/skill/SkillHolder.java`:

```java
package com.example.thesystem.skill;

import dev.onyxstudios.cca.api.v3.component.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Per-player skill progress, attached only to {@code Player} (unlike {@code StatHolder}, there's
 * no mob use case yet, so no generic {@code LivingEntity} registration this time). Every skill in
 * {@link SkillRegistry} is implicitly available starting at level 1, 0 XP — acquiring a skill in
 * the first place is out of scope for this pass (deferred to a future Skill Points economy); this
 * only tracks a known skill growing stronger through use.
 */
public interface SkillHolder extends Component {
	int getLevel(ResourceLocation skillId);

	int getXp(ResourceLocation skillId);

	void setLevel(ResourceLocation skillId, int level);

	void setXp(ResourceLocation skillId, int xp);
}
```

- [ ] **Step 4: Create `SkillHolderImpl`**

Create `src/main/java/com/example/thesystem/skill/SkillHolderImpl.java`:

```java
package com.example.thesystem.skill;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * Default {@link SkillHolder} implementation. No client sync — nothing renders client-side based
 * on skill level, the reveal happens via a server-composed chat message (see
 * {@code SkillUseNetworking}), so unlike {@code StatHolderImpl} this doesn't need
 * {@code AutoSyncedComponent}.
 */
public class SkillHolderImpl implements SkillHolder {
	private static final class Progress {
		int level = 1;
		int xp = 0;
	}

	private final Map<String, Progress> skills = new HashMap<>();

	/** Cardinal Components' registerForPlayers factory passes the owning entity; unused here. */
	public SkillHolderImpl(LivingEntity entity) {
	}

	@Override
	public int getLevel(ResourceLocation skillId) {
		return progressFor(skillId).level;
	}

	@Override
	public int getXp(ResourceLocation skillId) {
		return progressFor(skillId).xp;
	}

	@Override
	public void setLevel(ResourceLocation skillId, int level) {
		progressFor(skillId).level = level;
	}

	@Override
	public void setXp(ResourceLocation skillId, int xp) {
		progressFor(skillId).xp = xp;
	}

	private Progress progressFor(ResourceLocation skillId) {
		return skills.computeIfAbsent(skillId.toString(), key -> new Progress());
	}

	@Override
	public void readFromNbt(CompoundTag tag) {
		skills.clear();
		CompoundTag skillsTag = tag.getCompound("skills");
		for (String key : skillsTag.getAllKeys()) {
			CompoundTag entry = skillsTag.getCompound(key);
			Progress progress = new Progress();
			progress.level = entry.getInt("level");
			if (progress.level < 1) {
				progress.level = 1;
			}
			progress.xp = entry.getInt("xp");
			skills.put(key, progress);
		}
	}

	@Override
	public void writeToNbt(CompoundTag tag) {
		CompoundTag skillsTag = new CompoundTag();
		for (Map.Entry<String, Progress> entry : skills.entrySet()) {
			CompoundTag progressTag = new CompoundTag();
			progressTag.putInt("level", entry.getValue().level);
			progressTag.putInt("xp", entry.getValue().xp);
			skillsTag.put(entry.getKey(), progressTag);
		}
		tag.put("skills", skillsTag);
	}
}
```

- [ ] **Step 5: Register the new component in `ModComponents`**

In `src/main/java/com/example/thesystem/component/ModComponents.java`, add the import:

```java
import com.example.thesystem.skill.SkillHolder;
import com.example.thesystem.skill.SkillHolderImpl;
```

Add the new component key, right after the existing `STATS` field:

```java
	public static final ComponentKey<SkillHolder> SKILLS =
			ComponentRegistry.getOrCreate(TheSystem.id("skills"), SkillHolder.class);
```

Change `registerEntityComponentFactories` from:

```java
	@Override
	public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
		registry.registerFor(LivingEntity.class, STATS, StatHolderImpl::new);
		registry.registerForPlayers(STATS, StatHolderImpl::new, RespawnCopyStrategy.ALWAYS_COPY);
	}
```

to:

```java
	@Override
	public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
		registry.registerFor(LivingEntity.class, STATS, StatHolderImpl::new);
		registry.registerForPlayers(STATS, StatHolderImpl::new, RespawnCopyStrategy.ALWAYS_COPY);
		registry.registerForPlayers(SKILLS, SkillHolderImpl::new, RespawnCopyStrategy.ALWAYS_COPY);
	}
```

- [ ] **Step 6: Declare the new component id in `fabric.mod.json`**

In `src/main/resources/fabric.mod.json`, change:

```json
	"custom": {
		"cardinal-components": [
			"thesystem:stats"
		]
	},
```

to:

```json
	"custom": {
		"cardinal-components": [
			"thesystem:stats",
			"thesystem:skills"
		]
	},
```

This step is not optional — `CLAUDE.md` documents that Cardinal Components 5.x crashes at
startup (`IllegalStateException: ... was not registered through mod metadata or plugin`) if a
component id is missing from this array, even though the `cardinal-components` entrypoint
(`ModComponents`) is already registered.

- [ ] **Step 7: Compile and run the full test suite**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL, all existing tests still pass (no new tests in this task).

- [ ] **Step 8: Commit**

```bash
cd "the-system"
git add src/main/java/com/example/thesystem/skill/SkillBehavior.java src/main/java/com/example/thesystem/skill/SkillBehaviorRegistry.java src/main/java/com/example/thesystem/skill/SkillHolder.java src/main/java/com/example/thesystem/skill/SkillHolderImpl.java src/main/java/com/example/thesystem/component/ModComponents.java src/main/resources/fabric.mod.json
git commit -m "$(cat <<'EOF'
Add SkillBehavior/SkillBehaviorRegistry and the SkillHolder component

The Java-level half of the Skills extension point: a registration API for
skill behavior (data alone can't express "what a skill does"), plus
per-player storage for each skill's level/XP.
EOF
)"
```

---

## Task 7: `SkillProgressHandler` — proficiency-through-use

**Files:**
- Create: `src/main/java/com/example/thesystem/skill/SkillProgressHandler.java`

**Interfaces:**
- Consumes: `SkillRegistry.get(String)`, `ModComponents.STATS`/`ModComponents.SKILLS`,
  `SkillXpCurve.levelForTotalXp(int, int)`, `StatHolder.getLevel()`, `SkillHolder.getXp`/`setXp`/`setLevel`.
- Produces: `SkillProgressHandler.awardUseXp(ServerPlayer player, ResourceLocation skillId, LivingEntity target)`,
  called by `SkillUseNetworking` (Task 9) after every successful `SkillBehavior.onUse`.

No automated test — this is server-side glue requiring live `StatHolder`/`SkillHolder` instances,
same as the existing (untested) `LevelUpHandler` it mirrors. Verified by the full build/test suite
not regressing, and later by manual in-game verification (tracked in Task 15's `TODO.md` update).

- [ ] **Step 1: Create `SkillProgressHandler`**

Create `src/main/java/com/example/thesystem/skill/SkillProgressHandler.java`:

```java
package com.example.thesystem.skill;

import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Server-side glue awarding skill XP for successful use, mirroring
 * {@link com.example.thesystem.level.LevelUpHandler}'s total-XP/derived-level pattern: XP is
 * stored cumulatively on {@link SkillHolder}, level is always re-derived from it via
 * {@link SkillXpCurve#levelForTotalXp}, never tracked independently.
 *
 * <p>XP gained scales with the target's level — using a skill on a tougher target grants more,
 * the W System's proficiency-through-use mechanic the user asked for.
 */
public final class SkillProgressHandler {
	/** XP granted per use, multiplied by the target's level. */
	private static final int XP_PER_TARGET_LEVEL = 15;

	private SkillProgressHandler() {
	}

	public static void awardUseXp(ServerPlayer player, ResourceLocation skillId, LivingEntity target) {
		SkillDefinition definition = SkillRegistry.get(skillId.toString());
		if (definition == null) {
			return;
		}

		StatHolder targetStats = ModComponents.STATS.get(target);
		int gain = targetStats.getLevel() * XP_PER_TARGET_LEVEL;

		SkillHolder skills = ModComponents.SKILLS.get(player);
		int newXp = skills.getXp(skillId) + gain;
		skills.setXp(skillId, newXp);
		skills.setLevel(skillId, SkillXpCurve.levelForTotalXp(newXp, definition.maxLevel()));
	}
}
```

- [ ] **Step 2: Compile and run the full test suite**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL, all existing tests still pass.

- [ ] **Step 3: Commit**

```bash
cd "the-system"
git add src/main/java/com/example/thesystem/skill/SkillProgressHandler.java
git commit -m "$(cat <<'EOF'
Add SkillProgressHandler: usage-based skill leveling scaled by target level

Mirrors LevelUpHandler's total-XP/derived-level pattern. Called generically
after every skill use, so any future skill gets this for free.
EOF
)"
```

---

## Task 8: Debug command — `/thesystem debug skill set`

**Files:**
- Modify: `src/main/java/com/example/thesystem/command/DebugCommand.java`

**Interfaces:**
- Consumes: `SkillRegistry.get(String)`, `ModComponents.SKILLS`, `SkillXpCurve.xpToReach(int)`.

No automated test — Brigadier command dispatch needs a live server, same as the existing
(untested) `/thesystem debug stats`. Verified by the full build succeeding and later by manual
in-game verification (Task 15's `TODO.md` update).

- [ ] **Step 1: Add the imports**

In `src/main/java/com/example/thesystem/command/DebugCommand.java`, add:

```java
import com.example.thesystem.skill.SkillDefinition;
import com.example.thesystem.skill.SkillHolder;
import com.example.thesystem.skill.SkillRegistry;
import com.example.thesystem.skill.SkillXpCurve;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceLocationException;
```

- [ ] **Step 2: Register the new subcommand**

Change `onRegister` from:

```java
	private static void onRegister(CommandDispatcher<CommandSourceStack> dispatcher,
			CommandBuildContext buildContext, Commands.CommandSelection selection) {
		dispatcher.register(Commands.literal("thesystem")
				.then(Commands.literal("debug")
						.then(Commands.literal("stats")
								.executes(DebugCommand::runStats))));
	}
```

to:

```java
	private static void onRegister(CommandDispatcher<CommandSourceStack> dispatcher,
			CommandBuildContext buildContext, Commands.CommandSelection selection) {
		dispatcher.register(Commands.literal("thesystem")
				.then(Commands.literal("debug")
						.then(Commands.literal("stats")
								.executes(DebugCommand::runStats))
						.then(Commands.literal("skill")
								.then(Commands.literal("set")
										.then(Commands.argument("skill_id", StringArgumentType.string())
												.then(Commands.argument("level", IntegerArgumentType.integer(1))
														.executes(DebugCommand::runSkillSet)))))));
	}
```

- [ ] **Step 3: Add the `runSkillSet` handler**

Add this method to `DebugCommand`, after `runStats`:

```java
	private static int runSkillSet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		String skillIdString = StringArgumentType.getString(context, "skill_id");
		int requestedLevel = IntegerArgumentType.getInteger(context, "level");

		ResourceLocation skillId;
		try {
			skillId = new ResourceLocation(skillIdString);
		} catch (ResourceLocationException e) {
			context.getSource().sendFailure(Component.literal("Invalid skill id: " + skillIdString));
			return 0;
		}

		SkillDefinition definition = SkillRegistry.get(skillId.toString());
		if (definition == null) {
			context.getSource().sendFailure(Component.literal("Unknown skill id: " + skillId));
			return 0;
		}

		int clampedLevel = Math.min(requestedLevel, definition.maxLevel());
		SkillHolder skills = com.example.thesystem.component.ModComponents.SKILLS.get(player);
		skills.setLevel(skillId, clampedLevel);
		skills.setXp(skillId, SkillXpCurve.xpToReach(clampedLevel));

		int finalLevel = clampedLevel;
		context.getSource().sendSuccess(() -> Component.literal(
				"Set " + skillId + " to level " + finalLevel + " (xp " + skills.getXp(skillId) + ")"), false);
		return 1;
	}
```

- [ ] **Step 4: Compile and run the full test suite**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL, all existing tests still pass.

- [ ] **Step 5: Commit**

```bash
cd "the-system"
git add src/main/java/com/example/thesystem/command/DebugCommand.java
git commit -m "$(cat <<'EOF'
Add /thesystem debug skill set for testing skill progress directly

Mirrors the existing /thesystem debug stats convention. Stands in for the
still-deferred Skill Points economy while testing the new leveling path.
EOF
)"
```

---

## Task 9: Networking + client trigger — the generic "use skill" pipeline

**Files:**
- Create: `src/main/java/com/example/thesystem/network/SkillUseNetworking.java`
- Create: `src/main/java/com/example/thesystem/client/SkillUseTrigger.java`
- Modify: `src/main/java/com/example/thesystem/client/ModKeyBindings.java`
- Modify: `src/main/java/com/example/thesystem/TheSystem.java`
- Modify: `src/main/resources/assets/thesystem/lang/en_us.json`

**Interfaces:**
- Consumes: `SkillBehaviorRegistry.get(ResourceLocation)`, `SkillRegistry.all()`,
  `ModComponents.SKILLS`, `SkillProgressHandler.awardUseXp(...)` (all from Tasks 4, 6, 7).
- Produces: `SkillUseNetworking.USE_SKILL` (packet id), `SkillUseNetworking.registerServerReceiver()`
  (called from `TheSystem.onInitialize`). `SkillUseTrigger.trigger()` (called from the keybind
  tick handler).

No automated test — client input/networking, same as the existing (untested) HUD keybind
handling. Verified by the full build succeeding and later by manual in-game verification (Task
15's `TODO.md` update).

- [ ] **Step 1: Create `SkillUseNetworking`**

Create `src/main/java/com/example/thesystem/network/SkillUseNetworking.java`:

```java
package com.example.thesystem.network;

import com.example.thesystem.TheSystem;
import com.example.thesystem.component.ModComponents;
import com.example.thesystem.skill.SkillBehavior;
import com.example.thesystem.skill.SkillBehaviorRegistry;
import com.example.thesystem.skill.SkillDefinition;
import com.example.thesystem.skill.SkillHolder;
import com.example.thesystem.skill.SkillProgressHandler;
import com.example.thesystem.skill.SkillRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/**
 * C2S {@code use_skill}: the generic trigger pipeline any registered skill runs through — resolve
 * the active skill, run its {@link SkillBehavior}, then award proficiency XP via
 * {@link SkillProgressHandler}. No S2C packet exists for this; a skill's own behavior (e.g. the
 * addon-example's Appraisal) is responsible for messaging the player back, typically via a plain
 * chat message.
 */
public final class SkillUseNetworking {
	public static final ResourceLocation USE_SKILL = TheSystem.id("use_skill");

	private SkillUseNetworking() {
	}

	public static void registerServerReceiver() {
		ServerPlayNetworking.registerGlobalReceiver(USE_SKILL, (server, player, handler, buf, responseSender) -> {
			int targetEntityId = buf.readVarInt();
			server.execute(() -> {
				if (!(player.level().getEntity(targetEntityId) instanceof LivingEntity target)) {
					return;
				}
				ResourceLocation skillId = resolveActiveSkill();
				if (skillId == null) {
					return;
				}
				SkillBehavior behavior = SkillBehaviorRegistry.get(skillId);
				if (behavior == null) {
					return;
				}
				SkillHolder skills = ModComponents.SKILLS.get(player);
				behavior.onUse(player, target, skills.getLevel(skillId));
				SkillProgressHandler.awardUseXp(player, skillId, target);
			});
		});
	}

	/**
	 * v1 limitation: there is no skill-selection UI. With exactly one skill expected to be
	 * registered (the addon-example's Appraisal), this resolves to it directly. Behavior with more
	 * than one registered skill is unspecified — a real selector is future scope.
	 */
	private static ResourceLocation resolveActiveSkill() {
		for (SkillDefinition definition : SkillRegistry.all()) {
			return new ResourceLocation(definition.id());
		}
		return null;
	}
}
```

- [ ] **Step 2: Create `SkillUseTrigger`**

Create `src/main/java/com/example/thesystem/client/SkillUseTrigger.java`:

```java
package com.example.thesystem.client;

import com.example.thesystem.network.SkillUseNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/** Client-side crosshair-target raytrace + C2S send for the generic "use skill" keybind. */
public final class SkillUseTrigger {
	private SkillUseTrigger() {
	}

	public static void trigger() {
		Minecraft client = Minecraft.getInstance();
		HitResult hitResult = client.hitResult;
		if (!(hitResult instanceof EntityHitResult entityHitResult)) {
			return;
		}
		if (!(entityHitResult.getEntity() instanceof LivingEntity target)) {
			return;
		}

		FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
		buf.writeVarInt(target.getId());
		ClientPlayNetworking.send(SkillUseNetworking.USE_SKILL, buf);
	}
}
```

- [ ] **Step 3: Add the keybind**

In `src/main/java/com/example/thesystem/client/ModKeyBindings.java`, add a field after
`navDown`:

```java
	public static KeyMapping useSkill;
```

In `register()`, after the `navDown` assignment, add:

```java
		useSkill = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.thesystem.use_skill", InputConstants.Type.KEYSYM, InputConstants.KEY_V, "category.thesystem"));
```

In the `ClientTickEvents.END_CLIENT_TICK.register` block, after the `navDown` `while` loop, add:

```java
			while (useSkill.consumeClick()) {
				SkillUseTrigger.trigger();
			}
```

- [ ] **Step 4: Add the lang entry**

In `src/main/resources/assets/thesystem/lang/en_us.json`, add a new key after
`"key.thesystem.nav_down"`:

```json
  "key.thesystem.use_skill": "Use Skill",
```

- [ ] **Step 5: Wire registration into `TheSystem.java`**

In `src/main/java/com/example/thesystem/TheSystem.java`, add imports:

```java
import com.example.thesystem.network.SkillUseNetworking;
import com.example.thesystem.skill.SkillRegistry;
```

In `onInitialize()`, add these two calls alongside the existing registry/networking registrations
(near `DerivedStatRegistry.register();` and `ModNetworking.registerServerReceivers();`):

```java
		SkillRegistry.register();
```

and

```java
		SkillUseNetworking.registerServerReceiver();
```

- [ ] **Step 6: JSON-lint the changed lang file**

Run: `cd "the-system" && python3 -c "import json,glob;[json.load(open(f)) for f in glob.glob('src/main/resources/**/*.json', recursive=True)]"`
Expected: no output (success).

- [ ] **Step 7: Compile and run the full test suite**

Run: `cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL, all existing tests still pass.

- [ ] **Step 8: Commit**

```bash
cd "the-system"
git add src/main/java/com/example/thesystem/network/SkillUseNetworking.java src/main/java/com/example/thesystem/client/SkillUseTrigger.java src/main/java/com/example/thesystem/client/ModKeyBindings.java src/main/java/com/example/thesystem/TheSystem.java src/main/resources/assets/thesystem/lang/en_us.json
git commit -m "$(cat <<'EOF'
Wire the generic skill-use trigger: keybind, crosshair raytrace, C2S packet

Resolves the active skill, runs its SkillBehavior, then awards proficiency
XP. v1 auto-resolves to whichever single skill is registered (documented
limitation — no selection UI yet).
EOF
)"
```

---

## Task 10: Scaffold the `addon-example` Gradle project

**Files:**
- Create: `addon-example/settings.gradle`
- Create: `addon-example/gradle.properties`
- Create: `addon-example/build.gradle`
- Create: `addon-example/gradlew`, `addon-example/gradlew.bat`, `addon-example/gradle/wrapper/gradle-wrapper.properties`, `addon-example/gradle/wrapper/gradle-wrapper.jar` (copied from `the-system`)
- Create: `addon-example/src/main/resources/fabric.mod.json`
- Create: `addon-example/src/main/resources/data/exampleaddon/skills/appraisal.json`
- Create: `addon-example/src/main/java/com/example/exampleaddon/ExampleAddon.java`

**Interfaces:**
- Consumes: the `thesystem` Maven artifact (`com.example:thesystem:1.0.0`), published to
  `mavenLocal()` in Step 1 below.
- Produces: a buildable, independent Fabric mod project depending on `thesystem`. Later tasks
  (11-13) add real content on top of this scaffold.

This task's deliverable is "the project builds," verified directly by Gradle — no unit tests yet
(those start in Task 11).

- [ ] **Step 1: Build and publish `thesystem` to the local Maven repository**

`addon-example` depends on the real `thesystem` build output, so it must exist first:

```bash
cd "the-system"
JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew publishToMavenLocal
```

Expected: BUILD SUCCESSFUL. This publishes to `~/.m2/repository/com/example/thesystem/1.0.0/`
using the `maven-publish` plugin already configured in `the-system/build.gradle` — no changes
needed there.

- [ ] **Step 2: Create the sibling directory and copy the Gradle wrapper**

```bash
cd "the-system/.."
mkdir -p addon-example
cp -r the-system/gradle addon-example/gradle
cp the-system/gradlew addon-example/gradlew
cp the-system/gradlew.bat addon-example/gradlew.bat
chmod +x addon-example/gradlew
```

- [ ] **Step 3: Create `settings.gradle`**

Create `addon-example/settings.gradle`:

```groovy
pluginManagement {
	repositories {
		maven {
			name = 'Fabric'
			url = 'https://maven.fabricmc.net/'
		}
		mavenCentral()
		gradlePluginPortal()
	}
}

rootProject.name = 'exampleaddon'
```

- [ ] **Step 4: Create `gradle.properties`**

Create `addon-example/gradle.properties`:

```properties
org.gradle.jvmargs=-Xmx1G
org.gradle.parallel=true
org.gradle.configuration-cache=false

minecraft_version=1.20.1
loader_version=0.19.3
loom_version=1.17-SNAPSHOT

mod_version=1.0.0
maven_group=com.example.exampleaddon

fabric_api_version=0.92.11+1.20.1
cardinal_components_version=5.2.2

# The version of thesystem this addon was built and published against (see Task 10, Step 1).
thesystem_version=1.0.0
```

- [ ] **Step 5: Create `build.gradle`**

Create `addon-example/build.gradle`:

```groovy
plugins {
	id 'net.fabricmc.fabric-loom-remap' version "${loom_version}"
}

version = project.mod_version
group = project.maven_group

repositories {
	mavenLocal()
	maven {
		name = 'Ladysnake Mods'
		url = 'https://maven.ladysnake.org/releases'
	}
}

loom {
	mods {
		"exampleaddon" {
			sourceSet sourceSets.main
		}
	}
}

dependencies {
	minecraft "com.mojang:minecraft:${project.minecraft_version}"
	mappings loom.officialMojangMappings()
	modImplementation "net.fabricmc:fabric-loader:${project.loader_version}"
	modImplementation "net.fabricmc.fabric-api:fabric-api:${project.fabric_api_version}"

	modImplementation "dev.onyxstudios.cardinal-components-api:cardinal-components-base:${project.cardinal_components_version}"
	modImplementation "dev.onyxstudios.cardinal-components-api:cardinal-components-entity:${project.cardinal_components_version}"

	// The core mod this addon extends — published to mavenLocal() by `the-system`'s own
	// `publishToMavenLocal` task (see Task 10, Step 1 of the plan this was built from).
	modImplementation "com.example:thesystem:${project.thesystem_version}"

	testImplementation platform('org.junit:junit-bom:5.10.2')
	testImplementation 'org.junit.jupiter:junit-jupiter'
	testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}

test {
	useJUnitPlatform()
}

processResources {
	def version = project.version
	inputs.property "version", version

	filesMatching("fabric.mod.json") {
		expand "version": version
	}
}

tasks.withType(JavaCompile).configureEach {
	it.options.release = 17
}

java {
	withSourcesJar()
	sourceCompatibility = JavaVersion.VERSION_17
	targetCompatibility = JavaVersion.VERSION_17
}
```

- [ ] **Step 6: Create `fabric.mod.json`**

Create `addon-example/src/main/resources/fabric.mod.json`:

```json
{
	"schemaVersion": 1,
	"id": "exampleaddon",
	"version": "${version}",
	"name": "Example Addon: Appraisal",
	"description": "A worked example third-party addon for the System, adding one skill (Appraisal) via the SkillRegistry/SkillBehaviorRegistry addon API. See docs/ADDONS.md in the the-system repo.",
	"authors": [
		"You"
	],
	"contact": {},
	"license": "CC0-1.0",
	"environment": "*",
	"entrypoints": {
		"main": [
			"com.example.exampleaddon.ExampleAddon"
		]
	},
	"depends": {
		"fabricloader": ">=0.19.3",
		"minecraft": "~1.20.1",
		"java": ">=17",
		"fabric-api": "*",
		"thesystem": "*"
	}
}
```

- [ ] **Step 7: Create the skill data file**

Create `addon-example/src/main/resources/data/exampleaddon/skills/appraisal.json`:

```json
{
  "name": "Appraisal",
  "description": "Reveals more information about a creature the higher its level grows. Inspired by the W System.",
  "max_level": 10
}
```

- [ ] **Step 8: Create the mod entrypoint stub**

Create `addon-example/src/main/java/com/example/exampleaddon/ExampleAddon.java`:

```java
package com.example.exampleaddon;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ExampleAddon implements ModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("exampleaddon");

	@Override
	public void onInitialize() {
		LOGGER.info("exampleaddon initializing");
	}
}
```

- [ ] **Step 9: JSON-lint the new data files**

Run: `cd "addon-example" && python3 -c "import json,glob;[json.load(open(f)) for f in glob.glob('src/main/resources/**/*.json', recursive=True)]"`
Expected: no output (success).

- [ ] **Step 10: Build the addon project**

Run: `cd "addon-example" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL — confirms the `mavenLocal()` dependency on `thesystem` resolves and
the scaffold compiles.

- [ ] **Step 11: Commit both repositories**

`addon-example` is a separate project — commit it separately from `the-system` (no `git init` yet,
so initialize it as its own repo, matching how `the-system` itself is a standalone repo):

```bash
cd "addon-example"
git init
cat > .gitignore <<'EOF'
build/
.gradle/
run/
EOF
git add .
git commit -m "$(cat <<'EOF'
Scaffold exampleaddon: a standalone addon mod depending on thesystem

Builds against thesystem published to mavenLocal(). No real content yet —
just proves the cross-project dependency and Fabric mod loading work.
EOF
)"
```

---

## Task 11: `MobSnapshot` + `AppraisalBehavior.describe()` — pure tiered logic

**Files:**
- Create: `addon-example/src/main/java/com/example/exampleaddon/MobSnapshot.java`
- Create: `addon-example/src/main/java/com/example/exampleaddon/AppraisalBehavior.java`
- Create: `addon-example/src/test/java/com/example/exampleaddon/AppraisalBehaviorTest.java`

**Interfaces:**
- Produces: `record MobSnapshot(String name, int level, double currentHealth, double maxHealth,
  double vitality, double strength, double dexterity, double defense, double luck,
  Map<String, Double> derivedStats)`. `AppraisalBehavior.describe(int level, MobSnapshot snapshot) -> List<String>`
  (package-private, pure — consumed by `AppraisalBehavior.onUse` in Task 12 and directly by this
  task's tests).

- [ ] **Step 1: Write the failing tests**

Create `addon-example/src/test/java/com/example/exampleaddon/AppraisalBehaviorTest.java`:

```java
package com.example.exampleaddon;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppraisalBehaviorTest {
	private static MobSnapshot testSnapshot() {
		return new MobSnapshot("Zombie", 5, 12.0, 20.0, 10.0, 8.0, 6.0, 4.0, 2.0,
				Map.of("thesystem:stealth", 42.0));
	}

	@Test
	void level1ShowsOnlyName() {
		List<String> lines = AppraisalBehavior.describe(1, testSnapshot());
		assertEquals(List.of("Zombie"), lines);
	}

	@Test
	void level2AddsLevel() {
		List<String> lines = AppraisalBehavior.describe(2, testSnapshot());
		assertEquals(List.of("Zombie", "Level: 5"), lines);
	}

	@Test
	void level3AddsHealth() {
		List<String> lines = AppraisalBehavior.describe(3, testSnapshot());
		assertTrue(lines.contains("HP: 12.0/20.0"));
	}

	@Test
	void level8RevealsAllPrimaryStatsButNoDerived() {
		List<String> lines = AppraisalBehavior.describe(8, testSnapshot());
		assertTrue(lines.contains("Luck: 2.0"));
		assertTrue(lines.stream().noneMatch(line -> line.contains("stealth")));
	}

	@Test
	void level9AddsDerivedStats() {
		List<String> lines = AppraisalBehavior.describe(9, testSnapshot());
		assertTrue(lines.stream().anyMatch(line -> line.contains("thesystem:stealth") && line.contains("42.0")));
	}

	@Test
	void level10AddsClosingLine() {
		List<String> lines = AppraisalBehavior.describe(10, testSnapshot());
		assertEquals("-- Fully appraised. --", lines.get(lines.size() - 1));
	}

	@Test
	void higherLevelsAreCumulative() {
		List<String> level5Lines = AppraisalBehavior.describe(5, testSnapshot());
		List<String> level4Lines = AppraisalBehavior.describe(4, testSnapshot());
		assertTrue(level5Lines.containsAll(level4Lines));
	}
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd "addon-example" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.exampleaddon.AppraisalBehaviorTest"`
Expected: FAIL to compile — `MobSnapshot`/`AppraisalBehavior` don't exist yet.

- [ ] **Step 3: Create `MobSnapshot`**

Create `addon-example/src/main/java/com/example/exampleaddon/MobSnapshot.java`:

```java
package com.example.exampleaddon;

import java.util.Map;

/** Pure, Minecraft-free snapshot of everything Appraisal can reveal about a target. */
public record MobSnapshot(
		String name,
		int level,
		double currentHealth,
		double maxHealth,
		double vitality,
		double strength,
		double dexterity,
		double defense,
		double luck,
		Map<String, Double> derivedStats
) {
}
```

- [ ] **Step 4: Create `AppraisalBehavior` with `describe()`**

Create `addon-example/src/main/java/com/example/exampleaddon/AppraisalBehavior.java`:

```java
package com.example.exampleaddon;

import com.example.thesystem.skill.SkillBehavior;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The worked example addon skill: reveals progressively more information about a target as the
 * player's Appraisal level rises, W-System style. {@link #describe} is pure (no Minecraft classes
 * in its signature) so the tier logic is directly unit-testable; {@link #onUse} (added in a later
 * task) is the thin Minecraft-facing wrapper around it.
 */
public final class AppraisalBehavior implements SkillBehavior {
	@Override
	public void onUse(ServerPlayer player, LivingEntity target, int level) {
		// Wired in Task 12.
	}

	static List<String> describe(int level, MobSnapshot snapshot) {
		List<String> lines = new ArrayList<>();
		lines.add(snapshot.name());
		if (level >= 2) {
			lines.add("Level: " + snapshot.level());
		}
		if (level >= 3) {
			lines.add(String.format("HP: %.1f/%.1f", snapshot.currentHealth(), snapshot.maxHealth()));
		}
		if (level >= 4) {
			lines.add("Vitality: " + snapshot.vitality());
		}
		if (level >= 5) {
			lines.add("Strength: " + snapshot.strength());
		}
		if (level >= 6) {
			lines.add("Dexterity: " + snapshot.dexterity());
		}
		if (level >= 7) {
			lines.add("Defense: " + snapshot.defense());
		}
		if (level >= 8) {
			lines.add("Luck: " + snapshot.luck());
		}
		if (level >= 9) {
			for (Map.Entry<String, Double> entry : snapshot.derivedStats().entrySet()) {
				lines.add(entry.getKey() + ": " + entry.getValue());
			}
		}
		if (level >= 10) {
			lines.add("-- Fully appraised. --");
		}
		return lines;
	}
}
```

Note: `onUse` is a no-op placeholder in this task — Task 12 fills it in. This is acceptable here
(not a "no placeholders" violation) because the task's actual deliverable, `describe()`, is
complete and fully tested; `onUse` simply doesn't exist as working code until its own task.

- [ ] **Step 5: Run tests to verify they pass**

Run: `cd "addon-example" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.exampleaddon.AppraisalBehaviorTest"`
Expected: PASS (7 tests)

- [ ] **Step 6: Build the whole project to confirm no regression**

Run: `cd "addon-example" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL

- [ ] **Step 7: Commit**

```bash
cd "addon-example"
git add src/main/java/com/example/exampleaddon/MobSnapshot.java src/main/java/com/example/exampleaddon/AppraisalBehavior.java src/test/java/com/example/exampleaddon/AppraisalBehaviorTest.java
git commit -m "$(cat <<'EOF'
Add MobSnapshot and AppraisalBehavior.describe(): the pure tiered reveal logic

10-tier cumulative reveal (name -> level -> HP -> primary stats -> derived
stats -> closing line), unit-tested with no Minecraft classes involved.
EOF
)"
```

---

## Task 12: Wire `AppraisalBehavior.onUse()` and register it

**Files:**
- Modify: `addon-example/src/main/java/com/example/exampleaddon/AppraisalBehavior.java`
- Modify: `addon-example/src/main/java/com/example/exampleaddon/ExampleAddon.java`

**Interfaces:**
- Consumes: `com.example.thesystem.component.ModComponents.STATS`,
  `com.example.thesystem.component.StatHolder` (`getLevel()`, `getStat(PrimaryStat)`,
  `getDerivedStat(String)`), `com.example.thesystem.stat.PrimaryStat`,
  `com.example.thesystem.stat.DerivedStatRegistry.all()`,
  `com.example.thesystem.stat.DerivedStatDefinition.id()`,
  `com.example.thesystem.skill.SkillBehaviorRegistry.register(ResourceLocation, SkillBehavior)`.

No new automated test — this is the Minecraft-facing glue around the already-tested `describe()`,
same category as `SkillProgressHandler`/`SkillUseNetworking` in the core mod (untestable without a
live server, verified by build success + later manual verification).

- [ ] **Step 1: Implement `onUse` and a snapshot builder**

In `addon-example/src/main/java/com/example/exampleaddon/AppraisalBehavior.java`, add these
imports:

```java
import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import com.example.thesystem.stat.DerivedStatDefinition;
import com.example.thesystem.stat.DerivedStatRegistry;
import com.example.thesystem.stat.PrimaryStat;
import net.minecraft.network.chat.Component;

import java.util.HashMap;
```

Replace the placeholder `onUse` body:

```java
	@Override
	public void onUse(ServerPlayer player, LivingEntity target, int level) {
		// Wired in Task 12.
	}
```

with:

```java
	@Override
	public void onUse(ServerPlayer player, LivingEntity target, int level) {
		MobSnapshot snapshot = snapshotOf(target);
		for (String line : describe(level, snapshot)) {
			player.sendSystemMessage(Component.literal(line));
		}
	}

	private static MobSnapshot snapshotOf(LivingEntity target) {
		StatHolder stats = ModComponents.STATS.get(target);

		Map<String, Double> derived = new HashMap<>();
		for (DerivedStatDefinition definition : DerivedStatRegistry.all()) {
			derived.put(definition.id(), stats.getDerivedStat(definition.id()));
		}

		return new MobSnapshot(
				target.getName().getString(),
				stats.getLevel(),
				target.getHealth(),
				target.getMaxHealth(),
				stats.getStat(PrimaryStat.VITALITY),
				stats.getStat(PrimaryStat.STRENGTH),
				stats.getStat(PrimaryStat.DEXTERITY),
				stats.getStat(PrimaryStat.DEFENSE),
				stats.getStat(PrimaryStat.LUCK),
				derived);
	}
```

- [ ] **Step 2: Register the behavior in `ExampleAddon`**

In `addon-example/src/main/java/com/example/exampleaddon/ExampleAddon.java`, add imports:

```java
import com.example.thesystem.skill.SkillBehaviorRegistry;
import net.minecraft.resources.ResourceLocation;
```

Change `onInitialize()` from:

```java
	@Override
	public void onInitialize() {
		LOGGER.info("exampleaddon initializing");
	}
```

to:

```java
	@Override
	public void onInitialize() {
		LOGGER.info("exampleaddon initializing");
		SkillBehaviorRegistry.register(new ResourceLocation("exampleaddon", "appraisal"), new AppraisalBehavior());
	}
```

- [ ] **Step 3: Run the existing tests to confirm no regression**

Run: `cd "addon-example" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test`
Expected: PASS (the 7 `AppraisalBehaviorTest` tests from Task 11, unaffected by this change)

- [ ] **Step 4: Build the whole project**

Run: `cd "addon-example" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**

```bash
cd "addon-example"
git add src/main/java/com/example/exampleaddon/AppraisalBehavior.java src/main/java/com/example/exampleaddon/ExampleAddon.java
git commit -m "$(cat <<'EOF'
Wire AppraisalBehavior.onUse() and register it with SkillBehaviorRegistry

Builds a MobSnapshot from the target's real StatHolder, runs it through the
already-tested describe() tiers, and sends the result as chat lines.
EOF
)"
```

---

## Task 13: `addon-example/README.md`

**Files:**
- Create: `addon-example/README.md`

**Interfaces:** None — documentation only.

- [ ] **Step 1: Write the README**

Create `addon-example/README.md`:

```markdown
# exampleaddon — a worked example addon for the System

A small, real, buildable Fabric mod demonstrating how a third-party addon extends
[the System](../the-system) without touching its source. Read this alongside
`the-system/docs/ADDONS.md`, the main addon guide — this file explains what each piece of
*this specific example* does.

## What it adds

One skill, **Appraisal**: point your crosshair at a mob and press the "Use Skill" key
(unbound by default — set it in Controls) to reveal information about it. How much you learn
depends on your Appraisal level (1-10): name only at level 1, building up to a full stat
breakdown by level 10. Using the skill also levels it up — more XP for using it on higher-level
targets, exactly like the System's own player leveling.

Since there's no Skill Points economy yet to unlock a skill "for real," use
`/thesystem debug skill set exampleaddon:appraisal <level>` to set your starting level for
testing.

## File-by-file

- `build.gradle` / `settings.gradle` / `gradle.properties` — a standard Fabric Loom project,
  depending on `thesystem` via `mavenLocal()` (see the parent plan's Task 10 for how that gets
  published) rather than a Gradle subproject — this mirrors how a real, independently-versioned
  addon mod would actually depend on the System.
- `src/main/resources/fabric.mod.json` — declares `"thesystem": "*"` under `depends`, so Fabric
  Loader refuses to load this addon without the core mod present.
- `src/main/resources/data/exampleaddon/skills/appraisal.json` — the skill's *data*: display
  name, description, and `max_level`. Loaded by the System's own `SkillRegistry` — this addon
  never touches that class, it just ships a file under its own namespace
  (`data/exampleaddon/...`, matching this mod's id) and the cross-namespace scan picks it up
  automatically.
- `src/main/java/.../MobSnapshot.java` — a plain data record with no Minecraft types, holding
  everything Appraisal might reveal about a target.
- `src/main/java/.../AppraisalBehavior.java` — implements the System's `SkillBehavior`
  interface. `describe(level, snapshot)` is the pure, unit-tested tier logic (what to reveal at
  each level); `onUse(...)` is the thin Minecraft-facing wrapper that builds a `MobSnapshot` from
  the real target and sends the result as chat messages.
- `src/main/java/.../ExampleAddon.java` — the mod's entrypoint. The one line that matters:
  `SkillBehaviorRegistry.register(new ResourceLocation("exampleaddon", "appraisal"), new AppraisalBehavior())`
  — this is the entire addon-side Java API surface needed to plug a new skill in.
- `src/test/java/.../AppraisalBehaviorTest.java` — tests `describe()` directly, with no
  Minecraft classes and no `runClient`, the same headless-testing approach `the-system` itself
  uses throughout.

## Building

```bash
# thesystem must be published to mavenLocal() first — from the-system/:
JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew publishToMavenLocal

# then, from this directory:
JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build
```

The built jar lands in `build/libs/`. Manual in-game verification (the keybind flow, chat output,
and leveling) needs a real client and hasn't been done in this environment — same limitation
documented in `the-system/TODO.md`.
```

- [ ] **Step 2: Commit**

```bash
cd "addon-example"
git add README.md
git commit -m "$(cat <<'EOF'
Add addon-example README explaining what each file does and why
EOF
)"
```

---

## Task 14: `docs/ADDONS.md` — the main addon guide

**Files:**
- Create: `the-system/docs/ADDONS.md`

**Interfaces:** None — documentation only.

- [ ] **Step 1: Write the guide**

Create `the-system/docs/ADDONS.md`:

```markdown
# Extending the System

The System ships four extension points for addon mods. Three are pure JSON, cross-namespace
scanned so your addon's ids never collide with the core mod's. The fourth (Skills) additionally
needs a small Java registration call, since "what a skill does" can't be expressed as data.

A complete, buildable worked example lives in the sibling `addon-example/` project — it adds one
real skill (Appraisal) end-to-end and is referenced throughout this guide.

## The shared convention: namespace-scanned JSON

`classes/`, `derived_stats/`, `requirements/`, and `skills/` are all loaded the same way vanilla
loads recipes or loot tables: every installed mod's `data/<namespace>/<type>/*.json` files are
scanned together, and each definition's id is the full `namespace:path` (e.g.
`exampleaddon:appraisal`, never just `appraisal`). This means your addon can add new content
under **your own mod's namespace** without editing any of the System's own files and without any
risk of id collision — the reload listener doesn't care which mod a file came from.

A malformed or incomplete entry (missing required field, unknown stat name, bad JSON syntax) is
logged and skipped — it never crashes the reload, and never silently loads with wrong behavior.
This is verified by direct unit tests on every registry's `parse` method (see e.g.
`RequirementRegistryTest`, `ClassRegistryTest`, `DerivedStatRegistryTest`, `SkillRegistryTest`),
not just assumed.

## Classes: `data/<namespace>/classes/*.json`

A class biases (never locks) a character's starting stats, and picks a spawn biome.

```json
{
  "name": "Vanguard",
  "description": "A frontline bruiser, rolled tough and strong.",
  "primary_stats": {
    "vitality":  { "base": 14, "variance": 0.20 },
    "strength":  { "base": 16, "variance": 0.20 },
    "dexterity": { "base": 8,  "variance": 0.15 },
    "defense":   { "base": 14, "variance": 0.20 },
    "luck":      { "base": 8,  "variance": 0.15 }
  },
  "spawn_biome": { "biome_tag": "minecraft:is_mountain" }
}
```

- `primary_stats` must list all five stats (`vitality`, `strength`, `dexterity`, `defense`,
  `luck`) — each rolls uniformly within `base * (1 ± variance)` at character creation.
- `spawn_biome.biome_tag` is any biome tag id, vanilla or modded.

## Derived stats: `data/<namespace>/derived_stats/*.json`

A derived stat is a live proportional-share combination of primary stats — an input that's
disproportionately larger than its siblings dominates the result automatically, not a static
weighted average.

```json
{
  "inputs": [
    { "stat": "dexterity", "base_weight": 0.6 },
    { "stat": "luck",      "base_weight": 0.4 }
  ],
  "scale": 100,
  "description": "How well you avoid detection."
}
```

- Each `inputs[].stat` must be a real primary stat key (`vitality`, `strength`, `dexterity`,
  `defense`, `luck`) — an unknown key fails to parse and is skipped, logged.
- `scale` is optional, defaulting to `1.0`.

## Requirements: `data/<namespace>/requirements/*.json`

A requirement gates breaking a specific block behind one or more conditions (OR'd together),
optionally with a Luck-based probabilistic bypass on top.

```json
{
  "target": { "type": "block", "id": "minecraft:diamond_ore" },
  "conditions": [
    { "stat": "level",    "min": 80 },
    { "stat": "strength", "min": 500 }
  ],
  "luck_bypass": { "enabled": true, "luck_threshold": 1000 }
}
```

- Each `conditions[].stat` must be either the special value `"level"` or a real primary stat key
  — this is validated at load time (an unknown value like a typo'd stat name fails to parse and
  is skipped, logged), so a mistake can never silently produce a gate that just never opens.
- `luck_bypass` is optional. When enabled, the bypass chance is
  `min(1, playerLuck / luck_threshold)`, rolled independently of the hard gate.
- v1 only supports one requirement per block id (last-loaded wins on a collision) and only a
  block target — other target kinds aren't built yet.

## Skills: `data/<namespace>/skills/*.json` + Java behavior registration

This is the one extension point that needs code, not just data, because "what a skill does" is
inherently behavior. The core mod ships this framework **empty** — no built-in skills — precisely
so the pattern below is exactly what an addon does too, not a special core-only path.

### 1. Declare the skill's metadata

```json
{
  "name": "Appraisal",
  "description": "Reveals more information about a creature the higher its level grows.",
  "max_level": 10
}
```

Place this at `data/<your-namespace>/skills/<your_skill_id>.json`. `max_level` is yours to choose
per skill — there's no shared cap like the player level's 99.

### 2. Register what the skill does

```java
public interface SkillBehavior {
    void onUse(ServerPlayer player, LivingEntity target, int level);
}
```

Implement `SkillBehavior`, then register it from your mod's own `ModInitializer`:

```java
SkillBehaviorRegistry.register(
    new ResourceLocation("yournamespace", "your_skill_id"),
    new YourSkillBehavior());
```

That's the entire addon-side API surface. `onUse` receives the player, the target they used the
skill on, and their current level in that skill (1 through your `max_level`).

### 3. What you get for free

- **Storage**: every player implicitly has every registered skill at level 1, 0 XP — there's no
  "locked/unlocked" state yet (acquiring a skill for the first time is deferred to a future Skill
  Points economy).
- **Proficiency-through-use**: the framework automatically awards XP after every successful
  `onUse` call, scaled by the target's level (a tougher target grants more), and re-derives the
  skill's level from total XP the same way the player's own level is derived from total XP. You
  don't implement any of this yourself.
- **Triggering**: a generic keybind raytraces the player's crosshair target and sends a C2S
  packet; the server resolves the active skill and calls your `onUse`.

  **v1 limitation:** there's no skill-selection UI yet. The trigger resolves to whichever single
  skill is registered — correct as long as exactly one exists (true for the worked example, since
  it's the only skill in the ecosystem right now). Behavior with more than one registered skill is
  unspecified; a real selector is future scope.
- **Testing without the grind**: `/thesystem debug skill set <skill_id> <level>` sets your own
  level/XP directly, for testing without playing through the real proficiency curve.

### The worked example

`addon-example/` is a complete, separate, buildable Fabric mod implementing exactly the steps
above for one skill (Appraisal). Read its `README.md` for a file-by-file walkthrough, and
`AppraisalBehavior.java` for a real `SkillBehavior` implementation, including the pattern of
keeping the "what to reveal" tier logic (`describe()`) pure and unit-tested separately from the
Minecraft-facing `onUse()` wrapper around it.

## What's still hardcoded (not addon-extensible yet)

A few systems are real but not (yet) addon hooks — extending them means editing the System's own
source, not adding a data file or a registration call:

- **XP sources** (`XpSources.java`) — currently just combat kills and block mining, flat amounts.
- **Stat → combat attribute mapping** (`AttributeEffectFormula.java`) — the four combat stats'
  effect on vanilla attributes (max health, attack damage, armor, attack speed) is a fixed
  mapping.
- **Requirement condition *types*** — conditions are always "a stat at or above a minimum"; no
  other condition shapes exist.

These may become real extension points in a future pass; this one deliberately left them alone.
```

- [ ] **Step 2: Commit**

```bash
cd "the-system"
git add docs/ADDONS.md
git commit -m "$(cat <<'EOF'
Add docs/ADDONS.md: the addon-author guide for all four extension points

Covers the shared namespace-scanning JSON convention, per-type schemas,
and the Skills framework's data+Java registration pattern, using the
addon-example project's Appraisal skill as the worked reference throughout.
EOF
)"
```

---

## Task 15: Wrap-up — README link, CHANGELOG entry, TODO manual-verification list

**Files:**
- Modify: `the-system/README.md`
- Modify: `the-system/CHANGELOG.md`
- Modify: `the-system/TODO.md`

**Interfaces:** None — documentation only.

- [ ] **Step 1: Link `docs/ADDONS.md` from the README**

In `the-system/README.md`, change:

```markdown
See:
- [`CHANGELOG.md`](CHANGELOG.md) — what's been built so far
- [`TODO.md`](TODO.md) — what's left, tracked in one place
- [`CLAUDE.md`](CLAUDE.md) — detailed developer/architecture notes (build steps, verified API
  gotchas, design rationale)
```

to:

```markdown
See:
- [`CHANGELOG.md`](CHANGELOG.md) — what's been built so far
- [`TODO.md`](TODO.md) — what's left, tracked in one place
- [`CLAUDE.md`](CLAUDE.md) — detailed developer/architecture notes (build steps, verified API
  gotchas, design rationale)
- [`docs/ADDONS.md`](docs/ADDONS.md) — how to extend this mod from your own addon (classes,
  derived stats, requirements, and the Skills framework), with a complete worked example
```

- [ ] **Step 2: Add a CHANGELOG entry**

In `the-system/CHANGELOG.md`, add a new section right after the intro paragraph (before the
existing `## 2026-07-27 — 2026-07-28: HUD rework` entry), so newest stays first:

```markdown
## 2026-07-30: Addon extensibility hardening, Skills framework, and docs

Audited and documented the three existing data-driven extension points (`classes/`,
`derived_stats/`, `requirements/`), added a fourth (`skills/`), and built a real standalone addon
mod proving the whole pattern end-to-end. See
`docs/superpowers/specs/2026-07-30-addon-extensibility-design.md` and
`docs/superpowers/plans/2026-07-30-addon-extensibility-plan.md`.

**Fixed:**
- `RequirementRegistry` now validates a requirement's stat name at load time. Previously a
  typo'd stat name parsed successfully and then silently never matched at runtime — now it fails
  loudly and is skipped, matching `ClassRegistry`/`DerivedStatRegistry`'s existing behavior.

**Added:**
- A new Skills extension point: `SkillRegistry` (JSON metadata) + `SkillBehaviorRegistry` (Java
  behavior registration) + `SkillHolder` (per-player level/XP storage). Core ships this
  framework empty — no built-in skills.
- Proficiency-through-use leveling: using a skill grants it XP scaled by the target's level,
  re-deriving the skill's level from total XP the same way the player's own level works
  (`SkillXpCurve`/`SkillProgressHandler`). Inspired by the W System.
- A generic "use skill" pipeline: a new keybind raytraces the crosshair target and triggers
  whichever skill is registered, via a new C2S packet.
- `/thesystem debug skill set <skill_id> <level>` for testing skill progress directly.
- `addon-example/` — a real, separate, buildable Fabric mod (its own repo, sibling to this one)
  implementing one worked-example skill, Appraisal: a 10-level, cumulative mob-info reveal.
- `docs/ADDONS.md` — the addon-author guide covering all four extension points.
- Unit test coverage for every data-driven registry's `parse` method (`RequirementRegistryTest`,
  `ClassRegistryTest`, `DerivedStatRegistryTest`, `SkillRegistryTest`), plus `SkillXpCurveTest`
  and `AppraisalBehaviorTest` (in `addon-example`).

**Deferred (see `TODO.md`):** the rest of the W-System Skill Points economy (how a skill is first
unlocked, purchase costs, evolution), new addon hooks for XP sources/attribute effects/requirement
condition types, a skill-selection UI, and the separately-noted "dev/super mode" idea.
```

- [ ] **Step 3: Add manual-verification entries to `TODO.md`**

In `the-system/TODO.md`, in the `## Manual in-game verification` section, add these bullets at
the end of the existing list:

```markdown
- The Skills framework end-to-end: pressing the "Use Skill" keybind (unbound by default — set it
  in Controls) while looking at a mob sends the tiered Appraisal chat message from
  `addon-example`, and repeated use visibly raises the Appraisal level over time (check via
  `/thesystem debug skill set exampleaddon:appraisal <level>` to fast-forward, and confirm the
  chat output's tier count matches the level set).
- `addon-example` loading correctly as a genuinely separate mod alongside `thesystem` in the same
  Fabric instance (both jars in `mods/`), including Fabric Loader enforcing the `"thesystem": "*"`
  dependency (removing `thesystem-*.jar` should make Fabric Loader refuse to launch with
  `exampleaddon` present).
```

- [ ] **Step 4: JSON-lint check (no JSON changed, but confirm nothing else broke)**

Run: `cd "the-system" && python3 -c "import json,glob;[json.load(open(f)) for f in glob.glob('src/main/resources/**/*.json', recursive=True)]"`
Expected: no output (success).

- [ ] **Step 5: Final full build of both projects**

```bash
cd "the-system" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build
cd "../addon-example" && JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build
```

Expected: both BUILD SUCCESSFUL.

- [ ] **Step 6: Commit**

```bash
cd "the-system"
git add README.md CHANGELOG.md TODO.md
git commit -m "$(cat <<'EOF'
Document the addon-extensibility work in README/CHANGELOG/TODO

Links docs/ADDONS.md from the README, records what shipped in CHANGELOG,
and adds the new manual-in-game-verification items (keybind flow,
addon-example loading as a genuinely separate mod) to TODO.
EOF
)"
```

---

## Self-Review Notes

**Spec coverage:** Part 1 (hardening) → Tasks 1-3. Part 2 (Skills framework, including
proficiency-through-use) → Tasks 4-9. Part 3 (`addon-example`) → Tasks 10-13. Part 4
(`docs/ADDONS.md`) → Task 14. Wrap-up documentation (README/CHANGELOG/TODO, matching this
project's established convention) → Task 15. Every spec section maps to at least one task.

**Placeholder scan:** No "TBD"/"TODO"/"implement later" markers. The one intentional stub
(`AppraisalBehavior.onUse` in Task 11) is explicitly called out as filled in by the very next
task, not left dangling.

**Type consistency:** `SkillDefinition`, `SkillHolder`, `SkillBehavior`, `SkillBehaviorRegistry`,
`SkillXpCurve`, `SkillProgressHandler`, `SkillUseNetworking`, `SkillUseTrigger`, `MobSnapshot`,
and `AppraisalBehavior` are each defined exactly once (Tasks 4, 5, 6, 7, 9, 11) and referenced
with matching signatures in every later task that consumes them.
