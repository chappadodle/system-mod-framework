package com.example.thesystem.client;

import com.example.thesystem.client.hud.BlurEffect;
import com.example.thesystem.client.hud.StatsPanelState;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;

/**
 * Toggle + arrow-key navigation for the stats overlay. Scroll-wheel navigation is handled
 * separately by {@link com.example.thesystem.mixin.client.MouseScrollMixin} (no public Fabric API
 * scroll event exists); these are ordinary {@code KeyMapping}s polled once per client tick, the
 * standard Minecraft idiom (a {@code KeyMapping} isn't itself event-driven).
 */
public final class ModKeyBindings {
	public static KeyMapping togglePanel;
	public static KeyMapping navUp;
	public static KeyMapping navDown;

	private ModKeyBindings() {
	}

	public static void register() {
		togglePanel = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.thesystem.toggle_panel", InputConstants.Type.KEYSYM, InputConstants.KEY_K, "category.thesystem"));
		navUp = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.thesystem.nav_up", InputConstants.Type.KEYSYM, InputConstants.KEY_UP, "category.thesystem"));
		navDown = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.thesystem.nav_down", InputConstants.Type.KEYSYM, InputConstants.KEY_DOWN, "category.thesystem"));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (togglePanel.consumeClick()) {
				StatsPanelState.toggle();
			}
			while (navUp.consumeClick()) {
				StatsPanelState.moveSelection(-1);
			}
			while (navDown.consumeClick()) {
				StatsPanelState.moveSelection(1);
			}
			BlurEffect.update();
		});
	}
}
