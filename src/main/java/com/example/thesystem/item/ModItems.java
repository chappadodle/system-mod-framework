package com.example.thesystem.item;

import com.example.thesystem.TheSystem;
import com.example.thesystem.entity.ModEntities;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

public final class ModItems {
    public static final Item TEST_DUMMY_SPAWN_EGG = Registry.register(
            BuiltInRegistries.ITEM,
            TheSystem.id("test_dummy_spawn_egg"),
            new SpawnEggItem(ModEntities.TEST_DUMMY, 0x5D8A44, 0x2E4B1E, new Item.Properties())
    );

    private ModItems() {
    }

    public static void register() {
    }
}
