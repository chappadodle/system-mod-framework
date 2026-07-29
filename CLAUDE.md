# CLAUDE.md

Guidance for Claude Code when working in this repository.

## What this is

**the System** (mod id `thesystem`) — a Minecraft **1.20.1 / Fabric** mod: the core
leveling/stats framework for a much larger, still-unbuilt RPG-progression-overhaul mod. This repo
is **sub-project 1 only**: player-side stats, leveling, class-based character creation, and
requirement gating. No real game content, no mob leveling/evolution (a deliberate future
sub-project), no more than 2 example classes / 1 example derived stat / 1 example gated
requirement — this proves the framework end-to-end, it isn't meant to be a finished game.
Sibling projects in the same working directory (`mythicarsenal`, `origins-mod-study`) established
the scaffold/toolchain conventions this repo follows.

## Critical environment facts (read before building)

- **Mappings are Mojang official** (`loom.officialMojangMappings()`), NOT Yarn — same convention
  as this author's other Fabric projects. Use Mojang names throughout.
- **JDK requirement is split:** Gradle needs **Java 21+ to run**, but the mod compiles for
  **Java 17** (`options.release = 17`). A portable Temurin 21 JDK already exists at
  `~/.local/jdks/temurin-21` (shared with the sibling projects) — point `JAVA_HOME`/
  `org.gradle.java.home` at it before running Gradle in this environment.
