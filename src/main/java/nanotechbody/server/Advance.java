package nanotechbody.server;

import nanotechbody.NanotechBody;
import nanotechbody.mob.NaniteMobs;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/**
 * The Nanotech Body advancements tab (1.11.0): the ones the game can't see for itself ("impossible" criteria in their
 * files) are given here, where they happen. Everything in it gives a little experience, never items.
 */
public final class Advance {
	private Advance() {
	}

	private static Identifier id(final String name) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanotech/" + name);
	}

	/** Gives this player that advancement (all that's left of it), if it isn't done already. */
	public static void award(final ServerPlayer player, final String name) {
		final AdvancementHolder holder = player.level().getServer().getAdvancements().get(id(name));
		if (holder == null) {
			return;
		}
		final AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
		if (progress.isDone()) {
			return;
		}
		for (String criterion : progress.getRemainingCriteria()) {
			player.getAdvancements().award(holder, criterion);
		}
	}

	/** Has this player done that one? */
	public static boolean done(final ServerPlayer player, final String name) {
		final AdvancementHolder holder = player.level().getServer().getAdvancements().get(id(name));
		return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
	}

	/** The challenges (design 12), each unlocking a nanite colour; "All of it" is every other one. */
	public static final java.util.List<String> CHALLENGES = java.util.List.of("three_point_landing", "frequent_flyer", "diamond_sense",
		"bridge_over_troubled_water", "moo", "just_a_block", "full_charge", "hold_the_line", "night_watch", "struck");

	/** A challenge done: and if that was the last of them, "All of it" too. */
	public static void challenge(final ServerPlayer player, final String name) {
		if (done(player, name)) {
			return;
		}
		award(player, name);
		if (CHALLENGES.stream().allMatch(other -> done(player, other))) {
			award(player, "all_of_it");
		}
	}

	/** What each player is in the middle of, for the challenges that take a while. */
	private static final class Going {
		/** Flying on thrusters and the glider: where you were a tick ago, and how far since you last touched the ground. */
		net.minecraft.world.phys.@org.jspecify.annotations.Nullable Vec3 last;
		double flown;
		/** Riding your own bridge's wave over water: how far. */
		double overWater;
		/** The last scan: when (game ticks) and where. */
		long scannedAt = -10000L;
		net.minecraft.core.BlockPos scannedFrom = net.minecraft.core.BlockPos.ZERO;
		/** Damage your shield wall has soaked since you raised it. */
		float wallSoaked;
	}

	private static final java.util.Map<java.util.UUID, Going> GOING = new java.util.HashMap<>();

	private static Going going(final ServerPlayer player) {
		return GOING.computeIfAbsent(player.getUUID(), k -> new Going());
	}

	/** A scan pulse went out (see NanoServer): ore mined within 10 seconds of it counts for "Diamond sense". */
	public static void scanned(final ServerPlayer player) {
		final Going going = going(player);
		going.scannedAt = player.level().getGameTime();
		going.scannedFrom = player.blockPosition();
	}

	/** A shield wall went up: it starts counting what it soaks from nothing. */
	public static void wallRaised(final ServerPlayer player) {
		going(player).wallSoaked = 0.0F;
	}

	/** The shield wall soaked a hit: 20 damage stopped by one wall is "Hold the line". */
	public static void wallSoaked(final ServerPlayer player, final float damage) {
		final Going going = going(player);
		going.wallSoaked += damage;
		if (going.wallSoaked >= 20.0F) {
			challenge(player, "hold_the_line");
		}
	}

	/** A superhero landing: from 50 blocks or more, "Three-point landing". */
	public static void landed(final ServerPlayer player, final double fallDistance) {
		if (fallDistance >= 50.0) {
			challenge(player, "three_point_landing");
		}
	}

	/** A kinetic blast: at full charge, "Full charge". */
	public static void blasted(final ServerPlayer player, final int charge) {
		if (charge >= nanotechbody.form.KineticRules.MAX) {
			challenge(player, "full_charge");
		}
	}

	/** A new form (see NanoServer.setForm): a cow copy is "Moo". */
	public static void became(final ServerPlayer player, final nanotechbody.form.NanoState state) {
		if (state.form() == nanotechbody.form.NanoForm.MOB && state.mob().isPresent()
			&& state.mob().get().type() == net.minecraft.world.entity.EntityTypes.COW) {
			challenge(player, "moo");
		}
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Advance::tick);
		net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, entity) -> {
			if (player instanceof ServerPlayer miner && (state.is(net.minecraft.world.level.block.Blocks.DIAMOND_ORE) || state.is(net.minecraft.world.level.block.Blocks.DEEPSLATE_DIAMOND_ORE))) {
				final Going going = going(miner);
				// (the scan shows diamonds within 8 blocks of where it went out: see the scan's ranges)
				if (level.getGameTime() - going.scannedAt <= 200L && pos.distSqr(going.scannedFrom) <= 9 * 9) {
					challenge(miner, "diamond_sense");
				}
			}
		});
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> GOING.remove(handler.getPlayer().getUUID()));
	}

	private static void tick(final MinecraftServer server) {
		final boolean slow = server.getTickCount() % 40 == 0;
		final boolean often = server.getTickCount() % 10 == 0;
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isSpectator()) {
				continue;
			}
			// meeting a nanite mob opens the tab too (it shows once you've seen one up close, like holding copper does)
			if (slow && !done(player, "root")
				&& !player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(12.0), NaniteMobs::is).isEmpty()) {
				award(player, "root");
			}
			// (1.25.0) into the Nanite Bloom (it opens the tab too: the Bloom is full of nanite creatures)
			if (slow && !done(player, "into_the_bloom") && player.level().getBiome(player.blockPosition()).is(nanotechbody.bloom.BloomKeys.BIOME)) {
				award(player, "root");
				award(player, "into_the_bloom");
			}
			// (1.28.0) down into the Deep Bloom
			if (slow && !done(player, "deep_bloom") && player.level().getBiome(player.blockPosition()).is(nanotechbody.bloom.BloomKeys.DEEP)) {
				award(player, "root");
				award(player, "deep_bloom");
			}
			final nanotechbody.form.NanoState state = nanotechbody.form.NanoAttachments.get(player);
			if (!state.absorbed()) {
				continue;
			}
			final Going going = going(player);
			final net.minecraft.world.phys.Vec3 now = player.position();
			// "Frequent flyer": 1,000 blocks on thrusters and the glider without touching the ground (another form in the
			// air doesn't count, but doesn't start it over either)
			if (player.onGround() || player.isInWater() || player.isPassenger()) {
				going.flown = 0.0;
			} else if ((state.form() == nanotechbody.form.NanoForm.THRUST || state.form() == nanotechbody.form.NanoForm.GLIDER) && going.last != null
				&& going.last.distanceToSqr(now) < 100.0) {
				going.flown += going.last.distanceTo(now);
				if (going.flown >= 1000.0) {
					challenge(player, "frequent_flyer");
				}
			}
			// "Bridge over troubled water": riding your own bridge's wave with water under it, 12 blocks of it
			if (state.form() == nanotechbody.form.NanoForm.BRIDGE && going.last != null && going.last.distanceToSqr(now) < 100.0) {
				final net.minecraft.core.BlockPos under = player.blockPosition().below();
				if (player.level().getBlockState(under).is(nanotechbody.block.NanoBlocks.NANITE)
					&& (player.level().getFluidState(under.below()).is(net.minecraft.tags.FluidTags.WATER)
					|| player.level().getFluidState(under.below(2)).is(net.minecraft.tags.FluidTags.WATER))) {
					going.overWater += going.last.subtract(now).horizontalDistance();
					if (going.overWater >= 12.0) {
						challenge(player, "bridge_over_troubled_water");
					}
				}
			} else {
				going.overWater = 0.0;
			}
			going.last = now;
			// "Just a block": a hostile mob within 3 blocks while you're disguised as a block
			if (often && state.form() == nanotechbody.form.NanoForm.BLOCK && !player.level().getEntitiesOfClass(Mob.class,
				player.getBoundingBox().inflate(3.0), mob -> mob instanceof net.minecraft.world.entity.monster.Enemy && mob.isAlive()).isEmpty()) {
				challenge(player, "just_a_block");
			}
		}
	}
}
