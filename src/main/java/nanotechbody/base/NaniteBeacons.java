package nanotechbody.base;

import java.util.List;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.mixin.BeaconAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * Nanite Beacons: Seed Nanites used on a beacon make it one. Its own screen (right-click) pays for each power once (an
 * iron, gold, emerald, diamond or netherite ingot), and it gives all the ones paid for at once: Speed and Haste from a
 * 1-level pyramid, Resistance and Jump Boost from 2, Strength from 3, Regeneration at 4, all at level II on a full
 * pyramid, reaching 10 blocks farther than a beacon. Near its maker's dome it gives them to who they choose (only them,
 * them and their friends, or everyone). Each one within 100 blocks raises a dome by 25.
 */
public final class NaniteBeacons {
	private NaniteBeacons() {
	}

	/** The powers, in the order of the bits in BaseData.Beacon.powers, and the pyramid size each needs. */
	public static final List<Holder<MobEffect>> POWERS = List.of(MobEffects.SPEED, MobEffects.HASTE, MobEffects.RESISTANCE,
		MobEffects.JUMP_BOOST, MobEffects.STRENGTH, MobEffects.REGENERATION);
	public static final int[] NEEDS = {1, 1, 2, 2, 3, 4};
	private static final DustParticleOptions SPARK = new DustParticleOptions(0x5CF2E8, 1.0F);
	public static final int PAY = 1;
	public static final int AUDIENCE = 2;

	/** Open a Nanite Beacon's screen: where it is, its pyramid, what's paid for, who gets them, and who may change it. */
	public record Screen(BlockPos pos, int levels, int powers, int audience, boolean mine, boolean nearDome, String owner)
		implements CustomPacketPayload {
		public static final Type<Screen> TYPE = new Type<>(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_beacon_screen"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Screen> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Screen::pos,
			ByteBufCodecs.VAR_INT, Screen::levels,
			ByteBufCodecs.VAR_INT, Screen::powers,
			ByteBufCodecs.VAR_INT, Screen::audience,
			ByteBufCodecs.BOOL, Screen::mine,
			ByteBufCodecs.BOOL, Screen::nearDome,
			ByteBufCodecs.STRING_UTF8, Screen::owner,
			Screen::new);

		@Override
		public Type<Screen> type() {
			return TYPE;
		}
	}

	/** A choice on that screen: pay for power `value`, or who gets them (`value` 0 to 2). */
	public record Act(BlockPos pos, int action, int value) implements CustomPacketPayload {
		public static final Type<Act> TYPE = new Type<>(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite_beacon_act"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, Act::pos,
			ByteBufCodecs.VAR_INT, Act::action,
			ByteBufCodecs.VAR_INT, Act::value,
			Act::new);

		@Override
		public Type<Act> type() {
			return TYPE;
		}
	}

