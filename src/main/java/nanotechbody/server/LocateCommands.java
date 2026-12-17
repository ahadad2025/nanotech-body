package nanotechbody.server;

import net.minecraft.commands.arguments.StringArgument;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import nanotechbody.Txt;
import nanotechbody.base.BaseData;
import nanotechbody.base.Bases;
import nanotechbody.base.Dome;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.structures.StrongholdPieces;
import org.jspecify.annotations.Nullable;

/**
 * /locate's new parts (1.19.5; the mixin LocateCommandMixin opens /locate to everyone for them): "/locate base" (your
 * bases, wherever they are, with exact coordinates) and "/locate beacon" (your Nanite Beacons) for everyone; for
 * operators, "/locate base <player>", "/locate bases" (everyone's) and "/locate beacons". And the game's own "/locate
 * structure" tells a structure's exact place, height and all (a stronghold's end portal room too).
 */
public final class LocateCommands {
	private LocateCommands() {
	}

	/** A base: whose, where (the middle, at the height of its rods), in which world, how many domes. */
	private record Base(UUID owner, String ownerName, ResourceKey<Level> world, BlockPos at, int domes) {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(Commands.literal("locate")
			.then(Commands.literal("base")
				.executes(c -> mine(c.getSource()))
				.then(Commands.argument("player", StringArgument.word())
					.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
					// (the server makes the list: since 26.4 a suggestion is either one the game can send as data, or asks the server)
					.suggests(net.minecraft.commands.suggestions.SuggestionProviders.serverOnly((server, context, builder) -> {
						final String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
						for (String name : ownerNames(server)) {
							if (name.toLowerCase(Locale.ROOT).startsWith(typed)) {
								builder.suggest(name);
							}
						}
						return builder.buildFuture();
					}))
					.executes(c -> theirs(c.getSource(), StringArgument.getString(c, "player")))))
			.then(Commands.literal("beacon").executes(c -> myBeacons(c.getSource())))
			.then(Commands.literal("bases")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.executes(c -> everyBase(c.getSource())))
			.then(Commands.literal("beacons")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.executes(c -> everyBeacon(c.getSource())))));
	}

	// ---------------------------------------------------------------- bases

	private static List<Base> bases(final MinecraftServer server) {
		final List<Base> out = new ArrayList<>();
		for (ServerLevel level : server.getAllLevels()) {
			for (List<Dome> base : Bases.get(level).bases()) {
				final net.minecraft.world.phys.AABB box = Bases.box(base);
				long y = 0;
				int rods = 0;
				for (Dome dome : base) {
					for (BlockPos rod : dome.rods) {
						y += rod.getY();
						rods++;
					}
				}
				final Dome first = base.getFirst();
				final BlockPos at = BlockPos.containing((box.minX + box.maxX) / 2.0, rods > 0 ? (double) y / rods : first.minY, (box.minZ + box.maxZ) / 2.0);
				out.add(new Base(first.owner, first.ownerName, level.dimension(), at, base.size()));
			}
		}
		return out;
	}

	private static Set<String> ownerNames(final MinecraftServer server) {
		final Set<String> names = new LinkedHashSet<>();
		for (Base base : bases(server)) {
			if (!base.ownerName().isEmpty()) {
				names.add(base.ownerName());
			}
		}
		return names;
	}

	private static int mine(final CommandSourceStack source) {
		final ServerPlayer player = source.getPlayer();
		if (player == null) {
			source.sendFailure(Txt.t("locate.base.player_only", "Only a player has bases of their own: try /locate bases"));
			return 0;
		}
		final List<Base> mine = new ArrayList<>();
		for (Base base : bases(source.getServer())) {
			if (base.owner().equals(player.getUUID())) {
				mine.add(base);
			}
		}
		if (mine.isEmpty()) {
			source.sendFailure(Txt.t("locate.base.none", "You don't have a base yet: set down 3 or more Nanite Rods to raise a dome."));
			return 0;
		}
		basesTo(source, mine, mine.size() == 1 ? Txt.t("locate.base.yours_one", "Your base") : Txt.t("locate.base.yours", "Your bases (%s)", mine.size()), false);
		return mine.size();
	}

	private static int theirs(final CommandSourceStack source, final String name) {
		final List<Base> found = new ArrayList<>();
		for (Base base : bases(source.getServer())) {
			if (base.ownerName().equalsIgnoreCase(name)) {
				found.add(base);
			}
		}
		if (found.isEmpty()) {
			source.sendFailure(Txt.t("locate.base.none_theirs", "%s has no base", name));
			return 0;
		}
		basesTo(source, found, Txt.t("locate.base.theirs", "%s's bases (%s)", found.getFirst().ownerName(), found.size()), false);
		return found.size();
	}

	private static int everyBase(final CommandSourceStack source) {
		final List<Base> all = bases(source.getServer());
		if (all.isEmpty()) {
			source.sendFailure(Txt.t("locate.bases.none", "Nobody has a base yet"));
			return 0;
		}
		basesTo(source, all, Txt.t("locate.bases.all", "Every base (%s)", all.size()), true);
		return all.size();
	}

	private static void basesTo(final CommandSourceStack source, final List<Base> bases, final Component heading, final boolean owners) {
		source.sendSuccess(() -> heading.copy().withStyle(ChatFormatting.AQUA), false);
		for (Base base : bases) {
			final MutableComponent line = Component.literal("  ");
			if (owners) {
				line.append(Component.literal(base.ownerName().isEmpty() ? "?" : base.ownerName()).withStyle(ChatFormatting.WHITE)).append(": ");
			}
			line.append(coordinates(base.at(), true)).append(" ").append(where(source, base.world(), base.at()));
			if (base.domes() > 1) {
				line.append(Txt.t("locate.base.domes", " · %s domes", base.domes()).withStyle(ChatFormatting.GRAY));
			}
			source.sendSuccess(() -> line, false);
		}
	}

	// ---------------------------------------------------------------- Nanite Beacons

	private record Found(BaseData.Beacon beacon, ResourceKey<Level> world) {
	}

	private static List<Found> beacons(final MinecraftServer server) {
		final List<Found> out = new ArrayList<>();
		for (ServerLevel level : server.getAllLevels()) {
			for (BaseData.Beacon beacon : Bases.get(level).beacons()) {
				out.add(new Found(beacon, level.dimension()));
			}
		}
		return out;
	}

	private static int myBeacons(final CommandSourceStack source) {
		final ServerPlayer player = source.getPlayer();
		if (player == null) {
			source.sendFailure(Txt.t("locate.beacon.player_only", "Only a player has Nanite Beacons of their own: try /locate beacons"));
			return 0;
		}
		final List<Found> mine = new ArrayList<>();
		for (Found found : beacons(source.getServer())) {
			if (found.beacon().owner().equals(player.getUUID())) {
				mine.add(found);
			}
		}
		if (mine.isEmpty()) {
			source.sendFailure(Txt.t("locate.beacon.none", "You don't have a Nanite Beacon yet: use Seed Nanites on a beacon."));
			return 0;
		}
		beaconsTo(source, mine, mine.size() == 1 ? Txt.t("locate.beacon.yours_one", "Your Nanite Beacon")
			: Txt.t("locate.beacon.yours", "Your Nanite Beacons (%s)", mine.size()), false);
		return mine.size();
	}

	private static int everyBeacon(final CommandSourceStack source) {
		final List<Found> all = beacons(source.getServer());
		if (all.isEmpty()) {
			source.sendFailure(Txt.t("locate.beacons.none", "There are no Nanite Beacons yet"));
			return 0;
		}
		beaconsTo(source, all, Txt.t("locate.beacons.all", "Every Nanite Beacon (%s)", all.size()), true);
		return all.size();
	}

	private static void beaconsTo(final CommandSourceStack source, final List<Found> found, final Component heading, final boolean owners) {
		source.sendSuccess(() -> heading.copy().withStyle(ChatFormatting.AQUA), false);
		for (Found one : found) {
			final BaseData.Beacon beacon = one.beacon();
			final MutableComponent line = Component.literal("  ");
			if (owners) {
				line.append(Component.literal(beacon.ownerName().isEmpty() ? "?" : beacon.ownerName()).withStyle(ChatFormatting.WHITE)).append(": ");
			}
			line.append(coordinates(beacon.pos(), true)).append(" ").append(where(source, one.world(), beacon.pos()));
			final int levels = beacon.levels();
			if (levels > 0) {
				line.append(Txt.t("locate.beacon.levels", " · a %s-level pyramid", levels).withStyle(ChatFormatting.GRAY));
			} else if (levels == 0) {
				line.append(Txt.t("locate.beacon.no_pyramid", " · no pyramid under it").withStyle(ChatFormatting.GRAY));
			}
			source.sendSuccess(() -> line, false);
		}
	}

	// ---------------------------------------------------------------- structures, exactly

	/**
	 * The game's /locate structure found one near `approx`: tells where it is exactly, height and all (null: couldn't tell,
	 * so the game's own message goes out instead).
	 */
	public static @Nullable Integer structure(final CommandSourceStack source, final BlockPos sourcePos, final BlockPos approx, final Structure structure,
		final String name) {
		final ServerLevel level = source.getLevel();
		final ChunkPos chunk = ChunkPos.containing(approx);
		final ChunkAccess access = level.getChunk(chunk.x(), chunk.z(), ChunkStatus.STRUCTURE_STARTS);
		final StructureStart start = access.getStartForStructure(structure);
		if (start == null || start.getPieces().isEmpty()) {
			return null;
		}
		final BlockPos at = start.getPieces().getFirst().getBoundingBox().getCenter();
		BlockPos portal = null;
		for (StructurePiece piece : start.getPieces()) {
			if (piece instanceof StrongholdPieces.PortalRoom) {
				final BoundingBox box = piece.getBoundingBox();
				portal = new BlockPos(box.getCenter().getX(), box.minY() + 1, box.getCenter().getZ());
			}
		}
		final int distance = Mth.floor(Math.sqrt(Math.pow(at.getX() - sourcePos.getX(), 2) + Math.pow(at.getZ() - sourcePos.getZ(), 2)));
		final Component coordinates = coordinates(at, true);
		source.sendSuccess(() -> Component.translatable("commands.locate.structure.success", name, coordinates, distance), false);
		if (portal != null) {
			final BlockPos room = portal;
			final int toRoom = Mth.floor(Math.sqrt(Math.pow(room.getX() - sourcePos.getX(), 2) + Math.pow(room.getZ() - sourcePos.getZ(), 2)));
			source.sendSuccess(() -> Txt.t("locate.portal_room", "Its end portal room is at %s (%s blocks away)", coordinates(room, true), toRoom), false);
		}
		return distance;
	}

	// ---------------------------------------------------------------- a place, written down

	/** Green [x, y, z] in brackets: click it to put a teleport there in the chat, as the game's own /locate does. */
	private static Component coordinates(final BlockPos at, final boolean withY) {
		final String y = withY ? String.valueOf(at.getY()) : "~";
		return ComponentUtils.wrapInSquareBrackets(Component.translatable("chat.coordinates", at.getX(), y, at.getZ()))
			.withStyle(style -> style.withColor(ChatFormatting.GREEN)
				.withClickEvent(new ClickEvent.SuggestCommand("/tp @s " + at.getX() + " " + y + " " + at.getZ()))
				.withHoverEvent(new HoverEvent.ShowText(Component.translatable("chat.coordinates.tooltip"))));
	}

	/** How far it is from you (in the same world), or which world it's in. */
	private static Component where(final CommandSourceStack source, final ResourceKey<Level> world, final BlockPos at) {
		if (source.getLevel().dimension() == world) {
			final int distance = Mth.floor(Math.sqrt(Math.pow(at.getX() - source.getPosition().x, 2) + Math.pow(at.getZ() - source.getPosition().z, 2)));
			return Txt.t("locate.away", "%s blocks away", distance).withStyle(ChatFormatting.GRAY);
		}
		final String path = world.identifier().getPath();
		final Component name = switch (path) {
			case "overworld" -> Txt.t("locate.world.overworld", "in the Overworld");
			case "the_nether" -> Txt.t("locate.world.nether", "in the Nether");
			case "the_end" -> Txt.t("locate.world.end", "in the End");
			default -> Txt.t("locate.world.other", "in %s", path.replace('_', ' ').toLowerCase(Locale.ROOT));
		};
		return name.copy().withStyle(ChatFormatting.GRAY);
	}
}
