# Wire Stats Into Combat, Test-Dummy Mob, Damage Popups, Creative Tab

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task.

## Context

Investigation (three parallel Explore passes) confirmed that **none of the 5 `PrimaryStat` values
currently affect any real gameplay mechanic**. `VITALITY`/`STRENGTH`/`DEXTERITY`/`DEFENSE` are only
consumed by tooltip text; only `LUCK` has any live effect (the block-break requirement bypass) and
`DEXTERITY`+`LUCK` feed the Stealth derived stat. There is zero attribute-modifier code, zero
combat-damage mixin, and zero custom entity/item/creative-tab in this codebase at all — this mod
has been 100% player-side stat/logic/data so far, exactly as CLAUDE.md describes it.

The user asked to "test if the stats do anything" by adding a Level-1 test-dummy zombie. Since
nothing currently reads a stat's value for combat, spawning a low-stat mob would prove nothing on
its own — so, per the user's explicit decision, this plan also wires the 4 combat-relevant stats
into real vanilla `Attribute` effects, making the test dummy (and stat point allocation generally)
actually observable in combat for the first time.

Decisions already made by the user (final, not open questions):
- Wire all 4 combat stats into real attribute effects (Vitality→max health, Strength→melee damage,
  Defense→damage reduction via armor, Dexterity→attack speed). Luck stays as-is.
- The test dummy keeps full normal zombie AI (attacks, breaks doors, burns in daylight) — it's a
  believable weak enemy, not an inert prop.
- Damage-number popups show only for damage the player deals, visible only to that player.
- The deferred "mob level nametag" TODO item gets folded in now, generically (any non-player
  `LivingEntity` with a `StatHolder`, not hardcoded to the test dummy).

A Plan agent then produced a full technical design, decompiling every non-obvious Mojang-mapped
signature against the real mapped 1.20.1 jar and the pinned Fabric API submodule jars before relying
on it (this project's established verify-don't-guess convention) — findings below are ground truth,
not assumptions. Two load-bearing findings from that pass:
- **Vanilla `Zombie` has no `ATTACK_SPEED` attribute by default** (`Zombie.createAttributes()` →
  `Monster`/`Mob`/`LivingEntity` chain never adds it — only `Player.createAttributes()` does).
  Confirms the recompute logic must null-check `getAttribute(...)` per attribute, and the new test
  dummy entity type explicitly adds `ATTACK_SPEED` itself since it's the one entity this plan fully
  controls.
- **`StatHolderImpl`'s constructor sets `level = 1` as a raw field write, bypassing `setLevel(...)`**
  — a naive "hook the nametag into `setLevel()` only" would never fire for a freshly spawned mob.
  The plan below calls the nametag-refresh from three places (constructor, `setLevel`, `readFromNbt`)
  to account for this.

## Approach

Four new subsystems, ordered so each can be validated before the next depends on it: combat-formula
wiring first (testable against the player, who already exists) → test-dummy entity (exercises that
wiring against a second, weaker case, and hosts the nametag) → damage popups (benefits from having
the dummy to hit) → creative tab/spawn egg last (cosmetic access to already-working content).

**Tech Stack:** Java 17, Fabric Loader 0.19.3, Fabric API 0.92.11+1.20.1 (umbrella artifact — every
v1 module, including `fabric-object-builder-api-v1`, `fabric-item-group-api-v1`,
`fabric-rendering-v1`, is already transitively on the classpath, no build.gradle change needed),
Minecraft 1.20.1 (Mojang mappings), Cardinal Components API 5.2.2, JUnit 5.

## Global Constraints

- Mappings are Mojang official (`loom.officialMojangMappings()`) — use Mojang class/method names
  throughout, never Yarn.
- Gradle runs on Java 21 (`JAVA_HOME=~/.local/jdks/temurin-21`); the mod itself compiles for
  Java 17 (`options.release = 17`) — do not use Java 18+ language features.
