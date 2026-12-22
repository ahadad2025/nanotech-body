package nanotechbody.test;

import nanotechbody.form.GrappleHold;
import nanotechbody.form.GrappleRules;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * (1.32.0) Plays swinging on the grapple arm the way a person would, a tick at a time: runs and jumps, holds the button down
 * once it's falling, steers round what's ahead, and lets go on the way up past the spot. For tests and for filming.
 */
@SuppressWarnings("UnstableApiUsage")
final class Swinger {
	/** The way to go (a yaw, degrees), and how it looks up or down (a pitch). */
	float heading;
	float pitch = -6.0F;
	/** It lets go once it's climbing this steeply (its rise a block along), or once it's slowing down on the way up. */
	double steep = 0.75;
	/** How it's gone so far. */
	int swings;
	int grounds;
	int bumps;
	int ticks;
	double fastest;
	double highest = -1.0E9;
	double leap;
	boolean holding;
	private int since = 100;
	private int jumped = -100;
	private boolean wasOn = true;
	private double before;
	private @org.jspecify.annotations.Nullable Vec3 last;

	Swinger(final float heading) {
		this.heading = heading;
	}

	/** One tick's play (call it before the tick). */
	void tick(final ClientGameTestContext context) {
		this.ticks++;
		this.since++;
		final double[] v = new double[4];
		final boolean[] is = new boolean[4];
		context.runOnClient(client -> {
			final LocalPlayer me = client.player;
			final Vec3 d = me.getDeltaMovement();
			v[0] = d.y;
			v[1] = d.horizontalDistance();
			v[2] = me.getY();
			is[0] = me.onGround() || me.isInWater();
			is[1] = me.horizontalCollision;
			final GrappleHold hold = GrappleRules.hold(me);
			final Vec3 anchor = hold == null ? null : GrappleRules.anchor(me.level(), hold);
			is[2] = anchor != null && me.position().subtract(anchor).dot(new Vec3(d.x, 0.0, d.z)) > 0.0; // past under it
			if (this.last != null) {
				this.leap = Math.max(this.leap, me.position().distanceTo(this.last));
			}
			this.last = me.position();
			final float turn = Mth.wrapDegrees(this.steer(me) - me.getYRot());
			me.setYRot(me.getYRot() + Math.clamp(turn, -7.0F, 7.0F));
			me.setXRot(me.getXRot() + Math.clamp(this.pitch - me.getXRot(), -3.0F, 3.0F));
		});
		this.fastest = Math.max(this.fastest, Math.hypot(v[0], v[1]));
		this.highest = Math.max(this.highest, v[2]);
		if (is[0] && !this.wasOn) {
			this.grounds++;
		}
		if (is[1]) {
			this.bumps++;
		}
		this.wasOn = is[0];
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		if (this.holding) {
			final boolean up = is[2] && v[0] > 0.12 && (v[0] > v[1] * this.steep || v[0] < this.before - 0.02);
			if (this.since > 6 && up || is[0] && this.since > 14 || this.since > 70) {
				context.getInput().releaseKey(options -> options.keyUse);
				this.holding = false;
				this.since = 0;
				this.swings++;
			}
		} else if (is[0]) {
			if (this.ticks - this.jumped > 10) {
				context.getInput().holdKeyFor(options -> options.keyJump, 1);
				this.jumped = this.ticks;
			}
		} else if (v[0] < 0.1 && this.since > 2) {
			context.getInput().holdKey(options -> options.keyUse);
			this.holding = true;
			this.since = 0;
		}
		this.before = v[0];
	}

	/** The way to look: about the way to go, round whatever's in the way for the next 18 blocks. */
	private float steer(final LocalPlayer me) {
		float best = this.heading;
		double least = Double.MAX_VALUE;
		for (int k = -9; k <= 9; k++) {
			final float way = this.heading + k * 7.0F;
			final double a = Math.toRadians(way);
			final Vec3 ahead = new Vec3(-Math.sin(a), 0.0, Math.cos(a));
			final Vec3 side = new Vec3(ahead.z, 0.0, -ahead.x).scale(0.45);
			double clear = 18.0;
			for (int s = -1; s <= 1; s += 2) {
				for (double up : new double[] {0.6, 1.5}) {
					final Vec3 from = me.position().add(side.x * s, up, side.z * s);
					final var hit = me.level().clip(new ClipContext(from, from.add(ahead.scale(18.0)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, me));
					if (hit.getType() == HitResult.Type.BLOCK) {
						clear = Math.min(clear, hit.getLocation().distanceTo(from));
					}
				}
			}
			final double cost = Math.abs(k) * 0.8 + Math.abs(Mth.wrapDegrees(way - me.getYRot())) * 0.04 - clear;
			if (cost < least) {
				least = cost;
				best = way;
			}
		}
		return best;
	}

	/** Lets go of everything. */
	void stop(final ClientGameTestContext context) {
		context.getInput().releaseKey(options -> options.keyUse);
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keySprint);
		context.getInput().releaseKey(options -> options.keyJump);
		this.holding = false;
	}
}
