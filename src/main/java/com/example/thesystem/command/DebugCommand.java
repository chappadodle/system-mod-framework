package com.example.thesystem.command;

import com.example.thesystem.component.ModComponents;
import com.example.thesystem.component.StatHolder;
import com.example.thesystem.stat.PrimaryStat;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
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
								.executes(DebugCommand::runStats))));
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
}
