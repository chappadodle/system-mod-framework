# TODO / Roadmap

Tracking what's left, in one place. See `CHANGELOG.md` for what's already done.

## Manual in-game verification (needs a real client — can't be checked headlessly)

- Cardinal Components persistence across a relog, and across death/respawn specifically.
- The class-picker screen appearing on first join, landing the player in the right biome.
- The stats panel (HUD rework, merged to `master`): left-anchored position, dimmed (not blurred)
  backdrop, the three sections, tier-labeled bars reading correctly, cursor release/regrab with no
  camera snap, hover tooltips, click-to-spend.
- The gated diamond-ore example end-to-end, including the Luck bypass roll (check statistically
  over many attempts).
- Attribute effects changing real combat outcomes: raising VITALITY visibly raises max health,
  STRENGTH raises melee damage dealt, DEFENSE raises armor points (vanilla armor bar), and
  DEXTERITY raises attack speed on entities that actually carry that attribute.
- Test-dummy spawn (via the spawn egg or `/summon thesystem:test_dummy`): full vanilla zombie
  AI/behavior intact (pathing, burning in daylight, breaking doors if applicable), and the
  "Zombie Lv.1"-style nametag showing above its head and staying in sync as its level changes.
- Damage popups: rising, fading numbers appear only above mobs *this* player just hit, never for
  damage another nearby player deals; they drift/fade out correctly over their ~1-second lifetime.
- Creative-tab spawn egg: the `thesystem:main` creative tab shows the test-dummy spawn egg with
  its correct icon tint and item name, and using it spawns a correctly-labeled dummy.
- The Skills framework end-to-end: pressing the "Use Skill" keybind (bound to `V` by default)
  while looking at a mob sends the tiered Appraisal chat message from `addon-example`, and
  repeated use visibly raises the Appraisal level over time (check via
  `/thesystem debug skill set exampleaddon:appraisal <level>` to fast-forward, and confirm the
  chat output's tier count matches the level set). Note: a non-player target will currently show
  level 1 / all-zero stats since mob stats aren't populated yet — verify against another player
  if you want to see non-trivial values.
- `addon-example` loading correctly as a genuinely separate mod alongside `thesystem` in the same
  Fabric instance (both jars in `mods/`), including Fabric Loader enforcing the `"thesystem": "*"`
  dependency (removing `thesystem-*.jar` should make Fabric Loader refuse to launch with
  `exampleaddon` present).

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
  spawned/flagged as System mobs? This changes core XP-source rules and touches the larger,
  deliberately-deferred mob-leveling/evolution sub-project.
- **Mob leveling & evolution** (the big one) — mob-side leveling and evolution chains (e.g. zombie
  → ghoul). The data layer (`StatHolder` registered generically on every `LivingEntity`) is
  already built to support this without rework, but no mob-side logic exists yet. Large enough to
  need its own full brainstorm/design pass when it's time to start it.
- **Dev/"super" mode** — a debug toggle giving a player full manual control over skill XP/levels,
  their own player XP/stats, and other mobs' stats, all in one place (beyond the existing scattered
  `/thesystem debug stats` and the addon-extensibility spec's `/thesystem debug skill set`).
  Explicitly flagged by the user as "a bit advanced," to design properly later rather than bolt on
  now. Needs its own design pass: likely a single command/UI surface rather than growing the debug
  command family piecemeal.
