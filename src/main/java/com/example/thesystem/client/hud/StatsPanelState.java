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
