package com.example.thesystem.item;

import com.example.thesystem.TheSystem;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModItemGroups {
    public static final CreativeModeTab MAIN = Registry.register(
            BuiltInRegistries.CREATIVE_MODE_TAB,
            TheSystem.id("main"),
            FabricItemGroup.builder()
                    .title(Component.translatable("itemGroup.thesystem.main"))
                    .icon(() -> new ItemStack(ModItems.TEST_DUMMY_SPAWN_EGG))
                    .displayItems((params, output) -> output.accept(ModItems.TEST_DUMMY_SPAWN_EGG))
                    .build()
    );

    private ModItemGroups() {
    }

    public static void register() {
    }
}