- Build/test command: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build` from the worktree root.
- Only commit when the task step says to. Never use `git commit --amend`.
- JSON data files must be lint-checked after editing:
  `python3 -c "import json,glob;[json.load(open(f)) for f in glob.glob('src/main/resources/**/*.json', recursive=True)]"`
- Any non-obvious Mojang-mapped API signature (attribute classes, mixin injection targets, Fabric
  API builder methods, entity/item constructors) MUST be verified against the real mapped jar
  (`javap`/CFR on classes extracted from Loom's `minecraftMaven` cache, and the pinned Fabric API
  submodule jars resolved from the umbrella artifact's POM) before being relied on — this project
  never guesses signatures from memory. A prior design pass already decompiled and confirmed every
  signature named below (see the exact findings inline in each task); an implementer relying on
  those confirmed signatures does not need to re-decompile them, but MUST decompile anything this
  plan does not already give an exact, confirmed signature for.
- Combat/entity/rendering/mixin code cannot be headlessly tested (no display in this environment).
  A successful compile is the verification bar for that code; only the two explicitly pure classes
  (`AttributeEffectFormula`, `DamagePopup`) get JUnit tests, matching this codebase's existing
  convention (`XpCurveTest`, `DerivedStatFormulaTest`, `StatTierTest`, `StatsRowLayoutTest`, etc.).

---

### Task 1 — `AttributeEffectFormula` (pure, unit-tested)

**Files:**
- Create: `src/main/java/com/example/thesystem/stat/AttributeEffectFormula.java`
- Test: `src/test/java/com/example/thesystem/stat/AttributeEffectFormulaTest.java`

**Interfaces:**
- Produces: a way to convert a raw `PrimaryStat` value into an attribute bonus amount for one of
  the 4 combat-relevant stats (VITALITY, STRENGTH, DEXTERITY, DEFENSE — LUCK is excluded, it stays
  wired only to the existing requirement-bypass/Stealth logic). Used by Task 2 (`StatHolderImpl`).

Mirror `DerivedStatFormula`'s existing convention exactly: pure static logic, zero Minecraft
imports, a `final` class with a private constructor. One method per stat, or a single
`bonusFor(PrimaryStat stat, double statValue) -> double` dispatching via `switch` (your choice,
whichever reads more like this codebase's existing style — `DerivedStatFormula` uses a single
`evaluate(...)` entry point, so a single dispatch method is probably the better match). Each
mapping is a simple linear `statValue * PER_POINT_CONSTANT`, with named `private static final
double` constants at the top of the file, one per stat, each with a one-line comment explicitly
flagging it as a tunable placeholder (same spirit as this project's example classes/derived stats
being explicitly "not final content" — do not agonize over exact game balance, these are starting
values meant to be changed later by editing one number).

Starting constants (feel free to name them e.g. `VITALITY_HEALTH_PER_POINT` etc.):
- VITALITY → `0.04` (500 stat value → +20 max health, i.e. +10 hearts)
- STRENGTH → `0.02` (500 → +10 attack damage)
- DEFENSE → `0.02` (500 → +10 armor points; vanilla's effective armor formula saturates well before
  this, which is fine for a placeholder)
- DEXTERITY → `0.002` (500 → +1.0 attack-speed attribute units)
- LUCK is not part of this class at all.

Unit tests: a stat value of `0.0` produces a bonus of `0.0` for every stat; a known non-zero value
produces the expected bonus per stat (compute by hand using the constants above); increasing the
input value strictly increases the output bonus (monotonicity) for every stat.

**Step 1: write the failing tests, Step 2: confirm they fail to compile, Step 3: implement the
class, Step 4: confirm tests pass, Step 5: commit** (following this project's established
TDD-per-task rhythm from the HUD rework plan — the exact test code isn't dictated verbatim here
since the constants above are all an implementer needs to derive correct assertions).

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.stat.AttributeEffectFormulaTest"`

```bash
git add src/main/java/com/example/thesystem/stat/AttributeEffectFormula.java src/test/java/com/example/thesystem/stat/AttributeEffectFormulaTest.java
git commit -m "Add AttributeEffectFormula mapping primary stats to combat attribute bonuses"
```

---

### Task 2 — Wire attribute effects into `StatHolderImpl`

**Files:**
- Modify: `src/main/java/com/example/thesystem/component/StatHolderImpl.java`

**Interfaces:**
- Consumes: `AttributeEffectFormula` (Task 1).
- Produces: no public interface change — `setStat`/`readFromNbt` keep their existing signatures,
  they just also apply real attribute effects now.

**Decompilation-confirmed facts to rely on** (already verified against the mapped 1.20.1 jar — do
not re-verify, just use):
- `AttributeModifier(UUID, String, double, AttributeModifier.Operation)` constructor exists exactly
  as shown.
- `AttributeInstance.getModifier(UUID)`, `.removeModifier(UUID)`, `.addPermanentModifier(AttributeModifier)`
  all exist with those exact names.
- `LivingEntity.getAttribute(Attribute)` returns a nullable `AttributeInstance` — **vanilla
  `Zombie` has no `Attributes.ATTACK_SPEED` registered by default** (confirmed: `Zombie.createAttributes()`
  never adds it, only `Player.createAttributes()` does), so this code MUST null-check
  `getAttribute(...)` per attribute and skip gracefully (`continue`) when null, since it needs to
  run safely against players, the new test dummy (Task 3, which explicitly adds `ATTACK_SPEED`),
  and any other future `LivingEntity`.
