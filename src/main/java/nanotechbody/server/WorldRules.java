package nanotechbody.server;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import nanotechbody.NanotechBody;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.WorldPowers;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * What whoever runs a world sets for everyone in it, with /nanoworld (ops only):
 * - /nanoworld lists it all;
 * - /nanoworld <power> off|on switches a power off (or back on) for everyone ("all" for every power);
 * - /nanoworld costs off|on: off makes every power free for everyone, as in creative (on: they cost energy in
 *   survival, the default; see EnergyRules);
 * - /nanoworld starter off|on: off means new players don't get a free Nanites item the first time they join (they
 *   craft them instead).
 * The world keeps it all; everyone's game is told.
 */
public final class WorldRules {
	private WorldRules() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			final Integer saved = server.overworld().getAttached(NanoAttachments.WORLD_OFF);
			WorldPowers.off = saved != null ? saved : 0;
			final Integer flags = server.overworld().getAttached(NanoAttachments.WORLD_FLAGS);
			WorldPowers.setFlags(flags != null ? flags : 0);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			WorldPowers.off = 0;
			WorldPowers.setFlags(0);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> tell(handler.player));
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
			Commands.literal("nanoworld").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.executes(WorldRules::list)
				.then(Commands.literal("costs")
					.then(Commands.literal("off").executes(context -> flag(context, WorldPowers.FREE_PLAY, true)))
					.then(Commands.literal("on").executes(context -> flag(context, WorldPowers.FREE_PLAY, false))))
				.then(Commands.literal("starter")
					.then(Commands.literal("off").executes(context -> flag(context, WorldPowers.NO_STARTER, true)))
					.then(Commands.literal("on").executes(context -> flag(context, WorldPowers.NO_STARTER, false))))
				.then(Commands.argument("power", StringArgumentType.word())
					.suggests((context, builder) -> SharedSuggestionProvider.suggest(
						java.util.stream.Stream.concat(java.util.stream.Stream.of("all"), NanoFeatures.NAMES.stream()), builder))
					.then(Commands.literal("off").executes(context -> set(context, false)))
					.then(Commands.literal("on").executes(context -> set(context, true))))));
	}

	private static int list(final CommandContext<CommandSourceStack> context) {
		final StringBuilder names = new StringBuilder();
		if ((WorldPowers.off & NanoFeatures.MASTER) != 0) {
			names.append("all");
		}
		for (String name : NanoFeatures.NAMES) {
			if ((WorldPowers.off & NanoFeatures.byName(name)) != 0) {
				names.append(names.isEmpty() ? "" : ", ").append(name);
			}
		}
		context.getSource().sendSuccess(() -> Component.literal(names.isEmpty() ? "Every Nanotech Body power is allowed in this world."
			: "Switched off for everyone in this world: " + names + ". (/nanoworld <power> on to allow one again)").withStyle(ChatFormatting.AQUA), false);
		context.getSource().sendSuccess(() -> Component.literal(WorldPowers.freePlay
			? "Powers are free for everyone here, as in creative. (/nanoworld costs on to make them cost energy in survival)"
			: "Powers cost energy in survival here. (/nanoworld costs off to make them free for everyone)").withStyle(ChatFormatting.AQUA), false);
		context.getSource().sendSuccess(() -> Component.literal(WorldPowers.noStarter
			? "New players have to craft their nanites. (/nanoworld starter on to give them a free Nanites item on their first join)"
			: "New players get a free Nanites item on their first join. (/nanoworld starter off to make them craft their own)")
			.withStyle(ChatFormatting.AQUA), false);
		return 1;
	}

	/** Sets one of the world's flags (see WorldPowers) for everyone. */
	private static int flag(final CommandContext<CommandSourceStack> context, final int flag, final boolean set) {
		final MinecraftServer server = context.getSource().getServer();
		final int flags = set ? WorldPowers.flags() | flag : WorldPowers.flags() & ~flag;
		WorldPowers.setFlags(flags);
		server.overworld().setAttached(NanoAttachments.WORLD_FLAGS, flags);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			tell(player);
		}
		final String said = flag == WorldPowers.FREE_PLAY
			? (set ? "Powers are now free for everyone in this world, as in creative." : "Powers now cost energy in survival in this world.")
			: (set ? "New players now have to craft their nanites in this world." : "New players now get a free Nanites item on their first join.");
		NanotechBody.LOG.info("[nanotech] {}: {}", context.getSource().getTextName(), said);
		context.getSource().sendSuccess(() -> Component.literal(said).withStyle(ChatFormatting.AQUA), true);
		return 1;
	}

	private static int set(final CommandContext<CommandSourceStack> context, final boolean on) {
		final String name = StringArgumentType.getString(context, "power");
		final int bit = NanoFeatures.byName(name);
		if (bit == 0) {
			context.getSource().sendFailure(Component.literal("No power called \"" + name + "\" (try: all, " + String.join(", ", NanoFeatures.NAMES) + ")"));
			return 0;
		}
		final MinecraftServer server = context.getSource().getServer();
		// "all on" allows every power again (any switched off one by one too), as it says; "all off" switches powers off as a whole
		WorldPowers.off = on ? bit == NanoFeatures.MASTER ? 0 : WorldPowers.off & ~bit : WorldPowers.off | bit;
		server.overworld().setAttached(NanoAttachments.WORLD_OFF, WorldPowers.off);
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			tell(player);
		}
		NanotechBody.LOG.info("[nanotech] {} switched {} {} for this world", context.getSource().getTextName(), name, on ? "on" : "off");
		context.getSource().sendSuccess(() -> Component.literal((name.equals("all") ? "Every power" : "The " + name + " power") + " is now "
			+ (on ? "allowed" : "switched off for everyone") + " in this world.").withStyle(ChatFormatting.AQUA), true);
		return 1;
	}

	/** Tells this player's game what this world has set (powers switched off, and its flags). */
	private static void tell(final ServerPlayer player) {
		if (ServerPlayNetworking.canSend(player, NanoPayloads.WorldOff.TYPE)) {
			ServerPlayNetworking.send(player, new NanoPayloads.WorldOff(WorldPowers.off, WorldPowers.flags()));
		}
	}
}
