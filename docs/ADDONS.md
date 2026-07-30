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

A malformed or incomplete entry (missing required field, bad JSON syntax) is logged and skipped —
it never crashes the reload. More specifically: required fields and enum-like values (primary
stat keys, the special `level` key) are validated at load time, and a mismatch fails loudly and
is skipped rather than silently loading with wrong behavior. This is verified by direct unit
tests on every registry's `parse` method (see e.g. `RequirementRegistryTest`, `ClassRegistryTest`,
`DerivedStatRegistryTest`, `SkillRegistryTest`), not just assumed.

Id *references* to other things — biome tags, block ids — are a different story: they are **not**
resolved against real existing ids at parse time, so a nonexistent id (a typo'd biome tag, a bad
block id) parses successfully and then simply never matches at runtime. There's no validation
gap here to fix — it's inherent to referencing ids that may come from mods loaded in any order —
but it means "parses fine" is not the same guarantee as "will ever actually match."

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

  **Current limitation:** every non-player `LivingEntity` starts at level 1 with all primary
  stats at 0 — nothing in the core mod populates mob stats yet (that's deferred to a future
  mob-leveling sub-project) — so today this scaling is effectively a flat award against any mob
  target; it only varies meaningfully when used against another player.
- **Triggering**: a generic keybind raytraces the player's crosshair target and sends a C2S
  packet; the server resolves the active skill and calls your `onUse`.

  **v1 limitation:** there's no skill-selection UI yet. The trigger resolves to whichever single
  skill is registered — correct as long as exactly one exists (true for the worked example, since
  it's the only skill in the ecosystem right now). Behavior with more than one registered skill is
  unspecified; a real selector is future scope.
- **Testing without the grind**: `/thesystem debug skill set <skill_id> <level>` sets your own
  level/XP directly, for testing without playing through the real proficiency curve.

### 4. Setting up your build

`thesystem` isn't published anywhere public — you build it yourself and publish it to your local
Maven cache before any addon can compile against it:

```sh
# from the-system's own repo
./gradlew publishToMavenLocal
```

Your addon's `build.gradle` then needs:

- `mavenLocal()` in `repositories {}`, so Gradle can find the jar you just published.
- `modImplementation "com.example:thesystem:1.0.0"` — **not** plain `implementation`. Loom's
  `modImplementation` remaps against real runtime (Mojang-mapped) classes; plain `implementation`
  would compile against intermediary names and fail at runtime.

The published artifact carries no transitive dependencies, so your addon must also independently
declare Fabric API and Cardinal Components API (`cardinal-components-base` /
`cardinal-components-entity`), plus the Ladysnake maven repo
(`https://maven.ladysnake.org/releases`) that Cardinal Components is hosted on. See
`addon-example/build.gradle` for the exact coordinates and versions to copy.

`thesystem`'s version is not bumped automatically. If you change core mod code, re-run
`publishToMavenLocal` before rebuilding your addon — otherwise you'll compile against a stale jar
and may hit `NoSuchMethodError` at runtime.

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
