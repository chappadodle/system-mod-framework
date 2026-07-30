package com.example.thesystem.skill;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * Default {@link SkillHolder} implementation. No client sync — nothing renders client-side based
 * on skill level, the reveal happens via a server-composed chat message (see
 * {@code SkillUseNetworking}), so unlike {@code StatHolderImpl} this doesn't need
 * {@code AutoSyncedComponent}.
 */
public class SkillHolderImpl implements SkillHolder {
	private static final class Progress {
		int level = 1;
		int xp = 0;
	}

	private final Map<String, Progress> skills = new HashMap<>();

	/** Cardinal Components' registerForPlayers factory passes the owning entity; unused here. */
	public SkillHolderImpl(LivingEntity entity) {
	}

	@Override
	public int getLevel(ResourceLocation skillId) {
		return progressFor(skillId).level;
	}

	@Override
	public int getXp(ResourceLocation skillId) {
		return progressFor(skillId).xp;
	}

	@Override
	public void setLevel(ResourceLocation skillId, int level) {
		progressFor(skillId).level = level;
	}

	@Override
	public void setXp(ResourceLocation skillId, int xp) {
		progressFor(skillId).xp = xp;
	}

	private Progress progressFor(ResourceLocation skillId) {
		return skills.computeIfAbsent(skillId.toString(), key -> new Progress());
	}

	@Override
	public void readFromNbt(CompoundTag tag) {
		skills.clear();
		CompoundTag skillsTag = tag.getCompound("skills");
		for (String key : skillsTag.getAllKeys()) {
			CompoundTag entry = skillsTag.getCompound(key);
			Progress progress = new Progress();
			progress.level = entry.getInt("level");
			if (progress.level < 1) {
				progress.level = 1;
			}
			progress.xp = entry.getInt("xp");
			skills.put(key, progress);
		}
	}

	@Override
	public void writeToNbt(CompoundTag tag) {
		CompoundTag skillsTag = new CompoundTag();
		for (Map.Entry<String, Progress> entry : skills.entrySet()) {
			CompoundTag progressTag = new CompoundTag();
			progressTag.putInt("level", entry.getValue().level);
			progressTag.putInt("xp", entry.getValue().xp);
			skillsTag.put(entry.getKey(), progressTag);
		}
		tag.put("skills", skillsTag);
	}
}
