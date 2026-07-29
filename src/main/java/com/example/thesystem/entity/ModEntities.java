package com.example.thesystem.entity;

import com.example.thesystem.TheSystem;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public final class ModEntities {
    public static final EntityType<TestDummyZombie> TEST_DUMMY = Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            TheSystem.id("test_dummy"),
            FabricEntityTypeBuilder.createMob()
                    .spawnGroup(MobCategory.MONSTER)
                    .entityFactory(TestDummyZombie::new)
                    .dimensions(EntityDimensions.scalable(0.6F, 1.95F))
                    .trackRangeChunks(8)
                    .build()
    );

    private ModEntities() {
    }

    public static void register() {
        FabricDefaultAttributeRegistry.register(TEST_DUMMY, TestDummyZombie.createAttributes());
    }
}
