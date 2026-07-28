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
		if (mouseX < PANEL_X || mouseX >= PANEL_X + PANEL_WIDTH) {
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
