package com.example.thesystem.client.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DamagePopupTest {
	private static final long SPAWN = 1_000_000L;

	@Test
	void notExpiredAtSpawnTime() {
		DamagePopup popup = new DamagePopup(1, 5.0f, SPAWN, 0.0f);
		assertFalse(popup.isExpired(SPAWN));
	}

	@Test
	void expiredAtAndAfterLifetime() {
		DamagePopup popup = new DamagePopup(1, 5.0f, SPAWN, 0.0f);
		assertTrue(popup.isExpired(SPAWN + 1000L));
		assertTrue(popup.isExpired(SPAWN + 1500L));
	}

	@Test
	void yOffsetIncreasesMonotonicallyWithAge() {
		DamagePopup popup = new DamagePopup(1, 5.0f, SPAWN, 0.0f);
		float offsetEarly = popup.yOffset(SPAWN + 100L);
		float offsetLater = popup.yOffset(SPAWN + 500L);
		float offsetLatest = popup.yOffset(SPAWN + 900L);
		assertTrue(offsetEarly < offsetLater);
		assertTrue(offsetLater < offsetLatest);
	}

	@Test
	void alphaStartsAtOneAndDecreasesTowardZeroApproachingLifetime() {
		DamagePopup popup = new DamagePopup(1, 5.0f, SPAWN, 0.0f);
		assertEquals(1.0f, popup.alpha(SPAWN));
		float alphaMid = popup.alpha(SPAWN + 500L);
		float alphaNearEnd = popup.alpha(SPAWN + 999L);
		assertTrue(alphaMid < 1.0f);
		assertTrue(alphaNearEnd < alphaMid);
		assertTrue(alphaNearEnd >= 0.0f);
	}
}