- The entity's `AttributeMap` is always constructed in the `Entity`/`LivingEntity` constructor,
  before any Cardinal Component attaches — so calling `getAttribute(...)` is always safe by the
  time any `StatHolderImpl` method runs, including during `readFromNbt`.

**Step 1:** Add a private method, roughly:
```java
private static final java.util.Map<PrimaryStat, net.minecraft.world.entity.ai.attributes.Attribute> ATTRIBUTE_STATS = java.util.Map.of(
        PrimaryStat.VITALITY, net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH,
        PrimaryStat.STRENGTH, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
        PrimaryStat.DEFENSE, net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,
        PrimaryStat.DEXTERITY, net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED
);

private void applyAttributeEffects() {
    if (entity.level().isClientSide()) {
        return;
    }
    for (Map.Entry<PrimaryStat, Attribute> mapping : ATTRIBUTE_STATS.entrySet()) {
        AttributeInstance instance = entity.getAttribute(mapping.getValue());
        if (instance == null) {
            continue;
        }
        PrimaryStat stat = mapping.getKey();
        UUID modifierId = UUID.nameUUIDFromBytes(("thesystem:" + stat.key()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (instance.getModifier(modifierId) != null) {
            instance.removeModifier(modifierId);
        }
        double bonus = AttributeEffectFormula.bonusFor(stat, primaryStats.get(stat));
        instance.addPermanentModifier(new AttributeModifier(modifierId, "thesystem:" + stat.key() + "_bonus", bonus, AttributeModifier.Operation.ADDITION));
    }
}
```
(Adjust imports/organize as fits the file's existing style — this is the exact logic, not
necessarily the exact final code layout.)

**Step 2:** Call `applyAttributeEffects();` from `setStat(...)` (alongside the existing
`recomputeDerivedStats()`/`sync()` calls) and from `readFromNbt(...)` (after primary stats are
populated from NBT — covers a freshly-loaded entity/player whose persisted stats are already
non-zero, e.g. after a relog).

**Step 3:** Build to confirm it compiles: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`

Not unit-testable (touches `LivingEntity`/`AttributeInstance`) — joins the manual-verification
checklist (see Task 9 below).

```bash
git add src/main/java/com/example/thesystem/component/StatHolderImpl.java
git commit -m "Wire primary stats into real combat attribute effects"
```

---

### Task 3 — Test-dummy entity type (`thesystem:test_dummy`)

**Files:**
- Create: `src/main/java/com/example/thesystem/entity/TestDummyZombie.java`
- Create: `src/main/java/com/example/thesystem/entity/ModEntities.java`
- Modify: `src/main/java/com/example/thesystem/TheSystem.java`

**Interfaces:**
- Consumes: nothing from earlier tasks directly (it exercises Task 2's wiring at runtime, not at
  compile time).
- Produces: `ModEntities.TEST_DUMMY` — a `EntityType<TestDummyZombie>` constant. Used by Task 7
  (`ModItems`, for the spawn egg).

**Decompilation-confirmed facts to rely on:**
- `Zombie(EntityType<? extends Zombie>, Level)` — public two-arg constructor, exactly what a
  Fabric `EntityFactory<T>` needs.
- Real vanilla `EntityType.ZOMBIE` registration parameters: `sized(0.6F, 1.95F)`,
  `clientTrackingRange(8)` — mirror these exactly for consistency with vanilla zombies.
- `FabricEntityTypeBuilder.createMob()` returns a builder with `.spawnGroup(MobCategory)`,
  `.entityFactory(EntityType.EntityFactory<T>)`, `.dimensions(EntityDimensions)`,
  `.trackRangeChunks(int)`, `.build()` — all confirmed present in the pinned
  `fabric-object-builder-api-v1` module.
- `FabricDefaultAttributeRegistry.register(EntityType<? extends LivingEntity>, AttributeSupplier.Builder)`
  confirmed exact overload.
- `Zombie.createAttributes()` returns an `AttributeSupplier.Builder` — chainable `.add(Attribute)`
  to add `Attributes.ATTACK_SPEED` (which vanilla `Zombie` lacks by default, confirmed in Task 2).

**Step 1:** Create `TestDummyZombie.java`:
```java
package com.example.thesystem.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

/**
 * A test-dummy mob for exercising the stats framework end-to-end: identical to vanilla Zombie in
 * every way (full AI, no overrides) except its own registry id, so it can be deliberately spawned
 * and identified separately from ordinary zombies. Its stats start at StatHolderImpl's own
 * defaults (Level 1, every PrimaryStat at 0.0) with no extra initialization needed here.
 */