- **Cardinal Components API is a real runtime dependency here** (`modImplementation`, not
  `modCompileOnly` like `origins-mod-study`'s usage of the same library) — this mod ships and
  registers its own `StatHolder` component. Version `5.2.2` (Ladysnake's maven,
  `https://maven.ladysnake.org/releases`), same version already proven in the sibling project.
- **`StatHolder` is registered twice, deliberately**: once via
  `registry.registerFor(LivingEntity.class, STATS, StatHolderImpl::new)` (covers every mob,
  current and future — the seam a later mob-leveling sub-project needs), and once via
  `registry.registerForPlayers(STATS, StatHolderImpl::new, RespawnCopyStrategy.ALWAYS_COPY)`
  specifically so player stats survive death (confirmed via Cardinal Components' own wiki:
  registering the same key to both a class and a more-specific subclass is not a conflict — the
  more specific one wins for that subclass, `Player` in this case). Without the second
  registration, a dying player's stats would NOT persist across respawn, since death spawns a
  brand-new `Player` entity instance server-side.
- **`AutoSyncedComponent`'s default sync just round-trips `readFromNbt`/`writeToNbt`** (verified
  from the library's own source) — `StatHolderImpl` relies on this rather than hand-writing a
  packet format, since the component is small and infrequently changed. Derived-stat values are
  persisted/synced alongside the raw stats (not recomputed from a client-side registry, which is
  never populated — see the class doc on `StatHolderImpl.readFromNbt`).
- **Derived stats use a LIVE proportional-share weight, not a static one**:
  `contribution(stat) = base_weight(stat) * (value(stat) / sum(all input values))`. A stat that's
  disproportionately larger than its siblings dominates the result automatically (verified test
  case: Dexterity=10, Luck=1000 with Dexterity's base weight nominally *higher* — Luck still
  supplies ~98.5% of the result). See `DerivedStatFormula` and its test.
- **Requirement gating is OR across multiple conditions, plus a separate Luck-based
  probabilistic bypass on top of the hard gate** — not a single Level check. See
  `RequirementChecker` (pure, unit-tested) and `BlockRequirementBinding` (the real wiring).
  `PlayerBlockBreakEvents.BEFORE` fires exactly once per completed break attempt, not once per
  tick while mining — so a fresh luck roll on every invocation already satisfies "don't re-roll
  every tick" with no extra caching needed.
- **The stats HUD is deliberately never a `Screen`.** It's drawn every frame via
  `HudRenderCallback` only while a client-side boolean flag is true — `Minecraft.setScreen(...)`
  is never called for it, which is *why* movement/camera stay live while it's open (a `Screen`
  ties cursor release to movement/camera freeze; there's no supported way to decouple those once
  a `Screen` is involved). Navigation is scroll-wheel/arrow-keys for row selection, plus a
  released OS cursor for hover/click — opening the panel calls vanilla's own
  `MouseHandler.releaseMouse()`, closing it calls `grabMouse()` (see `StatsPanelState`, the single
  authoritative state-transition point for this). Both vanilla methods already handle the
  regrab-position reset internally — confirmed by decompiling the mapped jar — so the GLFW
  camera-snap-on-regrab bug that motivated avoiding a released cursor in the original design
  turned out not to apply here; no custom mixin was needed for the release/grab transition itself.
  Left-click is repurposed as "confirm", split across two mixins for reasons that are easy to get
  wrong: the **hit-test and `spend_point` send happen in `MouseHandler#onPress`**
  (`MousePressMixin`), not in `Minecraft#startAttack`, because `onPress` only *queues* a click via
  `KeyMapping.click(...)` which `handleKeybinds` drains on the *next* tick — and before that,
  `onPress`'s own `if (screen == null && !mouseGrabbed && press) grabMouse()` branch has already
  reset the tracked cursor position to the window centre. That branch is `@Redirect`ed to a no-op
  while the panel is open (a `@Redirect` on just that call, not a cancelling `@Inject`, so the
  method's button/`KeyMapping` bookkeeping still runs). `Minecraft#startAttack`
  (`AttackConfirmMixin`) is still mixed into, but only to suppress the attack — it's the right
  target for that, unlike `AttackBlockCallback`/`AttackEntityCallback`, which don't fire when the
  crosshair targets neither block nor entity, exactly the case while looking at the panel/sky.
  Scroll capture needed its own mixin too (`MouseHandler#onScroll`) since Fabric API exposes no
  public scroll event.
- **Nothing in vanilla knows the panel exists, so its cursor release has to be re-asserted.**
  `Minecraft.setScreen(null)` — i.e. closing *any* screen — calls `mouseHandler.grabMouse()`
  unconditionally, which would leave the panel rendering but un-interactable. `StatsPanelState`
  exposes `reconcileCursor()`, polled from the existing `END_CLIENT_TICK` callback, which
  re-releases the cursor whenever the panel is open, no `Screen` is up, and `isMouseGrabbed()` is
  true. Prefer extending that reconcile over special-casing new cursor-stealing paths one by one.
- **Class definitions roll starting stats randomly within a variance range, biased by the
  class** — `base * (1 ± variance)`, uniform within that band (see `CharacterCreation.rollStat`,
  a pure function taking a `DoubleSupplier` so it's unit-testable without any Minecraft classes).
  Classes are *not* rigid stat locks: free point allocation (via the HUD) still drives the build.
- **Data files scan across every namespace, not just `thesystem`** — `DerivedStatRegistry`,
  `ClassRegistry`, and `RequirementRegistry` all use `SimpleJsonResourceReloadListener` with a
  bare directory name (`"derived_stats"`, `"classes"`, `"requirements"`), the same convention
  vanilla's own recipe/loot-table listeners use. This means addon mods can add new derived
  stats/classes/requirements under their *own* namespace without touching this mod's files or
  colliding with its ids — definition ids are always the full `namespace:path`, never a bare path,
  for exactly that reason.
- **The four combat-relevant primary stats (VITALITY, STRENGTH, DEFENSE, DEXTERITY) now drive real
  vanilla combat attributes**, via `AttributeEffectFormula.bonusFor` (pure, unit-tested): VITALITY
  → `Attributes.MAX_HEALTH`, STRENGTH → `Attributes.ATTACK_DAMAGE`, DEFENSE → `Attributes.ARMOR`,
  DEXTERITY → `Attributes.ATTACK_SPEED`. LUCK is deliberately excluded —
  `AttributeEffectFormula.bonusFor` throws `IllegalArgumentException` if called with it, so
  `StatHolderImpl.ATTRIBUTE_STATS`'s keyset (the four-entry map above) is the only safe iteration
  source. Bonuses are applied as **replace-not-stack `AttributeModifier`s**: each stat's modifier
  id is a *fixed deterministic* UUID, `UUID.nameUUIDFromBytes(("thesystem:" + stat.key())
  .getBytes(UTF_8))`, so `StatHolderImpl.applyAttributeEffects()` removes any existing modifier
  with that id before adding the freshly computed one — re-applying after every `setStat`/
  `readFromNbt` call never stacks duplicate bonuses. **Gotcha:** vanilla `Zombie.createAttributes()`
  does not register `Attributes.ATTACK_SPEED` at all (confirmed via `javap`/CFR on the mapped jar)
  — an ordinary zombie has no attack-speed attribute instance to modify — so
  `applyAttributeEffects()` null-checks `LivingEntity#getAttribute` per mapping and skips missing
  attributes gracefully rather than assuming every `LivingEntity` subclass carries all four
  (`thesystem:test_dummy`'s own `createAttributes()` re-adds `ATTACK_SPEED` for exactly this
  reason — see below).
- **`thesystem:test_dummy` (`TestDummyZombie`, registered in `ModEntities`) is a vanilla `Zombie`
  with zero AI/behavior changes** — no method overrides besides its own `createAttributes()` — it
  exists purely to give a spawnable, disposable mob for exercising the stats framework end-to-end
  without touching ordinary zombie spawns. Every non-player `LivingEntity` (this test dummy
  included, but not limited to it) now shows a **generic level nametag** (e.g. "Zombie Lv.1"),
  driven entirely by `StatHolderImpl.updateNonPlayerNameTag()` — it guards on `entity instanceof
  Player` and no-ops for players, otherwise sets `entity.setCustomName(...)`/
  `setCustomNameVisible(true)` from `entity.getType().getDescription()` plus the current level.
  It's called from **three** places in `StatHolderImpl`, not one: the constructor, `setLevel`, and
  `readFromNbt`. The constructor call exists because `level` starts at its field-initializer
  default (`1`) directly, never through the `setLevel(int)` setter — without an explicit call
  there, a freshly spawned mob would carry no nametag until its level next actually changed.
- **`LivingEntityDamageMixin` is this mod's first non-client mixin.** It `@Redirect`s the
  `CombatTracker.recordDamage(DamageSource, float)` call inside `LivingEntity#actuallyHurt` — that
  call site hands over the *final*, post-armor/post-enchantment damage amount, which is what makes
  it the right hook for a damage-popup number rather than the raw incoming damage. When the
  `DamageSource`'s attacking entity is a `ServerPlayer`, it calls
  `DamagePopupNetworking.sendDamagePopup`, which sends a `thesystem:damage_popup` packet to **that
  one player only** (`ServerPlayNetworking.send`, not a broadcast) — a bystander never sees another
  player's damage numbers. Client-side, `TheSystemClient`'s receiver feeds
  `DamagePopupManager.add(entityId, amount)`, and `DamagePopupRenderer` (registered on
  `WorldRenderEvents.AFTER_ENTITIES`) draws each active `DamagePopup` every frame using the exact
  billboard pose sequence vanilla's own `EntityRenderer#renderNameTag` uses (confirmed by
  decompiling the mapped jar): translate to the target's camera-relative position,
  `mulPose(camera.rotation())` to face the camera, then the fixed `-0.025F` text-to-world scale
  before `Font#drawInBatch` — the same client-side billboard technique that draws vanilla nametags,
  reused here for a rising, fading number instead of a static label. **Known gap:** `Player` and
  `ArmorStand` both override their own damage-handling methods and never call
  `super.actuallyHurt`, so `LivingEntityDamageMixin` never fires for them — hitting another player
  or an armor stand currently produces no damage popup (mob targets only, matching this plan's
  original scope; left as-is for this pass).

## Build / run / verify

```bash
JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build   # compile + unit tests + build jar -> build/libs/
JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test    # unit tests only (XpCurve, DerivedStatFormula,
                                                      # RequirementChecker, CharacterCreation roll,
                                                      # StatTier, StatsRowLayout, PrimaryStat,
                                                      # AttributeEffectFormula, DamagePopup)
```

JSON-lint new/changed data files before building (same convention both sibling projects use):
```bash
python3 -c "import json,glob;[json.load(open(f)) for f in glob.glob('src/main/resources/**/*.json', recursive=True)]"
```

`runClient` needs a display and has not been run in this environment — this is a **known,
documented limitation**, same as both sibling projects' own `CLAUDE.md` files note. Everything
headlessly verifiable (compile, unit tests, JSON validity) has been checked; the following need a
real client and are still outstanding:
- Cardinal Components persistence across a relog, and across death/respawn specifically (the
  `RespawnCopyStrategy.ALWAYS_COPY` registration).
- The class-picker screen appearing on first join, and landing the player in the right biome.
- The stats panel: left-anchored position, dimmed (not blurred) backdrop, three visually distinct
  sections (header/Primary Stats/Derived Stats), tier-labeled bars reading correctly against the
  reference-max scale (500 for primary stats, each derived stat's own `scale` field).
- Cursor release on panel open (camera-look pauses, WASD still works) and grab on close (no
  camera snap — verify this explicitly, since it's the one behavior that can't be inferred from
  code review alone).
- Hovering a stat's `[i]` icon shows its description tooltip, word-wrapped at 190px and staying
  on-screen; clicking directly on a primary stat row spends a point into **that** row (this is the
  case the `MousePressMixin` `@Redirect` exists for — before it, vanilla re-grabbed the cursor on
  the first press and the point landed on whichever row sat at screen centre).
- Opening a `Screen` (class picker, inventory, pause menu) while the panel is open and then closing
  it: the cursor must come back released within a tick, panel still interactable.
- The gated diamond-ore example end-to-end: fails under threshold, succeeds once buffed past
  Level 80 or Strength 500, and occasionally succeeds via the Luck bypass roll while still under
  threshold (check statistically over many attempts).
- Attribute effects changing real combat outcomes: raising VITALITY visibly raises max health,
  STRENGTH raises melee damage dealt, DEFENSE raises armor points (shown in the vanilla armor
  bar), and DEXTERITY raises attack speed on entities that actually carry that attribute.
- Test-dummy spawn (via the spawn egg or `/summon thesystem:test_dummy`): full vanilla zombie
  AI/behavior intact (pathing, burning in daylight, breaking doors if applicable), and the
  "Zombie Lv.1"-style nametag showing above its head and staying in sync as its level changes.
- Damage popups: rising, fading numbers appear only above mobs *this* player just hit, never for
  damage another nearby player deals; they drift/fade out correctly over their ~1-second lifetime.
- Creative-tab spawn egg: the `thesystem:main` creative tab shows the test-dummy spawn egg with
  its correct icon tint and item name, and using it spawns a correctly-labeled dummy.

Two **known limitations** of the current HUD pass, deliberately not fixed:
- The Derived Stats section only appears in singleplayer/on an integrated server.
  `DerivedStatRegistry` is fed by a client-side resource-reload listener that a dedicated server
  never populates, so `StatsPanelGeometry.stealthDefinition()` comes back empty there and the
  section is simply absent. (Stat *values* still sync fine — they're persisted on the component.)
- Hovering a row does not highlight it, and the scroll/arrow `selectedRow` marker does not follow
  the cursor; the two navigation modes are independent.

To verify manually: build the jar and drop it into a PrismLauncher (or similar) 1.20.1 Fabric
instance's `mods/` folder alongside Fabric API and Cardinal Components API (base + entity)
`5.2.2`. `/thesystem debug stats` prints a player's current `StatHolder` state via chat, useful
for checking server-side state independent of the HUD.

## Layout

- `src/main/java/com/example/thesystem/`
  - `TheSystem.java` — common `ModInitializer`; wires every registrar/event listener.
  - `component/` — `StatHolder` (interface, extends Cardinal Components' `Component`),
    `StatHolderImpl`, `ModComponents` (the two `registerFor`/`registerForPlayers` calls).
  - `stat/` — `PrimaryStat` (the 5-value enum), `StatInput`/`DerivedStatDefinition`
    (data), `DerivedStatFormula` (pure evaluation), `DerivedStatRegistry` (the JSON reload
    listener).
  - `level/` — `XpCurve` (pure), `LevelUpHandler` (XP -> level -> points glue, player-only —
    mobs are a deliberate no-op seam for later), `XpSources` (the two example XP hooks: kills,
    mining).
  - `classdef/` — `StatRange`/`CharacterClassDefinition` (data), `ClassRegistry` (JSON reload
    listener), `CharacterCreation` (the roll + biome-teleport logic).
  - `requirement/` — `Condition`/`LuckBypass`/`RequirementDefinition` (data), `RequirementChecker`
    (pure OR-check + bypass-chance math), `RequirementRegistry` (JSON reload listener, indexed by
    target block id), `BlockRequirementBinding` (the real `PlayerBlockBreakEvents` wiring).
  - `entity/` — `TestDummyZombie` (vanilla `Zombie` subclass, zero AI overrides besides
    `createAttributes()`) and `ModEntities` (the `thesystem:test_dummy` `EntityType` registration
    plus its `FabricDefaultAttributeRegistry` call).
  - `item/` — `ModItems` (`thesystem:test_dummy_spawn_egg`, a `SpawnEggItem` for
    `ModEntities.TEST_DUMMY`) and `ModItemGroups` (`thesystem:main`, the mod's one creative-mode
    tab, icon'd with and populated by that spawn egg).
  - `network/ModNetworking.java` — `open_class_picker` (S2C), `choose_class` (C2S),
    `spend_point` (C2S). Plain `FriendlyByteBuf`-based Fabric Networking API v1 (this MC version
    predates the codec/payload networking system) — server-side logic lives here since
    `ServerPlayNetworking` is safe to reference from common code.
  - `network/DamagePopupNetworking.java` — the S2C `damage_popup` packet (target entity id + final
    dealt-damage amount), sent attacker-only from `LivingEntityDamageMixin` (see the "first
    non-client mixin" note above).
  - `command/DebugCommand.java` — `/thesystem debug stats`, a throwaway inspection tool.
  - `client/` — `TheSystemClient` (client entrypoint, registers the `open_class_picker` receiver),
    `ModKeyBindings` (toggle + arrow-nav keys), `ClassPickerScreen` (a normal modal `Screen` — fine
    for a one-time setup flow, unlike the HUD).
  - `client/hud/` — `StatsPanelState` (open flag + selected row; the single authoritative point
    that releases/grabs the OS cursor via vanilla's `MouseHandler`, on panel open/close and via the
    per-tick `reconcileCursor()`), `StatsHudOverlay` (the `HudRenderCallback`), `StatsRowLayout`
    (pure panel/row/icon geometry and mouse hit-testing, kept free of Minecraft rendering classes
    so it's unit-testable), `StatsPanelGeometry` (the thin layer that feeds `StatsRowLayout` the
    live derived-stat row count — the renderer and the click hit-tester must agree on panel height
    exactly or clicks land on the wrong row, so that lookup has exactly one home), `DamagePopup`
    (pure per-popup lifetime/drift/fade math — entity id, damage amount, spawn timestamp,
    horizontal jitter; unit-tested with no Minecraft classes involved), `DamagePopupManager`
    (client-side registry of currently-active popups, fed only by this player's own
    `damage_popup` packet receiver in `TheSystemClient`), and `DamagePopupRenderer` (the
    `WorldRenderEvents.AFTER_ENTITIES` draw call — see the mixin/network note above for the full
    server-to-render pipeline).
  - `mixin/LivingEntityDamageMixin.java` — the mod's one common-side mixin so far, registered in
    `thesystem.mixins.json`'s top-level `"mixins"` list (not its `"client"` list) because its
    target, `LivingEntity#actuallyHurt`, runs on the server — a client-only mixin config entry
    would simply never fire for it on a dedicated server.
  - `mixin/client/` — `MouseScrollMixin` (scroll capture), `MousePressMixin` (click-to-spend
    hit-test at `MouseHandler#onPress` HEAD, plus the `@Redirect` suppressing vanilla's
    re-grab-on-press), `AttackConfirmMixin` (suppresses the vanilla attack while the panel is open).
- `src/main/resources/data/thesystem/`
  - `classes/vanguard.json`, `classes/outrider.json` — the two example classes (Strength/Defense-
    and Dexterity/Luck-biased respectively). Names/flavor are placeholders, not final content.
  - `derived_stats/stealth.json` — the one example derived stat (Dexterity + Luck).
  - `requirements/diamond_ore.json` — the one example gated requirement (Level 80 OR Strength
    500, with a Luck-bypass threshold of 1000).
- `src/test/java/com/example/thesystem/` — JUnit 5 tests for every pure-logic piece above
  (`XpCurveTest`, `DerivedStatFormulaTest`, `CharacterCreationTest`, `RequirementCheckerTest`,
  `StatTierTest`, `StatsRowLayoutTest`, `PrimaryStatTest`, `AttributeEffectFormulaTest`,
  `DamagePopupTest`) — 46 tests total, all headlessly runnable, no Minecraft client/display needed.

## Conventions & gotchas

- Only commit when asked. Build artifacts (`build/`, `.gradle/`, `run/`) are gitignored.
- When adding a new derived stat / class / requirement JSON, remember ids are namespaced
  (`thesystem:stealth`, not `stealth`) — see the "data files scan across every namespace" note
  above for why.
- If a new Fabric/Minecraft API signature is needed and you're not certain of it, verify against
  the real mapped jar (`javap` on classes extracted from Loom's `minecraftMaven` cache, or CFR for
  method bodies) or the library's real source/docs — every non-obvious signature in this codebase
  so far was confirmed that way, not assumed from memory. This project reused
  `~/.local/jdks/temurin-21/bin/javap` and a Maven-Central-downloaded CFR jar for this, same
  technique `origins-mod-study` documents in its own `CLAUDE.md`.
