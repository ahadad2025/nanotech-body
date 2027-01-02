package nanotechbody.server;

import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import nanotechbody.NanoDamage;
import nanotechbody.NanoSounds;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.block.NanoBlocks;
import nanotechbody.bloom.LatticeLines;
import nanotechbody.bloom.Storms;
import nanotechbody.form.BallRules;
import nanotechbody.form.BodyText;
import nanotechbody.form.ChameleonRules;
import nanotechbody.form.ChillRules;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.FormRules;
import nanotechbody.form.FormSwitch;
import nanotechbody.form.Friendly;
import nanotechbody.form.GapRules;
import nanotechbody.form.Gestures;
import nanotechbody.form.GrappleHold;
import nanotechbody.form.GrappleRules;
import nanotechbody.form.Inside;
import nanotechbody.form.KineticRules;
import nanotechbody.form.LandingRules;
import nanotechbody.form.LatticeRideRules;
import nanotechbody.form.Looks;
import nanotechbody.form.LooksMore;
import nanotechbody.form.MobCopy;
import nanotechbody.form.MobCopyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.NanoTools;
import nanotechbody.form.NanoUse;
import nanotechbody.form.RiptideRules;
import nanotechbody.form.ShareRules;
import nanotechbody.form.ShotHits;
import nanotechbody.form.SizeRules;
import nanotechbody.form.SuitColors;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.SuitEnchants.Part;
import nanotechbody.form.SuitRules;
import nanotechbody.form.ThrustRules;
import nanotechbody.form.WorldPowers;
import nanotechbody.item.NaniteChill;
import nanotechbody.item.NanitesItem;
import nanotechbody.item.NanoItems;
import nanotechbody.lost.StepBack;
import nanotechbody.lost.Steps;
import nanotechbody.net.NanoPayloads;
import nanotechbody.seed.SeedServer;
import nanotechbody.server.DecoyPower.Ending;
import nanotechbody.water.WaterServer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.Fireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentTarget;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.TargetedConditionalEffect;
import net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/**
 * The world's side of the nanite body: decides when forms start and end,
 * checks requests from players, and applies each form's powers.
 */
public final class NanoServer {
	private NanoServer() {
	}

	/** How far away (blocks) you can copy a block from. */
	public static final double DISGUISE_RANGE = 16.0;
	/** Ticks to wait before trying the boat again where it didn't fit. */
	private static final int BOAT_RETRY = 10;
	/** A press of jump this short (ticks) is a tap: it brings back a boat you jumped out of (holding jump just swims up). */
	private static final int BOAT_TAP = 5;
	/** Out of the water this long (ticks), and the boat comes by itself again next time. */
	private static final int BOAT_OFF_RESET = 10;
	/**
	 * Under the water this long (ticks) without crouching, and the boat gives up and you swim (pushed under, say). Not at
	 * once: a boat made from a swimmer treading water starts low, with its top under the water, and floats up in about
	 * half a second; seeing that as a dive turned it straight back into you, over and over, so the boat never came.
	 */
	private static final int BOAT_SUNK = 30;

	private static final Identifier BOAT_SPEED = id("boat_speed");
	private static final Identifier BOAT_WATER = id("boat_water");
	private static final Identifier CUSHION_FALL = id("cushion_fall");
	private static final Identifier BALL_JUMP = id("ball_jump");
	private static final Identifier BALL_STEP = id("ball_step");
	private static final Identifier BRIDGE_STEP = id("bridge_step");
	private static final Identifier BALL_FALL = id("ball_fall");
	/** The wall climber: how squarely you must face the wall (1 = straight at it), and how long you push into it in the air before it grabs on (ticks). */
	public static final double CLIMB_FACING = 0.7;
	private static final int CLIMB_PUSH = 2;
	/** ...within this long of pressing jump (ticks: about one jump's time in the air). */
	private static final int CLIMB_JUMPED = 12;
	private static final int CLIMB_ON = 40;
	private static final Identifier BLADE_DAMAGE = id("nano_blade_damage");
	private static final Identifier BLADE_SPEED = id("nano_blade_speed");
	private static final Identifier SUIT_ARMOR = id("nano_suit_armor");
	private static final Identifier SUIT_TOUGHNESS = id("nano_suit_toughness");
	/** The suit's night vision: kept topped up while suited (shown as an effect, no swirls). */
	private static final int SUIT_SIGHT = 400;
	/** Rolling up only works this soon after sprinting (ticks): crouching stops a sprint a moment before the request gets here. */
	private static final int BALL_AFTER_SPRINT = 6;
	/** A ball stays a ball at least this long (ticks), so the second tap of a quick double tap doesn't undo it. */
	private static final int BALL_MIN_TICKS = 7;
	/** How long body text lasts (ticks): a second and a half for the show to fly up, three and a half to read, then it pours back. */
	private static final int SAY_TICKS = 100;
	/** Moving ends body text early, but not in the first moment (keys still held from before). */
	private static final int SAY_GRACE = 12;

	/** Little per-player counters that don't need saving or syncing. */
	private static final class Counters {
		/** The building platform (1.10.0): its middle, when it last moved, and how long crouch has been held on it. */
		BlockPos platformMiddle = BlockPos.ZERO;
		int platformMoved;
		int platformCrouch;
		int platformJump;
		/** When the platform last came in under you (its soft landing waits for the ground, up to PLATFORM_DROP ticks). */
		int platformDrop = -1000;
		/** When the platform was raised under you in flight: for a moment it takes you back on if you're past it (PLATFORM_CATCH). */
		int platformRaised = -1000;
		/** (1.27.0) Charged Lattice within reach (looked for every half second). */
		boolean byCharged;
		int dryTicks;
		/** (1.33.3) Water you can stand in: how long you've been walking through it, standing about as a boat, and when you last worked there. */
		int wading;
		int shallowRest;
		int shallowWork = -1000;
		int noWallTicks;
		int climbedOn = -1000;
		int groundTicks;
		boolean jumpWasDown = true;
		int sprintTicks = 1000;
		int ballTicks;
		int bridgeTicks;
		/** Where you were a tick ago (is crouching holding you at an edge?). */
		double edgeX;
		double edgeZ;
		/** When anything was last on your bridge (or you, still at your end), and whether anyone else has used it. */
		int bridgeBusy;
		boolean bridgeShared;
		/** Riding the bridge's wave (see BridgeRide): where it starts and the way it runs, and how many of its blocks have rolled up behind. */
		boolean bridgeRiding;
		/**
		 * Gone from the bridge into another form while someone was on it (you too, in your new shape): it stays up under
		 * them until they're off, then comes in (see leaveBridge).
		 */
		boolean bridgeLeft;
		/** In a shield wall: the way it faces, its middle (where you are, in it), and when it last slid a step forward. */
		Direction wallFacing = Direction.NORTH;
		BlockPos wallMiddle = BlockPos.ZERO;
		int wallSlid;
		Vec3 bridgeStart = Vec3.ZERO;
		double bridgeDirX;
		double bridgeDirZ;
		int sayTicks;
		/** How long this flight on thrusters has lasted, and how many ticks in a row it's been touching the ground. */
		int thrustTicks;
		int thrustGround;
		/** How long the grapple arm has had hold (ticks). */
		int grappleTicks;
		/** (1.32.0) The arm's still hauling them along (see GrappleRules.hauls). */
		boolean grappleHauls;
		boolean grapplePulls;
		/** (1.32.0) When a grab at a block was last paid for (the world's clock). */
		long grapplePaid = Long.MIN_VALUE / 2;
		/** How long you've been jumping into a climbable wall (ticks; the climber grabs on after CLIMB_PUSH). */
		int climbPush;
		/** When jump was last held (the player's own tick count). */
		int lastJump = -1000;
		/** When the player last right-clicked a block (placing blocks at an edge is building, not bridging). */
		int lastBuild = -1000;
		int suspicion;
		/** Counts up to the copied mob's next noise (a mob copy makes that mob's sounds now and then). */
		int ambient;
		/** No room for the boat last time (a narrow channel): don't try again until this tick. */
		int boatRetry;
		/** Jumped out of the boat: it stays off for the rest of this swim (out of the water, or a quick tap of jump, brings it back). */
		boolean boatOff;
		/** Jump in the water: down last tick, when it went down, and whether that press was used up (by jumping out of the boat). */
		boolean boatJump;
		int boatJumpAt = -1000;
		boolean boatJumpUsed;
		/** Ticks out of the water in a row. */
		int boatDry;
		/** Ticks in a row the boat has been under the water (a new boat rises to the top first: see BOAT_SUNK). */
		int boatUnder;
		/** Ticks spent crouched and still in your own shape (the chameleon blends you in after a moment). */
		int blendStill;
		/** The gestures this player has switched on (Gestures bits): the world checks the bridge's and the climber's. */
		int gestures = Gestures.ALL;
		/** Your height over the last 3 seconds of flight (thrusters or the glider), for a superhero landing out of the sky. */
		final double[] flightY = new double[60];
		int flightCount;
		double lastX;
		double lastZ;
		/** When energy was last spent (the player's own tick count): it starts refilling a second after. */
		int lastSpend = -1000;
		/** (1.30.0) Flying together (as of the last check), when that was last said, and for how long in all (ticks). */
		boolean flocking;
		int flockSaid = -10000;
		int flockTicks;
		/** Told already that energy is running low (until it's back up). */
		boolean lowWarned;
		/** The tick a fall's landing is softened with energy on (the cushion, a ball's bounce, a superhero landing). */
		int softLanding = -1000;
		/** The last reason given for a power that didn't go, and when (the same one is said at most every 2 seconds). */
		String whyNotKey = "";
		int whyNotAt = -1000;
		/** Pushing up a wall as the climber without getting any higher (a ceiling over your head), in ticks. */
		int climbStuck;
	}

	private static final Map<UUID, Counters> COUNTERS = new HashMap<>();

	/** The nanite blocks a player is holding up right now (a shield wall), and where they stood to do it. */
	private record Works(ResourceKey<Level> dimension, Set<BlockPos> blocks, Vec3 anchor, Map<BlockPos, BlockState> originals) {
		Works(final ResourceKey<Level> dimension, final Set<BlockPos> blocks, final Vec3 anchor) {
			this(dimension, blocks, anchor, Map.of());
		}
	}