public class TestDummyZombie extends Zombie {
    public TestDummyZombie(EntityType<? extends Zombie> entityType, Level level) {
        super(entityType, level);
    }

    /** Adds ATTACK_SPEED, which vanilla Zombie's own createAttributes() omits by default. */
    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.ATTACK_SPEED);
    }
}
```

**Step 2:** Create `ModEntities.java`, style-matching `ModNetworking.java` (final class, private
constructor, `public static final` fields, a `public static void register()` method):
```java
package com.example.thesystem.entity;

import com.example.thesystem.TheSystem;
import net.fabricmc.fabric.api.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    public static final EntityType<TestDummyZombie> TEST_DUMMY = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            TheSystem.id("test_dummy"),
            FabricEntityTypeBuilder.createMob()
                    .spawnGroup(MobCategory.MONSTER)
                    .entityFactory(TestDummyZombie::new)
                    .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                    .trackRangeChunks(8)
                    .build()
    );

    private ModEntities() {
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(TEST_DUMMY, TestDummyZombie.createAttributes());
    }
}
```
(Verify the exact import paths for `FabricEntityTypeBuilder`/`FabricDefaultAttributeRegistry` in
this Fabric API version if the above don't compile as written — the class names/methods are
confirmed correct, package paths should match the sibling projects' own equivalent imports if
there's any doubt; check `origins-mod-study`'s or `mythicarsenal`'s `ModEntities.java` for the
exact import lines they use for `FabricEntityTypeBuilder`, since both already compile successfully
against a Fabric API version in the same family.)

**Step 3:** Modify `TheSystem.java`: add `ModEntities.register();` to `onInitialize()`, right after
`DebugCommand.register();` (before anything else, since later tasks reference `ModEntities.TEST_DUMMY`).

**Step 4:** Build to confirm it compiles: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`

No stat-initialization code needed — `StatHolderImpl`'s existing Level-1/all-zero-stats constructor
default already makes this a "very low stats" test dummy with zero extra code.

Manual verification only (see Task 9): `/summon thesystem:test_dummy`, confirm normal zombie AI.

```bash
git add src/main/java/com/example/thesystem/entity/TestDummyZombie.java src/main/java/com/example/thesystem/entity/ModEntities.java src/main/java/com/example/thesystem/TheSystem.java
git commit -m "Register thesystem:test_dummy entity type extending vanilla Zombie"
```

---

### Task 4 — Generic non-player level nametag

**Files:**
- Modify: `src/main/java/com/example/thesystem/component/StatHolderImpl.java`

**Interfaces:**
- Consumes: nothing new.
- Produces: no interface change.

**Decompilation-confirmed facts to rely on:**
- `Entity.setCustomName(Component)`, `Entity.setCustomNameVisible(boolean)` both confirmed.
- `EntityType.getDescription()` returns `Component` — "this entity type's display name."
- Vanilla's own name-tag render path already renders any entity with a non-null, visible custom
  name using standard nametag styling/distance-culling — no new render hook needed at all.

**Step 1:** Add a private method:
```java
private void updateNonPlayerNameTag() {
    if (entity instanceof net.minecraft.world.entity.player.Player) {
        return;
    }
    net.minecraft.network.chat.Component label = net.minecraft.network.chat.Component.empty()
            .append(entity.getType().getDescription())
            .append(" Lv." + level);
    entity.setCustomName(label);
    entity.setCustomNameVisible(true);
}
```

**Step 2:** Call `updateNonPlayerNameTag();` from **three** places — this is deliberate, not
redundant: (a) the constructor, right after `this.entity = entity;` is assigned (covers a freshly
spawned mob immediately showing "Lv.1" — necessary because the constructor sets the `level` field
directly, bypassing `setLevel(...)`, so a naive "only hook `setLevel`" would never fire for a fresh
mob); (b) `setLevel(...)` (covers real level-ups, whenever a future mob-leveling sub-project adds
them); (c) `readFromNbt(...)` (idempotent re-assertion after a relog/world load — cheap, harmless).

