package nanotechbody.form;

import nanotechbody.NanotechBody;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;

/** The per-player nanite state, stored on the player and synced to everyone nearby. */
public final class NanoAttachments {
	private NanoAttachments() {
	}

	public static final AttachmentType<NanoState> STATE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "state"),
		builder -> builder
			.initializer(() -> NanoState.DEFAULT)
			.persistent(NanoState.CODEC)
			.copyOnDeath()
			.syncWith(NanoState.STREAM_CODEC, AttachmentSyncPredicate.all())
	);

	/**
	 * Kinetic charge: how much hit energy the nanites are holding (0 to KineticRules.MAX, half hearts), synced so everyone
	 * sees the glow. Gone on death.
	 */
	public static final AttachmentType<Integer> CHARGE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "charge"),
		builder -> builder
			.initializer(() -> 0)
			.persistent(com.mojang.serialization.Codec.INT)
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
	);

	/**
	 * Nanite energy (see EnergyRules): what's left in the pool, kept when you log out, and sent only to its owner (for the
	 * bar on their screen). Full to begin with, and full again after dying.
	 */
	public static final AttachmentType<Float> ENERGY = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "energy"),
		builder -> builder
			.initializer(() -> EnergyRules.MAX)
			.persistent(com.mojang.serialization.Codec.FLOAT)
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly())
	);

	public static float energy(final Player player) {
		final Float energy = player.getAttached(ENERGY);
		return energy != null ? energy : EnergyRules.MAX;
	}

	public static void setEnergy(final Player player, final float energy) {
		final float clamped = Math.max(0.0F, Math.min(EnergyRules.top(player), energy));
		if (Math.abs(clamped - energy(player)) > 1.0E-4F || player.getAttached(ENERGY) == null) {
			player.setAttached(ENERGY, clamped);
		}
	}

	/**
	 * Where you came into each world (1.12.0, by the world's id): in the Nether that's the portal back, which the scan
	 * points to as home there (see server HomeServer). Kept when you log out, and after dying.
	 */
	public static final AttachmentType<java.util.Map<String, net.minecraft.core.BlockPos>> WAY_BACK = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "way_back"),
		builder -> builder
			.persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, net.minecraft.core.BlockPos.CODEC))
			.copyOnDeath()
	);

	/**
	 * (1.33.1) The Hives and Lost Signals this player's Swarm Compass passes over: beaten, or skipped for another one (each a
	 * chunk's x and z, in its world: see gadget.SwarmSense). Kept when you log out, and after dying.
	 */
	public static final AttachmentType<java.util.List<net.minecraft.core.GlobalPos>> COMPASS_PASSED = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "compass_passed"),
		builder -> builder
			.persistent(net.minecraft.core.GlobalPos.CODEC.listOf())
			.copyOnDeath()
	);

	/** On the overworld (1.13.0): every Nanite Cocoon in the world, by its owner's id (see server CocoonServer). */
	public static final AttachmentType<java.util.Map<String, java.util.List<net.minecraft.core.GlobalPos>>> COCOONS_WORLD = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "cocoons_world"),
		builder -> builder.persistent(com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING,
			net.minecraft.core.GlobalPos.CODEC.listOf()))
	);
	/** Your own Nanite Cocoons (1.13.0): a copy of the world's list, for your game (the energy bar, the scan, home). */
	public static final AttachmentType<java.util.List<net.minecraft.core.GlobalPos>> COCOONS = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "cocoons"),
		builder -> builder
			.copyOnDeath()
			.syncWith(net.minecraft.core.GlobalPos.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list(8)), AttachmentSyncPredicate.targetOnly())
	);

	/**
	 * Overcharged (1.14.0): struck by lightning with a rod inside you, your energy went past its ceiling (see
	 * LightningRodServer). Sent to everyone (the sparks over your cubes), not kept when you log out.
	 */
	public static final AttachmentType<Boolean> OVERCHARGED = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "overcharged"),
		builder -> builder.syncWith(net.minecraft.network.codec.ByteBufCodecs.BOOL, AttachmentSyncPredicate.all())
	);

	public static boolean overcharged(final Player player) {
		return Boolean.TRUE.equals(player.getAttached(OVERCHARGED));
	}

	/**
	 * (1.27.0) Riding the Lattice as a swarm (see LatticeRideRules): the world says so, and both sides let you through
	 * Lattice while it does. Sent to you alone, not kept when you log out.
	 */
	public static final AttachmentType<Boolean> LATTICE_RIDE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "lattice_ride"),
		builder -> builder.syncWith(net.minecraft.network.codec.ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly())
	);

	public static boolean latticeRiding(final Player player) {
		return Boolean.TRUE.equals(player.getAttached(LATTICE_RIDE));
	}

	/**
	 * The upgrades fed to your nanites (1.14.0, packed: see Upgrades): kept when you log out and after dying, sent to you
	 * alone, and carried on the Nanites item while they're out of you.
	 */
	public static final AttachmentType<Integer> UPGRADES = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "upgrades"),
		builder -> builder
			.persistent(com.mojang.serialization.Codec.INT)
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly())
	);

	/** Your markers (1.12.0, see Markers): kept when you log out and after dying, and sent to you alone. */
	public static final AttachmentType<java.util.List<Markers.Marker>> MARKERS = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "markers"),
		builder -> builder
			.persistent(Markers.Marker.CODEC.listOf())
			.copyOnDeath()
			.syncWith(Markers.Marker.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list(Markers.MOST)), AttachmentSyncPredicate.targetOnly())
	);

	/** What you call junk (1.12.0, see server JunkServer): kept, and sent to you alone (the powers screen shows it). */
	public static final AttachmentType<java.util.List<net.minecraft.world.item.Item>> JUNK = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "junk"),
		builder -> builder
			.persistent(net.minecraft.core.registries.BuiltInRegistries.ITEM.byNameCodec().listOf())
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.registry(net.minecraft.core.registries.Registries.ITEM)
				.apply(net.minecraft.network.codec.ByteBufCodecs.list(9)), AttachmentSyncPredicate.targetOnly())
	);

	/**
	 * What your nanites pick up, leave and eat (1.19.5, see pickup PickupFilter): kept, and sent to you alone (the pickup
	 * screen shows it). Until it's set, the junk kinds above stand in as what's eaten.
	 */
	public static final AttachmentType<nanotechbody.pickup.PickupFilter> PICKUP = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "pickup"),
		builder -> builder
			.persistent(nanotechbody.pickup.PickupFilter.CODEC)
			.copyOnDeath()
			.syncWith(nanotechbody.pickup.PickupFilter.STREAM_CODEC, AttachmentSyncPredicate.targetOnly())
	);

	/** On the overworld: the world's settings flags (WorldPowers.FREE_PLAY, NO_STARTER), kept with the world. */
	public static final AttachmentType<Integer> WORLD_FLAGS = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "world_flags"),
		builder -> builder.initializer(() -> 0).persistent(com.mojang.serialization.Codec.INT)
	);

	/** On the overworld: how far the grapple arm reaches in this world (1.16.1, /nanoworld grapple; 0: as usual), kept with the world. */
	public static final AttachmentType<Integer> GRAPPLE_RANGE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "grapple_range"),
		builder -> builder.initializer(() -> 0).persistent(com.mojang.serialization.Codec.INT)
	);

	/** On the overworld: the powers switched off for everyone in this world (see WorldPowers), kept with the world. */
	public static final AttachmentType<Integer> WORLD_OFF = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "world_off"),
		builder -> builder.initializer(() -> 0).persistent(com.mojang.serialization.Codec.INT)
	);
	/** ...and the high half of those switches (1.12.0: the switches became a long). */
	public static final AttachmentType<Integer> WORLD_OFF_HIGH = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "world_off_high"),
		builder -> builder.initializer(() -> 0).persistent(com.mojang.serialization.Codec.INT)
	);

	/** On each dimension (1.10.0): its Nanite Base Protection rod sets and Nanite Beacons (see base.Bases). */
	public static final AttachmentType<nanotechbody.base.BaseData.World> BASES = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "bases"),
		builder -> builder.persistent(nanotechbody.base.BaseData.World.CODEC)
	);

	/** On the overworld (1.10.0): who each base owner has let in, for all their domes. */
	public static final AttachmentType<nanotechbody.base.BaseData.Friends> BASE_FRIENDS = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "base_friends"),
		builder -> builder.persistent(nanotechbody.base.BaseData.Friends.CODEC)
	);

	/** On the overworld (1.10.0): the villages that remember who defended them, and their gifts (see base.VillageDefence). */
	public static final AttachmentType<nanotechbody.base.VillageDefence.Memory> VILLAGE_MEMORY = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "village_memory"),
		builder -> builder.persistent(nanotechbody.base.VillageDefence.Memory.CODEC)
	);

	/** On the overworld (1.10.0): the base limits ops set (see base.BaseLimits), kept with the world. */
	public static final AttachmentType<nanotechbody.base.BaseLimits> BASE_LIMITS = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "base_limits"),
		builder -> builder.persistent(nanotechbody.base.BaseLimits.CODEC)
	);

	/**
	 * The suit's enchantments (see SuitEnchants): kept with your nanites, through death too, and synced to everyone (the
	 * game needs them on both sides, and the suit shimmers with them).
	 */
	public static final AttachmentType<net.minecraft.world.item.enchantment.ItemEnchantments> SUIT_ENCHANTS = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "suit_enchantments"),
		builder -> builder
			.persistent(net.minecraft.world.item.enchantment.ItemEnchantments.CODEC)
			.copyOnDeath()
			.syncWith(net.minecraft.world.item.enchantment.ItemEnchantments.STREAM_CODEC, AttachmentSyncPredicate.all())
	);

	/**
	 * The suit's enchantments switched off (in the power wheel, or left off because they clash with one that's on, see
	 * SuitEnchants): kept and synced the same way. Everything the suit has that isn't on this list is on.
	 */
	public static final AttachmentType<java.util.List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>>> SUIT_OFF =
		AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "suit_enchantments_off"),
			builder -> builder
				.persistent(net.minecraft.world.item.enchantment.Enchantment.CODEC.listOf())
				.copyOnDeath()
				.syncWith(net.minecraft.world.item.enchantment.Enchantment.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()),
					AttachmentSyncPredicate.all())
		);

	/** (1.33.4) The enchantments of your tools (inside you, or carried for the hand to copy) that you've switched off for your hand: see SuitEnchants.toolOff. */
	public static final AttachmentType<java.util.List<net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment>>> TOOL_OFF =
		AttachmentRegistry.create(
			Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "tool_enchantments_off"),
			builder -> builder
				.persistent(net.minecraft.world.item.enchantment.Enchantment.CODEC.listOf())
				.copyOnDeath()
				.syncWith(net.minecraft.world.item.enchantment.Enchantment.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()),
					AttachmentSyncPredicate.all())
		);

	/**
	 * The suit's colors (see SuitColors), as its owner picked them on the powers screen: sent by their game on joining
	 * and whenever they change, and synced to everyone so they all see the same suit. Not saved: it comes back on joining.
	 */
	public static final AttachmentType<Integer> SUIT_COLORS = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "suit_colors"),
		builder -> builder
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
	);

	public static int charge(final Player player) {
		final Integer charge = player.getAttached(CHARGE);
		return charge != null ? charge : 0;
	}

	public static void setCharge(final Player player, final int charge) {
		player.setAttached(CHARGE, Math.max(0, Math.min(KineticRules.MAX, charge)));
	}

	/**
	 * The decoy: on a player, the id of their decoy while it's out (you're see-through until it comes back); on the
	 * decoy itself (a mannequin), the id of the player it's a copy of. Synced so everyone draws both right; not saved
	 * (a decoy never outlasts the session).
	 */
	public static final AttachmentType<Integer> DECOY = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "decoy"),
		builder -> builder.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
	);
	public static final AttachmentType<Integer> DECOY_OF = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "decoy_of"),
		builder -> builder.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
	);

	/**
	 * The Nanites item you absorbed, as it was (its name and whatever else was on it), kept until you take your nanites
	 * out: what comes back is that item, with the suit's enchantments as they are by then (NanitesItem.takenOut). Kept
	 * through death, like the nanites; only the server needs it.
	 */
	public static final AttachmentType<net.minecraft.world.item.ItemStack> ABSORBED_NANITES = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "absorbed_nanites"),
		builder -> builder
			.persistent(net.minecraft.world.item.ItemStack.CODEC)
			.copyOnDeath()
	);

	/**
	 * The nanites' own luck for growing their enchantments toward what's inside them (see UpgradeRules: log10 of "one
	 * in" how many minutes). It goes out with them on their Nanites item, and comes back in.
	 */
	public static final AttachmentType<Float> SUIT_LUCK = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "suit_luck"),
		builder -> builder
			.persistent(com.mojang.serialization.Codec.FLOAT)
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly())
	);

	/**
	 * What your nanites have taken in (see Inside), and its switches: kept when you log out, and sent only to its owner
	 * (their power wheel shows it; nobody else needs what's in your shulker box). Copied over on death: what's inside
	 * has already dropped by then (InsideServer.died), unless the world keeps inventories; the switches always stay.
	 */
	public static final AttachmentType<Inside> INSIDE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "inside"),
		builder -> builder
			.initializer(() -> Inside.EMPTY)
			.persistent(Inside.CODEC)
			.copyOnDeath()
			.syncWith(Inside.STREAM_CODEC, AttachmentSyncPredicate.targetOnly())
	);

	/**
	 * How what's inside you looks (see Inside.look): the things themselves, without what's in them (a shulker box's
	 * contents stay its owner's), sent to everyone who can see you so your body can show them (an elytra's wings...).
	 * Not saved: worked out again from INSIDE whenever that changes, and when you join.
	 */
	public static final AttachmentType<InsideLook> INSIDE_LOOK = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "inside_look"),
		builder -> builder
			.initializer(() -> InsideLook.EMPTY)
			.syncWith(InsideLook.STREAM_CODEC, AttachmentSyncPredicate.all())
	);

	/**
	 * How you look to everyone (see Looks), as picked on the Look page: sent by your game on joining and whenever you
	 * change it, and synced to everyone so they all see the same. Not saved: it comes back on joining.
	 */
	public static final AttachmentType<Integer> LOOKS = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "looks"),
		builder -> builder
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
	);

	/**
	 * (1.23.0) More of how you look to everyone (see LooksMore: the footsteps, and room for more), picked on the Look page:
	 * sent by your game like LOOKS, synced to everyone, not saved.
	 */
	public static final AttachmentType<Integer> LOOKS_MORE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "looks_more"),
		builder -> builder
			.copyOnDeath()
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
	);

	/** Giant and tiny: which size you are (SizeRules), kept when you log out, synced so everyone knows. Back to normal on death. */
	public static final AttachmentType<Integer> SIZE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "size"),
		builder -> builder
			.initializer(() -> 0)
			.persistent(com.mojang.serialization.Codec.INT)
			.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
	);

	public static int size(final Player player) {
		final Integer size = player.getAttached(SIZE);
		return size != null ? size : SizeRules.NORMAL;
	}

	/**
	 * (1.30.0) Sharing energy: on the player giving it, the entity id of the one taking it (see ShareRules). Synced so
	 * everyone sees the stream of cubes between the two; not saved (it stops when you leave).
	 */
	public static final AttachmentType<Integer> SHARING = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "sharing"),
		builder -> builder.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
	);

	/** The entity id of the one this player is sharing energy with, or 0. */
	public static int sharing(final net.minecraft.world.entity.Entity player) {
		final Integer id = player.getAttached(SHARING);
		return id != null ? id : 0;
	}

	/**
	 * (1.30.1) 1 while this player's chill is a shake-loose from The Unbound's spear (see ChillServer.loosen), not the
	 * cold: the same powers stop, but it looks and reads as nanites shaken loose. Synced to everyone (others see it on you).
	 */
	public static final AttachmentType<Integer> LOOSE = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "loose"),
		builder -> builder.syncWith(net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all())
	);

	/** Is this player's chill a shake-loose (The Unbound's spear) rather than the cold? */
	public static boolean loose(final net.minecraft.world.entity.Entity player) {
		final Integer on = player.getAttached(LOOSE);
		return on != null && on != 0;
	}

	/** The entity id of this player's decoy, or 0 if none is out. */
	public static int decoy(final Player player) {
		final Integer id = player.getAttached(DECOY);
		return id != null ? id : 0;
	}

	/** The entity id of the player this is a decoy of, or 0 if it isn't one. */
	public static int decoyOf(final net.minecraft.world.entity.Entity entity) {
		final Integer id = entity.getAttached(DECOY_OF);
		return id != null ? id : 0;
	}

	public static void init() {
		// Loading this class registers the attachment.
	}

	public static NanoState get(final Player player) {
		final NanoState state = player.getAttached(STATE);
		return state != null ? state : NanoState.DEFAULT;
	}

	public static void set(final Player player, final NanoState state) {
		player.setAttached(STATE, state);
	}
}
