package com.example.thesystem.client.hud;

import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import com.example.thesystem.stat.PrimaryStat;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

/**
 * The non-modal stats panel. Only ever rendered via {@code HudRenderCallback} while
 * {@link StatsPanelState#isOpen()} — {@code Minecraft.setScreen(...)} is never called for this
 * panel, which is exactly why movement/camera stay live while it's open (see the design spec).
 * This milestone ships the flat alpha-blend background; the real blurred-glass look is
 * milestone 9's {@code PostChain} shader, layered on top without changing this rendering logic.
 */
public final class StatsHudOverlay {
	private static final int PANEL_WIDTH = 220;
	private static final int ROW_HEIGHT = 12;
	private static final int PADDING = 10;
	private static final int BACKGROUND_COLOR = 0xC0202020;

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

		PrimaryStat[] rows = PrimaryStat.values();
		int panelHeight = PADDING * 2 + ROW_HEIGHT * (rows.length + 4);
		int x1 = client.getWindow().getGuiScaledWidth() / 2 - PANEL_WIDTH / 2;
		int y1 = client.getWindow().getGuiScaledHeight() / 2 - panelHeight / 2;
		int x2 = x1 + PANEL_WIDTH;
		int y2 = y1 + panelHeight;

		graphics.fill(x1, y1, x2, y2, BACKGROUND_COLOR);

		int textX = x1 + PADDING;
		int textY = y1 + PADDING;

		graphics.drawString(client.font,
				"Level " + stats.getLevel() + " (" + stats.getXp() + " XP)  |  Points: " + stats.getUnspentPoints(),
				textX, textY, 0xFFFFFF);
		textY += ROW_HEIGHT * 2;

		int selected = StatsPanelState.selectedRow();
		for (int i = 0; i < rows.length; i++) {
			PrimaryStat stat = rows[i];
			boolean isSelected = i == selected;
			String prefix = isSelected ? "> " : "  ";
			int color = isSelected ? 0xFFFF55 : 0xE0E0E0;
			graphics.drawString(client.font,
					prefix + stat.key() + ": " + String.format("%.1f", stats.getStat(stat)),
					textX, textY, color);
			textY += ROW_HEIGHT;
		}

		textY += ROW_HEIGHT / 2;
		graphics.drawString(client.font,
				"Stealth: " + String.format("%.1f", stats.getDerivedStat("thesystem:stealth")),
				textX, textY, 0xA0A0FF);
		textY += ROW_HEIGHT;
		graphics.drawString(client.font, "Scroll/arrows: select   Click: +1 point", textX, textY, 0x808080);
	}
}
