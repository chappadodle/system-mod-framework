package com.example.thesystem.client.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class DamagePopupManager {
	private static final List<DamagePopup> ACTIVE = new ArrayList<>();
	private static final Random RANDOM = new Random();

	private DamagePopupManager() {
	}

	public static void add(int entityId, float amount) {
		float jitterX = (RANDOM.nextFloat() - 0.5f) * 0.3f;
		ACTIVE.add(new DamagePopup(entityId, amount, System.currentTimeMillis(), jitterX));
	}

	public static void removeExpired() {
		long now = System.currentTimeMillis();
		ACTIVE.removeIf(popup -> popup.isExpired(now));
	}

	public static List<DamagePopup> active() {
		return ACTIVE;
	}
}
