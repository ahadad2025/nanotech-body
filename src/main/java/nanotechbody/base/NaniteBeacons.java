package nanotechbody.base;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nanotechbody.NanoSounds;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.beacon.BeaconPowers;
import nanotechbody.beacon.NanoBeacon;
import nanotechbody.beacon.NaniteBeaconBlockEntity;
import nanotechbody.beacon.NaniteBeaconMenu;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoState;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Nanite Beacons. (1.10.0) Seed Nanites used on a beacon make it one; each one near a dome raises it by 25.
 * (1.19.5) It's a block of its own now, made in a little show (the beacon comes apart into cubes and clicks back
 * together as a Nanite Beacon). Its screen is a container like a beacon's: put an ingot in to pay for each power (once
 * each: Speed and Haste from a 1-level pyramid, Resistance and Jump Boost from 2, Strength from 3, Regeneration on a full
 * one; all at level II on a full one), and a potion and an ingot for a custom effect (a full pyramid; it replaces the
 * one before, which is gone). What it gives goes out every 4 seconds as a signal: the players it's for (only its maker,
 * them and their friends, or everyone) get it anywhere in the world, in any dimension, if they have nanites in them;
 * without nanites, only near it (levels * 10 + 20 blocks), as with a beacon. Its last pyramid is kept, so it still
 * sends while it's far off and not loaded.
 */
public final class NaniteBeacons {
	private NaniteBeacons() {
	}

	/** (still used by the Base screen and the tests) */
	public static final List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> POWERS = BeaconPowers.POWERS;
	public static final int[] NEEDS = BeaconPowers.NEEDS;
	/** Who it's for: its maker, them and their friends (new ones start here), everyone. */
	public static final int ONLY_YOU = 0;
	public static final int FRIENDS = 1;
	public static final int EVERYONE = 2;
	/** How often it sends (ticks), as a beacon gives its powers. */
	public static final int PULSE = 80;

	/** A signal came through your nanites this pulse, from this many Nanite Beacons (for the little signal icon). */
	public record Signal(int beacons) implements CustomPacketPayload {
		public static final Type<Signal> TYPE = new Type<>(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "beacon_signal"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Signal> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Signal::beacons,
			Signal::new);