**Step 3:** Build to confirm it compiles: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`

Deliberately entity-generic: no `TestDummyZombie`-specific code anywhere in this method, works for
any future `LivingEntity` with a `StatHolder`.

Manual verification only (see Task 9): summon a test dummy, confirm "Zombie Lv.1" renders above its
head with normal vanilla nametag styling.

```bash
git add src/main/java/com/example/thesystem/component/StatHolderImpl.java
git commit -m "Auto-refresh a generic level nametag for non-player LivingEntity holders"
```

---

### Task 5 — Server-side damage-dealt capture (first non-client mixin)

**Files:**
- Create: `src/main/java/com/example/thesystem/mixin/LivingEntityDamageMixin.java`
- Create: `src/main/java/com/example/thesystem/network/DamagePopupNetworking.java`
- Modify: `src/main/resources/thesystem.mixins.json`

**Interfaces:**
- Produces: `DamagePopupNetworking.DAMAGE_POPUP` (a `ResourceLocation` packet id) and
  `DamagePopupNetworking.sendDamagePopup(ServerPlayer, LivingEntity, float)`. Used by Task 6
  (client-side receiver).

**Decompilation-confirmed facts to rely on** (already verified against the mapped 1.20.1 jar):
- `LivingEntity.actuallyHurt(DamageSource, float)` is a protected method where the final,
  post-armor/post-absorption damage amount is computed as the method's own local `f`, and
  immediately before subtracting health, it calls `this.getCombatTracker().recordDamage(damageSource, f)`
  **exactly once**, only when `f != 0.0f`, with `f` passed as a **plain method argument** — this is
  the confirmed, robust injection point (far more robust than `@Inject`+`LocalCapture` at `TAIL`,
  since `actuallyHurt` has two early-return branches before that point).
- `CombatTracker.recordDamage(DamageSource, float)` lives in
  `net.minecraft.world.damagesource.CombatTracker`.
- `DamageSource.getEntity()` returns a nullable `Entity` — the attacker/owner.

**Step 1:** Create `LivingEntityDamageMixin.java` (package `com.example.thesystem.mixin` — common,
**not** `.client`, since this must run on a dedicated server too):
```java
package com.example.thesystem.mixin;

import com.example.thesystem.network.DamagePopupNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageMixin {
    @Redirect(method = "actuallyHurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/damagesource/CombatTracker;recordDamage(Lnet/minecraft/world/damagesource/DamageSource;F)V"))
    private void thesystem$captureFinalDamage(CombatTracker tracker, DamageSource damageSource, float amount) {
        tracker.recordDamage(damageSource, amount);
        if (damageSource.getEntity() instanceof ServerPlayer attacker) {
            DamagePopupNetworking.sendDamagePopup(attacker, (LivingEntity) (Object) this, amount);
        }
    }
}
```

**Step 2:** Modify `thesystem.mixins.json` — add `"mixin.LivingEntityDamageMixin"` to the currently
empty top-level `"mixins"` array (not `"client"`):
```json
{
	"required": true,
	"minVersion": "0.8",
	"package": "com.example.thesystem.mixin",
	"compatibilityLevel": "JAVA_17",
	"mixins": [
		"mixin.LivingEntityDamageMixin"
	],
	"client": [
		"client.MouseScrollMixin",
		"client.MousePressMixin",
		"client.AttackConfirmMixin"
	],
	"injectors": {
		"defaultRequire": 1
	}
}
```

**Step 3:** Create `DamagePopupNetworking.java`, style-matching `ModNetworking.java`:
```java
package com.example.thesystem.network;

import com.example.thesystem.TheSystem;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

public final class DamagePopupNetworking {
    public static final ResourceLocation DAMAGE_POPUP = TheSystem.id("damage_popup");

    private DamagePopupNetworking() {
    }

    public static void sendDamagePopup(ServerPlayer attacker, LivingEntity target, float amount) {
        FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        buf.writeVarInt(target.getId());
        buf.writeFloat(amount);
        ServerPlayNetworking.send(attacker, DAMAGE_POPUP, buf);
    }
}
```

**Step 4:** Build to confirm it compiles: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`

Not unit-testable (mixin + real damage pipeline). Manual verification only (see Task 9): hit a mob,
confirm exactly one popup packet per hit is sent, confirm a bystander player gets nothing.

```bash
git add src/main/java/com/example/thesystem/mixin/LivingEntityDamageMixin.java src/main/java/com/example/thesystem/network/DamagePopupNetworking.java src/main/resources/thesystem.mixins.json
git commit -m "Capture final dealt-damage amount and notify the attacking player"
```

---

### Task 6 — Client-side damage-popup data/manager/render

**Files:**
- Create: `src/main/java/com/example/thesystem/client/hud/DamagePopup.java`
- Test: `src/test/java/com/example/thesystem/client/hud/DamagePopupTest.java`
- Create: `src/main/java/com/example/thesystem/client/hud/DamagePopupManager.java`
- Create: `src/main/java/com/example/thesystem/client/hud/DamagePopupRenderer.java`
- Modify: `src/main/java/com/example/thesystem/client/TheSystemClient.java`

