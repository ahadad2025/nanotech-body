package nanotechbody.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import nanotechbody.Txt;
import nanotechbody.form.BallRules;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.FormRules;
import nanotechbody.form.GapRules;
import nanotechbody.form.GrappleRules;
import nanotechbody.form.MobCopyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.NanoTools;
import nanotechbody.form.RiptideRules;
import nanotechbody.form.SlipRules;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.SwarmRules;
import nanotechbody.form.ThrustRules;
import nanotechbody.server.CocoonServer;
import nanotechbody.server.InsideServer;
import nanotechbody.server.NanoServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
	/** Was this player flying as a swarm last tick? */
	@Unique
	private boolean nanotech$wasSwarm;
	/** (1.33.3) The thrusters: 0 off, 1 flying, 2 just lit in a fall and braking it. */
	@Unique
	private int nanotech$jets;
	/** (1.33.3) As a swarm or on the thrusters: still faster than they fly, with speed from before (see Carry). */
	@Unique
	private boolean nanotech$brought;

	/** A disguised player that mobs haven't noticed can't be picked as a target. */
	@ModifyReturnValue(method = "canBeSeenAsEnemy", at = @At("RETURN"))
	private boolean nanotech$hiddenDisguise(final boolean original) {
		return original && !FormRules.hiddenFromMobs((Player) (Object) this);
	}

	/**
	 * The scout swarm flies its own way: where you look, up with jump, down with crouch, hovering when you
	 * let go (see SwarmRules). It never falls, so it never takes fall damage either.
	 */
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void nanotech$swarmFlight(final Vec3 input, final CallbackInfo ci) {
		final Player player = (Player) (Object) this;
		if (!SwarmRules.flying(player)) {
			this.nanotech$wasSwarm = false;
			return;
		}
		Vec3 now = player.getDeltaMovement();
		if (!this.nanotech$wasSwarm) {
			// just came apart: the jump that started it shouldn't carry the cloud up into the sky
			this.nanotech$wasSwarm = true;
			this.nanotech$brought = true;
			now = new Vec3(now.x, 0.0, now.z);
		}
		if (player.isLocalPlayer() && SwarmRules.clientLatticeRide.test(player)) {
			// (1.27.0) riding the Lattice: your own game moved you along it
			player.resetFallDistance();
			ci.cancel();
			return;
		}
		if (player.isLocalPlayer()) {
			// (this skips the game's own moving, and the check for bars and fences with it: a swarm streams through them too)
			nanotechbody.form.SlipRules.clientTick(player, input);
		}
		this.nanotech$brought = this.nanotech$brought && SwarmRules.faster(player, ClimbRules.input(player), now);
		final Vec3 motion = SwarmRules.motion(player, ClimbRules.input(player), now, this.nanotech$brought);
		player.setDeltaMovement(motion);
		player.move(MoverType.SELF, motion);
		player.resetFallDistance();
		ci.cancel();
	}

	/**
	 * Thrusters fly their own way too: where you look, up with jump, down with crouch, faster with sprint, and
	 * hovering when you let go (see ThrustRules). They never fall, so there's no fall damage either.
	 */
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void nanotech$thrustFlight(final Vec3 input, final CallbackInfo ci) {
		final Player player = (Player) (Object) this;
		if (!ThrustRules.flying(player)) {
			this.nanotech$jets = 0;
			return;
		}
		if (player.isLocalPlayer()) {
			nanotechbody.form.SlipRules.clientTick(player, input);
		}
		Vec3 now = player.getDeltaMovement();
		if (this.nanotech$jets == 0) {
			// (1.33.3) just lit
			this.nanotech$jets = now.y < ThrustRules.FALLING ? 2 : 1;
			this.nanotech$brought = true;
			now = ThrustRules.lit(now);
		}
		this.nanotech$brought = this.nanotech$brought && ThrustRules.faster(player, ClimbRules.input(player), now);
		final Vec3 motion = this.nanotech$jets == 2 ? ThrustRules.caught(player, ClimbRules.input(player), now, this.nanotech$brought) : ThrustRules.motion(player, ClimbRules.input(player), now, this.nanotech$brought);
		if (motion.y > -0.02) {
			this.nanotech$jets = 1;
		}
		player.setDeltaMovement(motion);
		player.move(MoverType.SELF, motion);
		player.resetFallDistance();
		ci.cancel();
	}

	/**
	 * The grapple arm moves you its own way (see GrappleRules): reeling you in straight toward the spot it grabbed, quick
	 * and then easing off at the end, or (1.32.0) holding you on its strand as you swing, and letting you fly on with your
	 * speed when you let go. It catches you while it holds, so there's no fall damage from it (a fall counts from where you
	 * let go).
	 */
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void nanotech$grappleReel(final Vec3 input, final CallbackInfo ci) {
		final Player player = (Player) (Object) this;
		if (GrappleRules.grappling(player)) {
			player.resetFallDistance();
		}
		final Vec3 motion = GrappleRules.travel(player, input);
		if (motion == null) {
			return;
		}
		player.setDeltaMovement(motion);
		player.move(MoverType.SELF, motion);
		if (GrappleRules.grappling(player)) {
			player.resetFallDistance(); // (let go of, and flying on with the swing's speed, it counts)
		}
		ci.cancel();
	}

	/** (1.32.0) The strand catches you while it holds, even on a tick you moved the normal way (standing, or just grabbed). */
	@Inject(method = "travel", at = @At("TAIL"))
	private void nanotech$grappleCatches(final Vec3 input, final CallbackInfo ci) {
		final Player player = (Player) (Object) this;
		if (GrappleRules.grappling(player)) {
			player.resetFallDistance();
		}
	}

	/** Riptide: swimming through the rain, or leaping out of the water like a dolphin, you're posed swimming. */
	@Inject(method = "getDesiredPose", at = @At("HEAD"), cancellable = true)
	private void nanotech$riptidePose(final CallbackInfoReturnable<net.minecraft.world.entity.Pose> cir) {
		if (nanotechbody.form.RiptideRules.swimPose((Player) (Object) this)) {
			cir.setReturnValue(net.minecraft.world.entity.Pose.SWIMMING);
		}
	}

	/**
	 * Crouch sinks you on thrusters, and (1.32.0) lets out strand as you hang from the grapple arm: it shouldn't also crouch
	 * you down (that's the game's sneaking pose and smaller box).
	 */
	@WrapOperation(method = "getDesiredPose", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isShiftKeyDown()Z"))
	private boolean nanotech$thrustNoCrouch(final Player self, final Operation<Boolean> original) {
		return original.call(self) && !ThrustRules.flying(self) && !(GrappleRules.grappling(self) && !self.onGround());
	}

	/**
	 * In your shield wall you stand still (you can still look around; walking pushes the wall on, see NanoServer); so does
	 * a body spelling something out.
	 */
	@ModifyVariable(method = "travel", at = @At("HEAD"), argsOnly = true)
	private Vec3 nanotech$wallStandsStill(final Vec3 input) {
		final NanoState state = NanoAttachments.get((Player) (Object) this);
		return state.form() == NanoForm.WALL && state.feature(NanoFeatures.WALL) || state.form() == NanoForm.SAY ? Vec3.ZERO : input;
	}

	/**
	 * (1.33.3) Falling, not standing? The world works out a fall of its own for you between two of your game's messages; with crouch
	 * held it took you for standing at an edge where that fall reached the ground a moment early, so coming down fast (off a swing,
	 * out of the wings) it put you back up in the air and stopped you dead, just as you were about to land.
	 */
	@Unique
	private boolean nanotech$fallsCrouched() {
		final Player player = (Player) (Object) this;
		return !player.level().isClientSide() && player.fallDistance > 0.5 && NanoAttachments.get(player).absorbed();
	}

	/**
	 * Crouch sinks the swarm; it shouldn't also stop it at edges the way sneaking does. On the building platform, its
	 * edges hold you as sneaking would, crouched or not (1.10.0).
	 */
	@ModifyReturnValue(method = "isStayingOnGroundSurface", at = @At("RETURN"))
	private boolean nanotech$swarmDoesntSneak(final boolean original) {
		return NanoAttachments.get((Player) (Object) this).form() == NanoForm.PLATFORM
			? true
			: original && !this.nanotech$fallsCrouched() && !SwarmRules.flying((Player) (Object) this) && !ThrustRules.flying((Player) (Object) this) && !GapRules.offTheEdge((Player) (Object) this);
	}

	/** A rolling ball doesn't make footsteps (it has its own rolling sound). */
	@Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
	private void nanotech$ballNoSteps(final BlockPos pos, final BlockState state, final CallbackInfo ci) {
		if (BallRules.rolling((Player) (Object) this)) {
			ci.cancel();
		}
	}

	/** Nano tools: an empty hand digs like the right tool (see NanoTools). */
	@WrapOperation(
		method = "getDestroySpeed",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getDestroySpeed(Lnet/minecraft/world/level/block/state/BlockState;)F")
	)
	private float nanotech$nanoToolSpeed(final ItemStack held, final BlockState state, final Operation<Float> original) {
		final float speed = original.call(held, state);
		final Player player = (Player) (Object) this;
		return held.isEmpty() && NanoTools.active(player) ? Math.max(speed, NanoTools.digSpeed(player, state)) : speed;
	}

	/**
	 * ...at full speed even off the ground: the game digs five times slower in the air, but a nano tool works as
	 * well on thrusters, on the wall climber or on the grapple arm as standing on the floor.
	 */
	@WrapOperation(method = "getDestroySpeed", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;onGround()Z"))
	private boolean nanotech$nanoToolInTheAir(final Player player, final Operation<Boolean> original) {
		return original.call(player) || NanoTools.active(player);
	}

	/** ...and gets the drops that tool would (ores, stone, and so on). */
	@WrapOperation(
		method = "hasCorrectToolForDrops",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;isCorrectToolForDrops(Lnet/minecraft/world/level/block/state/BlockState;)Z")
	)
	private boolean nanotech$nanoToolDrops(final ItemStack held, final BlockState state, final Operation<Boolean> original) {
		final Player player = (Player) (Object) this;
		return original.call(held, state) || held.isEmpty() && NanoTools.active(player) && NanoTools.getsDrops(player, state);
	}

	/** The nano hand as the game sees it for this tick's hits (see SuitEnchants.hand), and the real sword it copied (if any). */
	@Unique
	private ItemStack nanotech$bladeCopy = ItemStack.EMPTY;
	@Unique
	private ItemStack nanotech$bladeSword = ItemStack.EMPTY;
	@Unique
	private int nanotech$bladeTick = -1;
	/** What the hand is hitting right now (during Player.attack): an axe inside takes over a hit on one that's blocking. */
	@Unique
	private net.minecraft.world.entity.@org.jspecify.annotations.Nullable Entity nanotech$hitting;

	@Inject(method = "attack", at = @At("HEAD"))
	private void nanotech$startHit(final net.minecraft.world.entity.Entity target, final CallbackInfo ci) {
		this.nanotech$hitting = target;
		this.nanotech$bladeTick = -1;
	}

	@Inject(method = "attack", at = @At("RETURN"))
	private void nanotech$endHit(final net.minecraft.world.entity.Entity target, final CallbackInfo ci) {
		this.nanotech$hitting = null;
		this.nanotech$bladeTick = -1;
	}

	/**
	 * A hit with the blade counts as a hit with the nano hand: where tools have to be earned, the best sword you carry
	 * (its enchantments work: Sharpness, Fire Aspect, Looting and so on), with the suit's hand enchantments switched on, on
	 * top (they work wherever: free or not). It's a copy, so the hit can't use up or empty anything in your hands; the
	 * real sword takes the wear (see below). While a superhero landing hurts what's around you, the hits count as made
	 * with the landing's enchantments instead (Breach, see SuitEnchants.strike).
	 */
	@ModifyReturnValue(method = "getWeaponItem", at = @At("RETURN"))
	private ItemStack nanotech$bladeWeapon(final ItemStack original) {
		final Player player = (Player) (Object) this;
		final ItemStack strike = nanotechbody.form.SuitEnchants.strike(player);
		if (strike != null) {
			return strike;
		}
		if (!original.isEmpty()) {
			return original;
		}
		if (this.nanotech$bladeTick != player.tickCount) {
			this.nanotech$bladeTick = player.tickCount;
			final boolean nano = player.getMainHandItem().isEmpty() && NanoTools.active(player);
			final boolean fair = nanotechbody.form.EnergyRules.fair(player);
			// an axe inside takes over a hit on something blocking with a shield: the axe knocks the shield down
			final ItemStack axe = nano && this.nanotech$hitting instanceof net.minecraft.world.entity.LivingEntity target && target.isBlocking()
				? NanoTools.insideAxe(player) : ItemStack.EMPTY;
			final ItemStack sword = !axe.isEmpty() ? axe : nano && fair ? NanoTools.carriedSword(player) : ItemStack.EMPTY;
			final ItemStack hand = nano ? nanotechbody.form.SuitEnchants.hand(player, sword) : null;
			this.nanotech$bladeSword = fair ? sword : ItemStack.EMPTY;
			this.nanotech$bladeCopy = hand != null ? hand : ItemStack.EMPTY;
		}
		return this.nanotech$bladeCopy.isEmpty() ? original : this.nanotech$bladeCopy;
	}

	/**
	 * ...and the wear a hit puts on the copy goes to the real sword (which you carry, so it can't empty your hands),
	 * unless the suit's Unbreaking spares it.
	 */
	@WrapOperation(
		method = "itemAttackInteraction",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;postHurtEnemy(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)V")
	)
	private void nanotech$bladeWear(final ItemStack weapon, final net.minecraft.world.entity.LivingEntity target, final net.minecraft.world.entity.LivingEntity attacker,
		final Operation<Void> original) {
		if (weapon == this.nanotech$bladeCopy && !weapon.isEmpty()) {
			final Player player = (Player) (Object) this;
			if (!this.nanotech$bladeSword.isEmpty() && !nanotechbody.form.SuitEnchants.spares(player, player.getRandom(), this.nanotech$bladeSword)) {
				final boolean inside = nanotechbody.server.InsideServer.isInside(player, this.nanotech$bladeSword);
				original.call(this.nanotech$bladeSword, target, attacker);
				if (!inside && player instanceof net.minecraft.server.level.ServerPlayer server
					&& nanotechbody.server.NanoServer.BLADE_TOLD.add(player.getUUID())) {
					// (1.9.0: said once a game: it wears a sword you carry, and that's how it should be, but it should say so)
					server.sendOverlayMessage(nanotechbody.Txt.t("blade.wears_carried", "Your nanite blade copies your %s: it wears that sword down a little",
						this.nanotech$bladeSword.getHoverName()));
				}
				if (inside) {
					nanotechbody.server.InsideServer.touched(player); // (worn inside your nanites: saved and sent)
					this.nanotech$bladeTick = -1; // (and the blade looks again: the sword inside is a fresh copy now)
				}
			}
			return;
		}
		original.call(weapon, target, attacker);
	}

	/** The blade sweeps like a sword when it has Sweeping Edge (the suit's, or the copied sword's). */
	@WrapOperation(
		method = "isSweepAttack",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/tags/TagKey;)Z")
	)
	private boolean nanotech$bladeSweeps(final ItemStack held, final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag,
		final Operation<Boolean> original) {
		return original.call(held, tag) || held.isEmpty() && tag == net.minecraft.tags.ItemTags.SWORDS
			&& nanotechbody.form.SuitEnchants.handSweep((Player) (Object) this) > 0.0;
	}

	/** ...as hard as its Sweeping Edge makes it (the game only counts what's really in your hand). */
	@WrapOperation(
		method = "doSweepAttack",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D")
	)
	private double nanotech$bladeSweepDamage(final Player player, final net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute,
		final Operation<Double> original) {
		final double value = original.call(player, attribute);
		return attribute.is(net.minecraft.world.entity.ai.attributes.Attributes.SWEEPING_DAMAGE_RATIO) && player.getMainHandItem().isEmpty()
			? value + nanotechbody.form.SuitEnchants.handSweep(player) : value;
	}

	/** A mob copy sounds like the mob it copies when it gets hurt... */
	@ModifyReturnValue(method = "getHurtSound", at = @At("RETURN"))
	private net.minecraft.sounds.SoundEvent nanotech$copyHurtSound(final net.minecraft.sounds.SoundEvent original, final DamageSource source) {
		final net.minecraft.world.entity.Mob standIn = nanotechbody.form.MobCopyRules.standIn((Player) (Object) this);
		if (standIn == null) {
			return original;
		}
		final net.minecraft.sounds.SoundEvent copied = ((LivingEntitySoundsInvoker) standIn).nanotech$hurtSound(source);
		return copied != null ? copied : original;
	}

	/** ...and when it dies. */
	@ModifyReturnValue(method = "getDeathSound", at = @At("RETURN"))
	private net.minecraft.sounds.SoundEvent nanotech$copyDeathSound(final net.minecraft.sounds.SoundEvent original) {
		final net.minecraft.world.entity.Mob standIn = nanotechbody.form.MobCopyRules.standIn((Player) (Object) this);
		if (standIn == null) {
			return original;
		}
		final net.minecraft.sounds.SoundEvent copied = ((LivingEntitySoundsInvoker) standIn).nanotech$deathSound();
		return copied != null ? copied : original;
	}

	/** Landing from a big fall: let the world side play the cube splash (a superhero landing takes no fall damage). */
	@Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
	private void nanotech$landing(final double fallDistance, final float multiplier, final DamageSource source, final CallbackInfoReturnable<Boolean> cir) {
		if ((Object) ((Object) this) instanceof ServerPlayer serverPlayer && NanoServer.onLanding(serverPlayer, fallDistance)) {
			cir.setReturnValue(false);
		}
	}

	/**
	 * Dying where inventories drop: what's inside your nanites stays inside, a little worn (1.13.0; the shulker box goes
	 * into the cocoon, see InsideServer.died). Where inventories are kept, it all stays inside as it was.
	 */
	@Inject(method = "dropEquipment", at = @At("TAIL"))
	private void nanotech$dropInside(final net.minecraft.server.level.ServerLevel level, final CallbackInfo ci) {
		if ((Object) ((Object) this) instanceof ServerPlayer serverPlayer
			&& !level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY)) {
			nanotechbody.server.InsideServer.died(serverPlayer);
			nanotechbody.server.CocoonServer.place(serverPlayer); // (1.13.0: what was gathered becomes a cocoon)
		}
	}

	/** Dying with nanites in you (1.13.0): your inventory goes into a Nanite Cocoon instead of spilling (see CocoonServer). */
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "dropEquipment",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;dropAll()V"))
	private void nanotech$cocoon(final net.minecraft.world.entity.player.Inventory inventory,
		final com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		if (!((Object) ((Object) this) instanceof ServerPlayer serverPlayer) || !nanotechbody.server.CocoonServer.gather(serverPlayer)) {
			original.call(inventory);
		}
	}
}
