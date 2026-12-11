package nanotechbody.server;

import nanotechbody.Txt;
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
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * What whoever runs a world sets for everyone in it, with /nanoworld (ops only):
 * - /nanoworld lists it all;
 * - /nanoworld <power> off|on switches a power off (or back on) for everyone ("all" for every power);
 * - /nanoworld costs off|on: off makes every power free for everyone, as in creative (on: they cost energy in
 *   survival, the default; see EnergyRules);
 * - /nanoworld starter off|on: on (the default) gives new players who join in creative a free Nanites item the first
 *   time they join (in survival nobody starts with them: they're crafted); off gives nobody one;
 * - /nanoworld nanitemobs off|on|<percent>: how common nanite mobs are (see mob.NaniteMobs; on is the usual, 100);
 * - /nanoworld chill off|on: off means cold (snowballs, powder snow...) never chills nanites (see ChillRules);
 * - /nanoworld nanite <mobs> on|off: makes mobs nanite mobs (or plain ones);
 * - /nanoworld skindeep open|locked (only with Skin Deep installed too): open lets everyone use all of Skin Deep's
 *   powers; locked (the default) keeps its big ones waiting for nanites (see compat.SkinDeep).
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
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			final com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("nanoworld")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.executes(WorldRules::list)
				.then(Commands.literal("costs")
					.then(Commands.literal("off").executes(context -> flag(context, WorldPowers.FREE_PLAY, true)))
					.then(Commands.literal("on").executes(context -> flag(context, WorldPowers.FREE_PLAY, false))))
				.then(Commands.literal("starter")
					.then(Commands.literal("off").executes(context -> flag(context, WorldPowers.NO_STARTER, true)))
					.then(Commands.literal("on").executes(context -> flag(context, WorldPowers.NO_STARTER, false))))
				.then(Commands.literal("chill")
					.then(Commands.literal("off").executes(context -> flag(context, WorldPowers.NO_CHILL, true)))
					.then(Commands.literal("on").executes(context -> flag(context, WorldPowers.NO_CHILL, false))))
				.then(Commands.literal("nanitemobs")
					.then(Commands.literal("off").executes(context -> naniteRate(context, 0)))
					.then(Commands.literal("on").executes(context -> naniteRate(context, 100)))
					.then(Commands.argument("percent", net.minecraft.commands.arguments.IntegerArgument.integer(0, 400))
						.executes(context -> naniteRate(context, net.minecraft.commands.arguments.IntegerArgument.getInteger(context, "percent")))))
				.then(Commands.literal("nanite")
					.then(Commands.argument("mobs", net.minecraft.commands.arguments.EntityArgument.entities())
						.then(Commands.literal("on").executes(context -> makeNanite(context, true)))
						.then(Commands.literal("off").executes(context -> makeNanite(context, false)))));
			if (nanotechbody.compat.SkinDeep.LOADED) {
				// with Skin Deep installed too: are its big powers locked until you have nanites (the default), or open to everyone?
				root.then(Commands.literal("skindeep")
					.then(Commands.literal("open").executes(context -> flag(context, WorldPowers.SKIN_DEEP_OPEN, true)))
					.then(Commands.literal("locked").executes(context -> flag(context, WorldPowers.SKIN_DEEP_OPEN, false))));
			}
			dispatcher.register(root
				.then(Commands.argument("power", StringArgument.word())
					// (the server makes the list: since 26.4 a suggestion is either one the game can send as data, or asks the server)
					.suggests(SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(
						java.util.stream.Stream.concat(java.util.stream.Stream.of("all"), NanoFeatures.NAMES.stream()), builder)))
					.then(Commands.literal("off").executes(context -> set(context, false)))
					.then(Commands.literal("on").executes(context -> set(context, true)))));
		});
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
		context.getSource().sendSuccess(() -> (names.isEmpty() ? Txt.t("world.all_allowed", "Every Nanotech Body power is allowed in this world.")
			: Txt.t("world.switched_off_list", "Switched off for everyone in this world: %s. (/nanoworld <power> on to allow one again)", names.toString()))
			.withStyle(ChatFormatting.AQUA), false);
		context.getSource().sendSuccess(() -> (WorldPowers.freePlay
			? Txt.t("world.free", "Powers are free for everyone here, as in creative. (/nanoworld costs on to make them cost energy in survival)")
			: Txt.t("world.cost", "Powers cost energy in survival here. (/nanoworld costs off to make them free for everyone)")).withStyle(ChatFormatting.AQUA), false);
		context.getSource().sendSuccess(() -> (WorldPowers.noStarter
			? Txt.t("world.no_starter", "Nobody gets free nanites here: new players craft theirs. (/nanoworld starter on: new players in creative get a Nanites item on their first join)")
			: Txt.t("world.starter", "New players in creative get a free Nanites item on their first join; in survival they craft them. (/nanoworld starter off: nobody gets one)"))
			.withStyle(ChatFormatting.AQUA), false);
		context.getSource().sendSuccess(() -> (WorldPowers.noChill
			? Txt.t("world.no_chill", "Cold never chills nanites here. (/nanoworld chill on to let snowballs, powder snow and the like stop the big reshaping powers for a moment)")
			: Txt.t("world.chill", "Cold chills nanites here: snowballs, powder snow and the like stop the big reshaping powers for a moment. (/nanoworld chill off to turn that off)"))
			.withStyle(ChatFormatting.AQUA), false);
		final int naniteRate = nanotechbody.mob.NaniteMobs.rate();
		context.getSource().sendSuccess(() -> (naniteRate == 0
			? Txt.t("world.no_nanite_mobs", "No nanite mobs appear here. (/nanoworld nanitemobs on to bring them back)")
			: Txt.t("world.nanite_mobs", "Nanite mobs appear %s%% as often as usual here. (/nanoworld nanitemobs off|on|<percent>)", naniteRate))
			.withStyle(ChatFormatting.AQUA), false);
		if (nanotechbody.compat.SkinDeep.LOADED) {
			context.getSource().sendSuccess(() -> (WorldPowers.skinDeepOpen
				? Txt.t("world.skindeep_open", "Skin Deep's powers are open to everyone here, nanites or not. (/nanoworld skindeep locked to make its big powers wait for nanites)")
				: Txt.t("world.skindeep_locked", "Skin Deep's big powers wait for nanites here: without them, only its swarm, cube, squeezing through and soft landings. (/nanoworld skindeep open to open them all)"))
				.withStyle(ChatFormatting.AQUA), false);
		}
		return 1;
	}

	/** How common nanite mobs are in this world, percent of the usual (0: none). */
	private static int naniteRate(final CommandContext<CommandSourceStack> context, final int percent) {
		nanotechbody.mob.NaniteMobs.setRate(context.getSource().getServer().overworld(), percent);
		final Component said = percent == 0 ? Txt.t("world.now_no_nanite_mobs", "No more nanite mobs will appear in this world.")
			: Txt.t("world.now_nanite_mobs", "Nanite mobs now appear %s%% as often as usual in this world.", percent);
		NanotechBody.LOG.info("[nanotech] {}: {}", context.getSource().getTextName(), said.getString());
		context.getSource().sendSuccess(() -> said.copy().withStyle(ChatFormatting.AQUA), true);
		return 1;
	}

	/** Makes these mobs nanite mobs (or plain ones). */
	private static int makeNanite(final CommandContext<CommandSourceStack> context, final boolean on) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		int count = 0;
		for (net.minecraft.world.entity.Entity entity : net.minecraft.commands.arguments.EntityArgument.getEntities(context, "mobs")) {
			if (entity instanceof net.minecraft.world.entity.Mob mob && nanotechbody.mob.NaniteMobs.canBe(mob)) {
				nanotechbody.mob.NaniteMobs.set(mob, on);
				count++;
			}
		}
		final int made = count;
		context.getSource().sendSuccess(() -> (on ? Txt.t("world.made_nanite", "Made %s mobs nanite mobs.", made)
			: Txt.t("world.made_plain", "Made %s mobs plain mobs.", made)).withStyle(ChatFormatting.AQUA), true);
		return count;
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
		final Component said = flag == WorldPowers.FREE_PLAY
			? (set ? Txt.t("world.now_free", "Powers are now free for everyone in this world, as in creative.")
				: Txt.t("world.now_cost", "Powers now cost energy in survival in this world."))
			: flag == WorldPowers.SKIN_DEEP_OPEN
			? (set ? Txt.t("world.now_skindeep_open", "Skin Deep's powers are now open to everyone in this world, nanites or not.")
				: Txt.t("world.now_skindeep_locked", "Skin Deep's big powers now wait for nanites in this world."))
			: flag == WorldPowers.NO_CHILL
			? (set ? Txt.t("world.now_no_chill", "Cold no longer chills nanites in this world.")
				: Txt.t("world.now_chill", "Cold chills nanites again in this world: snowballs, powder snow and the like stop the big reshaping powers for a moment."))
			: (set ? Txt.t("world.now_no_starter", "Nobody gets free nanites in this world now: new players craft theirs.")
				: Txt.t("world.now_starter", "New players in creative now get a free Nanites item on their first join (in survival they craft them)."));
		if (flag == WorldPowers.SKIN_DEEP_OPEN) {
			nanotechbody.compat.SkinDeep.changedForEveryone(server);
		}
		NanotechBody.LOG.info("[nanotech] {}: {}", context.getSource().getTextName(), said.getString());
		context.getSource().sendSuccess(() -> said.copy().withStyle(ChatFormatting.AQUA), true);
		return 1;
	}

	private static int set(final CommandContext<CommandSourceStack> context, final boolean on) {
		final String name = StringArgument.getString(context, "power");
		final int bit = NanoFeatures.byName(name);
		if (bit == 0) {
			context.getSource().sendFailure(Txt.t("world.no_such_power", "No power called \"%s\" (try: all, %s)", name, String.join(", ", NanoFeatures.NAMES)));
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
		context.getSource().sendSuccess(() -> (name.equals("all")
			? (on ? Txt.t("world.every_power_allowed", "Every power is now allowed in this world.")
				: Txt.t("world.every_power_off", "Every power is now switched off for everyone in this world."))
			: (on ? Txt.t("world.power_allowed", "The %s power is now allowed in this world.", name)
				: Txt.t("world.power_off", "The %s power is now switched off for everyone in this world.", name))).withStyle(ChatFormatting.AQUA), true);
		return 1;
	}

	/** Tells this player's game what this world has set (powers switched off, and its flags). */
	private static void tell(final ServerPlayer player) {
		if (ServerPlayNetworking.canSend(player, NanoPayloads.WorldOff.TYPE)) {
			ServerPlayNetworking.send(player, new NanoPayloads.WorldOff(WorldPowers.off, WorldPowers.flags()));
		}
	}
}