**Interfaces:**
- Consumes: `DamagePopupNetworking.DAMAGE_POPUP` (Task 5).
- Produces: no public interface consumed elsewhere — this is the terminal render step.

**Decompilation-confirmed facts to rely on:**
- Fabric API's `WorldRenderEvents.AFTER_ENTITIES` (functional method `afterEntities(WorldRenderContext)`)
  confirmed present in the pinned `fabric-rendering-v1` module. `WorldRenderContext` exposes
  `matrixStack()` (`PoseStack`), `camera()` (`Camera`), `consumers()` (`MultiBufferSource`),
  `tickDelta()`. `Camera.rotation()` returns a `Quaternionf` directly, `Camera.getPosition()`
  returns `Vec3`.
- Billboard technique, decompiled from vanilla's own `EntityRenderer.renderNameTag`:
  `poseStack.pushPose(); poseStack.translate(x, y, z); poseStack.mulPose(cameraRotationQuaternion);
  poseStack.scale(-0.025F, -0.025F, 0.025F); Matrix4f m = poseStack.last().pose();
  font.drawInBatch(text, -font.width(text)/2f, 0, color, false, m, buffer,
  Font.DisplayMode.SEE_THROUGH, backgroundColor, packedLight); poseStack.popPose();` — reuse this
  exact sequence, substituting the target entity's interpolated position (relative to the camera
  position) for the translate, and animating an upward Y-offset plus alpha fade over the popup's
  lifetime instead of the fixed nametag offset.

**Step 1:** Create `DamagePopup.java` — pure data/logic (mirrors `StatTier`/`StatsRowLayout`'s
separation from rendering, zero Minecraft imports):
```java
package com.example.thesystem.client.hud;

public final class DamagePopup {
    private static final long LIFETIME_MILLIS = 1000L;
    private static final float RISE_PIXELS_PER_MILLI = 0.02f;

    private final int entityId;
    private final float amount;
    private final long spawnTimeMillis;
    private final float jitterX;

    public DamagePopup(int entityId, float amount, long spawnTimeMillis, float jitterX) {
        this.entityId = entityId;
        this.amount = amount;
        this.spawnTimeMillis = spawnTimeMillis;
        this.jitterX = jitterX;
    }

    public int entityId() {
        return entityId;
    }

    public float amount() {
        return amount;
    }

    public float jitterX() {
        return jitterX;
    }

    public long ageMillis(long now) {
        return now - spawnTimeMillis;
    }

    public boolean isExpired(long now) {
        return ageMillis(now) >= LIFETIME_MILLIS;
    }

    public float yOffset(long now) {
        return ageMillis(now) * RISE_PIXELS_PER_MILLI;
    }

    public float alpha(long now) {
        float remaining = 1.0f - (float) ageMillis(now) / LIFETIME_MILLIS;
        return Math.max(0.0f, Math.min(1.0f, remaining));
    }
}
```

Write `DamagePopupTest.java` covering: not expired at spawn time, expired at/after 1000ms,
`yOffset` increases monotonically with age, `alpha` is 1.0 at spawn and decreases toward 0.0 as age
approaches the lifetime.

**Step 2:** Create `DamagePopupManager.java`:
```java
package com.example.thesystem.client.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class DamagePopupManager {
    private static final List<DamagePopup> ACTIVE = new ArrayList<>();
    private static final Random RANDOM = new Random();

    private DamagePopupManager() {
    }

    public static void add(int entityId, float amount) {
        float jitterX = (RANDOM.nextFloat() - 0.5f) * 0.3f;
        ACTIVE.add(new DamagePopup(entityId, amount, System.currentTimeMillis(), jitterX));
    }

    public static void removeExpired() {
        long now = System.currentTimeMillis();
        ACTIVE.removeIf(popup -> popup.isExpired(now));
    }

    public static List<DamagePopup> active() {
        return ACTIVE;
    }
}
```

**Step 3:** Create `DamagePopupRenderer.java`, registering on `WorldRenderEvents.AFTER_ENTITIES`,
iterating `DamagePopupManager.active()` (calling `removeExpired()` first each frame), resolving
each popup's target entity via `context.world().getEntity(popup.entityId())` (skip if null),
computing its position relative to the camera, and drawing using the exact billboard sequence
above with `popup.yOffset(now)` added to the vertical translate and `popup.alpha(now)` folded into
the text color's alpha channel. Use a `public static void register()` method, following this
project's existing registrar convention.

**Step 4:** Modify `TheSystemClient.java` — add inside `onInitializeClient()`:
```java
ClientPlayNetworking.registerGlobalReceiver(DamagePopupNetworking.DAMAGE_POPUP, (client, handler, buf, responseSender) -> {
    int entityId = buf.readVarInt();
    float amount = buf.readFloat();
    client.execute(() -> DamagePopupManager.add(entityId, amount));
});
DamagePopupRenderer.register();
```

