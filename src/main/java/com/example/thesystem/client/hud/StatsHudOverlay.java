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
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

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
	/**
	 * Tooltip wrap width in GUI-scaled pixels. Descriptions run up to ~155 characters, which as a
	 * single unwrapped line is several times the width of the panel itself and runs off-screen.
	 */
	private static final int TOOLTIP_WRAP_WIDTH = 190;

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
			// Font#split is vanilla's own word-wrapper (List<FormattedCharSequence>); the
			// single-Component renderTooltip overload used previously drew one unwrapped line.
			List<FormattedCharSequence> wrapped =
					client.font.split(Component.literal(hoveredDescription), TOOLTIP_WRAP_WIDTH);
			graphics.renderTooltip(client.font, wrapped, (int) mouseX, (int) mouseY);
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
