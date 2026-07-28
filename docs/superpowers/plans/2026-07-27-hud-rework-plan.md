# Stats HUD Rework Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the black-screen blur bug, reposition the stats panel to the left edge, make stat
values legible via tiered labels + bars, and add hover-based info tooltips and click-to-spend
point allocation.

**Architecture:** Extend the existing `HudRenderCallback`-based overlay (never a vanilla `Screen`,
preserving live WASD movement) rather than converting to one. Two new pure/testable classes carry
the non-rendering logic: `StatTier` (value → qualitative label) and `StatsRowLayout` (panel
geometry + mouse hit-testing, free of any Minecraft rendering classes). The broken PostChain-blur
subsystem (`BlurEffect`, `GameRendererAccessor`) is deleted outright, replaced by a flat dimmed
rectangle. Cursor release/regrab for mouse-hover uses vanilla's own `MouseHandler.releaseMouse()`/
`grabMouse()` directly — decompiling `MouseHandler` via CFR confirmed `grabMouse()` already resets
the tracked cursor position and sets `ignoreFirstMove` before regrabbing, so no custom mixin is
needed for that (the previous design doc's assumption that one was needed has been corrected).

**Tech Stack:** Java 17, Fabric Loader 0.19.3, Fabric API 0.92.11+1.20.1, Minecraft 1.20.1 (Mojang
mappings), Cardinal Components API 5.2.2, JUnit 5.

## Global Constraints

- Mappings are Mojang official (`loom.officialMojangMappings()`) — use Mojang class/method names
  throughout, never Yarn.
- Gradle runs on Java 21 (`JAVA_HOME=~/.local/jdks/temurin-21`); the mod itself compiles for
  Java 17 (`options.release = 17`) — do not use Java 18+ language features.
- Build/test command: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build` from
  `/home/chappadodle/Documents/Projects Claude Code/the-system`.
- Only commit when the task step says to. Never use `git commit --amend`.
- JSON data files must be lint-checked after editing:
  `python3 -c "import json,glob;[json.load(open(f)) for f in glob.glob('src/main/resources/**/*.json', recursive=True)]"`
- Client-rendering/input code (mouse hit-testing, tooltip rendering, cursor grab/release, dimmed
  background) cannot be headlessly tested — these join the existing manual-verification checklist
  in `CLAUDE.md` rather than getting JUnit tests. Only pure logic (`StatTier`, `StatsRowLayout`)
  gets unit tests, matching this codebase's existing convention (`XpCurveTest`,
  `DerivedStatFormulaTest`, etc.).

---

### Task 1: `StatTier` — value-to-label pure logic

**Files:**
- Create: `src/main/java/com/example/thesystem/stat/StatTier.java`
- Test: `src/test/java/com/example/thesystem/stat/StatTierTest.java`

**Interfaces:**
- Produces: `StatTier` enum with values `LOW, BELOW_AVERAGE, AVERAGE, HIGH, EXCEPTIONAL, LEGENDARY`;
  static method `StatTier.forRatio(double value, double referenceMax) -> StatTier`; instance
  method `label() -> String`. Used by Task 7 (`StatsHudOverlay`).

- [ ] **Step 1: Write the failing tests**

```java
package com.example.thesystem.stat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StatTierTest {
	private static final double MAX = 500.0;

	@Test
	void zeroValueIsLow() {
		assertEquals(StatTier.LOW, StatTier.forRatio(0.0, MAX));
	}

	@Test
	void justBelowTwentyPercentIsLow() {
		assertEquals(StatTier.LOW, StatTier.forRatio(MAX * 0.199, MAX));
	}

	@Test
	void exactlyTwentyPercentIsBelowAverage() {
		assertEquals(StatTier.BELOW_AVERAGE, StatTier.forRatio(MAX * 0.20, MAX));
	}

	@Test
	void exactlyFortyFivePercentIsAverage() {
		assertEquals(StatTier.AVERAGE, StatTier.forRatio(MAX * 0.45, MAX));
	}

	@Test
	void exactlySixtyFivePercentIsHigh() {
		assertEquals(StatTier.HIGH, StatTier.forRatio(MAX * 0.65, MAX));
	}

	@Test
	void exactlyEightyFivePercentIsExceptional() {
		assertEquals(StatTier.EXCEPTIONAL, StatTier.forRatio(MAX * 0.85, MAX));
	}

	@Test
	void justBelowOneHundredPercentIsExceptional() {
		assertEquals(StatTier.EXCEPTIONAL, StatTier.forRatio(MAX * 0.999, MAX));
	}

	@Test
	void exactlyOneHundredPercentIsLegendary() {
		assertEquals(StatTier.LEGENDARY, StatTier.forRatio(MAX, MAX));
	}

	@Test
	void wellPastReferenceMaxIsStillLegendary() {
		assertEquals(StatTier.LEGENDARY, StatTier.forRatio(MAX * 3, MAX));
	}

	@Test
	void labelsAreHumanReadable() {
		assertEquals("Low", StatTier.LOW.label());
		assertEquals("Below Average", StatTier.BELOW_AVERAGE.label());
		assertEquals("Average", StatTier.AVERAGE.label());
		assertEquals("High", StatTier.HIGH.label());
		assertEquals("Exceptional", StatTier.EXCEPTIONAL.label());
		assertEquals("Legendary", StatTier.LEGENDARY.label());
	}
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.stat.StatTierTest"`
Expected: FAIL (compile error — `StatTier` doesn't exist yet)

- [ ] **Step 3: Implement `StatTier`**

```java
package com.example.thesystem.stat;

/**
 * Qualitative read on a stat's value relative to a reference max — e.g. "Stealth 46 (Below
 * Average)" instead of a bare, meaningless number. Bands are non-overlapping half-open intervals
 * on [ratio, next) except the last, which is [1.0, +inf).
 */
public enum StatTier {
	LOW, BELOW_AVERAGE, AVERAGE, HIGH, EXCEPTIONAL, LEGENDARY;

	public static StatTier forRatio(double value, double referenceMax) {
		double ratio = value / referenceMax;
		if (ratio < 0.20) {
			return LOW;
		}
		if (ratio < 0.45) {
			return BELOW_AVERAGE;
		}
		if (ratio < 0.65) {
			return AVERAGE;
		}
		if (ratio < 0.85) {
			return HIGH;
		}
		if (ratio < 1.00) {
			return EXCEPTIONAL;
		}
		return LEGENDARY;
	}

	public String label() {
		return switch (this) {
			case LOW -> "Low";
			case BELOW_AVERAGE -> "Below Average";
			case AVERAGE -> "Average";
			case HIGH -> "High";
			case EXCEPTIONAL -> "Exceptional";
			case LEGENDARY -> "Legendary";
		};
	}
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.stat.StatTierTest"`
Expected: PASS (11 tests)

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/thesystem/stat/StatTier.java src/test/java/com/example/thesystem/stat/StatTierTest.java
git commit -m "Add StatTier for qualitative stat-value labels"
```

---

### Task 2: `StatsRowLayout` — panel geometry & mouse hit-testing

**Files:**
- Create: `src/main/java/com/example/thesystem/client/hud/StatsRowLayout.java`
- Test: `src/test/java/com/example/thesystem/client/hud/StatsRowLayoutTest.java`

**Interfaces:**
- Consumes: nothing (pure, no dependency on other tasks).
- Produces: constants `PANEL_X, PANEL_WIDTH, PADDING, ROW_HEIGHT, SECTION_LABEL_HEIGHT,
  SECTION_GAP, INFO_ICON_SIZE, HEADER_HEIGHT` (all `int`); methods `panelHeight(int
  primaryStatCount, int derivedStatCount) -> int`, `panelY(int screenHeight, int panelHeight) ->
  int`, `headerY(int panelY) -> int`, `primarySectionLabelY(int panelY) -> int`, `primaryRowY(int
  panelY, int rowIndex) -> int`, `derivedSectionLabelY(int panelY, int primaryStatCount) -> int`,
  `derivedRowY(int panelY, int primaryStatCount, int rowIndex) -> int`, `primaryRowAt(double
  mouseX, double mouseY, int panelY, int primaryStatCount) -> java.util.OptionalInt`,
  `isOverInfoIcon(double mouseX, double mouseY, int rowY) -> boolean`. Used by Task 7
  (`StatsHudOverlay`) and Task 8 (`AttackConfirmMixin`).

- [ ] **Step 1: Write the failing tests**

```java
package com.example.thesystem.client.hud;

import org.junit.jupiter.api.Test;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatsRowLayoutTest {
	@Test
	void panelHeightGrowsWithRowCounts() {
		int height5and1 = StatsRowLayout.panelHeight(5, 1);
		int height5and2 = StatsRowLayout.panelHeight(5, 2);
		assertEquals(StatsRowLayout.ROW_HEIGHT, height5and2 - height5and1);
	}

	@Test
	void primaryRowYIncreasesByRowHeightPerIndex() {
		int panelY = 100;
		int row0 = StatsRowLayout.primaryRowY(panelY, 0);
		int row1 = StatsRowLayout.primaryRowY(panelY, 1);
		assertEquals(StatsRowLayout.ROW_HEIGHT, row1 - row0);
	}

	@Test
	void derivedRowYStartsAfterPrimarySectionAndGap() {
		int panelY = 100;
		int primaryCount = 5;
		int lastPrimaryRowBottom = StatsRowLayout.primaryRowY(panelY, primaryCount - 1) + StatsRowLayout.ROW_HEIGHT;
		int derivedLabelY = StatsRowLayout.derivedSectionLabelY(panelY, primaryCount);
		assertTrue(derivedLabelY >= lastPrimaryRowBottom);
	}

	@Test
	void primaryRowAtHitsCorrectRow() {
		int panelY = 100;
		int primaryCount = 5;
		int row2Y = StatsRowLayout.primaryRowY(panelY, 2);
		double mouseX = StatsRowLayout.PANEL_X + 5;
		double mouseY = row2Y + 1;

		OptionalInt hit = StatsRowLayout.primaryRowAt(mouseX, mouseY, panelY, primaryCount);

		assertTrue(hit.isPresent());
		assertEquals(2, hit.getAsInt());
	}

	@Test
	void primaryRowAtMissesOutsidePanelWidth() {
		int panelY = 100;
		double mouseX = StatsRowLayout.PANEL_X - 5;
		double mouseY = StatsRowLayout.primaryRowY(panelY, 0) + 1;

		assertFalse(StatsRowLayout.primaryRowAt(mouseX, mouseY, panelY, 5).isPresent());
	}

	@Test
	void primaryRowAtMissesBetweenSections() {
		int panelY = 100;
		int primaryCount = 5;
		int lastPrimaryRowBottom = StatsRowLayout.primaryRowY(panelY, primaryCount - 1) + StatsRowLayout.ROW_HEIGHT;
		int derivedLabelY = StatsRowLayout.derivedSectionLabelY(panelY, primaryCount);
		// SECTION_GAP > 0 guarantees a real gap here; assert that precondition directly so this
		// test can't silently pass without exercising primaryRowAt if the constants ever change.
		assertTrue(derivedLabelY > lastPrimaryRowBottom, "expected a non-zero gap between sections");

		double mouseX = StatsRowLayout.PANEL_X + 5;
		double mouseY = lastPrimaryRowBottom + 1;
		assertFalse(StatsRowLayout.primaryRowAt(mouseX, mouseY, panelY, primaryCount).isPresent());
	}

	@Test
	void isOverInfoIconTrueInsideIconBounds() {
		int rowY = 200;
		int iconX = StatsRowLayout.PANEL_X + StatsRowLayout.PANEL_WIDTH - StatsRowLayout.PADDING - StatsRowLayout.INFO_ICON_SIZE;
		assertTrue(StatsRowLayout.isOverInfoIcon(iconX + 1, rowY + 1, rowY));
	}

	@Test
	void isOverInfoIconFalseJustOutsideBounds() {
		int rowY = 200;
		int iconX = StatsRowLayout.PANEL_X + StatsRowLayout.PANEL_WIDTH - StatsRowLayout.PADDING - StatsRowLayout.INFO_ICON_SIZE;
		assertFalse(StatsRowLayout.isOverInfoIcon(iconX - 1, rowY + 1, rowY));
		assertFalse(StatsRowLayout.isOverInfoIcon(iconX + 1, rowY - 1, rowY));
	}
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.client.hud.StatsRowLayoutTest"`
Expected: FAIL (compile error — `StatsRowLayout` doesn't exist yet)

- [ ] **Step 3: Implement `StatsRowLayout`**

```java
package com.example.thesystem.client.hud;

import java.util.OptionalInt;

/**
 * Pure geometry for the stats panel: section/row/icon bounding boxes and mouse hit-testing, kept
 * free of any Minecraft rendering classes so it's unit-testable like the rest of this panel's
 * logic. Pixel constants are conservative starting values, expected to be tuned visually during
 * manual playtesting — same limitation as any layout code that can't be verified headlessly.
 */
public final class StatsRowLayout {
	public static final int PANEL_X = 20;
	public static final int PANEL_WIDTH = 270;
	public static final int PADDING = 10;
	public static final int ROW_HEIGHT = 14;
	public static final int SECTION_LABEL_HEIGHT = 14;
	public static final int SECTION_GAP = 8;
	public static final int INFO_ICON_SIZE = 10;
	public static final int HEADER_HEIGHT = 14;

	private StatsRowLayout() {
	}

	public static int panelHeight(int primaryStatCount, int derivedStatCount) {
		return PADDING
				+ HEADER_HEIGHT + SECTION_GAP
				+ SECTION_LABEL_HEIGHT + ROW_HEIGHT * primaryStatCount + SECTION_GAP
				+ SECTION_LABEL_HEIGHT + ROW_HEIGHT * derivedStatCount
				+ PADDING;
	}

	public static int panelY(int screenHeight, int panelHeight) {
		return (screenHeight - panelHeight) / 2;
	}

	public static int headerY(int panelY) {
		return panelY + PADDING;
	}

	public static int primarySectionLabelY(int panelY) {
		return headerY(panelY) + HEADER_HEIGHT + SECTION_GAP;
	}

	public static int primaryRowY(int panelY, int rowIndex) {
		return primarySectionLabelY(panelY) + SECTION_LABEL_HEIGHT + ROW_HEIGHT * rowIndex;
	}

	public static int derivedSectionLabelY(int panelY, int primaryStatCount) {
		return primaryRowY(panelY, primaryStatCount) + SECTION_GAP;
	}

	public static int derivedRowY(int panelY, int primaryStatCount, int rowIndex) {
		return derivedSectionLabelY(panelY, primaryStatCount) + SECTION_LABEL_HEIGHT + ROW_HEIGHT * rowIndex;
	}

	/** Index of the primary-stat row the point falls in, or empty if it hits no row. */
	public static OptionalInt primaryRowAt(double mouseX, double mouseY, int panelY, int primaryStatCount) {
		if (mouseX < PANEL_X || mouseX > PANEL_X + PANEL_WIDTH) {
			return OptionalInt.empty();
		}
		for (int i = 0; i < primaryStatCount; i++) {
			int rowY = primaryRowY(panelY, i);
			if (mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) {
				return OptionalInt.of(i);
			}
		}
		return OptionalInt.empty();
	}

	/** Whether the point is over the info icon for a row whose top edge is at {@code rowY}. */
	public static boolean isOverInfoIcon(double mouseX, double mouseY, int rowY) {
		int iconX = PANEL_X + PANEL_WIDTH - PADDING - INFO_ICON_SIZE;
		return mouseX >= iconX && mouseX < iconX + INFO_ICON_SIZE
				&& mouseY >= rowY && mouseY < rowY + INFO_ICON_SIZE;
	}
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.client.hud.StatsRowLayoutTest"`
Expected: PASS (8 tests)

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/thesystem/client/hud/StatsRowLayout.java src/test/java/com/example/thesystem/client/hud/StatsRowLayoutTest.java
git commit -m "Add StatsRowLayout for panel geometry and mouse hit-testing"
```

---

### Task 3: Derived-stat descriptions (data-driven, for info tooltips)

**Files:**
- Modify: `src/main/java/com/example/thesystem/stat/DerivedStatDefinition.java`
- Modify: `src/main/java/com/example/thesystem/stat/DerivedStatRegistry.java:61-72` (the `parse` method)
- Modify: `src/main/resources/data/thesystem/derived_stats/stealth.json`
- Modify: `src/test/java/com/example/thesystem/stat/DerivedStatFormulaTest.java` (two `new
  DerivedStatDefinition(...)` call sites need the new trailing argument)

**Interfaces:**
- Produces: `DerivedStatDefinition` gains a 4th component, `description() -> String`. Used by
  Task 7 (`StatsHudOverlay`, for the Stealth info tooltip).

- [ ] **Step 1: Add the `description` field to the record**

Edit `DerivedStatDefinition.java`:

```java
package com.example.thesystem.stat;

import java.util.List;

/**
 * A derived stat, e.g. Stealth: a weighted combination of primary stats where each input's
 * effective weight is its own live proportional share of the total, not a static fraction.
 * See {@link DerivedStatFormula} for the evaluation itself.
 */
public record DerivedStatDefinition(String id, List<StatInput> inputs, double scale, String description) {
}
```

- [ ] **Step 2: Update `DerivedStatRegistry.parse` to read the new field**

In `DerivedStatRegistry.java`, replace the `parse` method (currently lines 61-72):

```java
	private static DerivedStatDefinition parse(String id, JsonObject json) {
		List<StatInput> inputs = new ArrayList<>();
		JsonArray inputsArray = json.getAsJsonArray("inputs");
		for (JsonElement inputElement : inputsArray) {
			JsonObject inputObject = inputElement.getAsJsonObject();
			PrimaryStat stat = PrimaryStat.byKey(inputObject.get("stat").getAsString());
			double baseWeight = inputObject.get("base_weight").getAsDouble();
			inputs.add(new StatInput(stat, baseWeight));
		}
		double scale = json.has("scale") ? json.get("scale").getAsDouble() : 1.0;
		String description = json.has("description") ? json.get("description").getAsString() : "No description available.";
		return new DerivedStatDefinition(id, inputs, scale, description);
	}
```

- [ ] **Step 3: Add the description to `stealth.json`**

```json
{
  "inputs": [
    { "stat": "dexterity", "base_weight": 0.6 },
    { "stat": "luck",      "base_weight": 0.4 }
  ],
  "scale": 100,
  "description": "How well you avoid detection. Combines Dexterity and Luck as a live proportional share, so whichever one is disproportionately higher dominates the result."
}
```

- [ ] **Step 4: Fix the now-broken test call sites**

In `DerivedStatFormulaTest.java`, both `new DerivedStatDefinition(...)` calls need a 4th argument.
Change:

```java
		DerivedStatDefinition stealth = new DerivedStatDefinition("stealth", List.of(
				new StatInput(PrimaryStat.DEXTERITY, 0.6),
				new StatInput(PrimaryStat.LUCK, 0.4)
		), 100.0);
```

to:

```java
		DerivedStatDefinition stealth = new DerivedStatDefinition("stealth", List.of(
				new StatInput(PrimaryStat.DEXTERITY, 0.6),
				new StatInput(PrimaryStat.LUCK, 0.4)
		), 100.0, "test description");
```

and the other three occurrences (`"test"` id, in `equalInputsSplitByBaseWeightAlone`,
`allZeroInputsProduceZeroNotNaN`, `missingInputStatDefaultsToZero`) each get `, "test description"`
appended to their constructor call in the same way.

- [ ] **Step 5: Lint the JSON and run the full test suite**

Run:
```bash
python3 -c "import json,glob;[json.load(open(f)) for f in glob.glob('src/main/resources/**/*.json', recursive=True)]"
JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test
```
Expected: JSON lint prints nothing (success); all tests PASS, including the 4 updated
`DerivedStatFormulaTest` cases.

- [ ] **Step 6: Commit**

```bash
git add src/main/java/com/example/thesystem/stat/DerivedStatDefinition.java src/main/java/com/example/thesystem/stat/DerivedStatRegistry.java src/main/resources/data/thesystem/derived_stats/stealth.json src/test/java/com/example/thesystem/stat/DerivedStatFormulaTest.java
git commit -m "Add description field to derived stat definitions"
```

---

### Task 4: Primary-stat descriptions (hardcoded, for info tooltips)

**Files:**
- Modify: `src/main/java/com/example/thesystem/stat/PrimaryStat.java`
- Test: `src/test/java/com/example/thesystem/stat/PrimaryStatTest.java`

**Interfaces:**
- Produces: `PrimaryStat.description() -> String`. Used by Task 7 (`StatsHudOverlay`).

- [ ] **Step 1: Write the failing test**

```java
package com.example.thesystem.stat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class PrimaryStatTest {
	@Test
	void everyPrimaryStatHasANonBlankDescription() {
		for (PrimaryStat stat : PrimaryStat.values()) {
			assertFalse(stat.description().isBlank(), stat + " has no description");
		}
	}
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.stat.PrimaryStatTest"`
Expected: FAIL (compile error — `description()` doesn't exist yet)

- [ ] **Step 3: Add `description()` to `PrimaryStat`**

Edit `PrimaryStat.java`, adding the method after `key()`:

```java
	/** Lowercase JSON key, e.g. "dexterity". */
	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Short player-facing explanation, shown in the stats panel's info tooltip. */
	public String description() {
		return switch (this) {
			case VITALITY -> "Increases max health.";
			case STRENGTH -> "Increases melee damage and heavy-tool effectiveness. Gates some high-tier resources at high values.";
			case DEXTERITY -> "Increases attack speed and contributes to Stealth.";
			case DEFENSE -> "Reduces incoming damage.";
			case LUCK -> "Improves loot rolls, contributes to Stealth, and can bypass some gated requirements at very high values.";
		};
	}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew test --tests "com.example.thesystem.stat.PrimaryStatTest"`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add src/main/java/com/example/thesystem/stat/PrimaryStat.java src/test/java/com/example/thesystem/stat/PrimaryStatTest.java
git commit -m "Add player-facing descriptions to PrimaryStat"
```

---

### Task 5: Delete the broken blur subsystem

**Files:**
- Delete: `src/main/java/com/example/thesystem/client/hud/BlurEffect.java`
- Delete: `src/main/java/com/example/thesystem/mixin/client/GameRendererAccessor.java`
- Modify: `src/main/resources/thesystem.mixins.json`
- Modify: `src/main/java/com/example/thesystem/client/ModKeyBindings.java`

**Interfaces:**
- Consumes: nothing from earlier tasks.
- Produces: nothing new — this is pure removal of dead/broken code, clearing the way for Task 6's
  dimmed-rectangle replacement.

- [ ] **Step 1: Delete the two files**

```bash
git rm src/main/java/com/example/thesystem/client/hud/BlurEffect.java
git rm src/main/java/com/example/thesystem/mixin/client/GameRendererAccessor.java
```

- [ ] **Step 2: Remove the mixin registration**

Edit `thesystem.mixins.json`, removing the `"client.GameRendererAccessor"` line:

```json
{
	"required": true,
	"minVersion": "0.8",
	"package": "com.example.thesystem.mixin",
	"compatibilityLevel": "JAVA_17",
	"mixins": [],
	"client": [
		"client.MouseScrollMixin",
		"client.AttackConfirmMixin"
	],
	"injectors": {
		"defaultRequire": 1
	}
}
```

- [ ] **Step 3: Remove the dead call from `ModKeyBindings`**

Edit `ModKeyBindings.java`: remove the `import com.example.thesystem.client.hud.BlurEffect;` line
and the `BlurEffect.update();` call inside `END_CLIENT_TICK.register`:

```java
package com.example.thesystem.client;

import com.example.thesystem.client.hud.StatsPanelState;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;

/**
 * Toggle + arrow-key navigation for the stats overlay. Scroll-wheel navigation is handled
 * separately by {@link com.example.thesystem.mixin.client.MouseScrollMixin} (no public Fabric API
 * scroll event exists); these are ordinary {@code KeyMapping}s polled once per client tick, the
 * standard Minecraft idiom (a {@code KeyMapping} isn't itself event-driven).
 */
public final class ModKeyBindings {
	public static KeyMapping togglePanel;
	public static KeyMapping navUp;
	public static KeyMapping navDown;

	private ModKeyBindings() {
	}

	public static void register() {
		togglePanel = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.thesystem.toggle_panel", InputConstants.Type.KEYSYM, InputConstants.KEY_K, "category.thesystem"));
		navUp = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.thesystem.nav_up", InputConstants.Type.KEYSYM, InputConstants.KEY_UP, "category.thesystem"));
		navDown = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.thesystem.nav_down", InputConstants.Type.KEYSYM, InputConstants.KEY_DOWN, "category.thesystem"));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (togglePanel.consumeClick()) {
				StatsPanelState.toggle();
			}
			while (navUp.consumeClick()) {
				StatsPanelState.moveSelection(-1);
			}
			while (navDown.consumeClick()) {
				StatsPanelState.moveSelection(1);
			}
		});
	}
}
```

- [ ] **Step 4: Build to confirm it still compiles**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL (no references to the deleted classes remain)

- [ ] **Step 5: Commit**

```bash
git add -A src/main/java/com/example/thesystem/client/hud/BlurEffect.java src/main/java/com/example/thesystem/mixin/client/GameRendererAccessor.java src/main/resources/thesystem.mixins.json src/main/java/com/example/thesystem/client/ModKeyBindings.java
git commit -m "Delete broken PostChain-blur subsystem"
```

---

### Task 6: Cursor release/grab wired to panel open/close

**Files:**
- Modify: `src/main/java/com/example/thesystem/client/hud/StatsPanelState.java`

**Interfaces:**
- Consumes: `net.minecraft.client.Minecraft.getInstance().mouseHandler` — a `MouseHandler` with
  public `releaseMouse()` / `grabMouse()` methods (confirmed via decompiling the mapped 1.20.1
  jar: both already reset the tracked cursor position and set `ignoreFirstMove` on regrab, so no
  additional snap-prevention code is needed here).
- Produces: no interface change — `toggle()`/`close()` keep their existing signatures, they just
  now also touch the cursor.

- [ ] **Step 1: Update `StatsPanelState`**

```java
package com.example.thesystem.client.hud;

import com.example.thesystem.stat.PrimaryStat;
import net.minecraft.client.Minecraft;

/**
 * Client-only state for the non-modal stats overlay: whether it's open, and which row is
 * selected for scroll/arrow navigation. Cursor release/grab is driven from here (the single
 * authoritative state-transition point) using vanilla's own {@code MouseHandler.releaseMouse()}/
 * {@code grabMouse()} — both already handle the regrab-position reset internally, verified by
 * decompiling the mapped jar, so no custom mixin is needed for that.
 */
public final class StatsPanelState {
	private static boolean open = false;
	private static int selectedRow = 0;

	private static final int ROW_COUNT = PrimaryStat.values().length;

	private StatsPanelState() {
	}

	public static boolean isOpen() {
		return open;
	}

	public static void toggle() {
		open = !open;
		if (open) {
			Minecraft.getInstance().mouseHandler.releaseMouse();
		} else {
			selectedRow = 0;
			Minecraft.getInstance().mouseHandler.grabMouse();
		}
	}

	public static void close() {
		if (open) {
			Minecraft.getInstance().mouseHandler.grabMouse();
		}
		open = false;
		selectedRow = 0;
	}

	public static int selectedRow() {
		return selectedRow;
	}

	public static void moveSelection(int delta) {
		selectedRow = Math.floorMod(selectedRow + delta, ROW_COUNT);
	}
}
```

- [ ] **Step 2: Build to confirm it compiles**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/example/thesystem/client/hud/StatsPanelState.java
git commit -m "Release/grab cursor on stats panel open/close"
```

---

### Task 7: Rewrite `StatsHudOverlay` — dimmed backdrop, sectioned left panel, bars, tooltips

**Files:**
- Modify: `src/main/java/com/example/thesystem/client/hud/StatsHudOverlay.java` (full rewrite)

**Interfaces:**
- Consumes: `StatTier.forRatio`/`.label()` (Task 1), `StatsRowLayout.*` (Task 2),
  `DerivedStatDefinition.description()` (Task 3), `PrimaryStat.description()` (Task 4),
  `StatHolder` (existing: `getStat`, `getLevel`, `getXp`, `getUnspentPoints`, `getDerivedStat`),
  `DerivedStatRegistry.all() -> Collection<DerivedStatDefinition>` (existing).
- Produces: no public interface — `register()` keeps its existing signature, called once from
  `TheSystemClient`.

- [ ] **Step 1: Replace the file**

```java
package com.example.thesystem.client.hud;

import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import com.example.thesystem.stat.DerivedStatDefinition;
import com.example.thesystem.stat.DerivedStatRegistry;
import com.example.thesystem.stat.PrimaryStat;
import com.example.thesystem.stat.StatTier;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/**
 * The non-modal stats panel. Only ever rendered via {@code HudRenderCallback} while
 * {@link StatsPanelState#isOpen()} — {@code Minecraft.setScreen(...)} is never called for this
 * panel, which is why movement stays live while it's open (camera-look pauses only because the
 * cursor is released for hover, see {@link StatsPanelState}).
 */
public final class StatsHudOverlay {
	private static final int BACKDROP_COLOR = 0x90000000;
	private static final int PANEL_BG_COLOR = 0xE0202020;
	private static final int SECTION_LABEL_COLOR = 0x808080;
	private static final int BAR_BG_COLOR = 0xFF404040;
	private static final int BAR_FILL_COLOR = 0xFF55AAFF;
	private static final int BAR_WIDTH = 60;
	private static final int BAR_OFFSET_X = 90;
	private static final double PRIMARY_REFERENCE_MAX = 500.0;
	private static final String STEALTH_ID = "thesystem:stealth";

	private StatsHudOverlay() {
	}

	public static void register() {
		HudRenderCallback.EVENT.register(StatsHudOverlay::render);
	}

	private static void render(GuiGraphics graphics, float tickDelta) {
		if (!StatsPanelState.isOpen()) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null) {
			return;
		}
		StatHolder stats = ModComponents.STATS.get(player);

		int screenWidth = client.getWindow().getGuiScaledWidth();
		int screenHeight = client.getWindow().getGuiScaledHeight();
		graphics.fill(0, 0, screenWidth, screenHeight, BACKDROP_COLOR);

		double mouseX = client.mouseHandler.xpos() * screenWidth / client.getWindow().getScreenWidth();
		double mouseY = client.mouseHandler.ypos() * screenHeight / client.getWindow().getScreenHeight();

		PrimaryStat[] primaryRows = PrimaryStat.values();
		DerivedStatDefinition stealthDef = DerivedStatRegistry.all().stream()
				.filter(def -> def.id().equals(STEALTH_ID))
				.findFirst()
				.orElse(null);
		int derivedCount = stealthDef != null ? 1 : 0;

		int panelHeight = StatsRowLayout.panelHeight(primaryRows.length, derivedCount);
		int panelX = StatsRowLayout.PANEL_X;
		int panelY = StatsRowLayout.panelY(screenHeight, panelHeight);
		int textX = panelX + StatsRowLayout.PADDING;

		graphics.fill(panelX, panelY, panelX + StatsRowLayout.PANEL_WIDTH, panelY + panelHeight, PANEL_BG_COLOR);

		graphics.drawString(client.font,
				"Level " + stats.getLevel() + " (" + stats.getXp() + " XP)  |  Points: " + stats.getUnspentPoints(),
				textX, StatsRowLayout.headerY(panelY), 0xFFFFFF);

		graphics.drawString(client.font, "Primary Stats", textX, StatsRowLayout.primarySectionLabelY(panelY), SECTION_LABEL_COLOR);

		String hoveredDescription = null;
		int selected = StatsPanelState.selectedRow();
		for (int i = 0; i < primaryRows.length; i++) {
			int rowY = StatsRowLayout.primaryRowY(panelY, i);
			PrimaryStat stat = primaryRows[i];
			double value = stats.getStat(stat);
			boolean isSelected = i == selected;
			drawStatRow(graphics, client, textX, rowY, capitalize(stat.key()), value, PRIMARY_REFERENCE_MAX, isSelected);
			if (StatsRowLayout.isOverInfoIcon(mouseX, mouseY, rowY)) {
				hoveredDescription = stat.description();
			}
		}

		if (stealthDef != null) {
			graphics.drawString(client.font, "Derived Stats", textX, StatsRowLayout.derivedSectionLabelY(panelY, primaryRows.length), SECTION_LABEL_COLOR);
			int derivedRowY = StatsRowLayout.derivedRowY(panelY, primaryRows.length, 0);
			double stealthValue = stats.getDerivedStat(STEALTH_ID);
			drawStatRow(graphics, client, textX, derivedRowY, "Stealth", stealthValue, stealthDef.scale(), false);
			if (StatsRowLayout.isOverInfoIcon(mouseX, mouseY, derivedRowY)) {
				hoveredDescription = stealthDef.description();
			}
		}

		if (hoveredDescription != null) {
			graphics.renderTooltip(client.font, Component.literal(hoveredDescription), (int) mouseX, (int) mouseY);
		}
	}

	private static void drawStatRow(GuiGraphics graphics, Minecraft client, int textX, int rowY,
			String label, double value, double referenceMax, boolean isSelected) {
		StatTier tier = StatTier.forRatio(value, referenceMax);
		int barX = textX + BAR_OFFSET_X;
		double ratio = Math.min(1.0, Math.max(0.0, value / referenceMax));

		graphics.fill(barX, rowY + 2, barX + BAR_WIDTH, rowY + 8, BAR_BG_COLOR);
		graphics.fill(barX, rowY + 2, barX + (int) (BAR_WIDTH * ratio), rowY + 8, BAR_FILL_COLOR);

		int color = isSelected ? 0xFFFF55 : 0xE0E0E0;
		String prefix = isSelected ? "> " : "  ";
		graphics.drawString(client.font, prefix + label, textX, rowY, color);
		graphics.drawString(client.font, String.format("%.1f (%s)", value, tier.label()), barX + BAR_WIDTH + 6, rowY, 0xA0A0FF);

		int iconX = StatsRowLayout.PANEL_X + StatsRowLayout.PANEL_WIDTH - StatsRowLayout.PADDING - StatsRowLayout.INFO_ICON_SIZE;
		graphics.drawString(client.font, "[i]", iconX, rowY, 0x66CCFF);
	}

	private static String capitalize(String s) {
		return Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}
}
```

- [ ] **Step 2: Build to confirm it compiles**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/example/thesystem/client/hud/StatsHudOverlay.java
git commit -m "Rewrite stats panel: left-anchored sections, tiered bars, info tooltips"
```

---

### Task 8: Click-to-spend on hovered row (replacing click-on-selected-row)

**Files:**
- Modify: `src/main/java/com/example/thesystem/mixin/client/AttackConfirmMixin.java`

**Interfaces:**
- Consumes: `StatsRowLayout.panelHeight`, `.panelY`, `.primaryRowAt` (Task 2);
  `DerivedStatRegistry.all()` (existing) to determine `derivedCount` the same way
  `StatsHudOverlay` does in Task 7 — both must agree, since `derivedCount` feeds `panelHeight`
  which feeds `panelY`, and a mismatch would make the clickable region drift from what's rendered.
- Produces: no interface change — this is a client-input mixin, not called directly by other code.

- [ ] **Step 1: Replace the file**

```java
package com.example.thesystem.mixin.client;

import com.example.thesystem.client.hud.StatsPanelState;
import com.example.thesystem.client.hud.StatsRowLayout;
import com.example.thesystem.network.ModNetworking;
import com.example.thesystem.stat.DerivedStatRegistry;
import com.example.thesystem.stat.PrimaryStat;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@code Minecraft#startAttack} (not {@code AttackBlockCallback}/{@code AttackEntityCallback}) is
 * the correct target for input suppression: those callbacks only fire when the crosshair targets
 * a block or entity, not when it targets neither — exactly the case while browsing the HUD
 * looking at open sky. While the panel is open, left-click spends a point into whichever primary
 * stat row the free cursor is currently over (no-op, but still suppressing the attack, if the
 * click doesn't land on a row).
 */
@Mixin(Minecraft.class)
public class AttackConfirmMixin {
	// Must match StatsHudOverlay's STEALTH_ID exactly — both need to agree on whether the
	// derived-stat section is present, since that affects panelHeight and therefore panelY.
	private static final String STEALTH_ID = "thesystem:stealth";

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void thesystem$startAttack(CallbackInfoReturnable<Boolean> cir) {
		if (!StatsPanelState.isOpen()) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		int screenWidth = client.getWindow().getGuiScaledWidth();
		int screenHeight = client.getWindow().getGuiScaledHeight();
		double mouseX = client.mouseHandler.xpos() * screenWidth / client.getWindow().getScreenWidth();
		double mouseY = client.mouseHandler.ypos() * screenHeight / client.getWindow().getScreenHeight();

		int primaryStatCount = PrimaryStat.values().length;
		boolean stealthLoaded = DerivedStatRegistry.all().stream().anyMatch(def -> def.id().equals(STEALTH_ID));
		int derivedCount = stealthLoaded ? 1 : 0;
		int panelHeight = StatsRowLayout.panelHeight(primaryStatCount, derivedCount);
		int panelY = StatsRowLayout.panelY(screenHeight, panelHeight);

		StatsRowLayout.primaryRowAt(mouseX, mouseY, panelY, primaryStatCount).ifPresent(index -> {
			PrimaryStat stat = PrimaryStat.values()[index];
			FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
			buf.writeUtf(stat.key());
			ClientPlayNetworking.send(ModNetworking.SPEND_POINT, buf);
		});

		cir.setReturnValue(false);
	}
}
```

- [ ] **Step 2: Build to confirm it compiles**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add src/main/java/com/example/thesystem/mixin/client/AttackConfirmMixin.java
git commit -m "Spend stat points via cursor click on a row instead of keyboard selection"
```

---

### Task 9: Full build, `CLAUDE.md` update, manual-verification checklist

**Files:**
- Modify: `CLAUDE.md` (manual-verification checklist section)

**Interfaces:**
- Consumes: nothing new — this is the final integration/documentation pass.
- Produces: nothing — end of plan.

- [ ] **Step 1: Full clean build and test run**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew clean build`
Expected: BUILD SUCCESSFUL, all unit tests pass (`StatTierTest`, `StatsRowLayoutTest`,
`PrimaryStatTest`, `DerivedStatFormulaTest`, plus the pre-existing `XpCurveTest`,
`CharacterCreationTest`, `RequirementCheckerTest`).

- [ ] **Step 2: Update `CLAUDE.md`'s manual-verification list**

Find the bullet list under "Build / run / verify" describing outstanding manual checks. Replace
the blur/HUD-related items with:

```markdown
- Cardinal Components persistence across a relog, and across death/respawn specifically (the
  `RespawnCopyStrategy.ALWAYS_COPY` registration).
- The class-picker screen appearing on first join, and landing the player in the right biome.
- The stats panel: left-anchored position, dimmed (not blurred) backdrop, three visually distinct
  sections (header/Primary Stats/Derived Stats), tier-labeled bars reading correctly against the
  reference-max scale (500 for primary stats, each derived stat's own `scale` field).
- Cursor release on panel open (camera-look pauses, WASD still works) and grab on close (no
  camera snap — verify this explicitly, since it's the one behavior that can't be inferred from
  code review alone).
- Hovering a stat's `[i]` icon shows its description tooltip; clicking directly on a primary stat
  row spends a point there.
- The gated diamond-ore example end-to-end: fails under threshold, succeeds once buffed past
  Level 80 or Strength 500, and occasionally succeeds via the Luck bypass roll while still under
  threshold (check statistically over many attempts).
```

Also remove any remaining mention of the deleted `BlurEffect`/PostChain approach elsewhere in the
file, and update the "Layout" section's `client/hud/` bullet to drop `BlurEffect` and add
`StatsRowLayout`.

- [ ] **Step 3: Commit**

```bash
git add CLAUDE.md
git commit -m "Update manual-verification checklist for HUD rework"
```

- [ ] **Step 4: Build the jar for manual in-game testing**

Run: `JAVA_HOME=~/.local/jdks/temurin-21 ./gradlew build`
The new jar is at `build/libs/thesystem-1.0.0.jar`. Copy it into the PrismLauncher instance's
`minecraft/mods/` folder (replacing the old one) for manual verification of the items listed in
Step 2.
