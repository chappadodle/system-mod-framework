# Addon extensibility: harden existing extension points, add a Skills framework, document both

**Status:** approved, ready for planning
**Date:** 2026-07-30

## Context

The System already has three data-driven, addon-friendly extension points — `classes/`,
`derived_stats/`, and `requirements/` JSON, all cross-namespace scanned via
`SimpleJsonResourceReloadListener` so a third-party mod can add content under its own namespace
without touching this repo. None of this is documented anywhere for an external addon author, and
one of the three registries has a silent-failure gap. Separately, the user wants to demonstrate a
second *kind* of extension point — one that needs real behavior code, not just data — using an
"Appraisal" skill (10 levels, revealing progressively more mob info, inspired by the W System from
*So I'm a Spider, So What?*) as the worked example.

This is documentation-and-example work built on the current stable core (player-side
stats/leveling/classes/requirements), not new core gameplay — with one deliberate exception: the
user asked for real proficiency-through-use leveling (a skill gains XP from use, scaled by the
target's level, like the W System), so that piece is genuinely built, not stubbed. Still explicitly
deferred, not part of this spec:
- The rest of the W-System Skill Points economy: how a skill is first *unlocked*/acquired,
  purchase costs, skill evolution, redundant-skill merging — a much larger future sub-project.
- XP sources, stat→attribute-effect mapping, and requirement *condition types* — these stay
  hardcoded. Only the already-data-driven registries get audited/hardened this round.

## Part 1: Harden the three existing registries

**Finding:** `ClassRegistry` and `DerivedStatRegistry` already catch `RuntimeException` per-entry
during `apply()` and log-and-skip malformed data (missing fields, bad enum values) rather than
crash the resource reload. Malformed JSON *syntax* is already handled upstream by vanilla's
`SimpleJsonResourceReloadListener` before `apply()` ever runs. Both are already addon-safe;
document this behavior, don't change it.

**Real gap:** `RequirementRegistry`'s `Condition` record stores `statName` as a raw, unvalidated
`String`. A typo'd stat name (e.g. `"strenght"`) parses successfully — `RequirementChecker.check`
just never finds a matching key in the stat-value map at runtime, so the gate silently never
triggers, with no error anywhere. This is the one addon-hostile trap in the current data layer:
a mistake produces no feedback at all.

**Fix:** validate `statName` against the known key set (`"level"` plus every `PrimaryStat.key()`)
at parse time in `RequirementRegistry.parse`, throwing (and thus getting caught and logged by the
existing per-entry try/catch) on an unknown value — same fail-loud-and-skip behavior the other two
registries already have.

**Testability:** loosen `ClassRegistry.parse`, `DerivedStatRegistry.parse`, and
`RequirementRegistry.parse` from `private` to package-private so test classes in the same package
can call them directly. Add JUnit tests per registry covering: a missing required field, an unknown
enum/stat value, and (for requirements specifically) the new statName validation — each asserting
the parse throws, and asserting real per-registry loading behavior isn't otherwise disturbed.

## Part 2: A minimal Skills framework (core)

A new, fourth extension point in `thesystem` core — but unlike the first three, this one is
**empty by design**: core ships the framework only, no built-in skills. This is the first
extension point that needs real behavior code, not just data, so it introduces a genuine Java-level
addon API alongside the existing JSON-only pattern.

### Data: `SkillRegistry`

Same convention as the other three: `data/<namespace>/skills/*.json`, cross-namespace scanned,
loaded via `SimpleJsonResourceReloadListener`, ids are full `namespace:path`. Fields: `name`
(display string), `description`, `max_level` (int — not hardcoded to 10; Appraisal's example will
set it to 10, but the field is skill-defined so other future skills aren't forced into the same
scale).

### Behavior: `SkillBehaviorRegistry`

A new Java-level registration API — **not** loaded from JSON, since "what a skill does" is code:

```java
public interface SkillBehavior {
    void onUse(ServerPlayer player, LivingEntity target, int level);
}

SkillBehaviorRegistry.register(ResourceLocation skillId, SkillBehavior behavior);
```

Any mod (core or addon) calls `SkillBehaviorRegistry.register(...)` from its own `ModInitializer`.
This is the addon guide's second documented pattern, distinct from "add a JSON file."

### Storage: `SkillHolder`

A new Cardinal Components component, registered on `Player` only via `registerForPlayers` (unlike
`StatHolder`, there's no current use case for mob-held skills, so no generic `LivingEntity`
registration this time — don't build that seam speculatively). Stores `Map<String skillId,
SkillProgress>` where `SkillProgress` is `(level, totalXp)` — same "total lifetime XP, level
derived from it" shape `StatHolder`/`XpCurve` already use for player levels, not tracked
independently so the two can't drift. **No "locked/unlearned" state in this pass**: acquiring a
skill in the first place (spending points to unlock it) is part of the deferred Skill Points
economy, out of scope here. Every skill in `SkillRegistry` is implicitly available to every player
starting at level 1, 0 XP — this pass is about a known skill *growing stronger through use*, not
about how you first get it. No client sync needed; nothing renders client-side based on skill
level, the reveal happens via a server-composed chat message (see below).

### Proficiency-through-use (like the W System)

Using a skill grants it XP, scaled by the level of the target it's used on — mirroring the W
System mechanic the user specifically asked for, and reusing this codebase's existing
total-XP/derived-level pattern (`XpCurve`/`LevelUpHandler`) rather than inventing a new one:

- **`SkillXpCurve`** (pure, unit-tested, mirrors `XpCurve`'s shape): `xpCost(level)` — XP to
  advance from `level` to `level + 1`; `levelForTotalXp(totalXp, maxLevel)` — derived level, capped
  at that skill's own `max_level` (from `SkillDefinition`, e.g. 10 for Appraisal — not the
  player-level curve's 99). Same escalating-cost shape (`base * level^exponent`) as `XpCurve`,
  independently tuned constants since the practical range is 1-10, not 1-99 (exact constants are an
  implementation-time tuning detail, not fixed by this spec).
- **`SkillProgressHandler.awardUseXp(ServerPlayer player, ResourceLocation skillId, LivingEntity
  target)`** — server-side glue mirroring `LevelUpHandler.awardXp`: reads `target`'s level from its
  own `StatHolder` (every `LivingEntity` already carries one via the existing generic
  registration), computes XP gain as an increasing function of that target level (e.g. `targetLevel
  * constant` — exact formula/constant is a plan-level tuning detail), adds it to the skill's total
  XP, and re-derives the level via `SkillXpCurve.levelForTotalXp`.
- Called **generically by the trigger pipeline** (see below) after every successful
  `SkillBehavior.onUse` invocation — proficiency-through-use is framework behavior, not something
  each skill's behavior implementation has to wire up itself. A future skill just works with it
  automatically.

### Testing the level: debug command

`/thesystem debug skill set <skillId> <level>` — directly sets the command sender's own
`SkillHolder` entry (level + resets XP to that level's threshold), mirroring the existing
`/thesystem debug stats` convention. Useful to fast-forward past the grind while testing, alongside
the real usage-based path above.

### Trigger: keybind + crosshair target

A new keybind (`ModKeyBindings`), client-side: on press, raytrace the crosshair target
(`Minecraft.getInstance().hitResult` as `EntityHitResult`); if a `LivingEntity` is targeted, send a
C2S packet to the server. Server resolves the skill and level from that player's `SkillHolder`,
invokes the matching `SkillBehaviorRegistry` entry, then calls `SkillProgressHandler.awardUseXp`.

**Explicit v1 limitation:** there is no skill-selection UI. With exactly one skill expected to be
registered in this demo (Appraisal), the trigger resolves to it directly; a real multi-skill
selector is future scope, out of this spec.

## Part 3: `addon-example/` — Appraisal, the worked reference

A standalone Fabric mod project, sibling to `the-system/`, with its own `build.gradle`,
`fabric.mod.json`, and modid (e.g. `exampleaddon`). Depends on the built `thesystem` jar (local
file/mavenLocal dependency — exact wiring is a plan-level detail, not fixed here). Ships:

- `data/exampleaddon/skills/appraisal.json` — name "Appraisal", `max_level: 10`, a flavor
  description.
- `AppraisalBehavior implements SkillBehavior` — registered in the addon's `ModInitializer` as
  `exampleaddon:appraisal`. On use, sends the triggering player a chat message built from a **pure**
  function `AppraisalBehavior.describe(int level, MobSnapshot snapshot) -> List<String>` (no
  Minecraft classes in its signature, matching this codebase's established pure-logic-is-tested
  convention), cumulative by level, using data already present on `StatHolder`:

  1. Name  2. Level  3. HP / Max HP  4. Vitality  5. Strength  6. Dexterity  7. Defense  8. Luck
  9. Derived stats (Stealth, etc.)  10. Full breakdown / flavor closing line

  Exact wording/formatting is an implementation detail for the plan, not fixed here — the tier
  *boundaries* above are the approved content.
- A short `README.md` in `addon-example/` explaining what each file does and why, meant to be read
  alongside `docs/ADDONS.md`.
- Unit tests for `AppraisalBehavior.describe` (pure, headlessly runnable) — no `runClient`
  dependency, consistent with this environment's existing limitation.

## Part 4: `docs/ADDONS.md`

The primary written guide, covering both extension patterns:

1. **Pure JSON** (`classes/`, `derived_stats/`, `requirements/`): the cross-namespace scanning
   convention and why it's collision-safe, a field-by-field schema + one worked example per type,
   and the now-verified error-handling behavior (bad entry → logged and skipped, reload never
   crashes).
2. **JSON + Java** (`skills/`): the `SkillRegistry` JSON schema, the `SkillBehaviorRegistry` Java
   API, and a walkthrough of the Appraisal example end-to-end (data file → behavior registration →
   how the keybind trigger reaches it), linking to `addon-example/` as the buildable reference.

Root `README.md` gets a link to `docs/ADDONS.md`.

## Out of scope (explicit)

- Skill Points economy (how a skill is first *unlocked*/acquired — every registered skill is
  implicitly available at level 1 for this pass), skill evolution, redundant-skill merging, Ruler
  Skills, species evolution — all previously-deferred W-System scope, untouched here.
  **Proficiency-through-use (XP-per-use, scaled by target level) is now IN scope** — see the
  dedicated section above — this is a narrower slice of the deferred economy the user specifically
  asked to pull forward.
- New addon hooks for XP sources, stat→attribute-effect mapping, or requirement condition types.
- A skill-selection UI / multi-skill trigger resolution.
- `runClient` manual verification — same standing headless-environment limitation as the rest of
  this project; add to `TODO.md`'s manual-verification list rather than attempting here.

## Testing

- New JUnit tests for the three hardened `parse()` methods (missing field, bad enum/stat →
  throws/skips).
- New JUnit tests for `SkillXpCurve` (mirrors `XpCurveTest`'s coverage shape: cost monotonically
  increases, level derivation caps at `max_level`, round-trip consistency).
- New JUnit tests for `AppraisalBehavior.describe` (pure, all 10 level tiers).
- JSON-lint pass on new data files (existing project convention).
- No new mixins, no client-rendering changes — this spec doesn't need a `runClient` pass to verify
  its headlessly-testable parts, though the full in-game flow (keybind → use → chat message → XP
  gain → level-up) still can't be manually verified in this environment and should be added to
  `TODO.md`.
