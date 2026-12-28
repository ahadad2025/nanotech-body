package nanotechbody.client.look;

import nanotechbody.NanoMath;
import java.util.List;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.net.NanoPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Riding your bridge's wave (1.8.0): the bridge goes out, and you are the crest of a wave running along it. Forward and
 * back move you along it, faster than a sprint, and you can't fall off its sides; at either end you step off onto the
 * ground there; jump pops you out, standing on it (walk it as before). Behind you it rolls up (the world does that, see
 * NanoServer.rollUp). The view sits just behind and above the crest, the mouse free to look around (unless the wave
 * view is switched off: then it's plain first person).
 *
 * Your own game moves you (the way it moves you when you walk), so it's as smooth as walking, even on a slow server.
 */
public final class BridgeRide {
	private BridgeRide() {
	}

	/** How fast the wave carries you (blocks a tick): 9 a second, past a sprint (5.6). */
	public static final double SPEED = 0.45;
	/** Riptide in the rain (1.9.0): a rolling wave of rain water, faster still (12 a second). */
	public static final double RAIN_SPEED = 0.6;
	/** How quickly it gets up to speed and slows down (the share of the gap closed each tick). */
	private static final double EASE = 0.3;
	/** How far behind the crest the view sits, and how far above your eyes (blocks). */
	private static final double VIEW_BACK = 4.2;
	private static final double VIEW_UP = 1.3;

	private static final class Ride {
		final Vec3 start;
		final double dirX;
		final double dirZ;
		final double length;
		final List<BlockPos> blocks;
		double t;
		double speed;
		boolean riding = true;

		Ride(final NanoPayloads.BridgeRide payload, final Vec3 at) {
			this.start = payload.start();
			this.dirX = payload.dirX();
			this.dirZ = payload.dirZ();
			this.length = payload.length();
			this.blocks = payload.blocks();
			this.t = nanotechbody.NanoMath.clamp((at.x - this.start.x) * this.dirX + (at.z - this.start.z) * this.dirZ, 0.0, this.length);
		}
	}

	private static @Nullable Ride ride;
	/** The view's height, eased (so going up and down the bridge's steps is smooth). */
	private static double viewY = Double.NaN;
	private static long lastNanos;

	/** The world raised your bridge: ride it. */
	public static void received(final Minecraft minecraft, final NanoPayloads.BridgeRide payload) {
		if (minecraft.player != null) {
			ride = new Ride(payload, minecraft.player.position());
			viewY = Double.NaN;
		}
	}

	/** Riding the wave right now? */
	public static boolean riding(final @Nullable Entity entity) {
		if (ride == null || !ride.riding || !(entity instanceof LocalPlayer player)) {
			return false;
		}
		final NanoState state = NanoAttachments.get(player);
		if (state.form() != NanoForm.BRIDGE || !state.absorbed() || player.isPassenger() || player.isSpectator()) {
			ride = null;
			return false;
		}
		return true;
	}

	/** (For the tests) how far along it you are, -1 if not riding. */
	public static double along() {
		return ride == null || !ride.riding ? -1.0 : ride.t;
	}

	/**
	 * Instead of walking, while riding: along the bridge with forward and back. Returns false when this tick should be
	 * the usual walk instead (you just popped out with jump: the jump goes ahead).
	 */
	public static boolean travel(final LocalPlayer player) {
		final Ride r = ride;
		if (r == null) {
			return false;
		}
		final net.minecraft.world.entity.player.Input keys = player.input.keyPresses;
		if (keys.jump()) {
			stand(r);
			return false;
		}
		// moved off the wave by something else (sent somewhere by a command, say): no longer riding it
		final double offX = player.getX() - (r.start.x + r.dirX * r.t);
		final double offZ = player.getZ() - (r.start.z + r.dirZ * r.t);
		if (offX * offX + offZ * offZ > 1.2 * 1.2) {
			stand(r);
			return false;
		}
		final double fast = nanotechbody.form.RiptideRules.on(player) && nanotechbody.form.RiptideRules.inRain(player) ? RAIN_SPEED : SPEED;
		final double want = keys.forward() == keys.backward() ? 0.0 : keys.forward() ? fast : -fast;
		r.speed += (want - r.speed) * EASE;
		if (want == 0.0 && Math.abs(r.speed) < 0.004) {
			r.speed = 0.0;
		}
		double t = r.t + r.speed;
		// at either end, still pushing that way: off onto the ground there
		if (t >= r.length && want > 0.0 || t <= 0.0 && want < 0.0) {
			final double off = t >= r.length ? r.length + 0.8 : -0.6;
			final double x = r.start.x + r.dirX * off;
			final double z = r.start.z + r.dirZ * off;
			final double y = ground(player, x, z);
			if (!Double.isNaN(y)) {
				player.move(MoverType.SELF, new Vec3(x - player.getX(), y - player.getY() - 0.02, z - player.getZ()));
				player.setDeltaMovement(Vec3.ZERO);
				stand(r);
				return true;
			}
		}
		t = nanotechbody.NanoMath.clamp(t, 0.0, r.length);
		final double x = r.start.x + r.dirX * t;
		final double z = r.start.z + r.dirZ * t;
		final double y = ground(player, x, z);
		if (Double.isNaN(y)) {
			r.speed = 0.0; // (nothing there: rolled up behind you, say)
			player.setDeltaMovement(Vec3.ZERO);
			return true;
		}
		r.t = t;
		player.move(MoverType.SELF, new Vec3(x - player.getX(), y - player.getY() - 0.02, z - player.getZ()));
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		return true;
	}

	/** Popped out: standing on the bridge (walking it), and the world told. */
	private static void stand(final Ride r) {
		r.riding = false;
		NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.BRIDGE_STAND));
	}

	/**
	 * The top of whatever's under you at x, z (the highest under any part of your feet), within a step up or down of
	 * where you are; NaN for nothing there.
	 */
	private static double ground(final LocalPlayer player, final double x, final double z) {
		final double half = player.getBbWidth() / 2.0 - 0.01;
		double best = Double.NaN;
		final int top = Mth.floor(player.getY() + 1.2);
		final int bottom = Mth.floor(player.getY() - 1.6);
		for (int bx = Mth.floor(x - half); bx <= Mth.floor(x + half); bx++) {
			for (int bz = Mth.floor(z - half); bz <= Mth.floor(z + half); bz++) {
				for (int by = top; by >= bottom; by--) {
					final BlockPos pos = new BlockPos(bx, by, bz);
					final BlockState state = player.level().getBlockState(pos);
					final VoxelShape shape = state.getCollisionShape(player.level(), pos);
					if (!shape.isEmpty()) {
						final double surface = by + shape.max(net.minecraft.core.Direction.Axis.Y);
						if (surface <= player.getY() + 1.2) {
							// (only somewhere you'd fit: not a ledge inside a wall that goes on up)
							final BlockPos above = pos.above();
							if (player.level().getBlockState(above).getCollisionShape(player.level(), above).isEmpty()) {
								best = Double.isNaN(best) ? surface : Math.max(best, surface);
							}
							break;
						}
					}
				}
			}
		}
		return best;
	}

	/**
	 * The view while riding: just behind and above the crest, looking where you look (the horizon level), eased up and
	 * down the steps. Null when it's the usual view.
	 */
	public static @Nullable Vec3 view(final @Nullable Entity entity, final Vec3 eyes, final float yaw) {
		final long now = System.nanoTime();
		final double dt = lastNanos == 0L ? 0.0 : Math.min(0.1, (now - lastNanos) / 1.0E9);
		lastNanos = now;
		if (!NanoSettings.enabled || !NanoSettings.waveView || !riding(entity)) {
			viewY = Double.NaN;
			return null;
		}
		viewY = Double.isNaN(viewY) ? eyes.y : viewY + (eyes.y - viewY) * (1.0 - Math.exp(-dt * 10.0));
		final double fx = -Mth.sin(yaw * Mth.DEG_TO_RAD);
		final double fz = Mth.cos(yaw * Mth.DEG_TO_RAD);
		final Vec3 from = new Vec3(eyes.x, viewY + 0.4, eyes.z);
		final Vec3 want = new Vec3(eyes.x - fx * VIEW_BACK, viewY + VIEW_UP, eyes.z - fz * VIEW_BACK);
		final HitResult hit = entity.level().clip(new ClipContext(from, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
		if (hit.getType() == HitResult.Type.MISS) {
			return want;
		}
		final Vec3 to = hit.getLocation();
		final Vec3 back = to.subtract(from);
		final double room = Math.max(0.0, back.length() - 0.25);
		return back.lengthSqr() < 1.0E-6 ? from : from.add(back.normalize().scale(room));
	}
}
