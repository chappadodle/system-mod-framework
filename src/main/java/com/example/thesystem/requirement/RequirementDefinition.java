package com.example.thesystem.requirement;

import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Multi-path (OR) requirement gating one block. Default below every {@link Condition}: a hard
 * gate (block effectively unbreakable) — see {@link BlockRequirementBinding}. v1 only supports a
 * block target; other target kinds are a future extension, not built now.
 */
public record RequirementDefinition(String id, ResourceLocation targetBlock, List<Condition> conditions, LuckBypass luckBypass) {
}