	static void init() {
		PayloadTypeRegistry.clientboundPlay().register(Screen.TYPE, Screen.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Act.TYPE, Act.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Act.TYPE, (payload, context) -> act(context.player(), payload));
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (!level.getBlockState(hit.getBlockPos()).is(Blocks.BEACON) || player.isSpectator()) {
				return InteractionResult.PASS;
			}
			final BlockPos pos = hit.getBlockPos();
			final ItemStack held = player.getItemInHand(hand);
			if (level instanceof ServerLevel server) {
				final BaseData.Beacon beacon = Bases.get(server).beacons.get(pos);
				if (beacon == null && held.is(nanotechbody.item.NanoItems.SEED_NANITES)) {
					make(server, (ServerPlayer) player, pos, held);
					return InteractionResult.SUCCESS;
				}
				if (beacon != null && !player.isSecondaryUseActive()) {
					open((ServerPlayer) player, server, beacon);
					return InteractionResult.SUCCESS;
				}
				return InteractionResult.PASS;
			}
			// on the game: a Nanite Beacon (or one about to be) is the server's to answer
			return held.is(nanotechbody.item.NanoItems.SEED_NANITES) || Domes.clientBeacons.contains(pos) && !player.isSecondaryUseActive()
				? InteractionResult.SUCCESS : InteractionResult.PASS;
		});
		ServerTickEvents.END_SERVER_TICK.register(NaniteBeacons::tick);
	}

	/** Seed Nanites into a beacon: it's a Nanite Beacon now (its own two powers go; it gives what's paid for on its screen). */
	private static void make(final ServerLevel level, final ServerPlayer player, final BlockPos pos, final ItemStack seeds) {
		if (!level.mayInteract(player, pos)) {
			return;
		}
		if (level.getBlockEntity(pos) instanceof BeaconBlockEntity beacon) {
			((BeaconAccessor) beacon).nanotech$setPrimary(null);
			((BeaconAccessor) beacon).nanotech$setSecondary(null);
			beacon.setChanged();
		}
		seeds.consume(1, player);
		final BaseData.Beacon made = new BaseData.Beacon(pos.immutable(), player.getUUID(), player.getName().getString(), 0, 2);
		Bases.get(level).putBeacon(made);
		level.sendParticles(SPARK, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 40, 0.4, 0.4, 0.4, 0.05);
		level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 1.4F);
		player.sendSystemMessage(Txt.t("beacon.made", "A Nanite Beacon: right-click it to pay for its powers. Each one near a dome also raises it by 25.")
			.withStyle(ChatFormatting.AQUA));
		NanotechBody.LOG.info("[nanotech] {} made a Nanite Beacon at {}", player.getName().getString(), pos.toShortString());
		open(player, level, made);
	}

	private static int levels(final ServerLevel level, final BlockPos pos) {
		return level.getBlockEntity(pos) instanceof BeaconBlockEntity beacon ? ((BeaconAccessor) beacon).nanotech$levels() : 0;
	}

	/** May this player pay for powers and choose who gets them: its maker, their friends, or an op in creative. */
	private static boolean mayChange(final ServerPlayer player, final BaseData.Beacon beacon) {
		return beacon.owner().equals(player.getUUID()) || player.canUseGameMasterBlocks()
			|| Bases.isFriend(player.level().getServer(), beacon.owner(), player.getUUID());
	}

	private static void open(final ServerPlayer player, final ServerLevel level, final BaseData.Beacon beacon) {
		ServerPlayNetworking.send(player, new Screen(beacon.pos(), levels(level, beacon.pos()), beacon.powers(), beacon.audience(),
			mayChange(player, beacon), nearDome(level, beacon), beacon.ownerName()));
	}

	/** Is it within 50 blocks of its maker's dome (where who gets its powers is theirs to choose)? */
	static boolean nearDome(final ServerLevel level, final BaseData.Beacon beacon) {
		for (Dome dome : Bases.get(level).domes()) {
			if (dome.owner.equals(beacon.owner())
				&& dome.edge(beacon.pos().getX() + 0.5, beacon.pos().getZ() + 0.5) <= BaseScreenServer.BEACON_NEAR) {
				return true;
			}
		}
		return false;
	}

	/** For tests: a choice on a Nanite Beacon's screen, as if sent from the game. */
	public static void actForTest(final ServerPlayer player, final BlockPos pos, final int action, final int value) {
		act(player, new Act(pos, action, value));
	}

	private static void act(final ServerPlayer player, final Act act) {
		final ServerLevel level = player.level();
		final Bases bases = Bases.get(level);
		final BaseData.Beacon beacon = bases.beacons.get(act.pos());
		if (beacon == null || !mayChange(player, beacon) || player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(act.pos())) > 64.0) {
			return;
		}
		if (act.action() == PAY) {
			final int power = act.value();
			if (power < 0 || power >= POWERS.size() || (beacon.powers() & (1 << power)) != 0 || levels(level, act.pos()) < NEEDS[power]) {
				return;
			}
			if (!player.getAbilities().instabuild && !pay(player)) {
				player.sendOverlayMessage(Txt.t("beacon.no_payment", "It takes an iron, gold, emerald, diamond or netherite ingot for each power")
					.withStyle(ChatFormatting.RED));
				return;
			}
			bases.putBeacon(beacon.withPowers(beacon.powers() | (1 << power)));
			level.playSound(null, act.pos(), SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 1.2F);
		} else if (act.action() == AUDIENCE) {
			bases.putBeacon(beacon.withAudience(Math.floorMod(act.value(), 3)));
		}
		open(player, level, bases.beacons.get(act.pos()));
	}

	/** Takes one payment (the least worth first: an iron ingot, then gold, an emerald, a diamond, netherite). */
	private static boolean pay(final ServerPlayer player) {
		for (net.minecraft.world.item.Item item : List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.EMERALD, Items.DIAMOND, Items.NETHERITE_INGOT)) {
			for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
				final ItemStack stack = player.getInventory().getItem(slot);
				if (stack.is(item) && stack.is(ItemTags.BEACON_PAYMENT_ITEMS)) {
					stack.shrink(1);
					return true;
				}
			}
		}
		return false;
	}

	/** Every 4 seconds (as a beacon does): each Nanite Beacon gives its powers; ones whose beacon is gone are forgotten. */
	private static void tick(final MinecraftServer server) {
		if (server.getTickCount() % 80 != 0) {
			return;
		}
		for (ServerLevel level : server.getAllLevels()) {
			final Bases bases = Bases.loaded(level);
			if (bases == null || bases.beacons.isEmpty()) {
				continue;
			}
			for (BaseData.Beacon beacon : List.copyOf(bases.beacons.values())) {
				if (!level.isLoaded(beacon.pos())) {
					continue;
				}
				if (!level.getBlockState(beacon.pos()).is(Blocks.BEACON)) {
					bases.removeBeacon(beacon.pos());
					continue;
				}
				give(level, beacon);
			}
		}
	}

	private static void give(final ServerLevel level, final BaseData.Beacon beacon) {
		final int levels = levels(level, beacon.pos());
		if (levels <= 0 || beacon.powers() == 0) {
			return;
		}
		final double range = levels * 10 + 20;
		final int amplifier = levels >= 4 ? 1 : 0;
		final int duration = (9 + levels * 2) * 20;
		final boolean chooses = nearDome(level, beacon);
		final AABB area = new AABB(beacon.pos()).inflate(range).expandTowards(0.0, level.getHeight(), 0.0);
		for (Player player : level.getEntitiesOfClass(Player.class, area)) {
			if (chooses && beacon.audience() < 2) {
				final boolean owner = player.getUUID().equals(beacon.owner());
				final boolean friend = beacon.audience() == 1 && Bases.isFriend(level.getServer(), beacon.owner(), player.getUUID());
				if (!owner && !friend) {
					continue;
				}
			}
			for (int i = 0; i < POWERS.size(); i++) {
				if ((beacon.powers() & (1 << i)) != 0 && levels >= NEEDS[i]) {
					player.addEffect(new MobEffectInstance(POWERS.get(i), duration, amplifier, true, true));
				}
			}
		}
		level.sendParticles(SPARK, beacon.pos().getX() + 0.5, beacon.pos().getY() + 1.2, beacon.pos().getZ() + 0.5, 6, 0.5, 0.4, 0.5, 0.02);
	}
}
