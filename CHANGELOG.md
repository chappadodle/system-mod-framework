# Changelog

All notable changes to this project, newest first. This is a personal/small-team project, so
entries are grouped by work session rather than by version number.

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
  (`SkillXpCurve`/`SkillProgressHandler`). Inspired by the W System. (Mob stats aren't populated
  yet, so this scaling is currently only meaningfully observable against another player.)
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

## 2026-07-27 — 2026-07-28: HUD rework (in progress)

First manual in-game playtest of sub-project 1 surfaced real problems with the stats panel, now
being addressed on the `worktree-hud-rework` branch via a full design → plan → implementation
cycle (see `docs/superpowers/specs/2026-07-27-hud-rework-design.md` and
`docs/superpowers/plans/2026-07-27-hud-rework-plan.md`).

**Fixed:**
- Startup crash: `IllegalStateException: thesystem:stats was not registered through mod metadata
  or plugin`. Cardinal Components 5.x requires the component id declared in `fabric.mod.json`'s
  `custom.cardinal-components` array, not just the `cardinal-components` entrypoint — added the
  missing declaration.

**In progress (design approved, implementation underway):**
- The stats panel's background PostChain-blur effect rendered the entire screen black instead of
  a blurred backdrop (an assumption from the original build that was never visually verified) —
  being replaced with a simple dimmed backdrop.
- Panel is being repositioned from screen-center to the left edge.
- Raw stat numbers (e.g. "Stealth: 46") carried no meaning — being replaced with a tier label
  (Low/Below Average/Average/High/Exceptional/Legendary) plus a filled bar, calibrated against
  each stat's existing meaningful thresholds (e.g. the `requirements/diamond_ore.json` Strength-500
  gate).
- Panel is being reorganized into visually distinct sections (header / Primary Stats / Derived
  Stats), with hover-triggered info tooltips per stat and click-to-spend point allocation
  (previously keyboard-only).
- Cursor release/regrab for the new hover interaction uses vanilla `MouseHandler`'s own
  `releaseMouse()`/`grabMouse()` directly — decompiling the mapped jar confirmed vanilla already
  solves the camera-snap-on-regrab problem the original design assumed needed a custom mixin.

**Completed so far on that branch:** `StatTier` (tier-label logic) and `StatsRowLayout` (panel
geometry/mouse hit-testing), both pure and unit-tested. Remaining: derived/primary stat
descriptions, deleting the broken blur subsystem, cursor wiring, the panel rewrite itself,
click-to-spend, and final integration.

## 2026-07-27: Sub-project 1 complete

Core stats/leveling framework implemented and headlessly verified (18 JUnit tests):

- Five primary attributes (Vitality, Strength, Dexterity, Defense, Luck), free point allocation,
  1-99 unified level with an escalating XP curve.
- Class-based character creation: two example classes (Vanguard, Outrider) with biased randomized
  stat rolls and biome-based spawn teleport.
- Live proportional-share derived stats (e.g. Stealth from Dexterity + Luck) — a stat
  disproportionately higher than its siblings dominates the result automatically, not a static
  weighted average.
- Multi-path requirement gating: OR conditions (e.g. Level 80 OR Strength 500) plus a separate
  Luck-based probabilistic bypass, demonstrated via a gated diamond-ore example.
- Non-modal stats HUD overlay (not a vanilla `Screen`) so movement/camera stay live while it's
  open — combat repurposed as UI confirm instead.
- Cardinal Components API integration: a `StatHolder` component attached to every `LivingEntity`
  generically (mobs included, for a future mob-leveling sub-project) plus a player-specific
  registration ensuring stats survive death/respawn.
- Data-driven classes/derived-stats/requirements via namespace-scanning JSON reload listeners, so
  addon mods can extend the framework without touching this mod's files.
