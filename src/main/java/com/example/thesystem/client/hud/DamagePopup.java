package com.example.thesystem.client.hud;

public final class DamagePopup {
	private static final long LIFETIME_MILLIS = 1000L;
	// yOffset is added directly into DamagePopupRenderer's world-space poseStack.translate (same
	// units as jitterX's +/-0.15-block horizontal jitter), not screen pixels, despite this
	// constant's name predating that wiring. 0.0005 blocks/ms yields 0.5 total blocks of rise over
	// the full 1000ms lifetime -- a subtle float in line with the "Genshin-style" popups this is
	// meant to evoke, not the ~20 blocks/second the original 0.02 value produced.
	private static final float RISE_BLOCKS_PER_MILLI = 0.0005f;

	private final int entityId;
	private final float amount;
	private final long spawnTimeMillis;
	private final float jitterX;

	public DamagePopup(int entityId, float amount, long spawnTimeMillis, float jitterX) {
		this.entityId = entityId;
		this.amount = amount;
		this.spawnTimeMillis = spawnTimeMillis;
		this.jitterX = jitterX;
	}

	public int entityId() {
		return entityId;
	}

	public float amount() {
		return amount;
	}

	public float jitterX() {
		return jitterX;
	}

	public long ageMillis(long now) {
		return now - spawnTimeMillis;
	}

	public boolean isExpired(long now) {
		return ageMillis(now) >= LIFETIME_MILLIS;
	}

	public float yOffset(long now) {
		return ageMillis(now) * RISE_BLOCKS_PER_MILLI;
	}

	public float alpha(long now) {
		float remaining = 1.0f - (float) ageMillis(now) / LIFETIME_MILLIS;
		return Math.max(0.0f, Math.min(1.0f, remaining));
	}
}
