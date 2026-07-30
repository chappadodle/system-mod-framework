package com.example.thesystem.command;

import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import com.example.thesystem.skill.SkillDefinition;
import com.example.thesystem.skill.SkillHolder;
import com.example.thesystem.skill.SkillRegistry;
import com.example.thesystem.skill.SkillXpCurve;
import com.example.thesystem.stat.PrimaryStat;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.ResourceLocationException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Throwaway {@code /thesystem debug stats} command for inspecting a player's StatHolder before
 * the stats HUD exists (milestones 2-7). Not part of the final feature set.
 */
public final class DebugCommand {
	private DebugCommand() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register(DebugCommand::onRegister);
	}

	private static void onRegister(CommandDispatcher<CommandSourceStack> dispatcher,
			CommandBuildContext buildContext, Commands.CommandSelection selection) {
		dispatcher.register(Commands.literal("thesystem")
				.then(Commands.literal("debug")
						.then(Commands.literal("stats")
								.executes(DebugCommand::runStats))
						.then(Commands.literal("skill")
								.then(Commands.literal("set")
										.then(Commands.argument("skill_id", StringArgumentType.string())
												.then(Commands.argument("level", IntegerArgumentType.integer(1))
														.executes(DebugCommand::runSkillSet)))))));
	}

	private static int runStats(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		StatHolder stats = ModComponents.STATS.get(player);

		context.getSource().sendSuccess(() -> Component.literal(String.format(
				"Level %d | XP %d | Unspent points %d | Class chosen: %s",
				stats.getLevel(), stats.getXp(), stats.getUnspentPoints(), stats.hasChosenClass())),
				false);

		StringBuilder primaries = new StringBuilder("Primary: ");
		for (PrimaryStat stat : PrimaryStat.values()) {
			primaries.append(stat.key()).append('=').append(stats.getStat(stat)).append(' ');
		}
		context.getSource().sendSuccess(() -> Component.literal(primaries.toString()), false);

		context.getSource().sendSuccess(() -> Component.literal(
				"Derived stealth: " + stats.getDerivedStat("thesystem:stealth")), false);

		return 1;
	}

	private static int runSkillSet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
		ServerPlayer player = context.getSource().getPlayerOrException();
		String skillIdString = StringArgumentType.getString(context, "skill_id");
		int requestedLevel = IntegerArgumentType.getInteger(context, "level");

		ResourceLocation skillId;
		try {
			skillId = new ResourceLocation(skillIdString);
		} catch (ResourceLocationException e) {
			context.getSource().sendFailure(Component.literal("Invalid skill id: " + skillIdString));
			return 0;
		}

		SkillDefinition definition = SkillRegistry.get(skillId.toString());
		if (definition == null) {
			context.getSource().sendFailure(Component.literal("Unknown skill id: " + skillId));
			return 0;
		}

		int clampedLevel = Math.min(requestedLevel, definition.maxLevel());
		SkillHolder skills = com.example.thesystem.component.ModComponents.SKILLS.get(player);
		skills.setLevel(skillId, clampedLevel);
		skills.setXp(skillId, SkillXpCurve.xpToReach(clampedLevel));

		int finalLevel = clampedLevel;
		context.getSource().sendSuccess(() -> Component.literal(
				"Set " + skillId + " to level " + finalLevel + " (xp " + skills.getXp(skillId) + ")"), false);
		return 1;
	}
}
