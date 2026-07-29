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
	void yOffsetMatchesExpectedMagnitudeAtLifetimeBoundary() {
		// RISE_BLOCKS_PER_MILLI is 0.0005f blocks/ms, so over the full 1000ms lifetime the popup
		// should have risen exactly 0.5 world-space blocks -- this is the assertion that should
		// have caught the earlier 40x-too-large rise-speed constant bug (0.02, ~20 blocks/second)
		// instead of only checking monotonicity, which any positive constant would satisfy.
		DamagePopup popup = new DamagePopup(1, 5.0f, SPAWN, 0.0f);
		assertEquals(0.5f, popup.yOffset(SPAWN + 1000L), 0.001f);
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
