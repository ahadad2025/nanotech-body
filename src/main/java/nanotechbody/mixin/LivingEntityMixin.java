package nanotechbody.mixin;

import nanotechbody.NanoMath;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import nanotechbody.form.BallRules;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.FlowRules;
import nanotechbody.form.FormRules;
import nanotechbody.form.GapRules;
import nanotechbody.form.GrappleRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.RiptideRules;
import nanotechbody.form.SlipRules;
import nanotechbody.form.SwarmRules;
import nanotechbody.form.ThrustRules;
import nanotechbody.server.NanoServer;
import nanotechbody.water.WaterRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets a player glide with no elytra when the nanite glider is on, using the game's own
 * elytra flight. Also stops the game trying to wear down an elytra that isn't there.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	/**
	 * A hit with the empty hand knocks a shield down the way its weapon would (the game only asks the item really in the
	 * hand): the axe inside, taking over a hit on something blocking (see PlayerMixin.nanotech$bladeWeapon).
	 */
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getSecondsToDisableBlocking", at = @At("RETURN"))
	private float nanotech$bladeKnocksShields(final float original) {
		if (original > 0.0F || !((Object) ((Object) this) instanceof net.minecraft.world.entity.player.Player player) || !player.getMainHandItem().isEmpty()) {
			return original;
		}
		final net.minecraft.world.item.component.Weapon weapon = player.getWeaponItem().get(net.minecraft.core.component.DataComponents.WEAPON);
		return weapon != null ? weapon.disableBlockingForSeconds() : original;
	}

	/**
	 * (1.33.3) From 26.4 on you only get out of the water onto the bank while you press jump. For a boat, jump means standing
	 * up, so it lay stuck at every shore: it slides up the bank by itself, and a ball rolls out, as in every version before.
	 */
	@com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "jumpOutOfFluid", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isJumping()Z"))
	private boolean nanotech$upTheBank(final boolean original) {
		if (original || !((Object) ((Object) this) instanceof Player player)) {
			return original;
		}
		final NanoForm form = NanoAttachments.get(player).form();
		if (form == NanoForm.BOAT || form == NanoForm.BALL) {
			this.nanotech$boatAtBank = player.tickCount;
			return true;
		}
		// (a shore one block up: the boat has stood up at it, and you're still on your way out)
		return form == NanoForm.HUMAN && player.tickCount >= this.nanotech$boatAtBank && player.tickCount - this.nanotech$boatAtBank <= 40;
	}

	/** When you were last a boat (or a ball) right at a bank. */
	@org.spongepowered.asm.mixin.Unique
	private int nanotech$boatAtBank = -1000;

	@Shadow
	protected abstract double getEffectiveGravity();

	@Shadow
	protected boolean jumping;

	/**
	 * The ball rolls with its own feel: it builds speed slowly, keeps it, turns wide, and in the air it keeps
	 * flying the way it was going. Bounces happen as it hits things (see EntityMixin).
	 */
	@Inject(method = "travelInAir", at = @At("HEAD"), cancellable = true)
	private void nanotech$ballRoll(final Vec3 input, final CallbackInfo ci) {
		if (((Object) this) instanceof Player player && BallRules.rolling(player)) {
			boolean ground = player.onGround();
			BlockPos below = player.getBlockPosBelowThatAffectsMyMovement();
			float blockFriction = ground ? player.level().getBlockState(below).getBlock().getFriction() : 0.6F;
			float yaw = player.getYRot() * (float) (Math.PI / 180.0);
			double wishX = input.x * Mth.cos(yaw) - input.z * Mth.sin(yaw);
			double wishZ = input.z * Mth.cos(yaw) + input.x * Mth.sin(yaw);
			BallRules.Going going = BallRules.going(player, wishX, wishZ);
			if (going != BallRules.Going.FREE) {
				player.setDeltaMovement(
					BallRules.steer(player.getDeltaMovement(), wishX, wishZ, ground ? 0.12 * Math.min(1.0, BallRules.grip(blockFriction)) : 0.05)
				);
			}

			if (going == BallRules.Going.KEYS) {
				player.moveRelative((float)(ground ? 0.065 * BallRules.grip(blockFriction) : 0.02), input);
			}

			player.move(MoverType.SELF, player.getDeltaMovement());
			Vec3 moved = player.getDeltaMovement();
			double fall = moved.y;
			if (!player.level().isClientSide() || player.level().hasChunkAt(below)) {
				fall -= this.getEffectiveGravity();
			} else if (player.getY() > player.level().getMinY()) {
				fall = -0.1;
			} else {
				fall = 0.0;
			}

			double keep = !ground
				? 0.99
				: (
					going == BallRules.Going.KEYS && !BallRules.sped(player)
						? BallRules.rollKeep(blockFriction)
						: Math.max(0.993, BallRules.rollKeep(blockFriction))
				);
			player.setDeltaMovement(moved.x * keep, fall * 0.99, moved.z * keep);
			ci.cancel();
		}
	}

	/** Riptide: swimming through the rain, the way you swim underwater (see RiptideRules). */
	@Inject(method = "travelInAir", at = @At("HEAD"), cancellable = true)
	private void nanotech$rainSwim(final Vec3 input, final CallbackInfo ci) {
		if (!((Object) ((Object) this) instanceof Player player) || !nanotechbody.form.RiptideRules.airSwimming(player)) {
			return;
		}
		player.setDeltaMovement(nanotechbody.form.RiptideRules.airSwim(player, input, player.getDeltaMovement(), this.jumping, player.isShiftKeyDown()));
		player.move(MoverType.SELF, player.getDeltaMovement());
		player.resetFallDistance();
		ci.cancel();
	}

	/** A nanite body flows up steps and ledges instead of stopping at them (see FlowRules). */
	@ModifyReturnValue(method = "maxUpStep", at = @At("RETURN"))
	private float nanotech$flowStep(final float original) {
		return (Object) ((Object) this) instanceof Player player ? nanotechbody.form.FlowRules.step(player, original) : original;
	}

	/**
	 * Streaming through bars, fences, leaves and the holes in doors: your own game works out each tick whether you're
	 * pushing into one (see SlipRules), before you move. Inside one you go a little slower (squeezing through).
	 */
	@Inject(method = "travel", at = @At("HEAD"))
	private void nanotech$slipCheck(final Vec3 travelInput, final CallbackInfo ci) {
		if ((Object) ((Object) this) instanceof Player player && player.isLocalPlayer()) {
			nanotechbody.form.SlipRules.clientTick(player, travelInput);
			nanotechbody.form.FlowRules.clientTick(player, travelInput);
		}
	}

	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void nanotech$pour(final Vec3 travelInput, final CallbackInfo ci) {
		if (((Object) this) instanceof Player player && player.isLocalPlayer()) {
			Vec3 motion = GapRules.clientTick(player);
			if (motion != null) {
				player.setDeltaMovement(motion);
				player.move(MoverType.SELF, motion);
				player.resetFallDistance();
				ci.cancel();
			}
		}
	}

	@ModifyReturnValue(method = "canGlide", at = @At("RETURN"))
	private boolean nanotech$nanoGlider(final boolean original) {
		if ((Object) ((Object) this) instanceof Player player) {
			if (BallRules.rolling(player) || SwarmRules.flying(player) || ThrustRules.flying(player) || nanotechbody.form.GrappleRules.grappling(player)) {
				return false; // a ball, a swarm or a flyer on thrusters can't open a wing, not even a real elytra (change back first)
			}
			if (!original) {
				return FormRules.canNanoGlide(player);
			}
		}
		return original;
	}

	/**
	 * A boat floats: in water, the body is pushed up until it sits a little below the surface,
	 * instead of slowly sinking the way swimming players do.
	 */
	/**
	 * Riptide underwater: you swim much faster, and breaking the surface fast and rising, you leap out like a dolphin
	 * (your own game works it out, and tells the world: see RiptideRules).
	 */
	@Inject(method = "travelInWater", at = @At("TAIL"))
	private void nanotech$riptideSwim(final Vec3 input, final double baseGravity, final boolean isFalling, final double oldY, final CallbackInfo ci) {
		if (!((Object) ((Object) this) instanceof Player player) || !nanotechbody.form.RiptideRules.fastSwim(player)) {
			return;
		}
		Vec3 now = nanotechbody.form.RiptideRules.waterSwim(player, player.getDeltaMovement());
		if (player.isLocalPlayer() && nanotechbody.form.RiptideRules.leapsNow(player, now)) {
			now = nanotechbody.form.RiptideRules.leap(now);
			nanotechbody.form.RiptideRules.leapt(player);
			nanotechbody.form.RiptideRules.onLeap.accept(player);
		}
		player.setDeltaMovement(now);
	}

	@Inject(method = "travelInWater", at = @At("TAIL"))
	private void nanotech$boatFloats(final Vec3 input, final double baseGravity, final boolean isFalling, final double oldY, final CallbackInfo ci) {
		if (!((Object) ((Object) this) instanceof Player player) || NanoAttachments.get(player).form() != NanoForm.BOAT) {
			return;
		}
		final Vec3 movement = player.getDeltaMovement();
		if (movement.y > 0.25) {
			return; // climbing out of the water onto a ledge: leave that boost alone
		}
		final double depth = player.getFluidHeight(FluidTags.WATER);
		final double lift = NanoMath.clamp((depth - FLOAT_DEPTH) * 0.12, -0.03, 0.06);
		player.setDeltaMovement(movement.x, movement.y * 0.5 + lift, movement.z);
	}

	/** Which way we were flying just before this tick (so a wall crash knows which way the splat goes). */
	@Unique
	private Vec3 nanotech$lastFlight = Vec3.ZERO;

	/**
	 * Gliding with no elytra means the nanite glider: use its own, gentler flight instead of the elytra dive (with an
	 * elytra inside your nanites, the elytra's own flight).
	 */
	@Inject(method = "updateFallFlyingMovement", at = @At("HEAD"), cancellable = true)
	private void nanotech$gliderFlight(final Vec3 movement, final CallbackInfoReturnable<Vec3> cir) {
		this.nanotech$lastFlight = movement;
		if ((Object) ((Object) this) instanceof Player player && !FormRules.hasRealGlider(player) && FormRules.elytraInside(player).isEmpty()) {
			cir.setReturnValue(FormRules.glide(player, movement));
		}
	}

	/**
	 * Flying into a wall: the game hurts you by how much speed you lost. With the cushion on,
	 * a nanite body doesn't get hurt; it splats instead (bigger the faster you hit).
	 */
	@Inject(method = "handleFallFlyingCollisions", at = @At("HEAD"), cancellable = true)
	private void nanotech$cushionWallCrash(final double speedBefore, final double speedAfter, final CallbackInfo ci) {
		if (!((Object) ((Object) this) instanceof ServerPlayer player) || !player.horizontalCollision) {
			return;
		}
		final double lost = speedBefore - speedAfter; // blocks per tick
		if (lost > 0.15) {
			NanoServer.onWallCrash(player, lost * 20.0, this.nanotech$lastFlight);
		}
		if (NanoAttachments.get(player).feature(NanoFeatures.CUSHION) && !NanoAttachments.get(player).chilled() && !nanotechbody.form.EnergyRules.fair(player)) {
			ci.cancel(); // free here (where powers cost energy, the crash is paid for, and a chilled body takes part of it: see below)
		}
	}

	/** Where powers cost energy, the cushion pays for a crash into a wall: 2 energy a point of damage (see NanoServer.soften). */
	@org.spongepowered.asm.mixin.injection.ModifyVariable(method = "handleFallFlyingCollisions", at = @At("STORE"), ordinal = 0)
	private float nanotech$payForCrash(final float damage) {
		if ((Object) ((Object) this) instanceof ServerPlayer player && damage > 0.0F) {
			return NanoServer.soften(player, damage, true);
		}
		return damage;
	}

	/** ...and for a fall (the landing marks itself first: see NanoServer.onLanding). */
	@ModifyReturnValue(method = "calculateFallDamage", at = @At("RETURN"))
	private int nanotech$payForFall(final int damage) {
		if ((Object) ((Object) this) instanceof ServerPlayer player && damage > 0) {
			return Math.round(NanoServer.soften(player, damage, false));
		}
		return damage;
	}

	/** Ticks left before a player who just jumped off (or let go of) a wall can be held by it again. */
	@Unique
	private int nanotech$climbRest;
	/** Was jump held last tick? (A jump only counts when it's pressed, not while it stays held.) */
	@Unique
	private boolean nanotech$jumpWasDown = true;

	/**
	 * The wall climber: while clinging to a wall, nanite strands hold you there with no gravity.
	 * Forward climbs, back goes down, left and right move along the wall, jump leaps off, crouch lets go.
	 */
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void nanotech$climb(final Vec3 travelInput, final CallbackInfo ci) {
		if (((Object) this) instanceof Player player) {
			Input input = ClimbRules.input(player);
			boolean jumpPressed = input.jump() && !this.nanotech$jumpWasDown;
			this.nanotech$jumpWasDown = input.jump();
			if (this.nanotech$climbRest > 0) {
				this.nanotech$climbRest--;
			} else if (ClimbRules.climbing(player)) {
				ClimbRules.Wall wall = ClimbRules.wall(player);
				if (input.shift()) {
					this.nanotech$climbRest = 8;
				} else {
					ClimbRules.Wall off = jumpPressed ? ClimbRules.leapFrom(player, wall) : null;
					Vec3 motion = off != null ? ClimbRules.leap(player, off) : ClimbRules.step(player, wall, input);
					if (motion != null) {
						if (off != null) {
							this.nanotech$climbRest = 8;
						}

						player.setDeltaMovement(motion);
						player.move(MoverType.SELF, motion);
						player.resetFallDistance();
						ci.cancel();
					}
				}
			}
		}
	}

	@ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
	private Vec3 nanotech$pullWater(final Vec3 travelInput) {
		return ((Object) this) instanceof Player player && travelInput.lengthSqr() > 0.0 && WaterRules.pulling(player) ? Vec3.ZERO : travelInput;
	}

	/**
	 * A swarm doesn't jump (jump makes it rise, see SwarmRules), and neither does a player behind a shield wall, or one
	 * on the grapple arm (jump reels the strand in).
	 */
	@Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
	private void nanotech$swarmNoJump(final CallbackInfo ci) {
		if (((Object) this) instanceof Player player
			&& (
				SwarmRules.flying(player)
					|| ThrustRules.flying(player)
					|| GrappleRules.grappling(player)
					|| NanoAttachments.get(player).form() == NanoForm.WALL
					|| NanoAttachments.get(player).form() == NanoForm.PLATFORM
					|| NanoAttachments.get(player).form() == NanoForm.SAY
					|| WaterRules.pulling(player)
			)) {
			ci.cancel();
		}
	}

	/** A ball's hops don't get the sprint-jump push forward (holding jump would keep adding speed with every bounce). */
	@WrapOperation(method = "jumpFromGround", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isSprinting()Z"))
	private boolean nanotech$ballNoSprintJump(final LivingEntity self, final Operation<Boolean> original) {
		return original.call(self) && !(self instanceof Player player && BallRules.rolling(player));
	}

	/** How deep a nanite boat's floor sits under the water (blocks). */
	private static final double FLOAT_DEPTH = 0.18;

	@WrapOperation(
		method = "updateFallFlying",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;getRandom(Ljava/util/List;Lnet/minecraft/util/RandomSource;)Ljava/lang/Object;")
	)
	private Object nanotech$noElytraToPick(final List<?> slots, final RandomSource random, final Operation<Object> original) {
		return slots.isEmpty() ? EquipmentSlot.BODY : original.call(slots, random);
	}

	@WrapWithCondition(
		method = "updateFallFlying",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;)V")
	)
	private boolean nanotech$onlyDamageRealGliders(final ItemStack stack, final int amount, final LivingEntity owner, final EquipmentSlot slot) {
		return LivingEntity.canGlideUsing(stack, slot);
	}

	/**
	 * A body made of nanites landing a fall doesn't throw up the game's big flat specks of the ground: players' games draw
	 * its own landing (the body giving and its nanites rippling out over the real ground, with a few grains of it).
	 */
	@WrapWithCondition(method = "checkFallDamage", at = @org.spongepowered.asm.mixin.injection.At(value = "INVOKE",
		target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
	private boolean nanotech$noLandingSpecks(final net.minecraft.server.level.ServerLevel level, final net.minecraft.core.particles.ParticleOptions options,
		final double x, final double y, final double z, final int count, final double dx, final double dy, final double dz, final double speed) {
		return !((Object) ((Object) this) instanceof ServerPlayer player && NanoAttachments.get(player).absorbed());
	}
}
