# Stats HUD Rework — Design

## Context

The first playable build surfaced real problems with the sub-project-1 stats panel:

1. **Bug:** the panel's background (`BlurEffect`, driving vanilla's `shaders/post/blur.json`
   PostChain via `GameRendererAccessor`) renders the entire screen black instead of a blurred
   backdrop. This was a known, explicitly-flagged gap — `CLAUDE.md` documented the blur's actual
   visual appearance as never having been verified in the headless dev environment. Now verified,
   in the worst way: it doesn't work.
2. Panel is centered; player wants it off to one side so it doesn't block the view.
3. Raw stat numbers (e.g. "Stealth: 46") carry no meaning — no sense of whether that's good,
   bad, or average.
4. Panel reads as one flat list; player wants it visually grouped/sectioned, plus hoverable info
   on what each stat does.

This spec covers a full rework of the panel to address all four. It does **not** cover the
separately-scoped mob-level-nametag / tagged-mob-XP-gating request raised in the same
conversation — that is deliberately tracked as its own follow-up task, since it's a gameplay-rule
change (XP source gating) rather than a HUD/UX concern, and touches the already-deferred
"sub-project 2: mob leveling" scope noted in project memory.

## Architectural fork (resolved)

Two ways to get real mouse-hover tooltips were considered:

- **Convert the panel to a vanilla `Screen`.** Gets cursor handling, widget hit-testing, and
  tooltip rendering for free from vanilla's framework. Rejected: a real `Screen` freezes the
  player entirely (movement included), which regresses past the original, still-standing
  requirement that movement stays live while the panel is open. The player only agreed to trade
  away camera-look for hover, not movement.
- **Extend the current `HudRenderCallback` overlay** with manual cursor release/regrab handling
  and hand-rolled AABB hit-testing. More custom code, but preserves movement. **Chosen.**

Consequence accepted by the player: releasing the OS cursor for hover pauses camera-look (mouse
no longer drives yaw/pitch) for as long as the panel is open, exactly like any vanilla menu.
WASD movement is unaffected.

## 1. Background dimming

Delete the broken blur subsystem outright — `BlurEffect.java`, the `GameRendererAccessor` mixin
usage, and the `ModKeyBindings` tick call into `BlurEffect.update()`. This is dead code once
replaced, not deprecated/kept as a fallback.

Replace with a single `graphics.fill(0, 0, screenWidth, screenHeight, 0x90000000)` (semi-
transparent black) drawn in `StatsHudOverlay.render` before the panel itself. No PostChain, no
shader, no global `GameRenderer` post-effect slot involved — removes the actual cause of the
black-screen bug rather than patching around it.

## 2. Panel position & layout

- Anchor: **left edge**, fixed margin (20px) from the left of the screen; vertically centered on
  screen height, same centering logic as today just on the Y axis only.
