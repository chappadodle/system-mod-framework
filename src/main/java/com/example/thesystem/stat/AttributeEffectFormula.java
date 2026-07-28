package com.example.thesystem.stat;

/**
 * Pure evaluation of combat attribute bonuses derived from primary stats.
 *
 * <p>Maps a raw {@link PrimaryStat} value to a single combat-attribute bonus amount using a
 * simple linear formula: {@code bonus = statValue * PER_POINT_CONSTANT}. Each stat has its own
 * tunable per-point constant, declared as a {@code private static final double} at the top of
 * this class.
 *
 * <p>All constants are intentional placeholders, meant to be adjusted later by editing one
 * number per stat — they are not final game-balance values.
 */
public final class AttributeEffectFormula {
	/** Tunable placeholder: 500 VITALITY → +20 max health. */
	private static final double VITALITY_HEALTH_PER_POINT = 0.04;

	/** Tunable placeholder: 500 STRENGTH → +10 attack damage. */
	private static final double STRENGTH_DAMAGE_PER_POINT = 0.02;

	/** Tunable placeholder: 500 DEFENSE → +10 armor points. */
	private static final double DEFENSE_ARMOR_PER_POINT = 0.02;

	/** Tunable placeholder: 500 DEXTERITY → +1.0 attack-speed attribute units. */
	private static final double DEXTERITY_SPEED_PER_POINT = 0.002;

	private AttributeEffectFormula() {
	}

	/**
	 * Compute the combat-attribute bonus for the given primary stat and value.
	 *
	 * @param stat the primary stat (VITALITY, STRENGTH, DEFENSE, DEXTERITY; LUCK is excluded)
	 * @param statValue the raw primary stat value
	 * @return the combat-attribute bonus amount
	 */
	public static double bonusFor(PrimaryStat stat, double statValue) {
		return switch (stat) {
			case VITALITY -> statValue * VITALITY_HEALTH_PER_POINT;
			case STRENGTH -> statValue * STRENGTH_DAMAGE_PER_POINT;
			case DEFENSE -> statValue * DEFENSE_ARMOR_PER_POINT;
			case DEXTERITY -> statValue * DEXTERITY_SPEED_PER_POINT;
			case LUCK -> throw new IllegalArgumentException("LUCK is not a combat attribute and has no bonus mapping");
		};
	}
}