**Step 5:** Build to confirm it compiles and run the new test:
`JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`

Manual verification only for the manager/renderer (see Task 9): popups appear above the hit mob,
drift up, fade over ~1s, don't appear for a bystander player.

```bash
git add src/main/java/com/example/thesystem/client/hud/DamagePopup.java src/test/java/com/example/thesystem/client/hud/DamagePopupTest.java src/main/java/com/example/thesystem/client/hud/DamagePopupManager.java src/main/java/com/example/thesystem/client/hud/DamagePopupRenderer.java src/main/java/com/example/thesystem/client/TheSystemClient.java
git commit -m "Render Genshin-style floating damage numbers for damage the player deals"
```

---

### Task 7 — `ModItems`, `ModItemGroups`, spawn egg, lang, model

**Files:**
- Create: `src/main/java/com/example/thesystem/item/ModItems.java`
- Create: `src/main/java/com/example/thesystem/item/ModItemGroups.java`
- Create: `src/main/resources/assets/thesystem/models/item/test_dummy_spawn_egg.json`
- Modify: `src/main/resources/assets/thesystem/lang/en_us.json`
- Modify: `src/main/java/com/example/thesystem/TheSystem.java`

**Interfaces:**
- Consumes: `ModEntities.TEST_DUMMY` (Task 3).
- Produces: nothing consumed elsewhere — this is the final, cosmetic-access task.

**Decompilation-confirmed facts to rely on:**
- `SpawnEggItem(EntityType<? extends Mob>, int backgroundColor, int highlightColor, Item.Properties)`
  — confirmed exact constructor, self-registers into its own internal `BY_ID` map.
- `ItemColors.createDefault(...)` auto-registers a tint handler for every spawn egg present in the
  item registry at client-bootstrap time (backed by that same map) — as long as the item is
  registered normally before that point (which it always is), the two constructor colors are
  picked up with **zero extra client code or texture file**. A model of `{"parent":
  "item/template_spawn_egg"}` is sufficient.
- `FabricItemGroup.builder()` returns a real `CreativeModeTab.Builder` directly, with `.title(Component)`,
  `.icon(Supplier<ItemStack>)`, `.displayItems(CreativeModeTab.DisplayItemsGenerator)` (functional
  method `accept(ItemDisplayParameters, CreativeModeTab.Output)`, where `Output.accept(ItemLike)`
  is a default method) — all confirmed present.
- `BuiltInRegistries.CREATIVE_MODE_TAB` and `BuiltInRegistries.ITEM` both confirmed real fields.

**Step 1:** Create `ModItems.java`, style-matching `ModNetworking.java`:
```java
package com.example.thesystem.item;

import com.example.thesystem.TheSystem;
import com.example.thesystem.entity.ModEntities;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

public final class ModItems {
    public static final Item TEST_DUMMY_SPAWN_EGG = Registry.register(
            BuiltInRegistries.ITEM,
            TheSystem.id("test_dummy_spawn_egg"),
            new SpawnEggItem(ModEntities.TEST_DUMMY, 0x5D8A44, 0x2E4B1E, new Item.Properties())
    );

    private ModItems() {
    }

    public static void register() {
    }
}
```
(The two hex colors are a plausible sickly-green zombie palette — cosmetic, not load-bearing;
adjust freely.)

**Step 2:** Create `ModItemGroups.java`:
```java
package com.example.thesystem.item;

import com.example.thesystem.TheSystem;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModItemGroups {
    public static final CreativeModeTab MAIN = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            TheSystem.id("main"),
            FabricItemGroup.builder()
                    .title(Component.translatable("itemGroup.thesystem.main"))
                    .icon(() -> new ItemStack(ModItems.TEST_DUMMY_SPAWN_EGG))
                    .displayItems((params, output) -> output.accept(ModItems.TEST_DUMMY_SPAWN_EGG))
                    .build()
    );

    private ModItemGroups() {
    }

    public static void register() {
    }
}
```

**Step 3:** Create `test_dummy_spawn_egg.json`:
```json
{
  "parent": "item/template_spawn_egg"
}
```

**Step 4:** Modify `en_us.json`, adding:
```json
"item.thesystem.test_dummy_spawn_egg": "Test Dummy Spawn Egg",
"entity.thesystem.test_dummy": "Zombie",
"itemGroup.thesystem.main": "the System"
```
(Merge into the existing JSON object rather than replacing the file — check current contents
first. `entity.thesystem.test_dummy` is deliberately "Zombie", not "Test Dummy", so the in-world
nametag from Task 4 reads naturally as "Zombie Lv.1".)

