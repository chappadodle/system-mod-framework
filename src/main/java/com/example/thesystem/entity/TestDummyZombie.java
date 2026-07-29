package com.example.thesystem.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

/**
 * A test-dummy mob for exercising the stats framework end-to-end: identical to vanilla Zombie in
 * every way (full AI, no overrides) except its own registry id, so it can be deliberately spawned
 * and identified separately from ordinary zombies. Its stats start at StatHolderImpl's own
 * defaults (Level 1, every PrimaryStat at 0.0) with no extra initialization needed here.
 */
public class TestDummyZombie extends Zombie {
    public TestDummyZombie(EntityType<? extends Zombie> entityType, Level level) {
        super(entityType, level);
    }

    /** Adds ATTACK_SPEED, which vanilla Zombie's own createAttributes() omits by default. */
    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.ATTACK_SPEED);
    }
}
