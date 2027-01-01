package nanotechbody.server;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import nanotechbody.form.Friendly;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * (1.33.3) The building platform takes along whoever stands on it: friends, pets, animals, villagers, boats, and what lies
 * on it. (Before, it wouldn't go up with anyone on it, slid out from under them, and dropped them hard when it came in.)
 */
final class PlatformRiders {
	/** Creatures the platform came in under, and when (their own age in ticks): they come down as softly as you do. */
	private static final Map<Entity, Integer> DROPPED = new HashMap<>();
	private static final int FALLING = 600;

	private PlatformRiders() {
	}

	/** What can ride: anyone on their own feet, a boat or a minecart, a thing lying there. */
	private static boolean goes(final Entity e) {
		return !e.isSpectator() && !e.isPassenger() && !e.noPhysics
			&& (e instanceof LivingEntity || e instanceof ItemEntity || e instanceof VehicleEntity)
			&& !(e instanceof Player friend && friend.getAbilities().flying);
	}

	/** Is this one over any of these blocks? */
	static boolean over(final Entity e, final Collection<BlockPos> cells) {
		final AABB box = e.getBoundingBox();
		for (BlockPos pos : cells) {
			if (box.maxX > pos.getX() && box.minX < pos.getX() + 1.0 && box.maxZ > pos.getZ() && box.minZ < pos.getZ() + 1.0) {
				return true;
			}
		}
		return false;
	}

	/** Everyone and everything standing or lying on these blocks, beside you. */
	static List<Entity> on(final ServerPlayer player, final Collection<BlockPos> cells) {
		if (cells.isEmpty()) {
			return List.of();
		}
		AABB all = null;
		for (BlockPos pos : cells) {
			final AABB top = new AABB(pos).move(0.0, 0.9, 0.0);
			all = all == null ? top : all.minmax(top);
		}
		final double low = all.minY;
		return new ArrayList<>(player.level().getEntities(player, all, e -> goes(e) && e.getY() >= low && e.getY() < low + 0.8 && over(e, cells)));
	}

	/** Raised on the ground: whoever stands right there comes up with you (no monsters, and only with room over their heads). */
	static List<Entity> lifts(final ServerPlayer player, final BlockPos middle) {
		return new ArrayList<>(player.level().getEntities(player, new AABB(middle).inflate(1.0, 0.0, 1.0),
			e -> goes(e) && !Friendly.hostile(e, player) && (e instanceof ItemEntity || room(e, 0.0, middle.getY() + 1.0 - e.getY(), 0.0))));
	}

	/**
	 * Whoever doesn't come along (a monster, most likely the one you're getting away from) is pushed off the spot, over the
	 * nearest edge that has room. (Before, a zombie right at you meant there was no room for a platform.)
	 */
	static void shoveOff(final ServerPlayer player, final BlockPos middle, final Collection<Entity> riders) {
		final AABB spot = new AABB(middle).inflate(1.0, 0.0, 1.0);
		for (Entity e : player.level().getEntities(player, spot, e -> e instanceof LivingEntity && goes(e) && !(e instanceof Player) && !riders.contains(e))) {
			final AABB box = e.getBoundingBox();
			final List<Vec3> ways = new ArrayList<>(List.of(new Vec3(spot.maxX - box.minX + 0.05, 0.0, 0.0), new Vec3(spot.minX - box.maxX - 0.05, 0.0, 0.0),
				new Vec3(0.0, 0.0, spot.maxZ - box.minZ + 0.05), new Vec3(0.0, 0.0, spot.minZ - box.maxZ - 0.05)));
			ways.sort(Comparator.comparingDouble(Vec3::lengthSqr));
			for (Vec3 way : ways) {
				if (room(e, way.x, 0.0, way.z)) {
					carry(e, way.x, 0.0, way.z);
					final Vec3 push = way.normalize().scale(0.25);
					e.push(push.x, 0.1, push.z);
					break;
				}
			}
		}
	}

	/** Is there room for this one (and whoever sits on it) that much further on? */
	static boolean room(final Entity e, final double x, final double y, final double z) {
		return e.getSelfAndPassengers().allMatch(one -> one.level().noCollision(one, one.getBoundingBox().deflate(1.0E-3).move(x, y, z)));
	}

	/** Is this one of them, or sitting on one of them? */
	static boolean among(final Entity e, final Collection<Entity> riders) {
		return riders.contains(e) || riders.contains(e.getRootVehicle());
	}

	/** Takes this one along (a player moves themselves: their own game is told how far). */
	static void carry(final Entity e, final double x, final double y, final double z) {
		if (e instanceof ServerPlayer friend) {
			Put.by(friend, x, y, z);
		} else {
			e.teleportTo(e.getX() + x, e.getY() + y, e.getZ() + z);
		}
		if (y > 0.0) {
			up(e);
		}
	}

	/**
	 * (1.33.8) This one came up with the platform: told to everybody around, whose games would slide them to where they are now
	 * in three ticks (meanwhile they'd stand in the platform).
	 */
	static void up(final Entity e) {
		if (e.level() instanceof net.minecraft.server.level.ServerLevel level) {
			nanotechbody.seed.SeedServer.effect(level, BlockPos.containing(e.getX(), e.getY() + 1.0E-3, e.getZ()), nanotechbody.seed.SeedPayloads.Effect.LIFTED, e.getId());
		}
	}

	/**
	 * The blocks that changed, shown to whoever stands there before they're moved: the world would only tell their games a tick
	 * later, and until then they'd sink into them (and be put back up, their look with them).
	 */
	static void showNow(final ServerPlayer player, final Collection<Entity> riders, final Collection<BlockPos> cells) {
		final List<ServerPlayer> there = new ArrayList<>(List.of(player));
		for (Entity e : riders) {
			e.getSelfAndPassengers().forEach(one -> {
				if (one instanceof ServerPlayer friend) {
					there.add(friend);
				}
			});
		}
		for (ServerPlayer one : there) {
			for (BlockPos pos : cells) {
				one.connection.send(new ClientboundBlockUpdatePacket(one.level(), pos));
			}
		}
	}

	/** The platform came in under this one. */
	static void drop(final Entity e) {
		if (e instanceof LivingEntity) {
			DROPPED.put(e, e.tickCount);
		}
	}

	/** Falling off a platform that came in doesn't hurt. */
	static boolean softly(final Entity e, final DamageSource source) {
		return !DROPPED.isEmpty() && source.is(DamageTypeTags.IS_FALL) && DROPPED.containsKey(e);
	}

	static void tick() {
		if (!DROPPED.isEmpty()) {
			DROPPED.entrySet().removeIf(one -> {
				final Entity e = one.getKey();
				final int since = e.tickCount - one.getValue();
				return e.isRemoved() || since > FALLING || since > 10 && (e.onGround() || e.isInWater());
			});
		}
	}
}
