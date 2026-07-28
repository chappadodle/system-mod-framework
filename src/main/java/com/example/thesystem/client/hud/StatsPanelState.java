package com.example.thesystem.client.hud;

import com.example.thesystem.stat.PrimaryStat;
import net.minecraft.client.Minecraft;

/**
 * Client-only state for the non-modal stats overlay: whether it's open, and which row is
 * selected for scroll/arrow navigation. Cursor release/grab is driven from here (the single
 * authoritative state-transition point) using vanilla's own {@code MouseHandler.releaseMouse()}/
 * {@code grabMouse()} — both already handle the regrab-position reset internally, verified by
 * decompiling the mapped jar, so no custom mixin is needed for that transition itself.
 *
 * <p>Because the panel is a {@code HudRenderCallback} overlay rather than a {@code Screen}, nothing
 * in vanilla knows it exists, and several vanilla code paths grab the cursor unconditionally — most
 * notably {@code Minecraft.setScreen(null)}, i.e. closing <em>any</em> screen. See
 * {@link #reconcileCursor()}, which is polled every client tick to repair that.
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
		if (open) {
			close();
		} else {
			open();
		}
	}

	public static void open() {
		if (open) {
			return;
		}
		open = true;
		selectedRow = 0;
		Minecraft.getInstance().mouseHandler.releaseMouse();
	}

	public static void close() {
		if (!open) {
			return;
		}
		open = false;
		selectedRow = 0;
		Minecraft.getInstance().mouseHandler.grabMouse();
	}

	/**
	 * Re-releases the cursor if something grabbed it behind the panel's back. Polled once per client
	 * tick from {@link com.example.thesystem.client.ModKeyBindings}.
	 *
	 * <p>Decompiled {@code Minecraft#setScreen} grabs the cursor on every screen <em>close</em>,
	 * with no way to know this panel is separately open:
	 *
	 * <pre>
	 * if (screen != null) {
	 *     this.mouseHandler.releaseMouse();
	 *     KeyMapping.releaseAll();
	 *     ...
	 * } else {
	 *     this.soundManager.resume();
	 *     this.mouseHandler.grabMouse();
	 * }
	 * </pre>
	 *
	 * So opening the class picker / inventory / pause menu while the panel is open and then closing
	 * it again left the panel rendering with a grabbed cursor: hover, tooltips and click-to-spend
	 * all silently dead, with nothing on screen to signal it. Rather than special-casing that one
	 * path, self-heal on a tick — which also covers any other current or future cursor-stealing
	 * code, in vanilla or another mod.
	 *
	 * <p>Only acts while no {@code Screen} is up: a real screen legitimately owns the cursor, and
	 * closing it lands here on the following tick anyway.
	 */
	public static void reconcileCursor() {
		if (!open) {
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.screen == null && client.mouseHandler.isMouseGrabbed()) {
			client.mouseHandler.releaseMouse();
		}
	}

	public static int selectedRow() {
		return selectedRow;
	}

	public static void moveSelection(int delta) {
		selectedRow = Math.floorMod(selectedRow + delta, ROW_COUNT);
	}
}
