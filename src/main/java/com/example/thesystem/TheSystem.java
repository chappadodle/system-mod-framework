package com.example.thesystem;

import com.example.thesystem.classdef.ClassRegistry;
import com.example.thesystem.command.DebugCommand;
import com.example.thesystem.component.ModComponents;
import com.example.thesystem.entity.ModEntities;
import com.example.thesystem.item.ModItemGroups;
import com.example.thesystem.item.ModItems;
import com.example.thesystem.level.XpSources;
import com.example.thesystem.network.ModNetworking;
import com.example.thesystem.network.SkillUseNetworking;
import com.example.thesystem.requirement.BlockRequirementBinding;
import com.example.thesystem.requirement.RequirementRegistry;
import com.example.thesystem.skill.SkillRegistry;
import com.example.thesystem.stat.DerivedStatRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TheSystem implements ModInitializer {
	public static final String MOD_ID = "thesystem";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static ResourceLocation id(String path) {
		return new ResourceLocation(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		LOGGER.info("the System initializing");
		DebugCommand.register();
		ModEntities.register();
		ModItems.register();
		ModItemGroups.register();
		XpSources.register();
		DerivedStatRegistry.register();
		ClassRegistry.register();
		RequirementRegistry.register();
		BlockRequirementBinding.register();
		SkillRegistry.register();
		ModNetworking.registerServerReceivers();
		SkillUseNetworking.registerServerReceiver();

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (!ModComponents.STATS.get(handler.player).hasChosenClass()) {
				ModNetworking.sendOpenPicker(handler.player);
			}
		});
	}
}