		@Override
		public Type<Signal> type() {
			return TYPE;
		}
	}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Signal.TYPE, Signal.CODEC);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!level.getBlockState(hit.getBlockPos()).is(Blocks.BEACON) || player.isSpectator()) {
				return InteractionResult.PASS;
			}
			final BlockPos pos = hit.getBlockPos();
			final ItemStack held = player.getItemInHand(hand);
			if (level instanceof ServerLevel server) {
				final BaseData.Beacon old = Bases.get(server).beacons.get(pos);
				if (old != null) {
					// one from before 1.19.5 not seen since: it's a Nanite Beacon block from now on
					convert(server, old);
					if (!player.isSecondaryUseActive()) {
						openMenu((ServerPlayer) player, server, pos);
					}
					return InteractionResult.SUCCESS;
				}
				if (held.is(nanotechbody.item.NanoItems.SEED_NANITES)) {
					transform(server, (ServerPlayer) player, pos, held);
					return InteractionResult.SUCCESS;
				}
				return InteractionResult.PASS;
			}
			// on the game: a beacon about to change (or an old Nanite Beacon) is the server's to answer
			return held.is(nanotechbody.item.NanoItems.SEED_NANITES) || Domes.clientBeacons.contains(pos) && !player.isSecondaryUseActive()
				? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(NaniteBeacons::tick);
	}

	// ---------------------------------------------------------------- making one

	/** Seed Nanites into a beacon: it comes apart and clicks back together as a Nanite Beacon (its pyramid stays). */
	private static void transform(final ServerLevel level, final ServerPlayer player, final BlockPos pos, final ItemStack seeds) {
		if (!level.mayInteract(player, pos)) {
			return;
		}
		seeds.consume(1, player);
		// (it looks like the beacon it was until it comes apart: see NaniteBeaconBlockEntity)
		level.setBlock(pos, NanoBeacon.BLOCK.defaultBlockState().setValue(nanotechbody.beacon.NaniteBeaconBlock.STAGE,
			nanotechbody.beacon.NaniteBeaconBlock.OLD), Block.UPDATE_ALL);
		if (level.getBlockEntity(pos) instanceof NaniteBeaconBlockEntity beacon) {
			beacon.startForming(level.getGameTime(), NaniteBeaconBlockEntity.FROM_BEACON, player.getId());
		}
		final int levels = NaniteBeaconBlockEntity.pyramid(level, pos.getX(), pos.getY(), pos.getZ());
		Bases.get(level).putBeacon(new BaseData.Beacon(pos.immutable(), player.getUUID(), player.getName().getString(), 0, FRIENDS, levels,
			List.of()));
		player.sendSystemMessage(Txt.t("beacon.made2",
			"A Nanite Beacon: right-click it to give it powers. Its signal reaches you anywhere, through your nanites.")
			.withStyle(ChatFormatting.AQUA));
		NanotechBody.LOG.info("[nanotech] {} made a Nanite Beacon at {}", player.getName().getString(), pos.toShortString());
	}

	/** A Nanite Beacon item set down: it clicks together, and whoever placed it is its maker (it keeps what it had). */
	public static void placed(final ServerLevel level, final BlockPos pos, final @Nullable LivingEntity by, final ItemStack stack) {
		final BeaconPowers had = stack.getOrDefault(NanoBeacon.POWERS, BeaconPowers.NONE);
		final UUID owner = by != null ? by.getUUID() : new UUID(0L, 0L);
		final String name = by != null ? by.getName().getString() : "";
		final int levels = NaniteBeaconBlockEntity.pyramid(level, pos.getX(), pos.getY(), pos.getZ());
		Bases.get(level).putBeacon(new BaseData.Beacon(pos.immutable(), owner, name, had.powers(), FRIENDS, levels, had.custom()));
		if (level.getBlockEntity(pos) instanceof NaniteBeaconBlockEntity beacon) {
			beacon.startForming(level.getGameTime(), NaniteBeaconBlockEntity.PLACED, by != null ? by.getId() : -1);
		}
	}

	/**
	 * A Nanite Beacon from before 1.19.5 (a beacon block with its data kept): the block becomes a Nanite Beacon, quietly.
	 * One that never stood near its maker's dome gave its powers to everyone near it; from now on it's for its maker and
	 * their friends (its signal reaches much further now).
	 */
	private static void convert(final ServerLevel level, final BaseData.Beacon old) {
		final BlockPos pos = old.pos();
		level.setBlock(pos, NanoBeacon.BLOCK.defaultBlockState(), Block.UPDATE_ALL);
		BaseData.Beacon now = old.withLevels(NaniteBeaconBlockEntity.pyramid(level, pos.getX(), pos.getY(), pos.getZ()));
		if (now.audience() == EVERYONE && !nearDome(level, now)) {
			now = now.withAudience(FRIENDS);
		}
		Bases.get(level).putBeacon(now);
		NanotechBody.LOG.info("[nanotech] the Nanite Beacon at {} is a Nanite Beacon block now", pos.toShortString());
	}

	// ---------------------------------------------------------------- what the block entity tells us

	/** Its pyramid, counted every 4 seconds while it's loaded (0 while its beam is blocked: no beam, no signal). */
	public static void seen(final ServerLevel level, final BlockPos pos, final int levels) {
		final Bases bases = Bases.get(level);
		BaseData.Beacon beacon = bases.beacons.get(pos);
		if (beacon == null) {
			return;
		}
		final int now = level.getBlockEntity(pos) instanceof NaniteBeaconBlockEntity entity && entity.getBeamSections().isEmpty() ? 0 : levels;
		if (beacon.levels() != now) {
			bases.putBeacon(beacon.withLevels(now));
		}
	}

	/** Broken or blown up: forgotten (its item, if it drops one, keeps what it gave). */
	public static void gone(final ServerLevel level, final BlockPos pos) {
		Bases.get(level).removeBeacon(pos);
	}

	/** What the one here gives (for its item). */
	public static BeaconPowers given(final ServerLevel level, final BlockPos pos) {
		final BaseData.Beacon beacon = Bases.get(level).beacons.get(pos);
		return beacon == null ? BeaconPowers.NONE : beacon.given();
	}

	// ---------------------------------------------------------------- its screen

	/** May this player pay for powers, set its custom effect and choose who it's for: its maker, their friends, an op in creative. */
	private static boolean mayChange(final ServerPlayer player, final BaseData.Beacon beacon) {
		return beacon.owner().equals(player.getUUID()) || player.canUseGameMasterBlocks()
			|| Bases.isFriend(player.level().getServer(), beacon.owner(), player.getUUID());
	}

	/** Its screen, for this player (anyone may look; only some may change it). */
	public static void openMenu(final ServerPlayer player, final ServerLevel level, final BlockPos pos) {
		final Bases bases = Bases.get(level);
		BaseData.Beacon beacon = bases.beacons.get(pos);
		if (beacon == null) {
			// (a Nanite Beacon block the data lost track of, as from a command: it's its opener's now)
			beacon = new BaseData.Beacon(pos.immutable(), player.getUUID(), player.getName().getString(), 0, FRIENDS,
				NaniteBeaconBlockEntity.pyramid(level, pos.getX(), pos.getY(), pos.getZ()), List.of());
			bases.putBeacon(beacon);
		}
		final String owner = beacon.ownerName();
		final ContainerData data = new ContainerData() {
			@Override
			public int get(final int index) {
				final BaseData.Beacon now = Bases.get(level).beacons.get(pos);
				if (now == null) {
					return 0;
				}
				return switch (index) {
					case 0 -> levels(level, now);
					case 1 -> now.powers();
					case 2 -> now.audience();
					case 3 -> mayChange(player, now) ? 1 : 0;
					default -> {
						final int which = (index - 4) / 2;
						if (which >= now.custom().size()) {
							yield 0;
						}
						final BeaconPowers.Custom custom = now.custom().get(which);
						yield (index - 4) % 2 == 0 ? NaniteBeaconMenu.encode(custom.effect()) : custom.amplifier();
					}
				};
			}

			@Override
			public void set(final int index, final int value) {
			}

			@Override
			public int getCount() {
				return NaniteBeaconMenu.DATA;
			}
		};
		player.openMenu(new SimpleMenuProvider((id, inventory, who) -> new NaniteBeaconMenu(id, inventory, data, ContainerLevelAccess.create(level, pos), pos),
			owner.isEmpty() ? Txt.t("beacon.screen.title", "Nanite Beacon") : Txt.t("beacon.screen.title_by", "Nanite Beacon (%s's)", owner)));
	}

	/** Its pyramid now: counted by its block entity while it's loaded, else as last seen. */
	private static int levels(final ServerLevel level, final BaseData.Beacon beacon) {
		if (level.isLoaded(beacon.pos()) && level.getBlockEntity(beacon.pos()) instanceof NaniteBeaconBlockEntity entity) {
			return entity.levels();
		}
		return Math.max(0, beacon.levels());
	}

	/** A button on its screen: pay for a power, set the custom effect, or who it's for (see NaniteBeaconMenu). */
	public static boolean menuButton(final NaniteBeaconMenu menu, final ServerPlayer player, final int button) {
		final BlockPos pos = menu.pos();
		if (pos == null) {
			return false;
		}
		final ServerLevel level = player.level();
		final Bases bases = Bases.get(level);
		final BaseData.Beacon beacon = bases.beacons.get(pos);
		if (beacon == null || !mayChange(player, beacon)) {
			return false;
		}
		if (button >= NaniteBeaconMenu.BUTTON_AUDIENCE && button < NaniteBeaconMenu.BUTTON_AUDIENCE + 3) {
			bases.putBeacon(beacon.withAudience(button - NaniteBeaconMenu.BUTTON_AUDIENCE));
			return true;
		}
		final int levels = levels(level, beacon);
		final boolean free = player.getAbilities().instabuild;
		if (button >= 0 && button < BeaconPowers.POWERS.size()) {
			if ((beacon.powers() & 1 << button) != 0 || levels < BeaconPowers.NEEDS[button]) {
				return false;
			}
			if (!menu.hasPayment() && !free) {
				player.sendOverlayMessage(Txt.t("beacon.no_payment2", "Put an iron, gold, emerald, diamond or netherite ingot in the slot").withStyle(ChatFormatting.RED));
				return false;
			}
			if (menu.hasPayment()) {
				menu.spendPayment();
			}
			bases.putBeacon(beacon.withPowers(beacon.powers() | 1 << button));
			level.playSound(null, pos, NanoSounds.BEACON_SET, SoundSource.BLOCKS, 1.0F, 1.0F + button * 0.05F);
			return true;
		}
		if (button == NaniteBeaconMenu.BUTTON_CUSTOM) {
			if (levels < BeaconPowers.CUSTOM_NEEDS) {
				player.sendOverlayMessage(Txt.t("beacon.custom.needs", "A custom effect needs a full pyramid (4 levels)").withStyle(ChatFormatting.RED));
				return false;
			}
			final ItemStack potion = menu.potion();
			final String why = BeaconPowers.refusal(potion);
			if (why != null) {
				player.sendOverlayMessage((switch (why) {
					case "instant" -> Txt.t("beacon.custom.instant", "It can't send an instant effect: pick a potion that lasts");
					case "harmful" -> Txt.t("beacon.custom.harmful", "A Nanite Beacon only sends good effects");
					case "no_effect" -> Txt.t("beacon.custom.no_effect", "That potion has no effect to send");
					default -> Txt.t("beacon.custom.no_potion", "Put a potion in the potion slot");
				}).withStyle(ChatFormatting.RED));
				return false;
			}
			if (!menu.hasPayment() && !free) {
				player.sendOverlayMessage(Txt.t("beacon.no_payment2", "Put an iron, gold, emerald, diamond or netherite ingot in the slot").withStyle(ChatFormatting.RED));
				return false;
			}
			final List<BeaconPowers.Custom> custom = BeaconPowers.fromPotion(potion);
			if (menu.hasPayment()) {
				menu.spendPayment();
			}
			menu.spendPotion();
			bases.putBeacon(beacon.withCustom(custom));
			level.playSound(null, pos, NanoSounds.BEACON_SET, SoundSource.BLOCKS, 1.0F, 0.8F);
			player.sendOverlayMessage(Txt.t("beacon.custom.set", "Its custom effect: %s", describe(custom)).withStyle(ChatFormatting.AQUA));
			return true;
		}
		return false;
	}

	/** "Night Vision II" (and the rest, for a potion of more than one). */
	public static Component describe(final List<BeaconPowers.Custom> custom) {
		final net.minecraft.network.chat.MutableComponent out = Component.empty();
		for (int i = 0; i < custom.size(); i++) {
			if (i > 0) {
				out.append(", ");
			}
			out.append(custom.get(i).effect().value().getDisplayName());
			if (custom.get(i).amplifier() > 0) {
				out.append(" ").append(Component.translatable("enchantment.level." + (custom.get(i).amplifier() + 1)));
			}
		}
		return out;
	}

	/** Is it within 50 blocks of its maker's dome? */
	static boolean nearDome(final ServerLevel level, final BaseData.Beacon beacon) {
		for (Dome dome : Bases.get(level).domes()) {
			if (dome.owner.equals(beacon.owner())
				&& dome.edge(beacon.pos().getX() + 0.5, beacon.pos().getZ() + 0.5) <= BaseScreenServer.BEACON_NEAR) {
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- the signal

	/** Is this player one it's for? */
	public static boolean isFor(final MinecraftServer server, final BaseData.Beacon beacon, final ServerPlayer player) {
		return beacon.audience() == EVERYONE || beacon.owner().equals(player.getUUID())
			|| beacon.audience() == FRIENDS && Bases.isFriend(server, beacon.owner(), player.getUUID());
	}

	/** Every 4 seconds of each dimension's time: each Nanite Beacon there sends what it gives. */
	private static void tick(final MinecraftServer server) {
		final Map<ServerPlayer, Integer> signals = new HashMap<>();
		for (ServerLevel level : server.getAllLevels()) {
			if (level.getGameTime() % PULSE != 0L) {
				continue;
			}
			final Bases bases = Bases.get(level);
			if (bases.beacons.isEmpty()) {
				continue;
			}
			for (BaseData.Beacon beacon : new ArrayList<>(bases.beacons.values())) {
				int levels = Math.max(0, beacon.levels());
				if (level.isLoaded(beacon.pos())) {
					final BlockState state = level.getBlockState(beacon.pos());
					if (state.is(Blocks.BEACON)) {
						convert(level, beacon);
						continue;
					}
					if (!state.is(NanoBeacon.BLOCK)) {
						bases.removeBeacon(beacon.pos());
						continue;
					}
					if (level.getBlockEntity(beacon.pos()) instanceof NaniteBeaconBlockEntity entity) {
						if (entity.forming(level.getGameTime())) {
							continue;
						}
						levels = entity.getBeamSections().isEmpty() ? 0 : entity.levels();
					}
				}
				if (levels > 0 && (beacon.powers() != 0 || !beacon.custom().isEmpty())) {
					send(server, level, beacon, levels, signals);
				}
			}
		}
		signals.forEach((player, count) -> ServerPlayNetworking.send(player, new Signal(count)));
	}

	private static void send(final MinecraftServer server, final ServerLevel level, final BaseData.Beacon beacon, final int levels,
		final Map<ServerPlayer, Integer> signals) {
		final double range = levels * 10 + 20;
		final int amplifier = levels >= 4 ? 1 : 0;
		final int duration = (9 + levels * 2) * 20;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator() || !isFor(server, beacon, player)) {
				continue;
			}
			final NanoState state = NanoAttachments.get(player);
			final boolean nanites = state.absorbed() && state.feature(NanoFeatures.MASTER);
			final boolean near = player.level() == level && Math.abs(player.getX() - (beacon.pos().getX() + 0.5)) <= range
				&& Math.abs(player.getZ() - (beacon.pos().getZ() + 0.5)) <= range && player.getY() >= beacon.pos().getY() - range;
			if (!nanites && !near) {
				continue;
			}
			for (int i = 0; i < BeaconPowers.POWERS.size(); i++) {
				if ((beacon.powers() & 1 << i) != 0 && levels >= BeaconPowers.NEEDS[i]) {
					player.addEffect(new MobEffectInstance(BeaconPowers.POWERS.get(i), duration, amplifier, true, true));
				}
			}
			if (levels >= BeaconPowers.CUSTOM_NEEDS) {
				for (BeaconPowers.Custom custom : beacon.custom()) {
					player.addEffect(new MobEffectInstance(custom.effect(), duration, Math.min(custom.amplifier(), BeaconPowers.CUSTOM_MOST), true, true));
				}
			}
			if (nanites) {
				signals.merge(player, 1, Integer::sum);
			}
		}
	}

	/** For tests: a Nanite Beacon as 1.10-1.19 kept one (a beacon block, its data saved, for everyone). */
	public static void oldForTest(final ServerLevel level, final BlockPos pos, final ServerPlayer owner, final int powers) {
		Bases.get(level).putBeacon(new BaseData.Beacon(pos.immutable(), owner.getUUID(), owner.getName().getString(), powers, EVERYONE, -1, List.of()));
	}

	/** For tests: what the saved data says about the one here. */
	public static BaseData.@Nullable Beacon at(final ServerLevel level, final BlockPos pos) {
		return Bases.get(level).beacons.get(pos);
	}
}
