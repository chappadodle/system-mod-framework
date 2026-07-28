package com.example.thesystem.stat;

import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** The five physical primary attributes. No Intelligence/magic pillar in v1. */
public enum PrimaryStat {
	VITALITY,
	STRENGTH,
	DEXTERITY,
	DEFENSE,
	LUCK;

	private static final Map<String, PrimaryStat> BY_KEY = java.util.Arrays.stream(values())
			.collect(Collectors.toMap(PrimaryStat::key, s -> s));

	/** Lowercase JSON key, e.g. "dexterity". */
	public String key() {
		return name().toLowerCase(Locale.ROOT);
	}

	/** Short player-facing explanation, shown in the stats panel's info tooltip. */
	public String description() {
		return switch (this) {
			case VITALITY -> "Increases max health.";
			case STRENGTH -> "Increases melee damage and heavy-tool effectiveness. Some high-tier resources stay locked until your Strength is high enough to unlock them.";
			case DEXTERITY -> "Increases attack speed and contributes to Stealth.";
			case DEFENSE -> "Reduces incoming damage.";
			case LUCK -> "Improves loot rolls, contributes to Stealth, and can bypass some gated requirements at very high values.";
		};
	}

	public static PrimaryStat byKey(String key) {
		PrimaryStat stat = BY_KEY.get(key);
		if (stat == null) {
			throw new IllegalArgumentException("Unknown primary stat: " + key);
		}
		return stat;
	}
}
