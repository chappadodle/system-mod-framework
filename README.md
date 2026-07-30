# the System

A Minecraft **1.20.1 / Fabric** mod (mod id `thesystem`) — the foundation of an ambitious
RPG-progression overhaul: class-based character creation, a single unified 1-99 level, free
stat-point allocation, live proportional-share derived stats, and multi-path/luck-gated
requirements.

This repository currently contains **sub-project 1**: the core player-side stats/leveling
framework. It's a deliberately small vertical slice (two example classes, one example derived
stat, one example gated requirement) meant to prove the framework end-to-end — not a finished
game. Mob leveling/evolution is a planned future sub-project; the data layer is already built to
support it without rework.

## Status

Sub-project 1's core framework is implemented and unit-tested. A rework of the in-game stats HUD
(fixing a rendering bug, repositioning the panel, adding legible tiered stat displays and hover
tooltips) is in progress on the `worktree-hud-rework` branch.

See:
- [`CHANGELOG.md`](CHANGELOG.md) — what's been built so far
- [`TODO.md`](TODO.md) — what's left, tracked in one place
- [`CLAUDE.md`](CLAUDE.md) — detailed developer/architecture notes (build steps, verified API
  gotchas, design rationale)
- [`docs/ADDONS.md`](docs/ADDONS.md) — how to extend this mod from your own addon (classes,
  derived stats, requirements, and the Skills framework), with a complete worked example

## Building

Requires JDK 21 to run Gradle (the mod itself compiles for Java 17):

```bash
JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build
```

The built jar lands in `build/libs/`. See `CLAUDE.md` for the full manual-verification checklist
(some behavior — HUD rendering, cursor handling — can only be checked in a real client).

## License

CC0-1.0 (see `fabric.mod.json`).
