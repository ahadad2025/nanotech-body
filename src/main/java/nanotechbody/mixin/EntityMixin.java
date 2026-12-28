package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import nanotechbody.form.BallRules;
import nanotechbody.form.SlipRules;
import nanotechbody.seed.SeedRules;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin {
	@Shadow
	protected abstract double getEffectiveGravity();

	@Shadow
	protected abstract float getAirDrag();

	/**
	 * The ball bounces its own way: off the ground (a share of the fall comes back up, and more if you hold
	 * jump as it lands), off walls and ceilings when it hits them hard, and not at all while you hold crouch.
	 * Gentle bumps just stop it, so it doesn't shake against a wall you're rolling into.
	 */
	@Inject(method = "restituteMovementAfterCollisions", at = @At("HEAD"), cancellable = true)
	private void nanotech$ballBounce(final BlockState effectState, final boolean xCollision, final boolean zCollision, final Vec3 movement, final CallbackInfo ci) {
		if (((Object) this) instanceof Player player && BallRules.rolling(player)) {
			ci.cancel();
			Vec3 before = player.getDeltaMovement();
			boolean brake = player.isSuppressingBounce();
			double vx = before.x;
			double vy = before.y;
			double vz = before.z;
			double wall = 0.0;
			if (xCollision) {
				if (!brake && Math.abs(before.x) > 0.18) {
					vx = BallRules.offWall(player, before.x);
					wall = Math.max(wall, Math.abs(before.x));
				} else {
					vx = 0.0;
				}
			}

			if (zCollision) {
				if (!brake && Math.abs(before.z) > 0.18) {
					vz = BallRules.offWall(player, before.z);
					wall = Math.max(wall, Math.abs(before.z));
				} else {
					vz = 0.0;
				}
			}

			double ground = 0.0;
			if (player.verticalCollision) {
				double restitution = 0.0;
				if (player.verticalCollisionBelow) {
					if (!brake && BallRules.rolledDown(player)) {
						double faster = BallRules.downhill(player, Math.hypot(vx, vz));
						vx *= faster;
						vz *= faster;
					} else if (!brake && -before.y > 0.25 && !effectState.is(BlockTags.SUPPRESSES_BOUNCE)) {
						restitution = Math.max(0.7, effectState.getBlock().getBounceRestitution());
					}
				} else if (!brake && before.y > 0.25) {
					restitution = 0.4;
				}

				if (restitution > 0.0) {
					double portion = Math.abs(before.y) > 1.0E-7 ? movement.y / before.y : 0.0;
					double gravityBack = portion * this.getEffectiveGravity();
					double drag = Mth.lerp(portion, 1.0, this.getAirDrag());
					vy = (gravityBack - before.y) * drag * restitution;
					if (player.verticalCollisionBelow) {
						ground = -before.y;
						if (BallRules.pumping(player)) {
							vy = Math.min(2.0, Math.max(vy, (gravityBack - before.y) * drag) + 0.4);
						}
					}
				} else {
					vy = 0.0;
				}
			}

			if (wall > 0.0) {
				double all = Math.hypot(vx, vz);
				double most = Math.max(1.6, Math.hypot(before.x, before.z));
				if (all > most) {
					vx *= most / all;
					vz *= most / all;
				}

				vy = BallRules.hitWall(player, wall, vy);
			}

			player.setDeltaMovement(vx, vy, vz);
			if (ground > 0.0 || wall > 0.0) {
				player.syncPosition = true;
				BallRules.bounced(player, ground, wall);
			}
		}
	}

	/** A rolling ball doesn't make footsteps (it has its own rolling sound). */
	@Inject(method = {"playCombinationStepSounds", "playMuffledStepSound"}, at = @At("HEAD"), cancellable = true)
	private void nanotech$ballNoSteps(final CallbackInfo ci) {
		if ((Object) ((Object) this) instanceof Player player && BallRules.rolling(player)) {
			ci.cancel();
		}
	}

	/**
	 * The crosshair skips a block your head is inside while you slip through it (leaves, bars, a fence): otherwise, in
	 * a tree, the leaves around your head would be all you could aim at, and you couldn't use anything on anything else.
	 */
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "pick(DFZ)Lnet/minecraft/world/phys/HitResult;", at = @At("RETURN"))
	private net.minecraft.world.phys.HitResult nanotech$aimPastSlip(final net.minecraft.world.phys.HitResult original, final double distance,
		final float partialTick, final boolean fluids) {
		if (!((Object) ((Object) this) instanceof Player player) || !(original instanceof net.minecraft.world.phys.BlockHitResult block)
			|| block.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
			return original;
		}
		final Vec3 eye = player.getEyePosition(partialTick);
		final net.minecraft.core.BlockPos head = net.minecraft.core.BlockPos.containing(eye);
		if (!block.getBlockPos().equals(head) || !player.level().getBlockState(head).is(nanotechbody.form.SlipRules.THROUGH)) {
			return original;
		}
		return nanotechbody.seed.SeedRules.aim(player.level(), player, eye, eye.add(player.getViewVector(partialTick).scale(distance)),
			fluids ? net.minecraft.world.level.ClipContext.Fluid.ANY : net.minecraft.world.level.ClipContext.Fluid.NONE);
	}
}