	private static final Map<UUID, Works> WORKS = new HashMap<>();
	/** Players told (this time the world's been running) that the nanite blade wears a sword they carry. */
	public static final Set<UUID> BLADE_TOLD = java.util.concurrent.ConcurrentHashMap.newKeySet();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(NanoServer::tick);
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (player instanceof ServerPlayer serverPlayer) {
				counters(serverPlayer).lastBuild = serverPlayer.tickCount;
			}
			return InteractionResult.PASS;
		});
		hurtSounds();
		DecoyPower.init();
		YankServer.init();
		ChillServer.init();
		SwarmShotServer.init();
		WorldRules.init();
		ServerPlayerEvents.JOIN.register(player -> {
			player.refreshDimensions();
			giveStarterNanites(player);
			nanotechbody.form.Inside.set(player, nanotechbody.form.Inside.of(player)); // (what everyone sees of what's inside you)
			backAgain(player);
		});
		// (last of all: the library that carries what's attached to you over into your new life listens to the same event, and which of us
		// comes first is up to the loader; before it, all of this was undone again: you came back as a ball, or with the suit on)
		final net.minecraft.resources.Identifier NEW_LIFE = net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", "new_life");
		ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, NEW_LIFE);
		ServerPlayerEvents.AFTER_RESPAWN.register(NEW_LIFE, (oldPlayer, newPlayer, alive) -> {
			// A new life counts its ticks from 0 again, so times kept from the last life (when the boat may try again,
			// when you last jumped or built) would sit far in the future and switch things off for as long as you'd
			// played: the boat wouldn't come. Start the counters fresh (keeping the gestures you chose).
			final Counters old = COUNTERS.remove(newPlayer.getUUID());
			if (old != null) {
				counters(newPlayer).gestures = old.gestures;
			}
			SizePower.forget(newPlayer);
			SuitEnchanting.forget(newPlayer);
			nanotechbody.form.Inside.set(newPlayer, nanotechbody.form.Inside.of(newPlayer));
			setForm(newPlayer, NanoAttachments.get(newPlayer).withForm(NanoForm.HUMAN).withSuited(false).withMimic(java.util.Optional.empty()));
		});
		ServerPlayerEvents.LEAVE.register(player -> {
			offTheBridge(player);
			takeDown(player);
			nanotechbody.form.ThrustRules.CRUISING.remove(player.getUUID());
			DecoyPower.end(player.level().getServer(), player.getUUID(), DecoyPower.Ending.GONE);
			SizePower.forget(player);
			SuitEnchanting.forget(player);
			InsideServer.forget(player);
			HandUseServer.forget(player);
			nanotechbody.form.RiptideRules.forget(player);
			nanotechbody.water.WaterServer.forget(player);
			PocketServer.forget(player);
			ElytraServer.forget(player);
			Steps.forget(player);
			COUNTERS.remove(player.getUUID());
		});

		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.Disguise.TYPE, (payload, context) -> disguise(context.player(), payload.pos()));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.Action.TYPE, (payload, context) -> action(context.player(), payload.action()));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.Toggle.TYPE, (payload, context) -> toggle(context.player(), payload.feature(), payload.on()));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.MarkerEdit.TYPE, (payload, context) -> MarkerServer.edit(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.JunkSet.TYPE, (payload, context) -> JunkServer.set(context.player(), payload));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.PickupSet.TYPE,
			(payload, context) -> context.player().setAttached(nanotechbody.form.NanoAttachments.PICKUP, payload.filter()));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.SuitEnchant.TYPE, (payload, context) ->
			SuitEnchanting.toggle(context.player(), payload.enchantment(), payload.on()));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.GestureBits.TYPE,
			(payload, context) -> counters(context.player()).gestures = payload.bits() & (Gestures.ALL | Gestures.SIMPLE));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.SuitColorPick.TYPE, (payload, context) -> {
			int packed = nanotechbody.form.SuitColors.clean(payload.packed());
			// silver, gold and the rainbow have to be earned (their challenges: see Advance); not yet, the suit's own
			final String earnedBy = nanotechbody.form.SuitColors.earnedBy(nanotechbody.form.SuitColors.lights(packed));
			if (earnedBy != null && !Advance.done(context.player(), earnedBy)) {
				packed = nanotechbody.form.SuitColors.pack(nanotechbody.form.SuitColors.plates(packed), 0);
			}
			if (nanotechbody.form.SuitColors.stored(context.player()) != packed || context.player().getAttached(NanoAttachments.SUIT_COLORS) == null) {
				context.player().setAttached(NanoAttachments.SUIT_COLORS, packed);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.LookPick.TYPE, (payload, context) -> {
			final int packed = nanotechbody.form.Looks.clean(payload.packed());
			if (nanotechbody.form.Looks.of(context.player()) != packed || context.player().getAttached(NanoAttachments.LOOKS) == null) {
				context.player().setAttached(NanoAttachments.LOOKS, packed);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.LookMorePick.TYPE, (payload, context) -> {
			final int packed = nanotechbody.form.LooksMore.clean(payload.packed());
			if (nanotechbody.form.LooksMore.of(context.player()) != packed || context.player().getAttached(NanoAttachments.LOOKS_MORE) == null) {
				context.player().setAttached(NanoAttachments.LOOKS_MORE, packed);
			}
		});
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.Say.TYPE, (payload, context) -> say(context.player(), payload.text()));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.Mimic.TYPE, (payload, context) -> mimic(context.player(), payload.entityId()));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.Grapple.TYPE, (payload, context) -> grapple(context.player(), payload.point()));
		ServerPlayNetworking.registerGlobalReceiver(NanoPayloads.CopyMob.TYPE, (payload, context) -> copyMob(context.player(), payload.entityId()));
	}

	// ---------------------------------------------------------------- requests

	private static void disguise(final ServerPlayer player, final BlockPos pos) {
		final NanoState state = NanoAttachments.get(player);
		if (!state.feature(NanoFeatures.BLOCK) || player.isSpectator()) {
			return;
		}
		if (state.form() != NanoForm.BLOCK && !startsFrom(state, NanoForm.BLOCK) || onElytra(player, state)) {
			return; // boats win over block disguises, and up in the air on your own power you'd only fall as a block
		}
		if (!mayLeave(player, state, NanoForm.BLOCK)) {
			return;
		}
		if (player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > DISGUISE_RANGE + 1.0 || !player.level().isLoaded(pos)) {
			return;
		}
		final BlockState copied = player.level().getBlockState(pos);
		if (copied.isAir() || !copied.isCollisionShapeFullBlock(player.level(), pos)) {
			player.sendOverlayMessage(Txt.t("nano_server.nanites_can_only_copy_full", "Nanites can only copy full blocks"));
			return;
		}
		final boolean unnoticed = FormRules.watchingMobs(player, 24.0).isEmpty();
		if (!switchTo(player, state, state.asBlock(copied, unnoticed))) {
			return;
		}
		counters(player).suspicion = 0;
		if (unnoticed) {
			for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0), mob -> mob.getTarget() == player)) {
				mob.setTarget(null);
			}
		}
		player.sendOverlayMessage(Txt.t("nano_server.disguised", "Disguised: %s", copied.getBlock().getName()));
	}

	private static void action(final ServerPlayer player, final int action) {
		NanoState state = NanoAttachments.get(player);
		switch (action) {
			case 0:
				if (state.form() == NanoForm.BLOCK && player.onGround()) {
					double x = Mth.floor(player.getX()) + 0.5;
					double z = Mth.floor(player.getZ()) + 0.5;
					double y = Mth.floor(player.getY() + 0.01);
					AABB target = NanoForm.BLOCK.dimensions().makeBoundingBox(x, y, z).deflate(1.0E-4);
					if (player.level().noCollision(player, target)) {
						Put.at(player, x, y, z);
						setForm(player, state.withSnapped(true));
						player.sendOverlayMessage(Txt.t("nano_server.locked_to_the_grid", "Locked to the grid", new Object[0]));
					}
				}
				break;
			case 1:
				if (state.form() == NanoForm.BLOCK) {
					if (FormRules.roomToStand(player)) {
						setForm(player, state.withForm(NanoForm.HUMAN));
					} else {
						player.sendOverlayMessage(Txt.t("nano_server.no_room_to_change_back", "No room to change back here", new Object[0]));
					}
				}
				break;
			case 2:
				if (state.form() == NanoForm.HUMAN && state.feature(32L) && player.isShiftKeyDown() && (gapAhead(player) || GapRules.inWall(player) != null)) {
					setForm(player, state.withForm(NanoForm.SQUEEZE));
				}
				break;
			case 3:
			case 32:
			case 33:
				if (state.absorbed()) {
					if (state.form() != NanoForm.HUMAN && !FormRules.roomToStand(player)) {
						player.sendOverlayMessage(Txt.t("nano_server.no_room_to_change_back", "No room to change back here", new Object[0]));
						return;
					}

					int chilled = state.chilled() ? (int)Math.max(1L, state.chillEnds() - player.level().getGameTime()) : 0;
					setForm(player, state.withAbsorbed(false));
					ItemStack nanites = NanitesItem.takenOut(player, chilled);
					Component things = InsideServer.out(
						player,
						nanites,
						action == 32 ? InsideServer.Leftovers.DROP : (action == 33 ? InsideServer.Leftovers.KEEP : InsideServer.Leftovers.KEEP_UNASKED)
					);
					giveOrDrop(player, nanites);
					play(player, NanoSounds.EXPEL, 0.9F, 1.0F);
					MutableComponent said = chilled > 0
						? Txt.t(
							"nano_server.your_nanites_are_back_in_chilled",
							"Your nanites are back in your inventory, still chilled: they thaw fastest in your hand",
							new Object[0]
						)
						: Txt.t("nano_server.your_nanites_are_back_in", "Your nanites are back in your inventory", new Object[0]);
					if (things != null) {
						player.sendSystemMessage(Txt.t("nano_server.back_in_and", "%s, and %s", new Object[]{said.copy(), things}).withStyle(ChatFormatting.GRAY));
					}

					player.sendOverlayMessage(said);
				}
				break;
			case 4:
				NanoServer.Counters counters = counters(player);
				if (startsFrom(state, NanoForm.BALL)
					&& state.feature(128L)
					&& counters.sprintTicks <= 6
					&& !onElytra(player, state)
					&& !player.isPassenger()
					&& !player.getAbilities().flying
					&& !player.isInWater()
					&& !ledgeAhead(player)
					&& mayLeave(player, state, NanoForm.BALL)) {
					counters.ballTicks = 0;
					switchTo(player, state, state.withForm(NanoForm.BALL));
				}
				break;
			case 5:
				if (state.form() == NanoForm.BALL && counters(player).ballTicks >= 7) {
					if (FormRules.roomToStand(player)) {
						setForm(player, state.withForm(NanoForm.HUMAN));
					} else {
						player.sendOverlayMessage(Txt.t("nano_server.no_room_to_change_back", "No room to change back here", new Object[0]));
					}
				}
				break;
			case 6:
				if (!startsFrom(state, NanoForm.SWARM)
					|| !state.feature(256L)
					|| onElytra(player, state)
					|| player.isPassenger()
					|| player.isInWater() && player.getFluidHeight(FluidTags.WATER) > 0.35) {
					break;
				}

				if (!affords(player, 1.0F) || !mayLeave(player, state, NanoForm.SWARM)) {
					return;
				}

				if (!switchTo(player, state, state.withForm(NanoForm.SWARM))) {
					return;
				}

				spend(player, 1.0F);

				for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0), mobx -> mobx.getTarget() == player)) {
					mob.setTarget(null);
				}
				break;
			case 7:
				if (state.form() == NanoForm.SWARM) {
					if (FormRules.roomToStand(player)) {
						setForm(player, state.withForm(NanoForm.HUMAN));
					} else {
						player.sendOverlayMessage(Txt.t("nano_server.no_room_to_pull_back", "No room to pull back together here", new Object[0]));
					}
				}
				break;
			case 8:
				if (startsFrom(state, NanoForm.WALL)
					&& state.feature(512L)
					&& !onElytra(player, state)
					&& !player.isPassenger()
					&& !player.isInWater()
					&& !player.getAbilities().flying) {
					if (!affords(player, 1.0F) || !mayLeave(player, state, NanoForm.WALL)) {
						return;
					}

					if (raiseWall(player)) {
						if (switchTo(player, state, state.withForm(NanoForm.WALL))) {
							spend(player, 1.0F);
							stepIn(player);
						}
					} else {
						player.sendOverlayMessage(Txt.t("nano_server.no_room_for_a_wall", "No room for a wall here", new Object[0]));
					}
				}
				break;
			case 9:
				if (state.form() == NanoForm.WALL) {
					pullBack(player);
					setForm(player, state.withForm(NanoForm.HUMAN));
				}
				break;
			case 10:
				if (state.suited()) {
					setForm(player, state.withSuited(false));
					play(player, NanoSounds.SUIT_DOWN, 0.8F, 1.0F);
				} else if (state.feature(16384L) && !player.isSpectator()) {
					setForm(player, state.withSuited(true));
					play(player, NanoSounds.SUIT_UP, 0.9F, 1.0F);
				}
				break;
			case 11:
				NanoForm form = state.form();
				if (startsFrom(state, NanoForm.THRUST)
					&& state.feature(32768L)
					&& !player.isPassenger()
					&& !player.isSpectator()
					&& !player.getAbilities().flying
					&& !player.isInWater()
					&& !FormRules.hasRealGlider(player)) {
					if (!affords(player, 1.0F) || !mayLeave(player, state, NanoForm.THRUST)) {
						return;
					}

					if (player.isFallFlying()) {
						player.stopFallFlying();
					}

					NanoServer.Counters countersx = counters(player);
					countersx.thrustTicks = 0;
					countersx.thrustGround = 0;
					if (switchTo(player, state, state.withForm(NanoForm.THRUST))) {
						spend(player, 1.0F);
						if (form == NanoForm.WALL || form == NanoForm.PLATFORM || form == NanoForm.BRIDGE || form == NanoForm.SWARM && !player.level().noCollision(player, player.getBoundingBox().expandTowards(0.0, -0.6, 0.0)) || player.onGround()) {
							Vec3 motion = player.getDeltaMovement();
							player.setDeltaMovement(motion.x, Math.max(motion.y, nanotechbody.form.ThrustRules.OFF_THE_GROUND), motion.z);
							player.needsSync = true;
							player.syncVelocity = true; // (a player moves themselves: this is what tells their own game)
						}
					}
				}
				break;
			case 12:
				if (state.form() == NanoForm.THRUST) {
					setForm(player, state.withForm(NanoForm.HUMAN));
				}
				break;
			case 13:
				if (state.mimic().isPresent()) {
					setForm(player, state.withMimic(Optional.empty()));
					play(player, NanoSounds.UNMIMIC, 0.8F, 1.0F);
				}
				break;
			case 14:
				if (state.form() == NanoForm.GRAPPLE) {
					setForm(player, state.withForm(NanoForm.HUMAN));
				}
				break;
			case 15:
				if (state.form() == NanoForm.GRAPPLE) {
					setForm(player, arrive(player, state));
				}
				break;
			case 16:
				if (state.form() == NanoForm.MOB) {
					if (FormRules.roomToStand(player)) {
						setForm(player, state.withForm(NanoForm.HUMAN));
					} else {
						player.sendOverlayMessage(Txt.t("nano_server.no_room_to_change_back", "No room to change back here", new Object[0]));
					}
				}
				break;
			case 17:
				if (state.feature(4194304L)
					&& KineticRules.releasesFrom(state.form())
					&& player.isShiftKeyDown()
					&& NanoAttachments.charge(player) >= 2
					&& !intoLattice(player)
					&& blastReaches(player)) {
					blast(player);
				}
				break;
			case 18:
				DecoyPower.toggle(player);
				break;
			case 19:
				SizePower.toggle(player);
				break;
			case 20:
				if (startsFrom(state, NanoForm.BALL)
					&& state.feature(128L)
					&& !onElytra(player, state)
					&& !player.isPassenger()
					&& !player.getAbilities().flying
					&& !player.isInWater()
					&& mayLeave(player, state, NanoForm.BALL)) {
					counters(player).ballTicks = 0;
					switchTo(player, state, state.withForm(NanoForm.BALL));
				}
				break;
			case 21:
				if (startsFrom(state, NanoForm.GLIDER)
					&& state.feature(8L)
					&& !player.onGround()
					&& !player.isPassenger()
					&& !player.isInWater()
					&& !player.getAbilities().flying
					&& !player.hasEffect(MobEffects.LEVITATION)
					&& !onElytra(player, state)
					&& mayLeave(player, state, NanoForm.GLIDER)
					&& switchTo(player, state, state.withForm(NanoForm.GLIDER))) {
					player.startFallFlying();
				}
				break;
			case 22:
				if (state.feature(4194304L)
					&& KineticRules.releasesFrom(state.form())
					&& NanoAttachments.charge(player) >= 2
					&& !intoLattice(player)
					&& blastReaches(player)) {
					blast(player);
				}
				break;
			case 23:
				if (state.form() == NanoForm.BRIDGE) {
					leaveBridge(player, false);
					setForm(player, state.withForm(NanoForm.HUMAN));
				} else if (startsFrom(state, NanoForm.BRIDGE)
					&& state.feature(1024L)
					&& player.onGround()
					&& !player.isPassenger()
					&& mayLeave(player, state, NanoForm.BRIDGE)) {
					int raised = raiseBridge(player);
					if (raised > 0) {
						switchTo(player, state, state.withForm(NanoForm.BRIDGE));
					} else if (raised == 0) {
						player.sendOverlayMessage(Txt.t("nano_server.no_room_for_a_bridge", "No room for a bridge that way", new Object[0]));
					}
				}
				break;
			case 24:
				boolean free = state.form() == NanoForm.GLIDER
					? !player.isSpectator() && !player.isInWater() && !player.getAbilities().flying
					: ClimbRules.canHold(player);
				if (startsFrom(state, NanoForm.CLIMB) && state.feature(64L) && !player.isPassenger() && free) {
					ClimbRules.Wall wall = ClimbRules.wall(player);
					if (wall != null && ClimbRules.facing(player, wall) > 0.7 && ClimbRules.tallWall(player, wall)) {
						if (!mayLeave(player, state, NanoForm.CLIMB)) {
							return;
						}

						NanoServer.Counters countersx = counters(player);
						countersx.climbPush = 0;
						countersx.noWallTicks = 0;
						countersx.groundTicks = 0;
						switchTo(player, state, state.withForm(NanoForm.CLIMB));
					} else {
						player.sendOverlayMessage(Txt.t("nano_server.no_wall_to_grab_in", "No wall to grab in front of you", new Object[0]));
					}
				}
				break;
			case 25:
				SizePower.toggle(player, false);
				break;
			case 26:
				SizePower.toggle(player, true);
				break;
			case 27:
				if (state.form() == NanoForm.CLIMB) {
					setForm(player, state.withForm(NanoForm.HUMAN));
				}
				break;
			case 28:
				if (state.form() == NanoForm.BALL && state.feature(4194304L) && NanoAttachments.charge(player) >= 2) {
					LivingEntity nearest = null;
					double best = 9.0;

					for (LivingEntity target : player.level()
						.getEntitiesOfClass(
							LivingEntity.class, player.getBoundingBox().inflate(3.0), e -> e != player && e.isAlive() && !e.isSpectator() && KineticRules.bowlsAt(e)
						)) {
						double d = target.distanceToSqr(player);
						if (d < best) {
							best = d;
							nearest = target;
						}
					}

					if (nearest != null) {
						Vec3 at = nearest.getBoundingBox().getCenter().subtract(player.getEyePosition());
						blast(player, at.lengthSqr() > 1.0E-6 ? at.normalize() : player.getLookAngle());
					}
				}
				break;
			case 29:
				if (state.feature(8192L) && !player.isSpectator()) {
					spend(player, 8.0F);
					Advance.scanned(player);
					HomeServer.scanned(player);
					MarkerServer.sendTeam(player, 9);
				}
				break;
			case 30:
				SuitEnchanting.soak(player);
				break;
			case 31:
				InsideServer.takeIn(player);
				break;
			case 34:
				ElytraServer.boost(player);
				break;
			case 35:
				counters(player).bridgeRiding = false;
				break;
			case 36:
				if (RiptideRules.on(player)) {
					RiptideRules.leapt(player);
				}
				break;
			case 37:
			case 38:
			case 39:
			case 40:
			case 41:
			case 42:
			case 43:
			case 44:
			case 45:
			case 46:
			case 47:
			case 48:
			case 69:
				WaterServer.act(player, action);
				break;
			case 49:
				if (state.form() == NanoForm.THRUST) {
					ThrustRules.CRUISING.add(player.getUUID());
				}
				break;
			case 50:
				ThrustRules.CRUISING.remove(player.getUUID());
				break;
			case 51:
				if (state.form() == NanoForm.PLATFORM) {
					NanotechBody.event("[nanotech] {} picked the building platform again: it comes in", player.getName().getString());
					takeDown(player);
					setForm(player, state.withForm(NanoForm.HUMAN));
				} else if (startsFrom(state, NanoForm.PLATFORM)
					&& state.feature(2147483648L)
					&& !onElytra(player, state)
					&& !player.isPassenger()
					&& !player.getAbilities().flying) {
					if (!affords(player, 1.0F) || !mayLeave(player, state, NanoForm.PLATFORM)) {
						return;
					}

					NanoServer.Works before = WORKS.get(player.getUUID());
					if (raisePlatform(player)) {
						NanoServer.Works pad = WORKS.remove(player.getUUID());
						if (switchTo(player, state, state.withForm(NanoForm.PLATFORM))) {
							WORKS.put(player.getUUID(), pad);
							spend(player, 1.0F);
							NanotechBody.event(
								"[nanotech] {} raised a building platform at {}", player.getName().getString(), counters(player).platformMiddle.toShortString()
							);
						} else {
							WORKS.put(player.getUUID(), pad);
							takeDown(player);
						}
					} else {
						if (before != null && !WORKS.containsKey(player.getUUID())) {
							WORKS.put(player.getUUID(), before);
						}

						player.sendOverlayMessage(Txt.t("nano_server.no_room_for_a_platform", "No room for a platform here", new Object[0]));
					}
				}
				break;
			case 52:
				if (state.form() == NanoForm.PLATFORM) {
					NanotechBody.event("[nanotech] {} took the building platform in", player.getName().getString());
					takeDown(player);
					setForm(player, state.withForm(NanoForm.HUMAN));
				}
				break;
			case 53:
			case 54:
			case 55:
			case 56:
				if (state.form() == NanoForm.PLATFORM) {
					NanoServer.Works works = WORKS.get(player.getUUID());
					if (works != null) {
						movePlatform(player, works, counters(player), Direction.from2DDataValue(action - 53));
					}
				}
				break;
			case 57:
				if (state.absorbed()) {
					Advance.award(player, "up_and_away");
				}
				break;
			case 58:
				ListenServer.start(player);
				break;
			case 59:
				MarkerServer.sendTeam(player, 1);
				break;
			case 60:
				if (RiptideRules.mayRainSwim(player)) {
					RiptideRules.hold(player);
				}
				break;
			case 61:
				LatticeRideRules.board(player);
				break;
			case 62:
				LatticeRideRules.off(player);
				break;
			case 63:
				ShareServer.toggle(player);
				break;
			case 64:
				RiptideRules.letGo(player);
				break;
			case 65:
				YankServer.pull(player);
				break;
			case 66:
				YankServer.letGo(player);
				break;
			case 67:
				YankServer.hold(player);
				break;
			case 68:
				counters(player).grapplePulls = NanoAttachments.get(player).form() == NanoForm.GRAPPLE;
				break;
			case 70:
				StepBack.use(player);
		}
	}

	/** Body text: the whole body flows up into giant letters (or a picture) above you for a few seconds. */
	private static void say(final ServerPlayer player, final String raw) {
		final NanoState state = NanoAttachments.get(player);
		if (!state.feature(NanoFeatures.SAY) || player.isSpectator()) {
			return;
		}
		final String text = BodyText.clean(raw);
		if (text.isEmpty()) {
			player.sendOverlayMessage(Txt.t("nano_server.nothing_to_spell_out_letters", "Nothing to spell out (letters, numbers and a few marks only)"));
			return;
		}
		// (busy being something else, a boat or up in the air: that isn't standing on the ground either)
		if (state.form() != NanoForm.SAY && !startsFrom(state, NanoForm.SAY) || !player.onGround() || player.isPassenger() || player.isFallFlying() || player.isInWater() || player.getAbilities().flying) {
			player.sendOverlayMessage(Txt.t("nano_server.stand_on_the_ground_to", "Stand on the ground to do that"));
			return;
		}
		if (!mayLeave(player, state, NanoForm.SAY)) {
			return;
		}
		counters(player).sayTicks = 0;
		switchTo(player, state, state.asSay(text));
		// like chat, what people spell out shows in the server's log
		NanotechBody.event("{} spelled out: {}", player.getName().getString(), text);
	}

	/**
	 * Mimic: the cubes copy the skin of a player (or a mannequin) you're looking at, nearby and in plain view.
	 * Your name tag stays your own, so nobody is really fooled for long. Like chat, it shows in the server's log.
	 */
	private static void mimic(final ServerPlayer player, final int entityId) {
		final NanoState state = NanoAttachments.get(player);
		if (!state.feature(NanoFeatures.MIMIC) || player.isSpectator()) {
			return;
		}
		final net.minecraft.world.entity.Entity target = player.level().getEntity(entityId);
		if (!(target instanceof net.minecraft.world.entity.Avatar) || target == player || !target.isAlive() || target.isSpectator()
			|| player.getEyePosition().distanceTo(target.position()) > DISGUISE_RANGE + 2.0 || !player.hasLineOfSight(target)) {
			return;
		}
		final net.minecraft.world.item.component.ResolvableProfile profile = profileOf(target);
		if (profile == null) {
			return;
		}
		setForm(player, state.withMimic(java.util.Optional.of(profile)));
		play(player, NanoSounds.MIMIC, 0.8F, 1.0F);
		NanotechBody.event("{} copied the skin of {}", player.getName().getString(), target.getName().getString());
	}

	/**
	 * Mob copy: the body becomes a nanite copy of the mob you're looking at (nearby, in plain view, and no bigger
	 * than an iron golem), down to its color and name. Mobs of that kind take you for one of their own, except any
	 * that were after you and watched you change. Like chat, it shows in the server's log.
	 */
	public static void copyMob(final ServerPlayer player, final int entityId) {
		final NanoState state = NanoAttachments.get(player);
		if (!mayBecomeMob(player, state)) {
			return;
		}
		final net.minecraft.world.entity.Entity target = player.level().getEntity(entityId);
		if (target == null || !MobCopy.copyable(target) || player.getEyePosition().distanceTo(target.position()) > DISGUISE_RANGE + 2.0
			|| !player.hasLineOfSight(target)) {
			return;
		}
		becomeMob(player, state, MobCopy.of((Mob) target));
	}

	/**
	 * Can you turn into a mob copy right now (the power on, not riding or on an elytra)? As yourself, as another mob copy,
	 * and straight from most other forms (1.9.0, see FormSwitch), but not up in the air on your own power.
	 */
	private static boolean mayBecomeMob(final ServerPlayer player, final NanoState state) {
		return state.feature(NanoFeatures.MOB_COPY) && !player.isSpectator() && !player.isPassenger() && !onElytra(player, state)
			&& (state.form() == NanoForm.MOB || startsFrom(state, NanoForm.MOB));
	}

	/** Turns you into this mob copy, if there's room and energy for it. */
	private static void becomeMob(final ServerPlayer player, final NanoState state, final MobCopy copy) {
		if (state.form() == NanoForm.MOB && state.mob().isPresent() && state.mob().get().equals(copy)) {
			return; // already that
		}
		if (FormRules.roomFor(player, copy.dimensions()) == null) {
			player.sendOverlayMessage(Txt.t("nano_server.no_room_to_become_that", "No room to become that here"));
			return;
		}
		if (!affords(player, EnergyRules.MOB_START) || !mayLeave(player, state, NanoForm.MOB)) {
			return;
		}
		switchTo(player, state, state.asMob(copy));
		final NanoState now = NanoAttachments.get(player);
		if (now.form() != NanoForm.MOB || !now.mob().equals(java.util.Optional.of(copy))) {
			return; // no room for it after all
		}
		spend(player, EnergyRules.MOB_START);
		counters(player).ambient = 0;
		// the ones of that kind that were after you, and saw you change, know it's really you
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0), mob -> mob.getType() == copy.type()
			&& (mob.getTargetUnchecked() == player || mob.getBrain().isMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET,
				(net.minecraft.world.entity.LivingEntity) player))
			&& mob.hasLineOfSight(player))) {
			MobCopyRules.expose(player, mob);
		}
		player.sendOverlayMessage(Txt.t("nano_server.copied", "Copied: %s", copy.type().getDescription()));
		NanotechBody.event("{} copied a {}", player.getName().getString(), copy.type().getDescription().getString());
	}

	/**
	 * The grapple arm: an empty hand right-clicked at a far block. The world checks the spot for itself (in
	 * reach, in plain sight from where you are) before the arm goes. Firing again while it pulls grabs the new spot.
	 */
	private static void grapple(final ServerPlayer player, final Vec3 point) {
		NanoState state = NanoAttachments.get(player);
		NanoForm form = state.form();
		if (state.feature(131072L)
			&& !player.isSpectator()
			&& !player.isPassenger()
			&& !player.getAbilities().flying
			&& (form == NanoForm.GRAPPLE || startsFrom(state, NanoForm.GRAPPLE))) {
			Vec3 eye = player.getEyePosition();
			Vec3 toward = point.subtract(eye);
			double length = toward.length();
			if (!(length < 1.0) && !(length > GrappleRules.range() + 2.0)) {
				BlockHitResult hit = null;
				// (1.34.0) flying past it fast, you see it from a little further on than the world thinks you are
				final double near = 1.5 + Math.min(2.5, player.getKnownMovement().length() * 1.5);

				for (int k = 0; k <= 4 && hit == null; k++) {
					Vec3 from = eye.subtract(player.getKnownMovement().scale(k));
					Vec3 way = point.subtract(from);
					BlockHitResult seen = player.level()
						.clip(
							new ClipContext(
								from,
								from.add(way.scale((way.length() + 1.5) / Math.max(0.1, way.length()))),
								net.minecraft.world.level.ClipContext.Block.COLLIDER,
								Fluid.NONE,
								CollisionContext.empty()
							)
						);
					if (seen.getType() == Type.BLOCK && seen.getLocation().distanceTo(point) <= near) {
						hit = seen;
					}
				}

				if (hit != null) {
					if (affords(player, 1.0F) && mayLeave(player, state, NanoForm.GRAPPLE)) {
						if (player.isFallFlying()) {
							player.stopFallFlying();
						}

						counters(player).grappleTicks = 0;
						counters(player).grappleHauls = true;
						counters(player).grapplePulls = false;
						if (switchTo(
							player, state, state.asGrapple(new GrappleHold(hit.getLocation(), hit.getBlockPos(), hit.getDirection(), player.level().getGameTime()))
						)) {
							spend(player, 1.0F);
							counters(player).grapplePaid = player.level().getGameTime();
							play(player, NanoSounds.GRAPPLE_SHOOT, 0.8F, 0.95F + player.getRandom().nextFloat() * 0.1F);
						}
					}
				}
			}
		}
	}

	/** (1.32.0) A double-click pulling a mob, whose first click went for the block behind it: that one's paid back. */
	static void grappleRefund(final ServerPlayer player) {
		final Counters counters = counters(player);
		if (player.level().getGameTime() - counters.grapplePaid <= GrappleRules.DOUBLE + 4 && EnergyRules.fair(player)) {
			NanoAttachments.setEnergy(player, Math.min(EnergyRules.MAX, NanoAttachments.energy(player) + EnergyRules.GRAPPLE));
		}
		counters.grapplePaid = Long.MIN_VALUE / 2;
	}

	/**
	 * (1.32.0) One click at a mob, held (see YankServer): you're put on its strand as the grapple arm, the arm already out
	 * ({@code ticks} ago). False if you can't leave the form you're in.
	 */
	static boolean holdMob(final ServerPlayer player, final GrappleHold hold, final int ticks) {
		final NanoState state = NanoAttachments.get(player);
		if (!mayLeave(player, state, NanoForm.GRAPPLE)) {
			return false;
		}
		if (player.isFallFlying()) {
			player.stopFallFlying();
		}
		counters(player).grappleTicks = ticks;
		counters(player).grappleHauls = true;
		counters(player).grapplePulls = false;
		return switchTo(player, state, state.asGrapple(hold));
	}

	/** Reeled in all the way up against a wall: the wall climber takes hold (if it's on); anywhere else you're just you again. */
	private static NanoState arrive(final ServerPlayer player, final NanoState state) {
		final GrappleHold hold = state.grapple().orElse(null);
		if (hold != null && state.feature(NanoFeatures.CLIMB) && ClimbRules.canHold(player)
			&& (GrappleRules.wall(player.level(), hold) && ClimbRules.wall(player) != null
				|| hold.face() == net.minecraft.core.Direction.DOWN && !Double.isNaN(ClimbRules.roof(player)))) {
			final Counters counters = counters(player);
			counters.noWallTicks = 0;
			counters.groundTicks = 0;
			return state.withForm(NanoForm.CLIMB);
		}
		return state.withForm(NanoForm.HUMAN);
	}

	/** What someone looks like right now (a player copying someone else's skin is copied as they look). */
	private static net.minecraft.world.item.component.@org.jspecify.annotations.Nullable ResolvableProfile profileOf(final net.minecraft.world.entity.Entity target) {
		if (target instanceof net.minecraft.world.entity.player.Player other) {
			final NanoState theirs = NanoAttachments.get(other);
			return theirs.mimic().orElseGet(() -> net.minecraft.world.item.component.ResolvableProfile.createResolved(other.getGameProfile()));
		}
		if (target instanceof net.minecraft.world.entity.decoration.Mannequin mannequin) {
			return mannequin.getProfile();
		}
		return null;
	}

	/**
	 * Says why a power didn't go, over the hotbar (1.9.0: some used to do nothing and say nothing, which looks broken). The
	 * same reason at most every 2 seconds, so a held key or a repeated click doesn't flood the screen.
	 */
	public static void whyNot(final ServerPlayer player, final String key, final String english, final Object... args) {
		final Counters counters = counters(player);
		if (key.equals(counters.whyNotKey) && player.tickCount - counters.whyNotAt < 40 && player.tickCount >= counters.whyNotAt) {
			return;
		}
		counters.whyNotKey = key;
		counters.whyNotAt = player.tickCount;
		player.sendOverlayMessage(Txt.t(key, english, args));
	}

	private static boolean intoLattice(final ServerPlayer player) {
		float power = KineticRules.power(NanoAttachments.charge(player));
		if (!LatticeLines.punched(player, power)) {
			return false;
		}

		ChillServer.warm(player, "a kinetic charge let go");
		NanoAttachments.setCharge(player, 0);
		Advance.award(player, "caught_lightning");
		return true;
	}

	/**
	 * Is there anything for a kinetic blast to hit, in front of you and within its reach (a creature, or something an
	 * arrow would hit: see blast)? With nothing there it doesn't go off, and keeps its charge, and says so.
	 */
	private static boolean blastReaches(final ServerPlayer player) {
		final float power = KineticRules.power(NanoAttachments.charge(player));
		final nanotechbody.form.SuitEnchants.Part part = nanotechbody.form.SuitEnchants.Part.BLAST;
		final int piercing = nanotechbody.form.SuitEnchants.level(player, part, net.minecraft.world.item.enchantment.Enchantments.PIERCING);
		final int multishot = nanotechbody.form.SuitEnchants.level(player, part, net.minecraft.world.item.enchantment.Enchantments.MULTISHOT);
		final double range = KineticRules.range(power) * (1.0 + 0.15 * piercing);
		final double cosHalf = Math.cos(Math.toRadians(multishot > 0 ? KineticRules.MULTISHOT_HALF_ANGLE : KineticRules.HALF_ANGLE));
		final Vec3 eye = player.getEyePosition();
		final Vec3 look = player.getLookAngle();
		for (net.minecraft.world.entity.Entity thing : player.level().getEntities(player, player.getBoundingBox().inflate(range),
			e -> e != player && e.isAlive() && !e.isSpectator() && (nanotechbody.form.ShotHits.hittable(e)
				|| e instanceof net.minecraft.world.entity.LivingEntity && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)))) {
			final Vec3 to = thing.getBoundingBox().getCenter().subtract(eye);
			final double distance = to.length();
			if (distance <= range && (distance <= 1.5 || to.normalize().dot(look) >= cosHalf)) {
				return true;
			}
		}
		whyNot(player, "why_not.blast_nothing", "Nothing close enough to blast: about %s blocks, in front of you", Math.round(range));
		return false;
	}

	// ---------------------------------------------------------------- form to form (1.9.0, see FormSwitch)

	/** Can a power's start take you into that form from the one you're in? As yourself always, and straight from most forms. */
	private static boolean startsFrom(final NanoState state, final NanoForm to) {
		return state.form() == NanoForm.HUMAN || FormSwitch.byKey(state.form(), to);
	}

	/** Flying on a real elytra (the nanite glider is a form, and you can switch out of it). */
	private static boolean onElytra(final ServerPlayer player, final NanoState state) {
		return player.isFallFlying() && state.form() != NanoForm.GLIDER;
	}

	/**
	 * The world's own check before leaving one form for another: out of something smaller (the swarm, the ball, a block,
	 * a mob copy, a squeeze) into a shape your own size needs room to stand, and a bridge you left that's still up under
	 * someone has to come in before you raise another bridge, a wall or a building platform. It says why not.
	 */
	private static boolean mayLeave(final ServerPlayer player, final NanoState state, final NanoForm next) {
		if (state.form() != NanoForm.HUMAN && state.form() != next && next.dimensions() == null && next != NanoForm.MOB
			&& !FormRules.roomToStand(player)) {
			player.sendOverlayMessage(Txt.t("nano_server.no_room_to_change_back", "No room to change back here"));
			return false;
		}
		if ((next == NanoForm.BRIDGE || next == NanoForm.WALL || next == NanoForm.PLATFORM) && counters(player).bridgeLeft) {
			player.sendOverlayMessage(Txt.t("nano_server.bridge_still_up", "Your bridge is still up under someone: it comes in once they're off"));
			return false;
		}
		return true;
	}

	/**
	 * Changes into the new state straight from the form you're in. The old form lets go first (a shield wall comes down
	 * and you pull back out of it, a bridge comes in or stays up under whoever's on it, a glide ends); if the new shape
	 * doesn't fit after all, you're your own self again rather than stuck half out of the old one. True if it changed.
	 */
	private static boolean switchTo(final ServerPlayer player, final NanoState state, final NanoState next) {
		final NanoForm from = state.form();
		if (from != next.form()) {
			switch (from) {
				case WALL -> pullBack(player);
				case BRIDGE -> leaveBridge(player, true);
				case PLATFORM -> takeDown(player);
				case GLIDER -> {
					if (player.isFallFlying()) {
						player.stopFallFlying();
					}
				}
				default -> {
				}
			}
		}
		setForm(player, next);
		final NanoState now = NanoAttachments.get(player);
		if (now.form() == next.form()) {
			return true;
		}
		if (from == NanoForm.WALL || from == NanoForm.BRIDGE || from == NanoForm.GLIDER) {
			setForm(player, now.withForm(NanoForm.HUMAN));
		}
		return false;
	}

	/**
	 * Out of the bridge: it comes back in, unless someone's on it. Then it stays up under them until they're off (see the
	 * tick). Going into another form, you count too: you won't drop into the river as a cow. Pulling it in on purpose
	 * (its key), only the others count.
	 */
	private static void leaveBridge(final ServerPlayer player, final boolean youCount) {
		final Works works = WORKS.get(player.getUUID());
		final Counters counters = counters(player);
		counters.bridgeRiding = false;
		if (works != null && works.dimension() == player.level().dimension()
			&& (youCount && onBridge(player, works) || othersOnBridge(player, works))) {
			counters.bridgeLeft = true;
			counters.bridgeBusy = player.tickCount;
		} else {
			takeDown(player);
		}
	}

	private static void toggle(final ServerPlayer player, final long asked, final boolean on) {
		long feature = asked & 17592186044415L;
		if (feature != 0L) {
			NanoState state = NanoAttachments.get(player);
			long features = on ? state.features() | feature : state.features() & ~feature;
			setForm(player, state.withFeatures(features));
		}
	}

	// ---------------------------------------------------------------- energy (see EnergyRules)

	/**
	 * Riptide in the rain (1.9.0): the shield wall is a curtain of falling rain. What comes up against it is put out (and
	 * what water hurts is hurt a little, sparing what the mace smash spares), and fireballs coming at it fizzle out in it.
	 */
	private static void rainCurtain(final ServerPlayer player, final Works works) {
		if (!(player.level() instanceof ServerLevel level) || works.blocks().isEmpty()) {
			return;
		}
		net.minecraft.world.phys.AABB box = null;
		for (BlockPos pos : works.blocks()) {
			final net.minecraft.world.phys.AABB one = new net.minecraft.world.phys.AABB(pos);
			box = box == null ? one : box.minmax(one);
		}
		final net.minecraft.world.phys.AABB near = box.inflate(1.2);
		for (net.minecraft.world.entity.LivingEntity hit : player.tickCount % 10 != 0 ? List.<net.minecraft.world.entity.LivingEntity>of() : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, near,
			e -> e != player && e.isAlive() && !e.isSpectator())) {
			hit.clearFire();
			if (hit.isSensitiveToWater() && MaceSmash.hits(player, hit)) {
				hit.hurtServer(level, level.damageSources().drown(), 1.0F);
			}
		}
		for (net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile ball : level.getEntitiesOfClass(
			net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile.class, near.inflate(1.0), e -> e.getOwner() != player
				&& (e instanceof net.minecraft.world.entity.projectile.hurtingprojectile.Fireball || e instanceof net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball))) {
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, ball.getX(), ball.getY(), ball.getZ(), 8, 0.2, 0.2, 0.2, 0.02);
			level.playSound(null, ball.getX(), ball.getY(), ball.getZ(), net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6F, 1.4F);
			ball.discard();
		}
	}

	/**
	 * Pays for a power where powers cost energy: true when paid (or when nothing costs anything here), false (and the
	 * player is told what it takes) when there isn't enough.
	 */
	/**
	 * The nanites' own shots (the swarm shot, throwing lifted blocks): with Infinity on the blast (the suit's, or lent by
	 * a bow inside), free, though there has to be that much in the bar; otherwise spent like anything else.
	 */
	public static boolean spendShot(final ServerPlayer player, final float cost) {
		if (nanotechbody.form.SuitEnchants.level(player, nanotechbody.form.SuitEnchants.Part.BLAST,
			net.minecraft.world.item.enchantment.Enchantments.INFINITY) > 0) {
			if (!EnergyRules.fair(player) || NanoAttachments.energy(player) >= cost - 1.0E-3F) {
				return true;
			}
			tooLow(player, cost, NanoAttachments.energy(player));
			return false;
		}
		return spend(player, cost);
	}

	public static boolean spend(final ServerPlayer player, final float cost) {
		if (cost <= 0.0F || !EnergyRules.fair(player)) {
			return true;
		}
		final float energy = NanoAttachments.energy(player);
		if (energy < cost - 1.0E-3F) {
			tooLow(player, cost, energy);
			return false;
		}
		NanoAttachments.setEnergy(player, energy - cost);
		counters(player).lastSpend = player.tickCount;
		return true;
	}

	/**
	 * Takes a little energy without a word (an arrow slipping through you, say): false when there isn't enough (the
	 * caller then doesn't do it).
	 */
	public static boolean drain(final ServerPlayer player, final float amount) {
		if (!EnergyRules.fair(player)) {
			return true;
		}
		final float energy = NanoAttachments.energy(player);
		if (energy < amount - 1.0E-4F) {
			return false;
		}
		NanoAttachments.setEnergy(player, energy - amount);
		counters(player).lastSpend = player.tickCount;
		return true;
	}

	/** Is there enough for this (paying comes after, once it's sure to happen)? The player is told when there isn't. */
	static boolean affords(final ServerPlayer player, final float cost) {
		if (EnergyRules.affords(player, cost)) {
			return true;
		}
		tooLow(player, cost, NanoAttachments.energy(player));
		return false;
	}

	private static void tooLow(final ServerPlayer player, final float cost, final float energy) {
		player.sendOverlayMessage(Txt.t("energy.not_enough", "Not enough energy (needs %s, you have %s)", Mth.ceil(cost), Mth.floor(energy)));
		notify(player, NanoSounds.ENERGY_LOW, 0.6F, 1.0F);
	}

	/** A sound only this player hears. */
	public static void notify(final ServerPlayer player, final SoundEvent sound, final float volume, final float pitch) {
		player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
			net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.PLAYERS,
			player.getX(), player.getEyeY(), player.getZ(), volume, pitch, player.getRandom().nextLong()));
	}

	/**
	 * (1.33.8) How much of a fall (or a crash into a wall) is left once a Resistance potion and what's enchanted on your armor (worn,
	 * or the suit's) have taken their part: they count first, and your nanites only pay for the rest.
	 */
	private static float past(final ServerPlayer player, final net.minecraft.world.damagesource.DamageSource source) {
		final MobEffectInstance holds = player.getEffect(MobEffects.RESISTANCE);
		final float left = holds == null ? 1.0F : Math.max(0.0F, 1.0F - 0.2F * (holds.getAmplifier() + 1));
		final float guards = net.minecraft.world.item.enchantment.EnchantmentHelper.getDamageProtection((ServerLevel) player.level(), player, source);
		return guards <= 0.0F ? left : net.minecraft.world.damagesource.CombatRules.getDamageAfterMagicAbsorb(left, guards);
	}

	/**
	 * Where powers cost energy, a fall's landing softened by the nanites (the cushion, a ball's bounce, a superhero
	 * landing, or the cushion in a crash into a wall) is paid for: 2 energy for each point of damage it soaks up
	 * (4 a heart). What there isn't enough energy for still hurts. Where powers are free, nothing changes here (the
	 * cushion and the ball take falls for free, see applyPowers).
	 */
	public static float soften(final ServerPlayer player, final float damage, final boolean crash) {
		if (damage <= 0.0F) {
			return damage;
		}
		final NanoState state = NanoAttachments.get(player);
		if (!EnergyRules.fair(player)) {
			// free here: the cushion takes it all (falls: see applyPowers); chilled nanites only take part of a crash
			return crash && state.chilled() && state.feature(NanoFeatures.CUSHION) ? damage * (1.0F - ChillRules.CUSHION_SHARE) : damage;
		}
		final Counters counters = counters(player);
		final boolean soft = crash ? state.feature(NanoFeatures.CUSHION) : counters.softLanding == player.tickCount;
		counters.softLanding = -1000;
		if (!soft || player.isInvulnerableTo((ServerLevel) player.level(), crash ? player.damageSources().flyIntoWall() : player.damageSources().fall())) { // (1.33.8) (where falls harm nobody, by the world's rule, there's nothing to pay for)
			return damage;
		}
		final float energy = NanoAttachments.energy(player);
		// chilled nanites are stiff: they only soften part of it
		final float wanted = state.chilled() ? damage * ChillRules.CUSHION_SHARE : damage;
		// whole points for a fall (the game counts falls in whole points), any amount for a crash
		// (1.14.0: the Toughness upgrade makes each point cheaper)
		final float perDamage = EnergyRules.perDamage(player) * past(player, crash ? player.damageSources().flyIntoWall() : player.damageSources().fall());
		float soaked = Math.min(wanted, energy / perDamage);
		if (!crash) {
			soaked = (float) Math.floor(soaked);
		}
		if (soaked > 0.0F) {
			NanoAttachments.setEnergy(player, energy - soaked * perDamage);
			counters.lastSpend = player.tickCount;
		}
		if (soaked < (crash ? wanted : (float) Math.floor(wanted)) - 1.0E-3F) {
			player.sendOverlayMessage((soaked > 0.0F ? Txt.t("energy.not_enough_to_soften", "Not enough energy to soften all of that") : Txt.t("energy.none_to_soften", "No energy left to soften that")));
		}
		NanotechBody.event("[nanotech] {} softened {} of {} damage with energy ({} left)", player.getName().getString(),
			String.format("%.1f", soaked), String.format("%.1f", damage), String.format("%.1f", NanoAttachments.energy(player)));
		return damage - soaked;
	}

	/** Is the player on something they could stand on or hold (not up in the air)? Energy only refills then. */
	private static boolean grounded(final ServerPlayer player, final NanoState state) {
		return player.onGround() || player.isInWater() || player.isPassenger() || player.onClimbable() || state.form() == NanoForm.CLIMB
			|| state.form() == NanoForm.BLOCK;
	}

	/**
	 * Every tick, where powers cost energy: the power you're in takes its share, the pool refills when nothing is
	 * running (a second after you last spent any, and only when you're not up in the air), and running out ends what
	 * you're in, safely. Returns the state to go on with.
	 */
	private static NanoState energy(final ServerPlayer player, NanoState state, final Counters counters) {
		if (!EnergyRules.fair(player)) {
			if (NanoAttachments.energy(player) < EnergyRules.MAX) {
				NanoAttachments.setEnergy(player, EnergyRules.MAX); // free here: always full (and full when costs come back)
			}
			counters.lowWarned = false;
			return state;
		}
		if (!state.absorbed()) {
			// No nanites in you: nothing fills or spends the pool (and it takes nothing from your food). It's kept just as
			// it was for when they're back, so taking them out and in again never fills it.
			return state;
		}
		// (1.27.0) beside Charged Lattice: a little energy every tick, even while a power runs (it costs no food)
		if (player.tickCount % 10 == 0) {
			counters.byCharged = nanotechbody.bloom.Storms.chargedNear(player);
		}
		if (counters.byCharged) {
			final float now = NanoAttachments.energy(player);
			final float most = EnergyRules.max(player);
			if (now < most) {
				NanoAttachments.setEnergy(player, Math.min(most, now + nanotechbody.bloom.Storms.FEED));
			}
		}
		float energy = NanoAttachments.energy(player);
		final int size = SizeRules.size(player);
		final Input input = player.getLastClientInput();
		float upkeep = state.absorbed() ? EnergyRules.upkeep(player, state, size, input.sprint() && input.forward(),
			nanotechbody.form.ThrustRules.cruising(player)) : 0.0F;
		// (1.30.0) flying together: with a teammate flying within 6 blocks, the thrusters and the swarm cost a quarter less
		if (player.tickCount % 10 == 0) {
			flockTick(player, counters);
		}
		if (counters.flocking && upkeep > 0.0F && (state.form() == NanoForm.THRUST || state.form() == NanoForm.SWARM)) {
			final float giant = size == SizeRules.GIANT ? EnergyRules.GIANT : 0.0F;
			upkeep = (upkeep - giant) * nanotechbody.form.ShareRules.FLOCK_SHARE + giant;
		}
		if (upkeep > 0.0F) {
			energy = Math.max(0.0F, energy - upkeep);
			counters.lastSpend = player.tickCount;
			NanoAttachments.setEnergy(player, energy);
			if (energy <= EnergyRules.LOW && !counters.lowWarned) {
				counters.lowWarned = true;
				player.sendOverlayMessage(Txt.t("energy.low", "Energy low"));
				notify(player, NanoSounds.ENERGY_LOW, 0.45F, 1.25F);
			}
			if (energy <= 0.0F) {
				state = outOfEnergy(player, state, size);
			}
			return state;
		}
		if (energy > EnergyRules.LOW + 10.0F) {
			counters.lowWarned = false;
		}
		final boolean grounded = grounded(player, state);
		// (gliding refills too, slower: the glider, or an elytra)
		final boolean gliding = !grounded && (state.form() == NanoForm.GLIDER || player.isFallFlying());
		final float most = EnergyRules.max(player);
		if (energy > most && !NanoAttachments.overcharged(player)) {
			NanoAttachments.setEnergy(player, most); // (a marker went out: it holds part of the pool)
			energy = most;
		}
		// (in lava, nothing refills: 1.13.0, so the lava shell comes up on what you had when you fell in)
		if (energy < most && !player.isInLava() && player.tickCount - counters.lastSpend >= EnergyRules.REFILL_DELAY && (grounded || gliding)) {
			final int food = player.getFoodData().getFoodLevel();
			// (1.14.0: faster with the Refill upgrade, and a little faster out in the sun)
			final float full = EnergyRules.refill(player, !grounded);
			final float rate = food <= 0 ? 0.0F : food <= EnergyRules.HUNGRY ? full * EnergyRules.HUNGRY_SHARE : full;
			if (rate > 0.0F) {
				final float added = Math.min(rate, most - energy);
				NanoAttachments.setEnergy(player, energy + added);
				player.causeFoodExhaustion(added * EnergyRules.EXHAUSTION);
			}
		}
		return state;
	}

	/**
	 * (1.30.0) Flying together, checked every half second: whether a teammate's flying near enough (ShareRules.flocking),
	 * a word the first time in a while, and "Birds of a Feather" after 10 seconds of it.
	 */
	private static void flockTick(final ServerPlayer player, final Counters counters) {
		final boolean now = EnergyRules.fair(player) && nanotechbody.form.ShareRules.flocking(player, nanotechbody.form.ShareRules.others(player));
		if (now && !counters.flocking && player.tickCount - counters.flockSaid > 600) {
			counters.flockSaid = player.tickCount;
			player.sendOverlayMessage(Txt.t("share.flock", "Flying together: a quarter less energy while you stay close"));
		}
		counters.flocking = now;
		if (now) {
			counters.flockTicks += 10;
			flockedTicks += 10;
			if (counters.flockTicks >= 200) {
				Advance.award(player, "birds_of_a_feather");
			}
		}
	}

	/** (for tests) ticks anyone's flown together */
	public static int flockedTicks;

	/** (1.30.0, for tests) Is this player flying together right now (as last checked)? */
	public static boolean flocking(final ServerPlayer player) {
		return counters(player).flocking;
	}

	/** Out of energy: whatever was running ends, safely (in the air, thrusters and the swarm turn into the glider). */
	private static NanoState outOfEnergy(final ServerPlayer player, NanoState state, final int size) {
		final NanoForm form = state.form();
		boolean ended = false;
		if (size == SizeRules.GIANT) {
			SizePower.toggle(player, false); // back to your own size
			ended = true;
		}
		if (form == NanoForm.THRUST || form == NanoForm.SWARM) {
			// up in the air (nothing to stand on within 3 blocks below): the glider; just above the ground, you simply drop
			final boolean high = !player.onGround() && !player.isInWater()
				&& player.level().noCollision(player, player.getBoundingBox().expandTowards(0.0, -3.0, 0.0));
			if (high && state.feature(NanoFeatures.GLIDER) && !player.isPassenger()) {
				player.resetFallDistance();
				player.startFallFlying();
				state = state.withForm(NanoForm.GLIDER);
				ended = true;
			} else if (FormRules.roomToStand(player)) {
				state = state.withForm(NanoForm.HUMAN);
				ended = true;
			}
		} else if (form == NanoForm.WALL) {
			pullBack(player);
			state = state.withForm(NanoForm.HUMAN);
			ended = true;
		} else if (form == NanoForm.MOB && FormRules.roomToStand(player)) {
			state = state.withForm(NanoForm.HUMAN);
			ended = true;
		} else if (form == NanoForm.PLATFORM) {
			takeDown(player); // (you come down softly: see onLanding)
			state = state.withForm(NanoForm.HUMAN);
			ended = true;
		}
		if (ended) {
			player.sendOverlayMessage((form == NanoForm.THRUST && state.form() == NanoForm.GLIDER
				? Txt.t("energy.out_gliding", "Out of energy: the jets cut out, gliding") : Txt.t("energy.out", "Out of energy")));
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.ENERGY_OUT, SoundSource.PLAYERS, 0.8F, 1.0F);
			NanotechBody.event("[nanotech] {} ran out of energy: {} -> {}", player.getName().getString(), form, state.form());
		}
		return state;
	}

	// ---------------------------------------------------------------- every tick

	private static void tick(final MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			tickPlayer(player);
		}
		DecoyPower.tick(server);
		ShareServer.tick(server); // (1.30.0: sharing energy)
		SwarmShotServer.tick(server);
		ElytraServer.tick(server);
		SizePower.tick(server);
		DropGrab.forget();
		PlatformRiders.tick();

		for (ServerLevel level : server.getAllLevels()) {
			LatticeLines.tick(level);
	}
	}

	private static void tickPlayer(final ServerPlayer player) {
		ChillServer.tick(player);
		LatticeLines.under(player); // (first: what the chill stops, the rest of this sees stopped)
		nanotechbody.water.WaterServer.tick(player);
		if (player.tickCount % nanotechbody.item.NaniteChill.EVERY == 0) {
			nanotechbody.item.NaniteChill.tick(player); // chilled Nanites items thawing
		}
		NanoState state = NanoAttachments.get(player);
		final Counters counters = counters(player);
		final NanoForm form = state.form();
		counters.sprintTicks = player.isSprinting() ? 0 : Math.min(counters.sprintTicks + 1, 1000);

		if (state.suited() && (!state.feature(NanoFeatures.SUIT) || player.isSpectator())) {
			state = state.withSuited(false);
		}
		if (state.mimic().isPresent() && (!state.feature(NanoFeatures.MIMIC) || player.isSpectator())) {
			state = state.withMimic(java.util.Optional.empty());
		}
		if (!state.feature(NanoFeatures.MASTER) || player.isSpectator()) {
			if (form != NanoForm.HUMAN && (player.isSpectator() || FormRules.roomToStand(player))) {
				state = state.withForm(NanoForm.HUMAN);
			}
		} else {
			state = autoForms(player, state, counters);
		}

		if (state.form() != NanoForm.THRUST && state.form() != NanoForm.GLIDER) {
			nanotechbody.form.ThrustRules.CRUISING.remove(player.getUUID());
		}
		state = blend(player, state, counters);
		state = energy(player, state, counters);
		setForm(player, state);
		// (what actually happened: a change with no room for it didn't)
		applyPowers(player, NanoAttachments.get(player));
		YankServer.tick(player);
		nanotechbody.form.LatticeRideRules.tick(player);
		// a bridge, a wall or the building platform is the body: any change out of it (into a boat in the water, say) takes
		// it down. A bridge left for another form with someone on it (you too: see leaveBridge) stays up until they're off,
		// then comes in
		final NanoForm now = NanoAttachments.get(player).form();
		final Works left = WORKS.get(player.getUUID());
		if (now != NanoForm.BRIDGE && now != NanoForm.WALL && now != NanoForm.PLATFORM && left != null) {
			if (!counters.bridgeLeft || left.dimension() != player.level().dimension()) {
				takeDown(player);
			} else {
				if (onBridge(player, left) || othersOnBridge(player, left) && nearBridge(player, left, BRIDGE_WAITS)) {
					counters.bridgeBusy = player.tickCount;
				}
				if (player.tickCount - counters.bridgeBusy > BRIDGE_LINGER) {
					takeDown(player);
				}
			}
		}
		counters.lastX = player.getX();
		counters.lastZ = player.getZ();
	}

	/**
	 * The chameleon: crouched and perfectly still in your own shape for a moment, you blend in (see
	 * {@link ChameleonRules}). Moving, standing up, jumping, swinging, using an item or getting hurt ends it.
	 */
	/** No blending in for this long after right-clicking a block (ticks). */
	private static final int BLEND_AFTER_BUILD = 60;

	private static NanoState blend(final ServerPlayer player, final NanoState state, final Counters counters) {
		final Input input = player.getLastClientInput();
		final boolean calm = state.feature(NanoFeatures.CHAMELEON) && !player.isSpectator() && player.isAlive()
			&& !input.forward() && !input.backward() && !input.left() && !input.right() && !input.jump()
			&& !player.isSwinging() && !player.isUsingItem() && player.hurtTime == 0 && !player.isPassenger()
			// someone crouched while placing blocks is building, not hiding (no blending in and out between blocks)
			&& player.tickCount - counters.lastBuild > BLEND_AFTER_BUILD;
		// crouched and still on the ground, or still on a wall (there crouch would let go, so no crouch needed)
		final boolean still = calm && (state.form() == NanoForm.HUMAN && input.shift() && player.onGround()
				&& player.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4
			|| state.form() == NanoForm.CLIMB && player.getDeltaMovement().lengthSqr() < 1.0E-4);
		counters.blendStill = still ? Math.min(counters.blendStill + 1, 1000) : 0;
		final boolean blending = counters.blendStill >= ChameleonRules.STILL_TICKS;
		if (blending == state.blending()) {
			return state;
		}
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), blending ? NanoSounds.CHAMELEON_ON : NanoSounds.CHAMELEON_OFF,
			SoundSource.PLAYERS, blending ? 0.5F : 0.45F, 0.95F + player.getRandom().nextFloat() * 0.1F);
		return state.withBlending(blending);
	}

	/** (1.33.3) In water you can stand in, you're only a boat once you've walked through it this long (ticks), and not this soon after digging, placing or using something there. */
	private static final int WADE_FIRST = 10;
	/** Ankle-deep water, running out over the ground, carries no boat (blocks). */
	private static final double WADE_DEEP = 0.6;
	private static final int SHALLOW_WORK = 60;
	/** Standing about in the shallows this long as a boat, you get up again (ticks). */
	private static final int SHALLOW_REST = 20;

	/** Is the ground right under the water here: could you just stand in it? */
	private static boolean shallow(final ServerPlayer player) {
		final AABB box = player.getBoundingBox();
		return player.getFluidHeight(FluidTags.WATER) < 1.1
			&& !player.level().noCollision(player, new AABB(box.minX, box.minY - 0.75, box.minZ, box.maxX, box.minY, box.maxZ));
	}

	/** How high the water stands at your feet (blocks): 0.9 in still water, less where it runs out, 1 with more water above it. */
	private static double waterHigh(final ServerPlayer player) {
		net.minecraft.core.BlockPos at = player.blockPosition();
		if (!player.level().getFluidState(at).is(FluidTags.WATER)) {
			at = at.below();
		}
		final net.minecraft.world.level.material.FluidState water = player.level().getFluidState(at);
		return water.is(FluidTags.WATER) ? water.getHeight(player.level(), at) : 0.0;
	}

	/** Water that carries no boat, however high it stands: it's coming down from above (a waterfall, a water curtain), or it's a lift of bubbles. */
	private static boolean wildWater(final ServerPlayer player) {
		final AABB box = player.getBoundingBox();
		final int feet = net.minecraft.util.Mth.floor(box.minY + 0.01);
		for (final net.minecraft.core.BlockPos at : net.minecraft.core.BlockPos.betweenClosed(net.minecraft.util.Mth.floor(box.minX), feet - 1, net.minecraft.util.Mth.floor(box.minZ),
			net.minecraft.util.Mth.floor(box.maxX), feet + 1, net.minecraft.util.Mth.floor(box.maxZ))) {
			final net.minecraft.world.level.block.state.BlockState there = player.level().getBlockState(at);
			final net.minecraft.world.level.material.FluidState water = there.getFluidState();
			if (there.is(net.minecraft.world.level.block.Blocks.BUBBLE_COLUMN) || at.getY() >= feet && water.is(FluidTags.WATER)
				&& water.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.FALLING) && water.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FALLING)) {
				return true;
			}
		}
		return false;
	}

	private static boolean walking(final ServerPlayer player) {
		final Input input = player.getLastClientInput();
		return input.forward() != input.backward() || input.left() != input.right();
	}

	private static NanoState autoForms(final ServerPlayer player, NanoState state, NanoServer.Counters counters) {
		NanoForm form = state.form();
		// (1.33.3) the land round you is still loading (you've just come back, or gone through a portal): nothing to judge yet
		if (player.touchingUnloadedChunk()) {
			return state;
		}
		boolean floating = player.isInWater() && player.getFluidHeight(FluidTags.WATER) > 0.35 && !player.isPassenger();
		boolean shallows = player.isInWater() && !player.isPassenger() && shallow(player);
		boolean wild = floating && wildWater(player);
		boolean working = player.isSwinging() || player.isUsingItem() || player.tickCount - counters.lastBuild <= 2;
		if (shallows && working) {
			counters.shallowWork = player.tickCount;
		}

		counters.wading = shallows && floating && waterHigh(player) > WADE_DEEP && walking(player) ? counters.wading + 1 : 0;
		boolean diving = player.getLastClientInput().shift()
			|| player.isEyeInFluid(FluidTags.WATER)
			|| player.isSwimming()
			|| player.getDeltaMovement().y < -0.25;
		boolean waterJump = player.getLastClientInput().jump();
		boolean waterJumpPressed = waterJump && !counters.boatJump;
		if (waterJumpPressed) {
			counters.boatJumpAt = player.tickCount;
			counters.boatJumpUsed = false;
		}

		boolean waterJumpTapped = !waterJump && counters.boatJump && !counters.boatJumpUsed && player.tickCount - counters.boatJumpAt <= 5;
		counters.boatJump = waterJump;
		counters.boatDry = player.isInWater() ? 0 : Math.min(counters.boatDry + 1, 1000);
		if (counters.boatOff && (counters.boatDry > 10 || waterJumpTapped && player.isInWater())) {
			counters.boatOff = false;
		}

		if (state.feature(4L)
			&& floating
			&& !diving
			&& form != NanoForm.BOAT
			&& form != NanoForm.GLIDER
			&& form != NanoForm.MOB
			&& !counters.boatOff
			&& player.tickCount >= counters.boatRetry
			&& !wild
			&& (!shallows || counters.wading >= WADE_FIRST && player.tickCount - counters.shallowWork > SHALLOW_WORK)
			&& SizeRules.size(player) == 0) {
			counters.dryTicks = 0;
			counters.boatUnder = 0;
			return state.withForm(NanoForm.BOAT);
		}

		if (form == NanoForm.BOAT && waterJumpPressed && player.isInWater() && FormRules.roomToStand(player)) {
			counters.boatOff = true;
			counters.boatJumpUsed = true;
			return state.withForm(NanoForm.HUMAN);
		}

		if (form == NanoForm.BOAT && (wild || shallows && (working || waterHigh(player) <= WADE_DEEP || !walking(player) && ++counters.shallowRest > SHALLOW_REST)) && FormRules.roomToStand(player)) {
			return state.withForm(NanoForm.HUMAN);
		}

		if (!shallows || walking(player)) {
			counters.shallowRest = 0;
		}

		if (form == NanoForm.BOAT) {
			counters.boatUnder = player.tickCount > 100 && player.isEyeInFluid(FluidTags.WATER) ? Math.min(counters.boatUnder + 1, 1000) : 0;
		}

		if (form == NanoForm.BOAT && player.isInWater() && (player.getLastClientInput().shift() || counters.boatUnder > 30) && FormRules.roomToStand(player)) {
			counters.boatRetry = player.tickCount + 10;
			return state.withForm(NanoForm.HUMAN);
		}

		if (form == NanoForm.BOAT) {
			counters.dryTicks = player.isInWater() ? 0 : counters.dryTicks + 1;
			return (!state.feature(4L) || counters.dryTicks > 8) && FormRules.roomToStand(player) ? state.withForm(NanoForm.HUMAN) : state;
		}

		boolean nanoGliding = player.isFallFlying() && !FormRules.hasRealGlider(player);
		if (nanoGliding && form != NanoForm.GLIDER) {
			return state.withForm(NanoForm.GLIDER);
		}

		if (form == NanoForm.GLIDER && !nanoGliding) {
			if (player.onGround()) {
				flightLanding(player, state, counters);
			}

			counters.flightCount = 0;
			return state.withForm(NanoForm.HUMAN);
		} else {
			if (form == NanoForm.GLIDER) {
				counters.flightY[counters.flightCount++ % counters.flightY.length] = player.getY();
				ElytraServer.wear(player);
				if (player.getLastClientInput().forward()
					&& state.feature(64L)
					&& (counters.gestures & 128) != 0
					&& !player.isPassenger()
					&& !player.isInWater()
					&& FormRules.roomToStandUp(player)) {
					ClimbRules.Wall wall = ClimbRules.wall(player);
					if (wall != null && ClimbRules.facing(player, wall) > 0.7 && ClimbRules.tallWall(player, wall)) {
						player.stopFallFlying();
						player.setDeltaMovement(Vec3.ZERO);
						player.needsSync = true;
						counters.climbPush = 0;
						counters.noWallTicks = 0;
						counters.groundTicks = 0;
						counters.flightCount = 0;
						NanotechBody.event("[nanotech] {} glided into a wall and caught hold", player.getName().getString());
						return state.withForm(NanoForm.CLIMB);
					}
				}
			}

			Input input = player.getLastClientInput();
			if (input.jump() && !counters.jumpWasDown) {
				boolean jumpPressed = true;
			} else {
				boolean jumpPressed = false;
			}

			counters.jumpWasDown = input.jump();
			if (form == NanoForm.GRAPPLE) {
				counters.grappleTicks++;
				player.resetFallDistance();
				GrappleHold hold = state.grapple().orElse(null);
				Vec3 anchor = hold == null ? null : GrappleRules.anchor(player.level(), hold);
				if (hold != null
					&& anchor != null
					&& state.feature(131072L)
					&& !player.isPassenger()
					&& !player.getAbilities().flying
					&& player.level().isLoaded(BlockPos.containing(anchor))
					&& (hold.onMob() || !player.level().getBlockState(hold.block()).getCollisionShape(player.level(), hold.block()).isEmpty())
					&& !(player.getEyePosition().distanceTo(anchor) > GrappleRules.range() + 24.0)) {
					if (counters.grappleTicks == GrappleRules.shoot(player)) {
						player.level()
							.playSound(
								null, anchor.x, anchor.y, anchor.z, NanoSounds.GRAPPLE_LATCH, SoundSource.PLAYERS, 0.9F, 0.95F + player.getRandom().nextFloat() * 0.1F
							);
					}

					if (counters.grappleTicks > GrappleRules.shoot(player)) {
						counters.grappleHauls = counters.grappleHauls & (!input.shift() && GrappleRules.hauls(player, hold, anchor));
						counters.grapplePulls = counters.grapplePulls & !input.shift();
						if (counters.grappleHauls || (input.jump() || counters.grapplePulls) && !GrappleRules.arrived(player, hold)) {
							drain(player, 0.05F);
						}
					}

					return state;
				} else {
					return state.withForm(NanoForm.HUMAN);
				}
			} else if (form == NanoForm.THRUST) {
				counters.thrustTicks++;
				player.resetFallDistance();
				if (player.isUnderWater() && !player.isPassenger()) {
					if (player.level() instanceof ServerLevel sea) {
						sea.sendParticles(ParticleTypes.BUBBLE, player.getX(), player.getY() + 0.4, player.getZ(), 14, 0.3, 0.4, 0.3, 0.02);
					}

					player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.35F, 1.4F);
					counters.flightCount = 0;
					return state.withForm(NanoForm.HUMAN);
				} else {
					counters.thrustGround = player.onGround() && counters.thrustTicks > 5 && !input.jump() ? counters.thrustGround + 1 : 0;
					if (state.feature(32768L) && !player.isPassenger() && !player.getAbilities().flying && counters.thrustGround <= 1) {
						counters.flightY[counters.flightCount++ % counters.flightY.length] = player.getY();
						return state;
					}

					if (counters.thrustGround > 1) {
						flightLanding(player, state, counters);
					}

					counters.flightCount = 0;
					return state.withForm(NanoForm.HUMAN);
				}
			} else {
				if (form == NanoForm.SAY) {
					counters.sayTicks++;
					boolean moving = counters.sayTicks > 12
						&& (input.forward() || input.backward() || input.left() || input.right() || input.jump() || input.shift());
					return state.feature(4096L) && counters.sayTicks <= 100 && !moving && !player.isPassenger() && !player.getAbilities().flying
						? state
						: state.withForm(NanoForm.HUMAN);
				}

				if (form == NanoForm.MOB) {
					if (state.feature(524288L) && !state.mob().isEmpty()) {
						Mob standIn = MobCopyRules.standIn(player);
						if (standIn != null && player.isAlive() && !player.isShiftKeyDown() && player.getRandom().nextInt(1000) < counters.ambient++) {
							counters.ambient = -standIn.getAmbientSoundInterval();
							standIn.playAmbientSound();
						}

						return state;
					} else {
						return FormRules.roomToStand(player) ? state.withForm(NanoForm.HUMAN) : state;
					}
				} else if (form == NanoForm.CLIMB) {
					ClimbRules.Wall wall = ClimbRules.wall(player);
					counters.noWallTicks = wall == null && !ClimbRules.holds(player) ? counters.noWallTicks + 1 : 0;
					counters.groundTicks = player.onGround() && !input.forward() ? counters.groundTicks + 1 : 0;
					if (wall != null && input.forward() && !ClimbRules.wallAtChest(player, wall) && !ClimbRules.wallAbove(player, wall)) {
						counters.climbedOn = player.tickCount;
					}

					if (state.feature(64L)
						&& ClimbRules.canHold(player)
						&& !input.shift()
						&& (counters.noWallTicks <= 3 || ClimbRules.near(player))
						&& counters.groundTicks <= 8) {
						if (!input.forward() || ClimbRules.roofed(player) || player.level().noCollision(player, player.getBoundingBox().move(0.0, 0.25, 0.0))) {
							counters.climbStuck = 0;
						} else if (++counters.climbStuck == 10) {
							whyNot(player, "why_not.climb_no_room", "No room to climb up here");
						}

						return state;
					} else {
						counters.climbStuck = 0;
						return state.withForm(NanoForm.HUMAN);
					}
				} else {
					if (input.jump()) {
						counters.lastJump = player.tickCount;
					}

					boolean pushing = false;
					Vec3 push = ClimbRules.push(player, input);
					if (form == NanoForm.HUMAN && !input.shift()
						&& state.feature(64L)
						&& (counters.gestures & 128) != 0
						&& (
							player.tickCount - counters.lastJump <= 12 && !player.onGround() && push.lengthSqr() > 0.0
								|| player.tickCount - counters.climbedOn <= 40 && input.forward()
						)
						&& ClimbRules.canHold(player)) {
						ClimbRules.Wall wall = ClimbRules.wall(player, push.x, push.z, null);
						double at = wall == null ? 0.0 : push.x * wall.dx() + push.z * wall.dz();
						pushing = wall != null
							&& (at > 0.5 || at > 0.0 && ClimbRules.facing(player, wall) > 0.7)
							&& ClimbRules.tallWall(player, wall)
							&& ClimbRules.beyondFlow(player, wall)
							&& !ClimbRules.wayIn(player, wall);
					}
					// (1.34.0) a jump at a ceiling you're looking up at
					if (form == NanoForm.HUMAN && state.feature(64L) && (counters.gestures & 128) != 0 && ClimbRules.reachesUp(player, input)) {
						pushing = true;
						counters.climbPush = 2;
					}

					counters.climbPush = pushing ? counters.climbPush + 1 : 0;
					if (counters.climbPush >= 2) {
						counters.climbPush = 0;
						counters.noWallTicks = 0;
						counters.groundTicks = 0;
						return state.withForm(NanoForm.CLIMB);
					}

					if (form == NanoForm.BALL) {
						counters.ballTicks++;
						return (!state.feature(128L) || player.getAbilities().flying || player.isPassenger()) && FormRules.roomToStand(player)
							? state.withForm(NanoForm.HUMAN)
							: state;
					}

					if (form == NanoForm.WALL) {
						NanoServer.Works works = WORKS.get(player.getUUID());
						if (works != null
							&& state.feature(512L)
							&& works.dimension() == player.level().dimension()
							&& !(horizontal(player.position(), Vec3.atBottomCenterOf(counters.wallMiddle)) > 0.75)
							&& !(Math.abs(player.getY() - counters.wallMiddle.getY()) > 1.6) // (the ground under it gone: you fall, and the wall comes down)
							&& !player.isPassenger()) {
							if (input.forward() && !input.backward() && player.tickCount - counters.wallSlid >= 8) {
								slideWall(player, works, counters);
							}

							if (RiptideRules.on(player) && RiptideRules.inRainOverWall(player)) {
								rainCurtain(player, works);
							}

							return state;
						} else {
							takeDown(player);
							return state.withForm(NanoForm.HUMAN);
						}
					} else {
						if (counters.platformDrop > -1000
							&& (form != NanoForm.HUMAN && form != NanoForm.PLATFORM || player.isInWater() || player.tickCount - counters.platformDrop > 600)) {
							counters.platformDrop = -1000;
						}

						if (form == NanoForm.PLATFORM) {
							NanoServer.Works works = WORKS.get(player.getUUID());
							catchOnPlatform(player, works, counters);
							String off = works == null
								? "no pad"
								: (
									!state.feature(2147483648L)
										? "switched off"
										: (
											works.dimension() != player.level().dimension()
												? "another dimension"
												: (
													player.isPassenger()
														? "riding"
														: (
															player.getAbilities().flying
																? "flying"
																: (
																	horizontal(player.position(), Vec3.atBottomCenterOf(counters.platformMiddle)) > 2.2
																		? "off its side"
																		: (
																			player.getY() < counters.platformMiddle.getY() + 0.5
																				? "below it"
																				: (player.getY() > counters.platformMiddle.getY() + (player.tickCount - counters.platformRaised <= 24 ? 12.0 : 4.0) ? "far above it" : null)
																		)
																)
														)
												)
										)
								);
							if (off != null) {
								NanotechBody.event(
									"[nanotech] {}'s building platform came in: {} (at {}, its middle {})",
									player.getName().getString(),
									off,
									player.blockPosition().toShortString(),
									counters.platformMiddle.toShortString()
								);
								takeDown(player);
								return state.withForm(NanoForm.HUMAN);
							}

							counters.platformCrouch = input.shift() ? counters.platformCrouch + 1 : 0;
							counters.platformJump = input.jump() ? counters.platformJump + 1 : 0;
							if (player.tickCount - counters.platformMoved >= 20) {
								if (counters.platformJump >= 7) {
									movePlatform(player, works, counters, Direction.UP);
								} else if (counters.platformCrouch >= 7) {
									movePlatform(player, works, counters, Direction.DOWN);
								}
							}

							return state;
						} else if (form == NanoForm.BRIDGE) {
							NanoServer.Works works = WORKS.get(player.getUUID());
							if (works != null
								&& state.feature(1024L)
								&& works.dimension() == player.level().dimension()
								&& !player.isPassenger()
								&& !player.getAbilities().flying
								&& nearBridge(player, works, 8.0)) {
								if (counters.bridgeRiding) {
									if (input.jump()) {
										counters.bridgeRiding = false;
									} else {
										rollUp(player, works, counters);
									}
								}

								boolean atStart = player.position().distanceTo(works.anchor()) < 1.3 && player.onGround();
								boolean ownerOn = onBridge(player, works);
								boolean othersOn = othersOnBridge(player, works);
								if (othersOn) {
									counters.bridgeShared = true;
								}

								if (ownerOn || othersOn || atStart) {
									counters.bridgeBusy = player.tickCount;
								}

								if (player.tickCount - counters.bridgeBusy > (counters.bridgeShared ? 40 : 6)) {
									takeDown(player);
									return state.withForm(NanoForm.HUMAN);
								} else {
									return state;
								}
							} else {
								if (works != null && works.dimension() == player.level().dimension() && othersOnBridge(player, works) && nearBridge(player, works, BRIDGE_WAITS)) {
									counters.bridgeLeft = true; // (someone's still on it: it stays up under them, and you're yourself again)
									counters.bridgeRiding = false;
									counters.bridgeBusy = player.tickCount;
									return state.withForm(NanoForm.HUMAN);
								}
								takeDown(player);
								return state.withForm(NanoForm.HUMAN);
							}
						} else {
							boolean held = heldAtEdge(player, counters);
							if (form != NanoForm.HUMAN
								|| !state.feature(1024L)
								|| (counters.gestures & 64) == 0
								|| !player.onGround()
								|| !input.shift()
								|| !input.forward()
								|| input.backward()
								|| player.tickCount - counters.lastBuild <= 20
								|| !held
								|| !dropAhead(player)) {
								counters.bridgeTicks = 0;
							} else if (++counters.bridgeTicks >= (player.getXRot() > BRIDGE_PEEK ? BRIDGE_PEEK_AFTER : BRIDGE_AFTER) && counters.bridgeTicks < BRIDGE_ASKED) {
								counters.bridgeTicks = BRIDGE_ASKED;
								int raised = raiseBridge(player);
								if (raised > 0) {
									counters.bridgeTicks = 0;
									return state.withForm(NanoForm.BRIDGE);
								}

								if (raised == 0) {
									player.sendOverlayMessage(Txt.t("nano_server.no_room_for_a_bridge", "No room for a bridge that way", new Object[0]));
								}
							}

							if (form == NanoForm.SWARM) {
								player.resetFallDistance();
								return !state.feature(256L) && FormRules.roomToStand(player) ? state.withForm(NanoForm.HUMAN) : state;
							}

							if (form == NanoForm.CUSHION) {
								return state.withForm(NanoForm.HUMAN);
							}

							if (form != NanoForm.SQUEEZE || player.isShiftKeyDown() && state.feature(32L) || !FormRules.roomToStand(player) && !stepBack(player)) {
								if (form == NanoForm.BLOCK) {
									if (!state.feature(2L) && FormRules.roomToStand(player)) {
										return state.withForm(NanoForm.HUMAN);
									}

									double moved = Math.hypot(player.getX() - counters.lastX, player.getZ() - counters.lastZ);
									if (state.snapped() && moved > 0.05) {
										state = state.withSnapped(false);
									}

									if (state.hidden()) {
										boolean seen = moved > 0.03 && !FormRules.watchingMobs(player, 8.0).isEmpty();
										counters.suspicion = seen ? counters.suspicion + 2 : Math.max(0, counters.suspicion - 1);
										if (counters.suspicion > 30) {
											state = state.withHidden(false);
											player.sendOverlayMessage(Txt.t("nano_server.youve_been_spotted", "You've been spotted!", new Object[0]));
										}
									}
								}

								return state;
							} else {
								return state.withForm(NanoForm.HUMAN);
							}
						}
					}
				}
			}
		}
	}

	/**
	 * Called when a player lands; a big fall turns into a cube splash (and, with the cushion on, no damage), or, holding
	 * crouch, a superhero landing. True when it was a superhero landing (no fall damage then).
	 */
	public static boolean onLanding(final ServerPlayer player, final double fallDistance) {
		ChillServer.landed(player, fallDistance); // a big fall shakes the cold off
		final NanoState state = NanoAttachments.get(player);
		final boolean fair = EnergyRules.fair(player);
		final Counters counters = counters(player);
		if (player.tickCount - counters.platformDrop <= PLATFORM_DROP) {
			// the building platform came in under you: what's left of it catches you (free: you paid to be up there),
			// unless you're crouching for a superhero landing
			counters.platformDrop = -1000;
			if (!(state.feature(NanoFeatures.LANDING) && fallDistance > LandingRules.MIN_FALL && player.isShiftKeyDown())) {
				if (fallDistance > LandingRules.SOFT_FALL) {
					final NanoPayloads.SoftLanding soft = new NanoPayloads.SoftLanding(player.getId(), LandingRules.softPower(fallDistance));
					for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
						// (with the cushion on, your own game shows its own soft landing straight away)
						if ((watcher != player || !state.feature(NanoFeatures.CUSHION)) && ServerPlayNetworking.canSend(watcher, NanoPayloads.SoftLanding.TYPE)) {
							ServerPlayNetworking.send(watcher, soft);
						}
					}
					if (!state.feature(NanoFeatures.CUSHION) && ServerPlayNetworking.canSend(player, NanoPayloads.SoftLanding.TYPE)) {
						ServerPlayNetworking.send(player, soft);
					}
				}
				return true;
			}
		}
		// where powers cost energy, a landing the nanites soften is paid for (see soften); where they're free, it just doesn't hurt
		if (fair && state.absorbed() && (state.form() == NanoForm.BALL || state.feature(NanoFeatures.CUSHION))) {
			counters.softLanding = player.tickCount;
		}
		if (state.form() == NanoForm.BALL && fallDistance > 0.45 && !player.isShiftKeyDown()) {
			// everyone else hears the bounce (the ball's own player heard it on their side already)
			player.level().playSound(player, player.getX(), player.getY(), player.getZ(), NanoSounds.BOUNCE, SoundSource.PLAYERS,
				BallRules.landingVolume(fallDistance), 1.1F - BallRules.landingVolume(fallDistance) * 0.35F);
			return false;
		}
		// (Simple controls: a big enough fall lands that way by itself, no crouch held)
		final boolean simple = (counters.gestures & Gestures.SIMPLE) != 0 && fallDistance >= Gestures.SIMPLE_LANDING;
		if (state.feature(NanoFeatures.LANDING) && fallDistance > LandingRules.MIN_FALL && state.form() == NanoForm.HUMAN && (player.isShiftKeyDown() || simple)
			&& !player.isPassenger() && !player.isSpectator() && player.isAlive()) {
			slam(player, fallDistance);
			if (fair) {
				counters.softLanding = player.tickCount;
				return false;
			}
			return true;
		}
		if (state.feature(NanoFeatures.CUSHION) && fallDistance > LandingRules.SOFT_FALL && state.form() == NanoForm.HUMAN) {
			// a soft landing: no change of shape, just the body giving at the knees and a few cubes splashing out at the
			// feet (your own game sees its own landing straight away; this is for everyone watching)
			final NanoPayloads.SoftLanding soft = new NanoPayloads.SoftLanding(player.getId(), LandingRules.softPower(fallDistance));
			for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
				if (watcher != player && ServerPlayNetworking.canSend(watcher, NanoPayloads.SoftLanding.TYPE)) {
					ServerPlayNetworking.send(watcher, soft);
				}
			}
		}
		return false;
	}

	/**
	 * Coming down out of the sky on thrusters or the glider holding crouch: the superhero landing, as hard as the drop
	 * over the last few seconds (the way a fall's height sets it). Flying keeps no fall distance, so this is how a
	 * landing from flight is measured.
	 */
	private static void flightLanding(final ServerPlayer player, final NanoState state, final Counters counters) {
		final boolean simple = (counters.gestures & Gestures.SIMPLE) != 0;
		if (!state.feature(NanoFeatures.LANDING) || !player.getLastClientInput().shift() && !simple || counters.flightCount == 0 || player.isPassenger()) {
			return;
		}
		double top = player.getY();
		for (int k = 0; k < Math.min(counters.flightCount, counters.flightY.length); k++) {
			top = Math.max(top, counters.flightY[k]);
		}
		final double drop = top - player.getY();
		if (drop > LandingRules.MIN_FALL && (player.getLastClientInput().shift() || drop >= Gestures.SIMPLE_LANDING)) {
			slam(player, drop);
		}
	}

	/** Kinetic charge: a hit you took soaks into the nanites (blows, shots and blasts; not burning, drowning and such). */
	private static void chargeUp(final ServerPlayer player, final net.minecraft.world.damagesource.DamageSource source, final float damageTaken) {
		final NanoState state = NanoAttachments.get(player);
		// (every form you can be hit in soaks it up: a ball, a climber, a glider, a mob copy...)
		if (!state.feature(NanoFeatures.KINETIC) || !KineticRules.charges(source)) {
			return;
		}
		final int before = NanoAttachments.charge(player);
		if (before >= KineticRules.MAX) {
			return;
		}
		// Quick Charge (on the blast): each hit charges it more, half again as much for each level
		final int quick = nanotechbody.form.SuitEnchants.level(player, nanotechbody.form.SuitEnchants.Part.BLAST,
			net.minecraft.world.item.enchantment.Enchantments.QUICK_CHARGE);
		final int after = Math.min(KineticRules.MAX, before + Math.round(KineticRules.gain(damageTaken) * (1.0F + 0.5F * quick)));
		NanoAttachments.setCharge(player, after);
		if (after >= KineticRules.MAX) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.KINETIC_FULL, SoundSource.PLAYERS, 0.8F, 1.0F);
		} else {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.KINETIC_CHARGE, SoundSource.PLAYERS, 0.5F,
				0.85F + 0.3F * KineticRules.power(after));
		}
	}

	/**
	 * Kinetic charge let out: a blast in front of you, as far and as hard as the charge you stored. Everything in it is
	 * thrown away from you and up (monsters are hurt too; other players only where players can hurt each other); the
	 * charge is used up.
	 */
	private static void blast(final ServerPlayer player) {
		blast(player, player.getLookAngle());
	}

	/** The blast, aimed this way (where you look; for a bowling ball, at what you rolled into). */
	private static void blast(final ServerPlayer player, final Vec3 look) {
		final ServerLevel level = player.level();
		Steps.shot(player.getUUID());
		ChillServer.warm(player, "a kinetic blast"); // all that energy let out at once warms the nanites up
		final int charge = NanoAttachments.charge(player);
		Advance.blasted(player, charge);
		final float power = KineticRules.power(charge);
		// the blast's enchantments (see SuitEnchants): Piercing reaches farther, Multishot spreads wider, Power hits harder,
		// Punch throws farther, Flame sets things alight, Channeling calls lightning down in a thunderstorm
		final nanotechbody.form.SuitEnchants.Part part = nanotechbody.form.SuitEnchants.Part.BLAST;
		final int piercing = nanotechbody.form.SuitEnchants.level(player, part, net.minecraft.world.item.enchantment.Enchantments.PIERCING);
		final int multishot = nanotechbody.form.SuitEnchants.level(player, part, net.minecraft.world.item.enchantment.Enchantments.MULTISHOT);
		final int powerLevel = nanotechbody.form.SuitEnchants.level(player, part, net.minecraft.world.item.enchantment.Enchantments.POWER);
		final int punch = nanotechbody.form.SuitEnchants.level(player, part, net.minecraft.world.item.enchantment.Enchantments.PUNCH);
		final boolean flame = nanotechbody.form.SuitEnchants.level(player, part, net.minecraft.world.item.enchantment.Enchantments.FLAME) > 0;
		// (1.14.0: overcharged by lightning, Channeling needs no storm, and calls down all its bolts: see the end)
		final boolean overcharged = LightningRodServer.overcharged(player);
		final boolean channeling = nanotechbody.form.SuitEnchants.level(player, part, net.minecraft.world.item.enchantment.Enchantments.CHANNELING) > 0
			&& (level.isThundering() || overcharged);
		final double range = KineticRules.range(power) * (1.0 + 0.15 * piercing);
		final double halfAngle = multishot > 0 ? KineticRules.MULTISHOT_HALF_ANGLE : KineticRules.HALF_ANGLE;
		final Vec3 eye = player.getEyePosition();
		final Vec3 flat = new Vec3(look.x, 0.0, look.z).lengthSqr() > 1.0E-6 ? new Vec3(look.x, 0.0, look.z).normalize() : new Vec3(0.0, 0.0, 1.0);
		final double cosHalf = Math.cos(Math.toRadians(halfAngle));
		final net.minecraft.world.damagesource.DamageSource source = nanotechbody.NanoDamage.of(level, nanotechbody.NanoDamage.KINETIC_BLAST, player, player);
		int thrown = 0;
		int bolts = 0;
		// what an arrow would hit besides creatures, in front of you: an end crystal blows up, a shulker bullet breaks, a
		// fireball or a wind charge turns where you look (see ShotHits)
		for (net.minecraft.world.entity.Entity thing : level.getEntities(player, player.getBoundingBox().inflate(range),
			nanotechbody.form.ShotHits::hittable)) {
			final Vec3 to = thing.getBoundingBox().getCenter().subtract(eye);
			final double distance = to.length();
			if (distance <= range && (distance <= 1.5 || to.normalize().dot(look) >= cosHalf)) {
				nanotechbody.form.ShotHits.hit(level, thing, source);
			}
		}
		for (net.minecraft.world.entity.LivingEntity target : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
			player.getBoundingBox().inflate(range), e -> e != player && e.isAlive() && !e.isSpectator()
				&& !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && !nanotechbody.form.Friendly.spared(e, player))) {
			final Vec3 to = target.getBoundingBox().getCenter().subtract(eye);
			final double distance = to.length();
			if (distance > range) {
				continue;
			}
			// in front of you (anything right up against you counts too)
			if (distance > 1.5 && to.normalize().dot(look) < cosHalf) {
				continue;
			}
			if (target instanceof net.minecraft.world.entity.player.Player other && !player.canHarmPlayer(other)) {
				continue;
			}
			final double near = 1.0 - distance / range;
			// (Power: a quarter more for each level, and a quarter, the way it is on a bow)
			final float damage = KineticRules.damage(power, near) * (powerLevel > 0 ? 1.0F + 0.25F * (powerLevel + 1) : 1.0F);
			final boolean hurts = target instanceof net.minecraft.world.entity.monster.Enemy || target instanceof net.minecraft.world.entity.player.Player;
			if (hurts) {
				target.hurtServer(level, source, damage);
			}
			// thrown the way you punched, and up (Punch: farther, the way it pushes an arrow's target)
			target.knockback(KineticRules.push(power, near) + 0.6 * punch, -flat.x, -flat.z, source, damage);
			final Vec3 motion = target.getDeltaMovement();
			target.setDeltaMovement(motion.x, Math.max(motion.y, KineticRules.lift(power, near) + Math.max(0.0, look.y) * 0.5), motion.z);
			target.needsSync = true;
			if (flame && hurts && !target.fireImmune()) {
				target.igniteForSeconds(5.0F);
			}
			// Channeling, in a thunderstorm: lightning on what it hits out under the sky (not near enough for it to catch you too)
			if (channeling && bolts < KineticRules.MAX_BOLTS && target.position().subtract(player.position()).horizontalDistance() > KineticRules.BOLT_CLEAR
				&& level.canSeeSky(target.blockPosition())) {
				final net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(level,
					net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
				if (bolt != null) {
					bolt.snapTo(Vec3.atBottomCenterOf(target.blockPosition()));
					bolt.setCause(player);
					level.addFreshEntity(bolt);
					level.playSound(null, target.getX(), target.getY(), target.getZ(), net.minecraft.sounds.SoundEvents.TRIDENT_THUNDER, SoundSource.WEATHER, 5.0F, 1.0F);
					bolts++;
				}
			}
			thrown++;
		}
		// overcharged, with Channeling: the rest of its bolts come down too, on the ground across the blast (beyond the
		// clear space round you, out under the sky)
		if (channeling && overcharged) {
			final net.minecraft.util.RandomSource random = level.getRandom();
			for (int tries = 0; bolts < KineticRules.MAX_BOLTS && tries < KineticRules.MAX_BOLTS * 4; tries++) {
				final double yaw = Math.toRadians((random.nextDouble() * 2.0 - 1.0) * halfAngle);
				final double along = KineticRules.BOLT_CLEAR + random.nextDouble() * Math.max(1.0, range - KineticRules.BOLT_CLEAR);
				final Vec3 way = new Vec3(flat.x * Math.cos(yaw) - flat.z * Math.sin(yaw), 0.0, flat.x * Math.sin(yaw) + flat.z * Math.cos(yaw));
				final net.minecraft.core.BlockPos spot = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
					net.minecraft.core.BlockPos.containing(player.position().add(way.scale(along))));
				if (!level.canSeeSky(spot)) {
					continue;
				}
				final net.minecraft.world.entity.LightningBolt bolt = net.minecraft.world.entity.EntityTypes.LIGHTNING_BOLT.create(level,
					net.minecraft.world.entity.EntitySpawnReason.TRIGGERED);
				if (bolt != null) {
					bolt.snapTo(Vec3.atBottomCenterOf(spot));
					bolt.setCause(player);
					level.addFreshEntity(bolt);
					bolts++;
				}
			}
			level.playSound(null, player.getX(), player.getY(), player.getZ(), net.minecraft.sounds.SoundEvents.TRIDENT_THUNDER, SoundSource.WEATHER, 5.0F, 0.8F);
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.KINETIC_BLAST, SoundSource.PLAYERS, 0.8F + 0.6F * power, 1.1F - 0.25F * power);
		if (flame) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), net.minecraft.sounds.SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.7F, 1.1F);
		}
		NanoAttachments.setCharge(player, 0);
		// everyone with the mod sees the blast itself: the fist's nanites shot out the way you punched, flying back into
		// the hand after (see KineticLook); anyone without it gets the game's own rings of force and violet sparks
		final NanoPayloads.Blast blast = new NanoPayloads.Blast(player.getId(), power, (float) range, (float) halfAngle, flame);
		final Set<ServerPlayer> watchers = new HashSet<>(PlayerLookup.tracking(player));
		watchers.add(player);
		final net.minecraft.core.particles.DustParticleOptions violet = new net.minecraft.core.particles.DustParticleOptions(0x9B5CFF, 1.4F);
		for (ServerPlayer watcher : watchers) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.Blast.TYPE)) {
				ServerPlayNetworking.send(watcher, blast);
				continue;
			}
			final int rings = Math.max(2, (int) Math.round(range / 1.6));
			for (int k = 1; k <= rings; k++) {
				final Vec3 at = eye.add(look.scale(range * k / (rings + 0.5)));
				level.sendParticles(watcher, net.minecraft.core.particles.ParticleTypes.SONIC_BOOM, false, false, at.x, at.y - 0.2, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
			for (int k = 0; k < 24 + Math.round(36 * power); k++) {
				final double along = range * (0.15 + 0.85 * level.getRandom().nextDouble());
				final double spread = along * Math.tan(Math.toRadians(halfAngle)) * 0.7;
				final Vec3 at = eye.add(look.scale(along)).add((level.getRandom().nextDouble() - 0.5) * spread,
					(level.getRandom().nextDouble() - 0.5) * spread * 0.6, (level.getRandom().nextDouble() - 0.5) * spread);
				level.sendParticles(watcher, violet, false, false, at.x, at.y - 0.2, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}
		}
		NanotechBody.event("[nanotech] {} let out a kinetic blast: charge {} of {}, reach {} blocks, threw {}{}", player.getName().getString(), charge,
			KineticRules.MAX, String.format("%.1f", range), thrown, bolts > 0 ? ", " + bolts + " lightning" : "");
	}

	/**
	 * The superhero landing: everything near you is thrown back (monsters are hurt too; other players only where players
	 * can hurt each other), the ground's dust flies up in a ring, and everyone sees your legs burst out across the ground.
	 */
	private static void slam(final ServerPlayer player, final double fallDistance) {
		Advance.landed(player, fallDistance);
		final ServerLevel level = player.level();
		final float power = LandingRules.power(fallDistance);
		// with a mace inside: a real smash (see MaceSmash), its damage the mace's own, over an area that grows with the fall
		final ItemStack mace = MaceSmash.mace(player);
		final boolean smash = !mace.isEmpty();
		final double radius = smash ? MaceSmash.radius(fallDistance) : LandingRules.radius(power);
		final net.minecraft.world.damagesource.DamageSource source = nanotechbody.NanoDamage.of(level, nanotechbody.NanoDamage.LANDING_SLAM, player, player);
		// the landing's enchantments (see SuitEnchants): Density hits harder the farther you fell, Breach gets through armor
		// (the hits count as made with them, so the game works armor out its own way), Wind Burst bounces you back up
		final ItemStack landing = smash ? MaceSmash.weapon(player, mace) : nanotechbody.form.SuitEnchants.landing(player);
		final int density = nanotechbody.form.SuitEnchants.level(player, nanotechbody.form.SuitEnchants.Part.LANDING,
			net.minecraft.world.item.enchantment.Enchantments.DENSITY);
		int thrown = 0;
		nanotechbody.form.SuitEnchants.strike(player, landing);
		try {
			for (net.minecraft.world.entity.LivingEntity target : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
				player.getBoundingBox().inflate(radius, 2.5, radius), e -> smash ? MaceSmash.hits(player, e) : e != player && e.isAlive() && !e.isSpectator()
					&& !(e instanceof net.minecraft.world.entity.decoration.ArmorStand) && !nanotechbody.form.Friendly.spared(e, player))) {
				final double dx = target.getX() - player.getX();
				final double dz = target.getZ() - player.getZ();
				final double distance = Math.sqrt(dx * dx + dz * dz);
				if (distance > radius || target instanceof net.minecraft.world.entity.player.Player other && !player.canHarmPlayer(other)) {
					continue;
				}
				final double near = 1.0 - distance / radius;
				final float damage = smash ? MaceSmash.damage(mace, fallDistance, density, near)
					: LandingRules.damage(power, near) + LandingRules.density(density, fallDistance, near);
				if (smash || target instanceof net.minecraft.world.entity.monster.Enemy || target instanceof net.minecraft.world.entity.player.Player) {
					target.hurtServer(level, source, damage);
				}
				// thrown away from where you landed, and up off the ground
				target.knockback(LandingRules.push(power, near), player.getX() - target.getX(), player.getZ() - target.getZ(), source, damage);
				final Vec3 motion = target.getDeltaMovement();
				target.setDeltaMovement(motion.x, Math.max(motion.y, LandingRules.lift(power, near)), motion.z);
				target.needsSync = true;
				thrown++;
			}
		} finally {
			nanotechbody.form.SuitEnchants.strike(player, null);
		}
		if (landing != null && thrown > 0) {
			windBurst(player, landing); // (like a mace's, only when it hits something: no bouncing on forever on empty ground)
		}
		if (smash) {
			if (thrown > 0) {
				MaceSmash.wear(player, mace);
			}
			MaceSmash.crater(player, fallDistance);
			MaceSmash.sound(player, fallDistance);
		}
		// (the ground's dust and the ring of nanites racing out over it are drawn by players' games, see LandingLook)
		level.playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.LANDING_SLAM, SoundSource.PLAYERS,
			0.9F + 0.6F * power, 1.05F - 0.2F * power);
		final NanoPayloads.Slam slam = new NanoPayloads.Slam(player.getId(), power, (float) radius);
		final Set<ServerPlayer> watchers = new HashSet<>(PlayerLookup.tracking(player));
		watchers.add(player);
		for (ServerPlayer watcher : watchers) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.Slam.TYPE)) {
				ServerPlayNetworking.send(watcher, slam);
			}
		}
		NanotechBody.event("[nanotech] {} made a superhero landing{} after falling {} blocks: power {}, reach {} blocks, threw {}",
			player.getName().getString(), smash ? " (a mace smash)" : "", String.format("%.1f", fallDistance), String.format("%.2f", power),
			String.format("%.1f", radius), thrown);
	}

	/**
	 * Wind Burst on the landing: the burst of wind the game sets off under a mace that's just smashed down (its own,
	 * level for level, the way the enchantment says), throwing you back up into the air.
	 */
	private static void windBurst(final ServerPlayer player, final ItemStack landing) {
		for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>> entry
			: nanotechbody.form.SuitEnchants.of(landing).entrySet()) {
			if (!entry.getKey().is(net.minecraft.world.item.enchantment.Enchantments.WIND_BURST)) {
				continue;
			}
			for (net.minecraft.world.item.enchantment.TargetedConditionalEffect<net.minecraft.world.item.enchantment.effects.EnchantmentEntityEffect> effect
				: entry.getKey().value().getEffects(net.minecraft.world.item.enchantment.EnchantmentEffectComponents.POST_ATTACK)) {
				if (effect.affected() == net.minecraft.world.item.enchantment.EnchantmentTarget.ATTACKER) {
					effect.effect().apply(player.level(), entry.getIntValue(),
						new net.minecraft.world.item.enchantment.EnchantedItemInUse(landing, net.minecraft.world.entity.EquipmentSlot.MAINHAND, player),
						player, player.position());
				}
			}
			NanotechBody.event("[nanotech] {} bounced back up off a superhero landing (Wind Burst {})", player.getName().getString(), entry.getIntValue());
		}
	}

	/** Gliding into a wall: with the cushion on it doesn't hurt (see LivingEntityMixin); either way, everyone sees the splat. */
	public static void onWallCrash(final ServerPlayer player, final double speed, final Vec3 flight) {
		if (!NanoAttachments.get(player).absorbed()) {
			return;
		}
		final double length = Math.sqrt(flight.x * flight.x + flight.z * flight.z);
		final float dirX = length > 1.0E-4 ? (float) (flight.x / length) : 0.0F;
		final float dirZ = length > 1.0E-4 ? (float) (flight.z / length) : 0.0F;
		final NanoPayloads.Splat splat = new NanoPayloads.Splat(player.getId(), (float) speed, dirX, dirZ);
		final Set<ServerPlayer> watchers = new HashSet<>(PlayerLookup.tracking(player));
		watchers.add(player);
		for (ServerPlayer watcher : watchers) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.Splat.TYPE)) {
				ServerPlayNetworking.send(watcher, splat);
			}
		}
		final float loudness = (float) Mth.clamp(speed / 12.0, 0.3, 1.5);
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
			NanoSounds.SPLAT, SoundSource.PLAYERS, loudness, 1.15F - 0.25F * loudness);
	}

	// ---------------------------------------------------------------- the building platform (1.10.0)

	/**
	 * A block a second up or down; jump or crouch has to be held this long first (a quick crouch to place a block doesn't
	 * sink it, and jumping twice to take it in doesn't lift it).
	 */
	private static final int PLATFORM_STEP = 20;
	/** How long after the platform comes in its soft landing still waits for the ground (30 seconds). */
	private static final int PLATFORM_DROP = 600;
	private static final int PLATFORM_HOLD = 7;
	/** How long after it's raised in flight the platform still catches you when you're past it (ticks). */
	private static final int PLATFORM_CATCH = 12;
	private static final TagKey<Block> WALL_STANDS_IN = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("nanotechbody", "wall_stands_in"));

	/** Can a pad cell go here: empty (or grass, snow, water, what a block would replace), with nobody in it? */
	private static boolean padFits(final ServerLevel level, final ServerPlayer player, final BlockPos pos, final Set<BlockPos> own) {
		return padFits(level, player, pos, own, List.of());
	}

	/** (1.33.3) The same, but for those who come along. */
	private static boolean padFits(final ServerLevel level, final ServerPlayer player, final BlockPos pos, final Set<BlockPos> own, final List<Entity> along) {
		final BlockState there = level.getBlockState(pos);
		if (!(own.contains(pos) && there.is(NanoBlocks.NANITE)) && !there.isAir() && !there.canBeReplaced() && !wallFits(there) && !lowerHalf(level, pos, there)) {
			return false;
		}
		return level.getEntities(player, new net.minecraft.world.phys.AABB(pos).deflate(0.05, 0.0, 0.05), e -> !e.isSpectator() && e.isPickable() && !PlatformRiders.among(e, along)).isEmpty()
			&& level.mayInteract(player, pos);
	}

	/** (1.33.3) Just raised in flight, and you're past it or beside it (a fast dive, a slow connection): it takes you back on. */
	private static void catchOnPlatform(final ServerPlayer player, final @Nullable Works works, final Counters counters) {
		if (works == null || player.tickCount - counters.platformRaised > PLATFORM_CATCH || works.dimension() != player.level().dimension()
			|| player.isPassenger() || player.getAbilities().flying) {
			return;
		}
		final Vec3 middle = Vec3.atBottomCenterOf(counters.platformMiddle);
		final double dx = player.getX() - middle.x;
		final double dz = player.getZ() - middle.z;
		if (Math.max(Math.abs(dx), Math.abs(dz)) > 1.7 || player.getY() < middle.y + 0.95) {
			NanotechBody.event("[nanotech] {}'s building platform takes them back on ({} {} from its middle, {} over it)", player.getName().getString(), dx, dz, player.getY() - middle.y - 1.0);
			Put.at(player, middle.x + Math.clamp(dx, -1.2, 1.2), middle.y + 1.0, middle.z + Math.clamp(dz, -1.2, 1.2));
			halt(player);
		}
	}

	/** (1.33.3) You stop: your own game is told so too (a player moves themselves). */
	private static void halt(final ServerPlayer player) {
		player.setDeltaMovement(Vec3.ZERO);
		player.syncVelocity = true;
	}

	/** (1.33.3) Where you'll be in a moment in flight, as far as the way there is free: what's raised under you has to be there, not where you were. */
	private static Vec3 soon(final ServerPlayer player) {
		final Vec3 goes = player.onGround() ? Vec3.ZERO : player.getKnownMovement();
		for (double ticks = 1.5; goes.lengthSqr() > 0.04 && goes.lengthSqr() < 64.0 && ticks > 0.2; ticks -= 0.5) {
			final Vec3 way = goes.scale(ticks);
			if (player.level().noCollision(player, player.getBoundingBox().expandTowards(way))) {
				return player.position().add(way);
			}
		}
		return player.position();
	}

	/**
	 * The platform: your legs spread into a 3 by 3 pad of nanite blocks under your feet (in the air, just under you; on
	 * the ground, where you stand, lifting you a block). Its middle has to fit; the other cells go where they fit.
	 */
	private static boolean raisePlatform(final ServerPlayer player) {
		takeDown(player);
		final ServerLevel level = player.level();
		final Vec3 at = soon(player);
		final BlockPos feet = BlockPos.containing(at);
		int y = player.onGround() ? feet.getY() : feet.getY() - 1;
		if (!player.onGround() && !padFits(level, player, feet.below(), Set.of())) {
			y = feet.getY();
		}
		if (player.onGround() && standsIn(level, feet)) {
			y = feet.getY() + 1; // (1.33.8) (what you stand on takes that space: right above it, then)
		}
		final BlockPos middle = new BlockPos(feet.getX(), y, feet.getZ());
		final List<Entity> with = player.onGround() ? PlatformRiders.lifts(player, middle) : List.of(); // (friends, pets: they come up with you)
		PlatformRiders.shoveOff(player, middle, with);
		if (!padFits(level, player, middle, Set.of(), with)) {
			return false;
		}
		final double lift = y + 1.0 - at.y;
		if (lift > 0.0 && !level.noCollision(player, player.getBoundingBox().move(at.subtract(player.position())).move(0.0, lift, 0.0))) {
			return false;
		}
		final Set<BlockPos> cells = new HashSet<>();
		final Map<BlockPos, BlockState> originals = new HashMap<>();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				final BlockPos pos = middle.offset(dx, 0, dz);
				if (pos.equals(middle) || padFits(level, player, pos, Set.of(), with)) {
					cells.add(pos.immutable());
					if (!level.getBlockState(pos).isAir()) {
						originals.put(pos.immutable(), level.getBlockState(pos));
					}
				}
			}
		}
		WORKS.put(player.getUUID(), new Works(level.dimension(), cells, player.position(), originals));
		for (BlockPos pos : cells) {
			putIn(level, pos, originals.get(pos));
		}
		PlatformRiders.showNow(player, with, cells);
		for (Entity e : with) {
			if (PlatformRiders.over(e, cells)) {
				PlatformRiders.carry(e, 0.0, y + 1.0 - e.getY(), 0.0);
			}
		}
		final Counters counters = counters(player);
		counters.platformMiddle = middle;
		counters.platformMoved = player.tickCount;
		if (lift > 0.0) {
			Put.at(player, at.x, y + 1.0, at.z);
			PlatformRiders.up(player);
		}
		if (!player.onGround()) {
			counters.platformRaised = player.tickCount;
			halt(player);
		}
		return true;
	}

	/** The platform moves a block (up, down, or along), you on it; it stays where it is if any of it won't fit. */
	private static void movePlatform(final ServerPlayer player, final Works works, final Counters counters, final Direction way) {
		final ServerLevel level = player.level();
		final Set<BlockPos> moved = new HashSet<>();
		for (BlockPos pos : works.blocks()) {
			moved.add(pos.relative(way).immutable());
		}
		counters.platformMoved = player.tickCount;
		final List<Entity> with = PlatformRiders.on(player, works.blocks());
		if (way == Direction.UP) {
			for (Entity e : with) {
				if (!(e instanceof net.minecraft.world.entity.item.ItemEntity) && !PlatformRiders.room(e, 0.0, 1.0, 0.0)) {
					return;
				}
			}
		}
		if (way.getAxis().isHorizontal()) {
			for (BlockPos pos : moved) { // (what stands in its way goes on ahead of it, as with the shield wall)
				if (!works.blocks().contains(pos) && (level.getBlockState(pos).isAir() || level.getBlockState(pos).canBeReplaced())) {
					clearForWall(level, player, pos, way);
				}
			}
		}
		for (BlockPos pos : moved) {
			if (!padFits(level, player, pos, works.blocks(), with)) {
				return;
			}
		}
		// you go with it (up: room over your head)
		final net.minecraft.world.phys.AABB box = player.getBoundingBox().move(way.getStepX(), way.getStepY(), way.getStepZ());
		if (way != Direction.DOWN && !level.noCollision(player, box)) {
			return;
		}
		if (!works.blocks().isEmpty()) {
			for (BlockPos pos : works.blocks()) {
				if (!moved.contains(pos) && level.getBlockState(pos).is(NanoBlocks.NANITE)) {
					final BlockState was = works.originals().get(pos);
					if (was != null) {
						putBack(level, pos, was);
					} else {
						level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
					}
				}
			}
		}
		final Map<BlockPos, BlockState> originals = new HashMap<>();
		for (BlockPos pos : moved) {
			final BlockState there = level.getBlockState(pos);
			if (works.blocks().contains(pos)) {
				final BlockState was = works.originals().get(pos);
				if (was != null) {
					originals.put(pos, was);
				}
			} else if (!there.isAir()) {
				originals.put(pos, there);
			}
		}
		WORKS.put(player.getUUID(), new Works(works.dimension(), moved, works.anchor().add(way.getStepX(), way.getStepY(), way.getStepZ()), originals));
		for (BlockPos pos : moved) {
			putIn(level, pos, originals.get(pos));
		}
		final Set<BlockPos> changed = new HashSet<>(works.blocks());
		changed.addAll(moved);
		PlatformRiders.showNow(player, with, changed);
		if (way != Direction.DOWN) {
			for (Entity e : with) { // (along: past a wall that's in their way, they're left behind)
				if (way == Direction.UP || PlatformRiders.room(e, way.getStepX(), 0.0, way.getStepZ())) {
					PlatformRiders.carry(e, way.getStepX(), way.getStepY(), way.getStepZ());
				}
			}
		}
		counters.platformMiddle = counters.platformMiddle.relative(way);
		if (way != Direction.DOWN) {
			Put.by(player, way.getStepX(), way.getStepY(), way.getStepZ());
			if (way == Direction.UP) {
				PlatformRiders.up(player);
			}
		}
		level.playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.SHIFT, SoundSource.PLAYERS, 0.5F, way == Direction.DOWN ? 0.8F : 1.2F);
	}

	private static boolean wallFits(final BlockState state) {
		return state.isAir() || state.is(WALL_STANDS_IN) && (!state.hasProperty(SnowLayerBlock.LAYERS) || state.getValue(SnowLayerBlock.LAYERS) <= 1);
	}

	/** (1.33.8) The lower half of a plant two blocks tall (its other half is right above it)? */
	private static boolean lowerHalf(final ServerLevel level, final BlockPos pos, final BlockState state) {
		if (!(state.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock) || !state.getFluidState().isEmpty()
			|| state.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF) != net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) {
			return false;
		}
		final BlockState top = level.getBlockState(pos.above());
		return top.is(state.getBlock()) && top.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER;
	}

	/** (1.33.8) A wall stands in tall grass and the like, too, where both halves of the plant are in it (they come back together). */
	private static boolean wallFits(final ServerLevel level, final BlockPos pos, final boolean top) {
		final BlockState state = level.getBlockState(pos);
		return wallFits(state) || (top ? state.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock && lowerHalf(level, pos.below(), level.getBlockState(pos.below()))
			: lowerHalf(level, pos, state));
	}

	/**
	 * (1.33.8) A nanite block goes in, where something may have stood. A plant two blocks tall is taken out whole and without a
	 * word to its halves (each would drop as soon as the other's gone).
	 */
	private static void putIn(final ServerLevel level, final BlockPos pos, final @Nullable BlockState was) {
		if (was == null || !(was.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock)) {
			level.setBlock(pos, NanoBlocks.NANITE.defaultBlockState(), 3);
			return;
		}
		if (lowerHalf(level, pos, level.getBlockState(pos))) {
			level.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 18);
		}
		level.setBlock(pos, NanoBlocks.NANITE.defaultBlockState(), 18);
	}

	/** (1.33.8) What stood there comes back (a plant two blocks tall with its other half). */
	private static void putBack(final ServerLevel level, final BlockPos pos, final BlockState was) {
		if (!(was.getBlock() instanceof net.minecraft.world.level.block.DoublePlantBlock)) {
			level.setBlock(pos, was, 3);
			return;
		}
		level.setBlock(pos, was, 18);
		if (was.getValue(net.minecraft.world.level.block.DoublePlantBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER && level.getBlockState(pos.above()).isAir()) {
			level.setBlock(pos.above(), was.setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 18);
		}
	}

	// ---------------------------------------------------------------- the shield wall

	/**
	 * Raises a shield wall: nanite blocks in the 3 wide, 2 tall panel right in front of the player, facing the
	 * way they look, that the player then steps into (its middle, see stepIn). Only empty spaces with nothing in them
	 * get one, and its middle has to have room for you. False if there's no room for a wall.
	 */
	private static boolean raiseWall(final ServerPlayer player) {
		takeDown(player);
		ServerLevel level = player.level();
		Direction facing = player.getDirection();
		Direction side = facing.getClockWise();
		// (1.33.8) (on a path, farmland, soul sand, a chest or a slab, the space at your feet is what you stand on: the wall stands on top of it)
		final BlockPos feet = player.blockPosition();
		final double raised = player.getY() - feet.getY();
		BlockPos front = (raised >= 0.4 && standsIn(level, feet) ? feet.above() : feet).relative(facing);
		if (raised > 0.05 && player.onGround() && front.getY() == feet.getY() && floorGoesOn(player, front) && !(wallFits(level, front, false) && wallFits(level, front.above(), true))) {
			front = front.above(); // (1.33.8) (the floor itself takes that space: daylight detectors, trapdoors, deep snow)
		}
		if (wallFits(level, front, false) && wallFits(level, front.above(), true)) {
			Set<BlockPos> placed = new HashSet<>();
			Map<BlockPos, BlockState> stoodThere = new HashMap<>();
			List<BlockPos> cells = new ArrayList<>();

			for (int up = 0; up < 2; up++) {
				for (int across = -1; across <= 1; across++) {
					cells.add(front.relative(side, across).above(up));
				}
			}

			for (BlockPos pos : cells) {
				if (wallFits(level, pos, pos.getY() > front.getY()) && clearForWall(level, player, pos, facing)) {
					placed.add(pos.immutable());
					if (!level.getBlockState(pos).isAir()) {
						stoodThere.put(pos.immutable(), level.getBlockState(pos));
					}
				}
			}

			if (placed.contains(front) && placed.contains(front.above())) {
				WORKS.put(player.getUUID(), new NanoServer.Works(level.dimension(), placed, player.position(), stoodThere));

				for (BlockPos pos : placed) {
					putIn(level, pos, stoodThere.get(pos));
				}

				NanoServer.Counters counters = counters(player);
				counters.wallFacing = facing;
				counters.wallMiddle = front;
				counters.wallSlid = player.tickCount;
				Advance.wallRaised(player);
				return true;
			} else {
				return false;
			}
		} else {
			return false;
		}
	}

	/** How often the wall slides a step forward while you walk (ticks): 2.5 blocks a second, slowly. */
	private static final int WALL_SLIDE = 8;

	/** (1.33.8) Is this space taken by something you can stand on that isn't a full block (a path, farmland, soul sand, a chest, a slab, a carpet)? */
	private static boolean standsIn(final ServerLevel level, final BlockPos feet) {
		final BlockState low = level.getBlockState(feet);
		return !low.isAir() && !low.canBeReplaced() && !low.is(NanoBlocks.NANITE) && !wallFits(low) && !lowerHalf(level, feet, low);
	}

	/** (1.33.8) Does what's in this space end at about the height you stand at (the floor you're on goes on there)? */
	private static boolean floorGoesOn(final ServerPlayer player, final BlockPos pos) {
		final net.minecraft.world.phys.shapes.VoxelShape low = player.level().getBlockState(pos).getCollisionShape(player.level(), pos);
		return !low.isEmpty() && Math.abs(pos.getY() + low.max(net.minecraft.core.Direction.Axis.Y) - player.getY()) <= 0.6;
	}

	/** (1.33.8) How high you stand at this spot of the wall: a path or a slab is a little lower than what's next to it. */
	private static double wallFloor(final ServerPlayer player, final BlockPos spot) {
		final net.minecraft.world.phys.shapes.VoxelShape low = player.level().getBlockState(spot.below()).getCollisionShape(player.level(), spot.below());
		final double floor = low.isEmpty() ? player.getY() : spot.getY() - 1 + low.max(net.minecraft.core.Direction.Axis.Y);
		return Math.abs(floor - player.getY()) <= 0.6 ? floor : player.getY();
	}

	/** Into the wall you've just raised: its middle (its blocks there let you through, see NaniteBlock). */
	private static void stepIn(final ServerPlayer player) {
		final BlockPos middle = counters(player).wallMiddle;
		Put.at(player, middle.getX() + 0.5, wallFloor(player, middle), middle.getZ() + 0.5);
	}

	/** Letting go: the wall comes down and you pull back out of it, onto the spot you stood on (if there's still room). */
	private static void pullBack(final ServerPlayer player) {
		final Works works = WORKS.get(player.getUUID());
		takeDown(player);
		if (works == null || works.dimension() != player.level().dimension()) {
			return;
		}
		final Vec3 from = works.anchor();
		final Vec3 spot = new Vec3(from.x, wallFloor(player, BlockPos.containing(from.x, counters(player).wallMiddle.getY() + 0.5, from.z)), from.z);
		if (player.level().noCollision(player, player.getBoundingBox().move(spot.subtract(player.position())))) {
			Put.at(player, spot.x, spot.y, spot.z);
		}
	}

	/**
	 * Walking forward in a wall: it slides a step on, you in it, shoving any mob in its way on ahead (or stopping where
	 * something won't move: the ground, another player). The spot you'd pull back onto moves with it.
	 */
	private static void slideWall(final ServerPlayer player, final NanoServer.Works works, final NanoServer.Counters counters) {
		ServerLevel level = player.level();
		Direction facing = counters.wallFacing;
		BlockPos next = counters.wallMiddle.relative(facing);
		Set<BlockPos> wanted = new HashSet<>();
		Map<BlockPos, BlockState> stoodThere = new HashMap<>();

		for (BlockPos pos : works.blocks()) {
			BlockPos ahead = pos.relative(facing);
			BlockState there = level.getBlockState(ahead);
			boolean own = works.blocks().contains(ahead) && there.is(NanoBlocks.NANITE);
			if ((wallFits(level, ahead, ahead.getY() > next.getY()) || own) && clearForWall(level, player, ahead, facing)) {
				wanted.add(ahead.immutable());
				BlockState was = own ? works.originals().get(ahead) : (there.isAir() ? null : there);
				if (was != null) {
					stoodThere.put(ahead.immutable(), was);
				}
			}
		}

		if (wanted.contains(next) && wanted.contains(next.above()) && affords(player, 0.5F)) {
			spend(player, 0.5F);
			NanoServer.Works moved = new NanoServer.Works(works.dimension(), wanted, works.anchor().add(facing.getStepX(), 0.0, facing.getStepZ()), stoodThere);
			WORKS.put(player.getUUID(), moved);

			for (BlockPos pos : works.blocks()) {
				if (!wanted.contains(pos) && level.getBlockState(pos).is(NanoBlocks.NANITE)) {
					BlockState was = works.originals().get(pos);
					if (was != null) {
						putBack(level, pos, was);
					} else {
						level.removeBlock(pos, false);
					}
				}
			}

			for (BlockPos pos : wanted) {
				if (!level.getBlockState(pos).is(NanoBlocks.NANITE)) {
					putIn(level, pos, stoodThere.get(pos));
				}
			}

			counters.wallMiddle = next;
			counters.wallSlid = player.tickCount;
			Put.at(player, next.getX() + 0.5, wallFloor(player, next), next.getZ() + 0.5);
			level.playSound(null, next.getX() + 0.5, next.getY() + 1.0, next.getZ() + 0.5, NanoSounds.WALL_UP, SoundSource.PLAYERS, 0.45F, 1.3F);
		} else {
			counters.wallSlid = player.tickCount;
		}
	}

	/**
	 * A hit on you in your shield wall (a mob's, a player's, a shot, a blast) is a hit on the wall: it costs energy
	 * instead of health (where powers cost energy; where they're free, nothing). Out of energy, the wall caves in and you
	 * pour back out of it (that hit's soaked up all the same). True: the hit's soaked up.
	 */
	private static boolean wallTakesHit(final ServerPlayer player, final net.minecraft.world.damagesource.DamageSource source, final float amount) {
		if (NanoAttachments.get(player).form() != NanoForm.WALL || source.getEntity() == player
			|| source.getEntity() == null && !source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
			return false;
		}
		final BlockPos middle = counters(player).wallMiddle;
		player.level().playSound(null, middle.getX() + 0.5, middle.getY() + 1.0, middle.getZ() + 0.5, NanoSounds.WALL_HIT, SoundSource.PLAYERS, 0.8F,
			0.85F + player.getRandom().nextFloat() * 0.3F);
		player.level().sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, middle.getX() + 0.5, middle.getY() + 1.0,
			middle.getZ() + 0.5, 8, 0.5, 0.5, 0.5, 0.05);
		chargeUp(player, source, amount); // (hits you take charge your cubes, in any form)
		wallPays(player, amount * wallGuard(player, source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE),
			source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)));
		wallThorns(player, source);
		// (1.20.0) a ring of light runs across the wall from where it came from: the shot, the blow, the blast
		final net.minecraft.world.entity.Entity direct = source.getDirectEntity();
		final net.minecraft.world.phys.Vec3 from = direct instanceof net.minecraft.world.entity.projectile.Projectile ? direct.position()
			: source.getSourcePosition() != null ? source.getSourcePosition()
			: source.getEntity() != null ? source.getEntity().getEyePosition() : null;
		if (from != null && player.level() instanceof ServerLevel level) {
			nanotechbody.seed.SeedServer.effect(level, BlockPos.containing(from), nanotechbody.seed.SeedPayloads.Effect.WALL_STRUCK, player.getId());
		}
		return true;
	}

	/** For the tests: how many times the wall's Thorns has hurt something back. */
	public static int wallThorned;

	/**
	 * (1.31.0) What the suit's armor enchantments take off what a hit on the shield wall costs: Projectile Protection off
	 * a shot, Blast Protection off a blast, 15% a level (at most three quarters off).
	 */
	static float wallGuard(final ServerPlayer player, final boolean shot, final boolean blast) {
		final int level = shot ? nanotechbody.form.SuitEnchants.level(player, nanotechbody.form.SuitEnchants.Part.ARMOR,
			net.minecraft.world.item.enchantment.Enchantments.PROJECTILE_PROTECTION)
			: blast ? nanotechbody.form.SuitEnchants.level(player, nanotechbody.form.SuitEnchants.Part.ARMOR,
				net.minecraft.world.item.enchantment.Enchantments.BLAST_PROTECTION) : 0;
		return Math.max(0.25F, 1.0F - 0.15F * level);
	}

	/**
	 * (1.31.0) Thorns on the suit, for the shield wall: what hits your wall up close (not a shot) gets hurt back, three
	 * times in ten a level, 1 to 4 damage, the way Thorns hurts what hits you.
	 */
	private static void wallThorns(final ServerPlayer player, final net.minecraft.world.damagesource.DamageSource source) {
		final int thorns = nanotechbody.form.SuitEnchants.level(player, nanotechbody.form.SuitEnchants.Part.ARMOR,
			net.minecraft.world.item.enchantment.Enchantments.THORNS);
		if (thorns <= 0 || !(source.getEntity() instanceof net.minecraft.world.entity.LivingEntity attacker) || source.getDirectEntity() != attacker
			|| !attacker.isAlive() || !(player.level() instanceof ServerLevel level) || player.getRandom().nextFloat() >= 0.3F * thorns) {
			return;
		}
		attacker.hurtServer(level, player.damageSources().thorns(player), 1 + player.getRandom().nextInt(4));
		level.playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(), net.minecraft.sounds.SoundEvents.THORNS_HIT, SoundSource.PLAYERS, 0.8F, 1.0F);
		wallThorned++;
	}

	/**
	 * A hit on your shield wall (on you in it, or a shot into it) costs energy instead of health, as much as landing a
	 * fall does (where powers cost energy; where they're free, nothing). Out of energy, the wall caves in and you pour
	 * back out of it (that hit's soaked up all the same).
	 */
	private static void wallPays(final ServerPlayer player, final float damage) {
		Advance.wallSoaked(player, damage);
		if (!EnergyRules.fair(player)) {
			return;
		}
		final float cost = damage * EnergyRules.perDamage(player); // (1.14.0: less with the Toughness upgrade)
		if (NanoAttachments.energy(player) >= cost) {
			spend(player, cost);
			return;
		}
		pullBack(player);
		setForm(player, NanoAttachments.get(player).withForm(NanoForm.HUMAN));
		player.sendOverlayMessage(Txt.t("energy.wall_caved_in", "Out of energy: your wall caved in"));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.ENERGY_OUT, SoundSource.PLAYERS, 0.8F, 1.0F);
		NanotechBody.event("[nanotech] {}'s shield wall caved in (out of energy)", player.getName().getString());
	}

	/** Whether that block is part of the shield wall someone's in (seeing it is seeing them: see WallSightMixin). */
	public static boolean partOfWall(final net.minecraft.world.entity.Entity target, final BlockPos pos) {
		if (!(target instanceof ServerPlayer player) || NanoAttachments.get(player).form() != NanoForm.WALL) {
			return false;
		}
		final Works works = WORKS.get(player.getUUID());
		return works != null && works.dimension() == player.level().dimension() && works.blocks().contains(pos);
	}

	/**
	 * Makes room in one of the wall's spaces: a mob standing there (the one you're fighting, most likely) gets shoved
	 * out the far side, so it ends up behind the wall instead of leaving a hole in it. Arrows, drops and the like don't
	 * count (an arrow lying in front of you used to leave a hole). Another player there keeps the space empty, and
	 * so does a mob with nowhere to go.
	 */
	private static boolean clearForWall(final ServerLevel level, final ServerPlayer player, final BlockPos pos, final Direction facing) {
		final AABB cell = new AABB(pos);
		if (!level.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, cell, p -> p != player && !p.isSpectator()).isEmpty()) {
			return false;
		}
		for (net.minecraft.world.entity.LivingEntity mob : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, cell,
			e -> !(e instanceof net.minecraft.world.entity.player.Player) && e.isAlive())) {
			final AABB box = mob.getBoundingBox();
			final double need = 0.05 + switch (facing) {
				case SOUTH -> cell.maxZ - box.minZ;
				case NORTH -> box.maxZ - cell.minZ;
				case EAST -> cell.maxX - box.minX;
				case WEST -> box.maxX - cell.minX;
				default -> 0.0;
			};
			final double dx = facing.getStepX() * need;
			final double dz = facing.getStepZ() * need;
			if (!level.noCollision(mob, box.move(dx, 0.0, dz))) {
				return false;
			}
			mob.teleportTo(mob.getX() + dx, mob.getY(), mob.getZ() + dz);
			mob.push(facing.getStepX() * 0.25, 0.1, facing.getStepZ() * 0.25);
			mob.needsSync = true;
		}
		return true;
	}

	/** How far apart two places are across the ground (up and down doesn't count: a wall raised mid-hop stays up as you land). */
	private static double horizontal(final net.minecraft.world.phys.Vec3 a, final net.minecraft.world.phys.Vec3 b) {
		return Math.hypot(a.x - b.x, a.z - b.z);
	}

	/**
	 * Where the wall's middle bottom block goes: the first block wholly in front of the player's body. Walking up to
	 * something, your body can already reach into the next block; a wall there used to skip the spaces you were in,
	 * leaving a hole right in front of you (and you slid into it). Then it goes one further out.
	 */
	static BlockPos wallFront(final net.minecraft.world.entity.player.Player player, final Direction facing) {
		final BlockPos next = player.blockPosition().relative(facing);
		final AABB body = player.getBoundingBox();
		final AABB cell = new AABB(next);
		final boolean reaches = switch (facing) {
			case SOUTH -> body.maxZ > cell.minZ + 1.0E-4;
			case NORTH -> body.minZ < cell.maxZ - 1.0E-4;
			case EAST -> body.maxX > cell.minX + 1.0E-4;
			case WEST -> body.minX < cell.maxX - 1.0E-4;
			default -> false;
		};
		return reaches ? next.relative(facing) : next;
	}

	/** How long to lean over an edge before the bridge goes across (ticks), and the longest bridge (blocks, along the ground). */
	private static final int BRIDGE_AFTER = 10;
	/**
	 * (1.33.3) Looking down steeper than this (degrees), you're more likely having a look over the edge, or building there: the
	 * bridge waits this long (ticks).
	 */
	private static final float BRIDGE_PEEK = 40.0F;
	private static final int BRIDGE_PEEK_AFTER = 30;
	/** The bridge has been tried here (raised, or no room): not again until you've stepped back from the edge or let go. */
	private static final int BRIDGE_ASKED = 1000;

	/**
	 * (1.33.3) Has crouching stopped this player: pushing on the way they face, and no further for it? The bridge used to
	 * count from the edge's block on, so walking up to an edge crouched, to look down, was enough.
	 */
	private static boolean heldAtEdge(final ServerPlayer player, final Counters counters) {
		final Direction way = player.getDirection();
		final double along = (player.getX() - counters.edgeX) * way.getStepX() + (player.getZ() - counters.edgeZ) * way.getStepZ();
		counters.edgeX = player.getX();
		counters.edgeZ = player.getZ();
		return Math.abs(along) < 0.01;
	}

	public static final int BRIDGE_SPAN = 28;
	/** How long a clear bridge stays (ticks): after you're off it, and after the last of anyone else is. */
	private static final int BRIDGE_OWN_LINGER = 6;
	private static final int BRIDGE_LINGER = 40;
	/** Farther than this from your bridge (blocks) and it comes back to you. */
	private static final double BRIDGE_LEASH = 8.0;
	/** The steepest a bridge goes: one block up (or down) for each block along. */
	private static final double BRIDGE_STEEPEST = 1.0;
	/** No bridge for this long after right-clicking a block: someone placing blocks at an edge is building their own. */
	private static final int BUILD_PAUSE = 20;

	/**
	 * The floor block the player is standing on. Crouched at an edge, their middle can hang a little out over
	 * the drop, so the block under their middle may be empty: then it's the one just behind.
	 */
	private static BlockPos standingFloor(final ServerPlayer player) {
		final ServerLevel level = player.level();
		final BlockPos floor = BlockPos.containing(player.getX(), player.getY() - 0.2, player.getZ());
		return level.getBlockState(floor).getCollisionShape(level, floor).isEmpty() ? floor.relative(player.getDirection().getOpposite()) : floor;
	}

	/** Is there a drop right past the edge in front of the player (no floor there, and nothing below it either)? */
	private static boolean dropAhead(final ServerPlayer player) {
		final ServerLevel level = player.level();
		final BlockPos gap = standingFloor(player).relative(player.getDirection());
		return level.getBlockState(gap).getCollisionShape(level, gap).isEmpty()
			&& level.getBlockState(gap.below()).getCollisionShape(level, gap.below()).isEmpty()
			&& level.getBlockState(gap.above()).getCollisionShape(level, gap.above()).isEmpty();
	}

	/**
	 * Is the player running at the edge of a real drop (2 blocks or more, or lava), within a couple of blocks of where
	 * they're heading? Then crouching while sprinting is someone stopping at the edge, the way crouching always has,
	 * not someone wanting to roll off it as a ball. (One-block steps down are fine: the ball rolls down those.)
	 */
	static boolean ledgeAhead(final ServerPlayer player) {
		final ServerLevel level = player.level();
		Vec3 heading = player.getDeltaMovement().multiply(1.0, 0.0, 1.0);
		if (heading.lengthSqr() < 0.0025) {
			heading = Vec3.directionFromRotation(0.0F, player.getYRot());
		}
		heading = heading.normalize();
		for (double ahead = 0.6; ahead <= 1.81; ahead += 0.6) {
			final double x = player.getX() + heading.x * ahead;
			final double z = player.getZ() + heading.z * ahead;
			final AABB column = new AABB(x - 0.15, player.getY() - 2.0, z - 0.15, x + 0.15, player.getY() - 0.05, z + 0.15);
			if (level.noCollision(column)) {
				return true;
			}
			for (int down = 0; down <= 2; down++) {
				final BlockPos at = BlockPos.containing(x, player.getY() - down, z);
				if (level.getFluidState(at).is(FluidTags.LAVA)) {
					return true;
				}
				if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) {
					break;
				}
			}
		}
		return false;
	}

	/**
	 * Stretches a bridge out the way the player looks, from the edge of the floor they stand on, up to {@link #BRIDGE_SPAN}
	 * blocks: across a gap, over water or lava, up to a ledge or down to one. Looking at somewhere you could stand (no
	 * steeper than one block up or down for each block along), it runs straight there and meets it; otherwise it runs
	 * level until it meets something. Each block of it goes into an empty space (or water, lava, grass or flowers, which
	 * come back when it's gone) with room to walk above it.
	 *
	 * @return 1 when it's up, 0 with no room for one that way, -1 with not enough energy (the player was told)
	 */
	private static int raiseBridge(final ServerPlayer player) {
		takeDown(player);
		ServerLevel level = player.level();
		BlockPos floor = standingFloor(player);
		double dirX = -Mth.sin(player.getYRot() * (float) (Math.PI / 180.0));
		double dirZ = Mth.cos(player.getYRot() * (float) (Math.PI / 180.0));
		double slope = 0.0;
		double reach = 28.0;
		Vec3 eye = player.getEyePosition();
		BlockHitResult hit = level.clip(
			new ClipContext(
				eye, eye.add(player.getLookAngle().scale(36.0)), net.minecraft.world.level.ClipContext.Block.COLLIDER, Fluid.NONE, CollisionContext.empty()
			)
		);
		if (hit.getType() == Type.BLOCK) {
			BlockPos target = standable(level, hit.getBlockPos());
			if (target != null) {
				double toX = target.getX() + 0.5 - player.getX();
				double toZ = target.getZ() + 0.5 - player.getZ();
				double along = Math.sqrt(toX * toX + toZ * toZ);
				double rise = target.getY() - floor.getY();
				if (along > 1.2 && along <= 29.0 && Math.abs(rise) <= along * 1.0) {
					dirX = toX / along;
					dirZ = toZ / along;
					slope = rise / along;
					reach = along;
				}
			}
		}

		List<BlockPos> path = new ArrayList<>();
		BlockPos last = floor;

		for (double t = 0.5; t <= reach + 0.25; t += 0.2) {
			int y = Mth.clamp(floor.getY() + (int)Math.round(slope * t), last.getY() - 1, last.getY() + 1);
			BlockPos at = BlockPos.containing(player.getX() + dirX * t, y, player.getZ() + dirZ * t);
			if (at.getX() != last.getX() || at.getZ() != last.getZ()) {
				if (at.getX() != last.getX() && at.getZ() != last.getZ()) {
					path.add(new BlockPos(at.getX(), at.getY(), last.getZ()));
				}

				path.add(at);
				last = at;
			}
		}

		Set<BlockPos> span = new LinkedHashSet<>();
		Map<BlockPos, BlockState> originals = new HashMap<>();

		for (BlockPos at : path) {
			BlockState was = level.getBlockState(at);
			boolean open = was.isAir() || bridgeable(level, at, was);
			boolean headroom = level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()
					&& level.getBlockState(at.above(2)).getCollisionShape(level, at.above(2)).isEmpty()
				|| span.contains(at.above());
			if (open || !span.isEmpty() || at.getY() > floor.getY() || !headroom) {
				if (!open || !headroom || !level.getEntitiesOfClass(Entity.class, new AABB(at), e -> !e.isSpectator() && e.isPickable()).isEmpty()) {
					break;
				}

				span.add(at.immutable());
				if (!was.isAir()) {
					originals.put(at.immutable(), was);
				}
			}
		}

		if (span.isEmpty()) {
			return 0;
		}

		if (!spend(player, span.size() * 0.25F)) {
			return -1;
		}

		WORKS.put(player.getUUID(), new NanoServer.Works(level.dimension(), span, player.position(), originals));

		for (BlockPos pos : span) {
			putIn(level, pos, originals.get(pos));
		}

		NanoServer.Counters counters = counters(player);
		counters.bridgeBusy = player.tickCount;
		counters.bridgeShared = false;
		counters.bridgeRiding = true;
		counters.bridgeStart = player.position();
		counters.bridgeDirX = dirX;
		counters.bridgeDirZ = dirZ;
		BlockPos lastBlock = span.stream().reduce((a, b) -> b).orElse(floor);
		double runs = (lastBlock.getX() + 0.5 - player.getX()) * dirX + (lastBlock.getZ() + 0.5 - player.getZ()) * dirZ + 0.5;
		if (ServerPlayNetworking.canSend(player, NanoPayloads.BridgeRide.TYPE)) {
			ServerPlayNetworking.send(player, new NanoPayloads.BridgeRide(player.position(), (float)dirX, (float)dirZ, (float)runs, new ArrayList<>(span)));
		}

		NanotechBody.event(
			"[nanotech] {} stretched a bridge {} blocks long, rising {} (slope {}){}",
			player.getName().getString(),
			span.size(),
			span.isEmpty() ? 0 : ((BlockPos)span.toArray()[span.size() - 1]).getY() - floor.getY(),
			String.format("%.2f", slope),
			originals.isEmpty() ? "" : ", over " + originals.size() + " blocks of water, lava or plants"
		);
		return 1;
	}

	/** How far behind the wave its bridge rolls up (blocks): a little way back is still there to back up onto. */
	private static final double ROLL_BEHIND = 2.2;

	/**
	 * Riding the bridge's wave: the bridge rolls up behind you, block by block from your end, as you go (only what's well
	 * behind you; and it waits where someone else is standing).
	 */
	private static void rollUp(final ServerPlayer player, final Works works, final Counters counters) {
		final double along = (player.getX() - counters.bridgeStart.x) * counters.bridgeDirX + (player.getZ() - counters.bridgeStart.z) * counters.bridgeDirZ;
		final ServerLevel level = player.level();
		final java.util.Iterator<BlockPos> blocks = works.blocks().iterator();
		while (blocks.hasNext()) {
			final BlockPos pos = blocks.next();
			final double at = (pos.getX() + 0.5 - counters.bridgeStart.x) * counters.bridgeDirX + (pos.getZ() + 0.5 - counters.bridgeStart.z) * counters.bridgeDirZ;
			if (at > along - ROLL_BEHIND || !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(pos).inflate(0.4, 2.0, 0.4),
				e -> e != player && e.isAlive() && !e.isSpectator()).isEmpty()) {
				return; // (not yet behind you, or someone's on it: it waits)
			}
			blocks.remove();
			if (level.getBlockState(pos).is(NanoBlocks.NANITE)) {
				final BlockState was = works.originals().get(pos);
				if (was != null) {
					putBack(level, pos, was);
				} else {
					level.removeBlock(pos, false);
				}
			}
		}
	}

	/** What a bridge block can go in besides air (and comes back afterwards): water, lava, grass, flowers, snow. */
	private static boolean bridgeable(final ServerLevel level, final BlockPos pos, final BlockState state) {
		if (state.is(NanoBlocks.NANITE) || state.hasBlockEntity()) {
			return false;
		}
		if (state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
			return true;
		}
		return state.canBeReplaced() && state.getCollisionShape(level, pos).isEmpty();
	}

	/**
	 * Where you'd stand looking at this block: the block itself if there's room to stand on it, or the first one above it
	 * that has room (up to two blocks up: the top of a low wall you're looking at the side of). Null if there's none.
	 */
	private static @org.jspecify.annotations.Nullable BlockPos standable(final ServerLevel level, final BlockPos looked) {
		for (int up = 0; up <= 2; up++) {
			final BlockPos at = looked.above(up);
			final BlockPos head = at.above();
			// (somewhere dry: the bottom of a pond isn't somewhere to go)
			if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()
				&& level.getBlockState(head).getCollisionShape(level, head).isEmpty() && level.getFluidState(head).isEmpty()
				&& level.getBlockState(head.above()).getCollisionShape(level, head.above()).isEmpty() && level.getFluidState(head.above()).isEmpty()) {
				return at;
			}
		}
		return null;
	}

	/** Is this player on their own bridge (standing on it, or just above it: a hop on it doesn't count as leaving)? */
	private static boolean onBridge(final ServerPlayer player, final Works works) {
		if (player.onGround() && works.blocks().contains(player.getOnPos())) {
			return true;
		}
		for (int down = 1; down <= 3; down++) {
			if (works.blocks().contains(BlockPos.containing(player.getX(), player.getY() - down + 0.01, player.getZ()))) {
				return true;
			}
		}
		return false;
	}

	/** Is anyone else (a player, a mob, a horse) standing on this player's bridge? */
	private static boolean othersOnBridge(final ServerPlayer player, final Works works) {
		AABB area = null;
		for (BlockPos pos : works.blocks()) {
			area = area == null ? new AABB(pos) : area.minmax(new AABB(pos));
		}
		if (area == null) {
			return false;
		}
		for (net.minecraft.world.entity.LivingEntity other : player.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
			area.inflate(0.5, 2.0, 0.5), e -> e != player && e.isAlive() && !e.isSpectator())) {
			if (works.blocks().contains(other.getOnPos()) || works.blocks().contains(BlockPos.containing(other.getX(), other.getY() - 0.2, other.getZ()))) {
				return true;
			}
		}
		return false;
	}

	/** (1.33.3) How far off you can be with somebody still on your bridge (blocks): farther, and it comes in all the same. */
	private static final double BRIDGE_WAITS = 64.0;

	/** Is this player within {@code reach} blocks of any block of their bridge? */
	private static boolean nearBridge(final ServerPlayer player, final Works works, final double reach) {
		for (BlockPos pos : works.blocks()) {
			if (pos.distToCenterSqr(player.position()) < (reach + 0.5) * (reach + 0.5)) {
				return true;
			}
		}
		return false;
	}

	/** (1.33.3) Leaving the game on your own bridge: you come back where it began, not in the air where it was. */
	private static void offTheBridge(final ServerPlayer player) {
		final Works works = WORKS.get(player.getUUID());
		if (works == null || works.dimension() != player.level().dimension() || NanoAttachments.get(player).form() != NanoForm.BRIDGE && !counters(player).bridgeLeft || !onBridge(player, works)) {
			return;
		}
		final Vec3 start = works.anchor();
		if (player.level().noCollision(player, player.getBoundingBox().move(start.subtract(player.position())))) {
			player.setPos(start.x, start.y, start.z);
		}
	}

	/** (1.33.3) Back in the game: if you left on your building platform, it's there again. Whatever else held you up there lets you down softly. */
	private static void backAgain(final ServerPlayer player) {
		final NanoForm form = NanoAttachments.get(player).form();
		if (form != NanoForm.PLATFORM && form != NanoForm.BRIDGE && form != NanoForm.GRAPPLE || WORKS.containsKey(player.getUUID())) {
			return;
		}
		player.setOnGround(false); // (you stood on it, and it's gone: right under your feet is where it goes)
		if (form != NanoForm.PLATFORM || !raisePlatform(player)) {
			counters(player).platformDrop = player.tickCount;
		}
	}

	/** Takes down whatever nanite blocks this player was holding up. */
	private static void takeDown(final ServerPlayer player) {
		final Works works = WORKS.remove(player.getUUID());
		final Counters counters = COUNTERS.get(player.getUUID());
		if (counters != null) {
			counters.bridgeLeft = false;
			if (works != null && NanoAttachments.get(player).form() == NanoForm.PLATFORM) {
				counters.platformDrop = player.tickCount; // the soft landing (see onLanding)
				for (Entity e : PlatformRiders.on(player, works.blocks())) { // (and theirs, whoever stood on it with you)
					if (e instanceof ServerPlayer friend) {
						counters(friend).platformDrop = friend.tickCount;
					} else {
						PlatformRiders.drop(e);
					}
				}
			}
		}
		if (works == null) {
			return;
		}
		final ServerLevel level = player.level().getServer().getLevel(works.dimension());
		if (level == null) {
			return;
		}
		for (BlockPos pos : works.blocks()) {
			if (level.getBlockState(pos).is(NanoBlocks.NANITE)) {
				// whatever was there before (the water, the lava, the grass) comes back
				final BlockState was = works.originals().get(pos);
				if (was != null) {
					putBack(level, pos, was);
				} else {
					level.removeBlock(pos, false);
				}
			}
		}
	}

	/** Is somebody holding up a nanite block here? (Each nanite block asks this now and then.) */
	/**
	 * A shot hit a block someone's nanites are holding up: if it's their shield wall, the hit soaks into their kinetic
	 * charge, as if it had hit them (block arrows, then blast back).
	 */
	public static void wallShot(final ServerLevel level, final BlockPos pos, final net.minecraft.world.entity.projectile.Projectile projectile) {
		for (Map.Entry<UUID, Works> entry : WORKS.entrySet()) {
			final Works works = entry.getValue();
			if (works.dimension() != level.dimension() || !works.blocks().contains(pos)) {
				continue;
			}
			final ServerPlayer owner = level.getServer().getPlayerList().getPlayer(entry.getKey());
			if (owner != null && NanoAttachments.get(owner).form() == NanoForm.WALL && projectile.getOwner() != owner) {
				// how hard it would have hit: an arrow by its speed, anything else a little
				final boolean arrow = projectile instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow;
				final float damage = arrow ? (float) Math.max(2.0, 2.0 * Math.min(3.0, projectile.getDeltaMovement().length())) : 2.0F;
				chargeUp(owner, level.damageSources().thrown(projectile, projectile.getOwner()), damage);
				if (arrow) {
					wallPays(owner, damage * wallGuard(owner, true, false)); // (an arrow or a trident in your wall is a hit on you: a snowball isn't)
				}
			}
			return;
		}
	}

	public static boolean holdsUp(final ServerLevel level, final BlockPos pos) {
		for (Works works : WORKS.values()) {
			if (works.dimension() == level.dimension() && works.blocks().contains(pos)) {
				return true;
			}
		}
		return false;
	}

	// ---------------------------------------------------------------- items

	/**
	 * A first join: in creative, one handful of nanites to start with (unless the world has switched that off:
	 * /nanoworld starter off). In survival nobody starts with them: they're crafted. Decided once, on that first join.
	 */
	public static void giveStarterNanites(final ServerPlayer player) {
		final NanoState state = NanoAttachments.get(player);
		if (state.starterGiven() || nanotechbody.form.WorldPowers.noStarter) {
			return;
		}
		NanoAttachments.set(player, state.withStarterGiven());
		if (!state.absorbed() && player.isCreative()) {
			giveOrDrop(player, new ItemStack(NanoItems.NANITES));
		}
	}

	private static void giveOrDrop(final ServerPlayer player, final ItemStack stack) {
		if (!player.getInventory().add(stack) && !stack.isEmpty()) {
			player.drop(stack, false, Prediction.SERVER_ONLY);
		}
	}

	// ---------------------------------------------------------------- powers

	private static void applyPowers(final ServerPlayer player, final NanoState state) {
		final boolean boat = state.form() == NanoForm.BOAT;
		modifier(player, Attributes.MOVEMENT_SPEED, BOAT_SPEED, boat ? 0.6 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		modifier(player, Attributes.WATER_MOVEMENT_EFFICIENCY, BOAT_WATER, boat ? 1.0 : 0.0, AttributeModifier.Operation.ADD_VALUE);
		final boolean fair = EnergyRules.fair(player);
		// Where powers are free, the cushion is a creative toy: with it switched on, falls never hurt. Where they cost
		// energy, the cushion pays for each fall instead (see soften).
		// (chilled nanites are stiff: then they only take part of a fall)
		modifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, CUSHION_FALL,
			!fair && state.feature(NanoFeatures.CUSHION) ? (state.chilled() ? -ChillRules.CUSHION_SHARE : -1.0) : 0.0,
			AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		// The ball: higher hops, rolls straight up one-block steps, and bouncing doesn't hurt (paid for like the cushion
		// where powers cost energy).
		final boolean ball = state.form() == NanoForm.BALL;
		modifier(player, Attributes.JUMP_STRENGTH, BALL_JUMP, ball ? 0.35 : 0.0, AttributeModifier.Operation.ADD_VALUE);
		modifier(player, Attributes.STEP_HEIGHT, BALL_STEP, ball ? 0.45 : 0.0, AttributeModifier.Operation.ADD_VALUE);
		// on your own bridge: up its slope a block at a time without a jump (riding its wave, and walking it)
		modifier(player, Attributes.STEP_HEIGHT, BRIDGE_STEP, state.form() == NanoForm.BRIDGE ? 0.5 : 0.0, AttributeModifier.Operation.ADD_VALUE);
		modifier(player, Attributes.FALL_DAMAGE_MULTIPLIER, BALL_FALL, ball && !fair ? -1.0 : 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		// Nano tools: an empty hand that hits becomes a blade: the best sword you carry (a stone one with none) where tools
		// have to be earned; where powers are free, as strong as a netherite sword and as quick as a bare fist. With a
		// spear inside that the left-click jabs with, the spear: its own hit, its own pace (see NanoUse).
		final boolean blade = NanoTools.active(player);
		final ItemStack spear = blade ? nanotechbody.form.NanoUse.jabSpear(player) : ItemStack.EMPTY;
		modifier(player, Attributes.ATTACK_DAMAGE, BLADE_DAMAGE, !blade ? 0.0 : spear.isEmpty() ? NanoTools.bladeDamage(player) : NanoTools.added(spear, true),
			AttributeModifier.Operation.ADD_VALUE);
		modifier(player, Attributes.ATTACK_SPEED, BLADE_SPEED, !blade ? 0.0 : spear.isEmpty() ? NanoTools.bladeSpeed(player) : NanoTools.added(spear, false),
			AttributeModifier.Operation.ADD_VALUE);
		// The suit: armor plating, a sealed helmet and night vision. Where powers are free, plating like iron and you never run
		// out of air; where they cost energy, plating like gold and your air lasts twice as long.
		final boolean suit = state.suited() && state.feature(NanoFeatures.SUIT);
		// the suit's nanite pieces, in the armor slots you've left empty (real armor counts for itself, as always)
		// (1.31.0) shaken loose by The Unbound's spear, the suit's plates scatter: no armor from them until it passes
		modifier(player, Attributes.ARMOR, SUIT_ARMOR, suit && !NanoAttachments.loose(player) ? nanotechbody.form.SuitRules.armor(player, fair) : 0.0,
			AttributeModifier.Operation.ADD_VALUE);
		modifier(player, Attributes.ARMOR_TOUGHNESS, SUIT_TOUGHNESS, 0.0, AttributeModifier.Operation.ADD_VALUE);
		final MobEffectInstance sight = player.getEffect(MobEffects.NIGHT_VISION);
		if (suit) {
			if (!fair) {
				player.setAirSupply(player.getMaxAirSupply());
			} else if (player.isEyeInFluid(FluidTags.WATER) && (player.tickCount & 1) == 0 && player.getAirSupply() > 0
				&& player.getAirSupply() < player.getMaxAirSupply()) {
				player.setAirSupply(player.getAirSupply() + 1); // the helmet holds back half of each breath
			}
			final boolean wantsSight = nanotechbody.form.Looks.nightVision(nanotechbody.form.Looks.of(player));
			if (wantsSight && (sight == null || sight.getDuration() < SUIT_SIGHT - 100 && sight.isAmbient())) {
				player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SUIT_SIGHT, 0, true, false, true));
			} else if (!wantsSight && sight != null && sight.isAmbient() && sight.getDuration() <= SUIT_SIGHT && !sight.isVisible()) {
				// (switched off on the Look page: the suit's own goes; a potion's stays)
				player.removeEffect(MobEffects.NIGHT_VISION);
			}
		} else if (sight != null && sight.isAmbient() && sight.getDuration() <= SUIT_SIGHT && !sight.isVisible()) {
			// the suit's own night vision goes with it (a potion's stays)
			player.removeEffect(MobEffects.NIGHT_VISION);
		}
		// what the suit's enchantments do through the body's own numbers (Respiration, Swift Sneak and so on)
		SuitEnchanting.tick(player);
		InsideServer.tick(player); // (a minute of play: what's inside might grow)
	}

	/** (1.31.0) The suit's armor off at once (shaken loose mid-tick: the hit that did it lands without it, not only the next). */
	public static void suitArmorOff(final ServerPlayer player) {
		modifier(player, Attributes.ARMOR, SUIT_ARMOR, 0.0, AttributeModifier.Operation.ADD_VALUE);
	}

	private static void modifier(
		final ServerPlayer player, final Holder<Attribute> attribute, final Identifier id, final double amount, final AttributeModifier.Operation operation
	) {
		final AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) {
			return;
		}
		if (amount == 0.0) {
			if (instance.hasModifier(id)) {
				instance.removeModifier(id);
			}
		} else {
			final AttributeModifier existing = instance.getModifier(id);
			if (existing == null || existing.amount() != amount) {
				instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
			}
		}
	}

	// ---------------------------------------------------------------- helpers

	/** Saves the new state (which syncs it) and resizes the hitbox when the form changed. */
	public static void setForm(final ServerPlayer player, final NanoState next) {
		final NanoState current = NanoAttachments.get(player);
		if (current.equals(next)) {
			return;
		}
		if (!nanotechbody.form.SizeRules.keepsSize(next.form())) {
			SizePower.resetNow(player); // a form with a shape of its own: your own size first
		}
		if ((current.form() != next.form() || !current.mob().equals(next.mob())) && !makeRoom(player, next)) {
			return; // no room for that shape here: stay as you are
		}
		NanoAttachments.set(player, next);
		if (!current.mob().equals(next.mob())) {
			MobCopyRules.forget(player); // a new copy (or none): every mob is fooled again
		}
		if (current.form() != next.form() || !current.mob().equals(next.mob())) {
			player.refreshDimensions();
			Advance.became(player, next);
			NanotechBody.LOG.debug("{} -> {}", player.getName().getString(), next.form());
			if (current.absorbed() && next.absorbed()) {
				formSound(player, current.form(), next.form());
			}
		}
	}

	/**
	 * A change of shape can make the body bigger: a block, a ball and a boat are all wider than you are (and a copied
	 * mob can be bigger every way). The game doesn't push a player out of a wall when they get bigger (it does for
	 * mobs), so changing next to a wall would leave you partly inside it, suffocating. So the body first steps aside
	 * to where the new shape fits (a fraction of a block, never through anything); with no room close by, the change
	 * doesn't happen (and you're told, if you asked for it). Changing back to your own size always happens (the
	 * callers check there's room to stand or at least crouch): you come back crouching if there's no room to stand,
	 * rather than with your head in the ceiling.
	 */
	private static boolean makeRoom(final ServerPlayer player, final NanoState next) {
		if (player.isPassenger() || player.isSpectator()) {
			return true; // a ride holds you where you are
		}
		final EntityDimensions size = next.form() == NanoForm.MOB && next.mob().isPresent() ? next.mob().get().dimensions() : next.form().dimensions();
		if (size == null) {
			if (!FormRules.roomToStandUp(player)) {
				player.setPose(net.minecraft.world.entity.Pose.CROUCHING);
			}
			return true;
		}
		final Vec3 room = FormRules.roomFor(player, size);
		if (room == null) {
			if (next.form() == NanoForm.BOAT) {
				counters(player).boatRetry = player.tickCount + BOAT_RETRY; // a channel too narrow for a boat: you just swim
			} else {
				player.sendOverlayMessage(Txt.t("nano_server.no_room_to_change_shape", "No room to change shape here"));
			}
			return false;
		}
		if (room.distanceToSqr(player.position()) > 1.0E-10) {
			player.connection.teleport(new net.minecraft.world.entity.PositionMoveRotation(room, Vec3.ZERO, 0.0F, 0.0F),
				net.minecraft.world.entity.Relative.union(net.minecraft.world.entity.Relative.DELTA, net.minecraft.world.entity.Relative.ROTATION));
		}
		return true;
	}

	/** The sound of changing form (everyone nearby hears it). */
	private static void formSound(final ServerPlayer player, final NanoForm from, final NanoForm to) {
		switch (to) {
			// (the everyday ones are quieter: they happen all the time while moving about)
			case GLIDER -> play(player, NanoSounds.GLIDE, 0.55F, 0.95F + player.getRandom().nextFloat() * 0.1F);
			case CLIMB -> play(player, NanoSounds.GRAB, 0.5F, 0.9F + player.getRandom().nextFloat() * 0.2F);
			case BALL -> play(player, NanoSounds.SHIFT, 0.5F, 1.22F + player.getRandom().nextFloat() * 0.1F);
			case SWARM -> play(player, NanoSounds.SCATTER, 0.85F, 0.95F + player.getRandom().nextFloat() * 0.1F);
			case WALL -> play(player, NanoSounds.WALL_UP, 0.85F, 0.95F + player.getRandom().nextFloat() * 0.1F);
			case BRIDGE -> play(player, NanoSounds.WALL_UP, 0.8F, 0.8F + player.getRandom().nextFloat() * 0.08F);
			case SAY -> play(player, NanoSounds.SCATTER, 0.8F, 1.25F + player.getRandom().nextFloat() * 0.1F);
			case THRUST -> play(player, NanoSounds.THRUST_START, 0.9F, 0.95F + player.getRandom().nextFloat() * 0.1F);
			case GRAPPLE -> {
				// (the arm shooting out has its own sound, played when it fires)
			}
			case HUMAN -> {
				if (from == NanoForm.GRAPPLE) {
					play(player, NanoSounds.GRAPPLE_RELEASE, 0.75F, 0.95F + player.getRandom().nextFloat() * 0.1F);
				} else if (from == NanoForm.THRUST) {
					play(player, NanoSounds.THRUST_STOP, 0.8F, 0.95F + player.getRandom().nextFloat() * 0.1F);
				} else if (from == NanoForm.SWARM || from == NanoForm.WALL || from == NanoForm.BRIDGE || from == NanoForm.SAY) {
					play(player, NanoSounds.GATHER, 0.85F, from == NanoForm.WALL ? 1.1F : 0.95F + player.getRandom().nextFloat() * 0.1F);
				} else if (from == NanoForm.CLIMB) {
					play(player, NanoSounds.STRAND, 0.4F, 0.8F);
				} else if (from != NanoForm.GLIDER && from != NanoForm.CUSHION) {
					play(player, NanoSounds.SHIFT, 0.4F, 1.15F);
				}
			}
			default -> play(player, NanoSounds.SHIFT, 0.8F, 0.92F + player.getRandom().nextFloat() * 0.16F);
		}
	}

	private static void play(final ServerPlayer player, final SoundEvent sound, final float volume, final float pitch) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	/** Getting hurt knocks cubes off (crack), and dying powers the nanites down. */
	private static void hurtSounds() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
			!(entity instanceof ServerPlayer player && wallTakesHit(player, source, amount)) && !PlatformRiders.softly(entity, source));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
			if (source.getEntity() instanceof ServerPlayer attacker && entity instanceof Mob hit) {
				final MobCopy copy = MobCopyRules.copying(attacker);
				if (copy != null && copy.type() == hit.getType()) {
					MobCopyRules.expose(attacker, hit); // you hit one of "your own": that one knows it's you now
				}
			}
			if (entity instanceof ServerPlayer player && !blocked && damageTaken > 0.0F && entity.isAlive()
				&& NanoAttachments.get(player).absorbed() && NanoAttachments.get(player).form() != NanoForm.BLOCK
				&& NanoAttachments.get(player).form() != NanoForm.MOB) {
				play(player, NanoSounds.HIT, 0.7F, 0.9F + player.getRandom().nextFloat() * 0.25F);
				chargeUp(player, source, damageTaken);
				if (NanoAttachments.get(player).form() == NanoForm.SAY) {
					// a hit knocks the letters apart: back into your body
					setForm(player, NanoAttachments.get(player).withForm(NanoForm.HUMAN));
				}
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer player) {
				takeDown(player);
				DecoyPower.end(player.level().getServer(), player.getUUID(), DecoyPower.Ending.GONE);
				if (NanoAttachments.get(player).absorbed()) {
					play(player, NanoSounds.POWER_DOWN, 1.0F, 1.0F);
				}
			}
		});
	}

	private static boolean stepBack(final ServerPlayer player) {
		Vec3 room = FormRules.standClose(player, 0.15);
		if (room == null) {
			return false;
		}

		player.connection.teleport(new PositionMoveRotation(room, Vec3.ZERO, 0.0F, 0.0F), Relative.union(Relative.DELTA, Relative.ROTATION));
		return true;
	}

	/** Is there a gap in front that a crouching player can't fit through but a squeezed one can? */
	private static boolean gapAhead(final ServerPlayer player) {
		final Vec3 look = Vec3.directionFromRotation(0.0F, player.getYRot());
		final Vec3 ahead = player.position().add(look.scale(0.55));
		final EntityDimensions squeezed = NanoForm.SQUEEZE.dimensions();
		final AABB small = squeezed.makeBoundingBox(ahead).deflate(1.0E-3);
		final AABB crouch = EntityDimensions.scalable(0.6F, 1.5F).makeBoundingBox(ahead).deflate(1.0E-3);
		return player.level().noCollision(player, small) && !player.level().noCollision(player, crouch);
	}

	private static Counters counters(final ServerPlayer player) {
		return COUNTERS.computeIfAbsent(player.getUUID(), uuid -> new Counters());
	}

	private static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, path);
	}
}
