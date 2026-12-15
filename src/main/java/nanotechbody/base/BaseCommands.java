package nanotechbody.base;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.network.chat.Component;

/**
 * /nanoworld base (ops): whether Nanite Base Protection works in this world, and its limits:
 * - /nanoworld base: what's set;
 * - /nanoworld base off|on;
 * - /nanoworld base across <blocks>: one dome at most this far between its rods (100);
 * - /nanoworld base size <blocks>: a base (touching domes) at most this big each way (250);
 * - /nanoworld base spacing <blocks>: one player's bases at least this far apart (1,000);
 * - /nanoworld base clearance <blocks>: domes at least this far from other players' bases (50).
 */
public final class BaseCommands {
	private BaseCommands() {
	}

	public static LiteralArgumentBuilder<CommandSourceStack> node() {
		return Commands.literal("base")
			.executes(BaseCommands::list)
			.then(Commands.literal("off").executes(context -> set(context, limits(context).with(-1, -1, -1, -1, false))))
			.then(Commands.literal("on").executes(context -> set(context, limits(context).with(-1, -1, -1, -1, true))))
			.then(Commands.literal("across").then(Commands.argument("blocks", IntegerArgumentType.integer(4, 1000))
				.executes(context -> set(context, limits(context).with(IntegerArgumentType.getInteger(context, "blocks"), -1, -1, -1, null)))))
			.then(Commands.literal("size").then(Commands.argument("blocks", IntegerArgumentType.integer(4, 10000))
				.executes(context -> set(context, limits(context).with(-1, IntegerArgumentType.getInteger(context, "blocks"), -1, -1, null)))))
			.then(Commands.literal("spacing").then(Commands.argument("blocks", IntegerArgumentType.integer(0, 100000))
				.executes(context -> set(context, limits(context).with(-1, -1, IntegerArgumentType.getInteger(context, "blocks"), -1, null)))))
			.then(Commands.literal("clearance").then(Commands.argument("blocks", IntegerArgumentType.integer(0, 10000))
				.executes(context -> set(context, limits(context).with(-1, -1, -1, IntegerArgumentType.getInteger(context, "blocks"), null)))));
	}

	private static BaseLimits limits(final CommandContext<CommandSourceStack> context) {
		return BaseLimits.of(context.getSource().getServer());
	}

	private static int set(final CommandContext<CommandSourceStack> context, final BaseLimits limits) {
		BaseLimits.set(context.getSource().getServer(), limits);
		NanotechBody.LOG.info("[nanotech] {} set the base limits: {}", context.getSource().getTextName(), limits);
		return list(context);
	}

	private static int list(final CommandContext<CommandSourceStack> context) {
		final BaseLimits limits = limits(context);
		final Component said = limits.on()
			? Txt.t("world.bases", "Nanite bases work here: a dome is at most %s blocks across, a base at most %s by %s, each player's bases %s blocks apart, and %s blocks from other players' bases unless they let you in. (/nanoworld base across|size|spacing|clearance <blocks>, /nanoworld base off)",
				limits.across(), limits.size(), limits.size(), limits.spacing(), limits.clearance())
			: Txt.t("world.no_bases", "Nanite bases are switched off here: no new rods go down. (/nanoworld base on)");
		context.getSource().sendSuccess(() -> said.copy().withStyle(ChatFormatting.AQUA), true);
		return 1;
	}
}
