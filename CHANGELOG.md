# Changelog

All notable changes to this project, newest first. This is a personal/small-team project, so
entries are grouped by work session rather than by version number.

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