**Step 5:** Modify `TheSystem.java` — add `ModItems.register();` then `ModItemGroups.register();`
to `onInitialize()`, both immediately after `ModEntities.register();` (ordering matters: entities →
items → item groups, since each references the previous).

**Step 6:** Lint the JSON and build:
```bash
python3 -c "import json,glob;[json.load(open(f)) for f in glob.glob('src/main/resources/**/*.json', recursive=True)]"
JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build
```

Manual verification only (see Task 9): open creative inventory, confirm the new tab with a
correctly-tinted egg icon; confirm using it spawns a dummy showing "Zombie Lv.1".

```bash
git add src/main/java/com/example/thesystem/item/ModItems.java src/main/java/com/example/thesystem/item/ModItemGroups.java src/main/resources/assets/thesystem/models/item/test_dummy_spawn_egg.json src/main/resources/assets/thesystem/lang/en_us.json src/main/java/com/example/thesystem/TheSystem.java
git commit -m "Add test-dummy spawn egg and a creative-mode item group for the mod"
```

---

### Task 8 — Full build, CLAUDE.md/TODO.md update, jar build

**Files:**
- Modify: `CLAUDE.md`
- Modify: `TODO.md`

**Step 1:** Full clean build and test run:
```bash
JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew clean build
```
Expected: BUILD SUCCESSFUL, all unit tests pass, including the 2 new test classes
(`AttributeEffectFormulaTest`, `DamagePopupTest`) alongside every pre-existing test.

**Step 2:** Update `CLAUDE.md`:
- Add a new "Critical environment facts" bullet documenting: the 4 combat-relevant stats now have
  real attribute effects (name the formula class and the 4 attribute mappings), the
  replace-not-stack modifier pattern with its fixed deterministic UUID scheme, and the
  `Zombie`-lacks-`ATTACK_SPEED` gotcha.
- Add a bullet documenting the new `thesystem:test_dummy` entity (extends vanilla `Zombie`, zero AI
  changes, exists to exercise the stats framework) and the generic non-player nametag mechanism
  (three call sites in `StatHolderImpl`, and why — the constructor bypasses `setLevel`).
  documenting the first non-client mixin (`LivingEntityDamageMixin`, targeting `actuallyHurt`'s
  `CombatTracker.recordDamage` call via `@Redirect`) and the damage-popup packet/render pipeline,
  attacker-only, client-side billboard technique reused from vanilla's own nametag rendering.
- Update the "Layout" section to list the new packages/files: `entity/` (`TestDummyZombie`,
  `ModEntities`), `item/` (`ModItems`, `ModItemGroups`), the new `mixin/LivingEntityDamageMixin`
  (note it's in the common `mixin` package, not `mixin/client`, and why), the new
  `network/DamagePopupNetworking`, and the new `client/hud/` files (`DamagePopup`,
  `DamagePopupManager`, `DamagePopupRenderer`).
- Update the manual-verification checklist (replacing/extending the existing one) with: attribute
  effects changing real combat outcomes; test-dummy spawn/AI/nametag; damage popups appearing only
  for the attacker, drifting/fading correctly; creative-tab spawn egg spawning a correctly-labeled
  dummy.
- Update the test-count/test-class list to include the 2 new test classes.

**Step 3:** Update `TODO.md` — move the "Mob level nametag" item from "Next sub-projects
(deliberately deferred)" to done/changelog-appropriate status (it's now implemented, generically);
leave "Tag-gated XP" and "Mob leveling & evolution" as still deferred (out of scope for this plan).

**Step 4:** Commit:
```bash
git add CLAUDE.md TODO.md
git commit -m "Document combat-stat wiring, test dummy, damage popups, and creative tab"
```

**Step 5:** Build the jar for manual in-game testing:
```bash
JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build
```
Copy `build/libs/thesystem-1.0.0.jar` into the PrismLauncher "The System 1.20.1" instance's
`minecraft/mods/` folder (replacing the old one), per this project's standing habit of always
keeping that instance current.

---

## Unit-testable vs. manual-only

| Testable headlessly | Manual-only |
|---|---|
| `AttributeEffectFormula` (Task 1) | Attribute effects changing real combat outcomes (Task 2) |
| `DamagePopup` lifetime/drift/fade math (Task 6) | Test-dummy spawn/AI/nametag (Tasks 3–4) |
| | Mixin firing, packet reaching only the attacker (Task 5) |
| | Popup rendering/billboarding (Task 6) |
| | Creative tab, spawn egg icon/tint, item name (Task 7) |
