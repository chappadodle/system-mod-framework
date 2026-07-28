package com.example.thesystem.client.hud;

import com.example.thesystem.stat.DerivedStatDefinition;
import com.example.thesystem.stat.DerivedStatRegistry;
import com.example.thesystem.stat.PrimaryStat;

import java.util.Optional;

/**
 * The one place that answers "how tall is the panel right now, and where does it start?" for the
 * live client. Both {@link StatsHudOverlay} (which draws the rows) and
 * {@link com.example.thesystem.mixin.client.MousePressMixin} (which hit-tests clicks against them)
 * need the exact same answer — if they ever disagreed, clicks would land on the wrong row.
 *
 * <p>The answer isn't static because the panel's height depends on how many derived-stat rows are
 * actually loaded, so it can't live in {@link StatsRowLayout}: that class is deliberately kept as
 * pure arithmetic with no registry lookups so it stays unit-testable. This class is the thin layer
 * that feeds {@code StatsRowLayout} the live row counts.
 */
public final class StatsPanelGeometry {
	/**
	 * The single example derived stat. v1 renders at most this one row; a general
	 * "every loaded derived stat gets a row" pass is future work, so the id is hardcoded here
	 * rather than in each call site.
	 */
	public static final String STEALTH_ID = "thesystem:stealth";

	private StatsPanelGeometry() {
	}

	/**
	 * The Stealth definition, or empty when the registry hasn't been populated — which is the
	 * normal case on a dedicated server, since {@code DerivedStatRegistry} is a client-side
	 * resource-reload listener only fed in singleplayer/integrated-server. See the known
	 * limitation noted in {@code CLAUDE.md}.
	 */
	public static Optional<DerivedStatDefinition> stealthDefinition() {
		return DerivedStatRegistry.all().stream()
				.filter(def -> def.id().equals(STEALTH_ID))
				.findFirst();
	}

	/** Number of derived-stat rows the panel is currently drawing (0 or 1 in v1). */
	public static int derivedRowCount() {
		return stealthDefinition().isPresent() ? 1 : 0;
	}

	public static int panelHeight() {
		return StatsRowLayout.panelHeight(PrimaryStat.values().length, derivedRowCount());
	}

	/** Top edge of the panel, vertically centred for the given GUI-scaled screen height. */
	public static int panelY(int screenHeight) {
		return StatsRowLayout.panelY(screenHeight, panelHeight());
	}
}
