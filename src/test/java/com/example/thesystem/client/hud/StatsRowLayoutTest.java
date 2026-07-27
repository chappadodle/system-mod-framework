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
	void primaryRowAtMissesAtRightPanelEdge() {
		int panelY = 100;
		int primaryCount = 5;
		double mouseX = StatsRowLayout.PANEL_X + StatsRowLayout.PANEL_WIDTH;
		double mouseY = StatsRowLayout.primaryRowY(panelY, 0) + 1;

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
