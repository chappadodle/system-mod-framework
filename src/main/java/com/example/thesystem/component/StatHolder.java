package com.example.thesystem.component;

import com.example.thesystem.stat.PrimaryStat;
import dev.onyxstudios.cca.api.v3.component.Component;

/**
 * Attached to every {@code LivingEntity} (players and mobs alike) via Cardinal Components. Only
 * player-facing content (character creation, the stats screen) is built in this pass, but the
 * data model is deliberately entity-generic so a later mob-leveling sub-project can reuse this
 * exact engine without reworking it.
 */
public interface StatHolder extends Component {
	double getStat(PrimaryStat stat);

	/** Sets a primary stat and recomputes/caches derived stats before syncing to the client. */
	void setStat(PrimaryStat stat, double value);

	int getLevel();

	/** Sets the level directly and recomputes/caches derived stats before syncing. */
	void setLevel(int level);

	int getXp();

	void setXp(int xp);

	int getUnspentPoints();

	void setUnspentPoints(int points);

	/** Returns the last-cached value for a derived stat id, or 0 if unknown/not yet computed. */
	double getDerivedStat(String id);

	boolean hasChosenClass();

	void setHasChosenClass(boolean hasChosenClass);
}
