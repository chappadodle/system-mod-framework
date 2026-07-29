# TODO / Roadmap

Tracking what's left, in one place. See `CHANGELOG.md` for what's already done.

## In progress: HUD rework (`worktree-hud-rework` branch)

Full plan at `docs/superpowers/plans/2026-07-27-hud-rework-plan.md`. Remaining tasks:

- [x] `StatTier` — value-to-tier-label pure logic
- [x] `StatsRowLayout` — panel geometry & mouse hit-testing pure logic
- [ ] Derived-stat descriptions (data-driven, for info tooltips)
- [ ] Primary-stat descriptions (hardcoded, for info tooltips)
- [ ] Delete the broken blur subsystem (`BlurEffect`, `GameRendererAccessor`)
- [ ] Cursor release/grab wired to panel open/close
- [ ] Rewrite `StatsHudOverlay` — dimmed backdrop, sectioned left panel, bars, tooltips
- [ ] Click-to-spend on hovered row (replacing click-on-selected-row)
- [ ] Final build, `CLAUDE.md` update, manual-verification checklist
- [ ] Final whole-branch review, then merge to `master`

## Manual in-game verification (needs a real client — can't be checked headlessly)

- Cardinal Components persistence across a relog, and across death/respawn specifically.
- The class-picker screen appearing on first join, landing the player in the right biome.
- Once the HUD rework lands: left-anchored position, dimmed (not blurred) backdrop, the three
  sections, tier-labeled bars reading correctly, cursor release/regrab with no camera snap, hover
  tooltips, click-to-spend.
- The gated diamond-ore example end-to-end, including the Luck bypass roll (check statistically
  over many attempts).

## Recently completed: combat-stat wiring, test dummy, damage popups, creative tab

Implemented via `.superpowers/sdd/2026-07-28-combat-stats-test-dummy-plan/` (8 tasks), on the
`worktree-combat-stats-and-test-dummy` branch. See `CLAUDE.md` for full technical detail.

- The four combat-relevant primary stats (Vitality, Strength, Defense, Dexterity) now drive real
  vanilla combat attributes (max health, attack damage, armor, attack speed) via replace-not-stack
  `AttributeModifier`s.
- `thesystem:test_dummy` — a vanilla `Zombie` with zero AI/behavior changes, spawnable via its own
  spawn egg or `/summon`, for exercising the stats framework end-to-end.
- **Mob level nametag — done, and done generically**, superseding the item that used to be listed
  here as deferred: every non-player `LivingEntity`, not just the test dummy, now shows its level
  above its head (e.g. "Zombie Lv.1"), driven by `StatHolderImpl.updateNonPlayerNameTag()`.
- Attacker-only floating damage-popup numbers (Genshin-style), via the mod's first non-client
  mixin (`LivingEntityDamageMixin`) plus a dedicated S2C packet and client-side billboard renderer.
- A `thesystem:main` creative-mode tab holding the test-dummy spawn egg.

## Next sub-projects (not started, deliberately deferred)

- **Tag-gated XP** — XP should only be gained from mobs that show the level tag above ("tagged"
  mobs); untagged/vanilla-default mobs should not grant XP. Needs its own design pass first: does
  "tagged" mean *every* mob (since all already carry `StatHolder`), or only mobs explicitly
  spawned/flagged as System mobs? Note that as of the combat-stat/test-dummy work above, literally
  every non-player mob *already* shows the level nametag generically — so "tagged" as originally
  envisioned no longer distinguishes any subset of mobs; this design pass would need to introduce
  actual mob-flagging, not just consume the existing nametag. This changes core XP-source rules and
  touches the larger, deliberately-deferred mob-leveling/evolution sub-project.
- **Mob leveling & evolution** (the big one) — mob-side leveling and evolution chains (e.g. zombie
  → ghoul). The data layer (`StatHolder` registered generically on every `LivingEntity`) is
  already built to support this without rework, but no mob-side logic exists yet. Large enough to
  need its own full brainstorm/design pass when it's time to start it.
