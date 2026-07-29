package com.example.thesystem.client;

import com.example.thesystem.client.hud.DamagePopupManager;
import com.example.thesystem.client.hud.DamagePopupRenderer;
import com.example.thesystem.client.hud.StatsHudOverlay;
import com.example.thesystem.entity.ModEntities;
import com.example.thesystem.network.DamagePopupNetworking;
import com.example.thesystem.network.ModNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.renderer.entity.ZombieRenderer;

import java.util.ArrayList;
import java.util.List;

public class TheSystemClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(ModNetworking.OPEN_PICKER, (client, handler, buf, responseSender) -> {
			int count = buf.readVarInt();
			List<ClassPickerScreen.ClassOption> options = new ArrayList<>(count);
			for (int i = 0; i < count; i++) {
				String id = buf.readUtf();
				String name = buf.readUtf();
				String description = buf.readUtf();
				options.add(new ClassPickerScreen.ClassOption(id, name, description));
			}
			client.execute(() -> client.setScreen(new ClassPickerScreen(options)));
		});

		ClientPlayNetworking.registerGlobalReceiver(DamagePopupNetworking.DAMAGE_POPUP, (client, handler, buf, responseSender) -> {
			int entityId = buf.readVarInt();
			float amount = buf.readFloat();
			client.execute(() -> DamagePopupManager.add(entityId, amount));
		});
		DamagePopupRenderer.register();

		// thesystem:test_dummy is a plain Zombie subclass with no new model/texture — reuse
		// vanilla's own ZombieRenderer rather than shipping redundant assets. Without this
		// registration, EntityRenderDispatcher#getRenderer has no fallback and the client crashes
		// (NPE in LevelRenderer#renderLevel) the moment a test dummy is nearby.
		EntityRendererRegistry.register(ModEntities.TEST_DUMMY, ZombieRenderer::new);

		ModKeyBindings.register();
		StatsHudOverlay.register();
	}
}