- Width grows from 220px to roughly 260–280px (sized to fit the new sectioned content and bars
  comfortably; exact value decided during implementation based on longest row's rendered width).
- Content is divided into three visually distinct sections within the one panel (not tabs, not
  separate screens — each just gets its own background tint / border so it doesn't read as one
  flat list):
  1. **Header** — Level, XP, unspent points (unchanged content from today).
  2. **Primary Stats** — one row per `PrimaryStat`: name, tier-labeled bar, raw number, info icon.
  3. **Derived Stats** — same row treatment (currently just Stealth), visually separated since
     these are computed values, not stats the player spends points on directly.
- Scroll/arrow-key row selection still moves a single highlighted row spanning both stat
  sections as one combined list, for keyboard-only play.

## 3. Stat legibility — tier label + bar

Each row renders as: `Dexterity  [████████░░]  46  (High)` — a filled bar plus a tier word.

Tier is computed from `value / referenceMax`:

- **Primary stats:** `referenceMax = 500`, reusing the exact threshold `requirements/diamond_ore.json`
  already treats as meaningful ("Strength 500" hard gate) rather than inventing a new number.
  Values may exceed 500 (points keep growing via leveling) — bar visually caps at full, tier caps
  at "Legendary".
- **Derived stats:** `referenceMax` = the stat's own `scale` field from its JSON definition
  (e.g. Stealth's `"scale": 100`) — already exists in `DerivedStatDefinition`, no new config needed.

Tier bands (shared table, since both cases reduce to a ratio against a reference max):

| % of reference max | Tier |
|---|---|
| 0–20% | Low |
| 20–45% | Below Average |
| 45–65% | Average |
| 65–85% | High |
| 85–100% | Exceptional |
| 100%+ | Legendary |

Implemented as a pure, unit-testable function, `StatTier.forRatio(double value, double referenceMax) -> Tier`,
in the same style as `DerivedStatFormula`/`XpCurve` — no per-stat JSON-configurable thresholds,
since there's no current need for it and the two existing anchor numbers already give a sensible
default (YAGNI: revisit only if actual play reveals the fixed bands feel wrong for a specific stat).

Example: the player's reported "Stealth: 46" becomes **Stealth 46 (Below Average)**, since
46 / 100 = 46%, which falls in the 20–45% band.

## 4. Info hover & interaction model

- **On panel open:** call `Minecraft.getInstance().mouseHandler.releaseMouse()` so a real pointer
  appears. Camera-look pauses (mouse no longer drives yaw/pitch) for the duration; WASD movement
  is unaffected.
- **On panel close:** call `Minecraft.getInstance().mouseHandler.grabMouse()`. **Correction from
  the original design assumption:** decompiling `MouseHandler` (CFR, same technique this repo's
  `CLAUDE.md` already documents) shows vanilla's own `grabMouse()` already resets `xpos`/`ypos` to
  screen-center and sets `ignoreFirstMove = true` before re-grabbing — the exact camera-snap fix,
  already built in. The "known GLFW snap bug" the original HUD design flagged was, like the blur
  effect, never actually verified. No custom mixin is needed for cursor handling at all — both
  methods are already public.
- **Info icons:** each stat row gets a small `[i]` icon to its right. Every frame the panel is
  open, the live cursor position (`Minecraft.mouseHandler`) is checked against each icon's
  screen-space bounding box (simple AABB, no vanilla widget class needed). On a hit, draw a
  tooltip via `GuiGraphics.renderTooltip(...)` (vanilla's own tooltip renderer — usable outside a
  `Screen`) showing a short description.
  - Primary stats: five short hardcoded descriptions (e.g. "Dexterity — affects Stealth and
    combat speed").
  - Derived stats: an optional `"description"` field added to `DerivedStatDefinition`'s JSON
    schema, falling back to a generic message if absent — keeps this data-driven, consistent with
    how derived stats are already authored.
- **Point-spend interaction (revised):** now that a real cursor exists, left-clicking directly on
  a stat's row (same AABB hit-test as the info icon, just the row's own bounds) adds a point to
  that stat. Scroll/arrow keys still move the highlighted row for keyboard-only play; clicking a
  different row overrides that highlight and applies the point there instead.

## 5. Data flow & testing

- `StatTier.forRatio` is pure logic — gets JUnit tests alongside `DerivedStatFormulaTest`/
  `XpCurveTest`: boundary values at each band edge, and values past 100% (Legendary, uncapped
  input).
- Cursor grab/regrab, AABB hit-testing, tooltip rendering, and the dimmed background are all
  client-rendering/input concerns — not headlessly testable, same limitation already documented
  for the rest of the HUD in `CLAUDE.md`. They join the existing manual-verification checklist:
  build the jar, test in a real client.
- `BlurEffect.java`, the `GameRendererAccessor` mixin, and the dead `ModKeyBindings` tick call are
  deleted, not deprecated.

## Out of scope (tracked separately)

- Mob level nametag (e.g. "Zombie Lv.1") and gating XP gain to "tagged" mobs only — a gameplay-
  rule change, not a HUD concern; needs its own brainstorming pass on what "tagged" means before
  implementation.
