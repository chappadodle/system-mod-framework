package com.example.thesystem.client.hud;

import com.example.thesystem.stat.PrimaryStat;

/**
 * Client-only state for the non-modal stats overlay: whether it's open, and which row is
 * selected for scroll/arrow navigation. Deliberately holds no OS-cursor state at all — see
 * {@link com.example.thesystem.mixin.client.MouseScrollMixin} for why.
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
		if (!open) {
			selectedRow = 0;
		}
	}

	public static void close() {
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
