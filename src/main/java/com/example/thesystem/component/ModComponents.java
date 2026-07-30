package com.example.thesystem.component;

import com.example.thesystem.TheSystem;
import com.example.thesystem.skill.SkillHolder;
import com.example.thesystem.skill.SkillHolderImpl;
import dev.onyxstudios.cca.api.v3.component.ComponentKey;
import dev.onyxstudios.cca.api.v3.component.ComponentRegistry;
import dev.onyxstudios.cca.api.v3.entity.EntityComponentFactoryRegistry;
import dev.onyxstudios.cca.api.v3.entity.EntityComponentInitializer;
import dev.onyxstudios.cca.api.v3.entity.RespawnCopyStrategy;
import net.minecraft.world.entity.LivingEntity;

/**
 * Registers the {@link StatHolder} component for every {@code LivingEntity} (mobs get it via the
 * generic registration; players get a second, more-specific registration purely to attach an
 * explicit respawn-copy strategy — Cardinal Components resolves overlapping registrations by
 * specificity, so this is not a duplicate/conflicting registration, per the library's own docs).
 * Without an explicit player respawn strategy, stats would NOT survive death by default, since
 * death creates a brand-new Player entity instance server-side.
 */
public final class ModComponents implements EntityComponentInitializer {
	public static final ComponentKey<StatHolder> STATS =
			ComponentRegistry.getOrCreate(TheSystem.id("stats"), StatHolder.class);
	public static final ComponentKey<SkillHolder> SKILLS =
			ComponentRegistry.getOrCreate(TheSystem.id("skills"), SkillHolder.class);

	@Override
	public void registerEntityComponentFactories(EntityComponentFactoryRegistry registry) {
		registry.registerFor(LivingEntity.class, STATS, StatHolderImpl::new);
		registry.registerForPlayers(STATS, StatHolderImpl::new, RespawnCopyStrategy.ALWAYS_COPY);
		registry.registerForPlayers(SKILLS, SkillHolderImpl::new, RespawnCopyStrategy.ALWAYS_COPY);
	}
}
