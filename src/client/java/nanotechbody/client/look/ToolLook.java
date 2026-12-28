package nanotechbody.client.look;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import nanotechbody.NanoSounds;
import nanotechbody.client.NanoLook;
import nanotechbody.form.InsideKind;
import nanotechbody.form.InsideLook;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.NanoTools;
import nanotechbody.form.NanoTools.Kind;
import nanotechbody.form.NanoUse;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.LivingEntity.SwingDescription;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * What shape each player's nano-tool hand is in, worked out on your own screen from what you can see
 * them doing: swinging at a block (that block's tool) or at a mob (a blade). Your own hand also follows
 * your digging directly. The shape lingers a moment after the last swing, then flows back into a hand.
 */
public final class ToolLook {
	private ToolLook() {
	}

	/**
	 * The hand right now: flowing from one shape to another ({@code t} 0 = all {@code from}, 1 = all {@code to}),
	 * NONE meaning a plain hand; {@code left} = the tool is in the left hand (left-handed players); {@code grow}
	 * = how much bigger than usual the mace is drawn (it grows the farther you fall), 1 as usual.
	 */
	public record Pose(Kind from, Kind to, float t, boolean left, float grow) {
		public static final Pose NONE = new Pose(Kind.NONE, Kind.NONE, 1.0F, false, 1.0F);

		public boolean any() {
			return this.from != Kind.NONE || this.to != Kind.NONE;
		}

		/** How much of the forearm has gone into a tool (0 a hand, 1 all tool). */
		public float toolness() {
			return (this.from != Kind.NONE ? 1.0F - this.t : 0.0F) + (this.to != Kind.NONE ? this.t : 0.0F);
		}
	}

	/** How long (seconds) the tool stays after the last swing. */
	private static final float HOLD = 1.1F;
	/** How fast the hand turns into a tool and back (whole changes per second). */
	private static final float RATE = 4.5F;
	/** The mace head at its biggest (after a long fall): this much bigger than usual. */
	private static final float GROW_MAX = 0.9F;
	/** It starts growing after a fall of this many blocks, and is at its biggest this many blocks after that. */
	private static final float GROW_FROM = 3.0F;
	private static final float GROW_OVER = 15.0F;

	private static final class State {
		Kind from = Kind.NONE;
		Kind to = Kind.NONE;
		float t = 1.0F;
		Kind wanted = Kind.NONE;
		float lastActive = -100.0F;
		float lastTime = Float.NaN;
		long seenNanos;
		/** The highest you've been since you were last on the ground. */
		double topY = Double.NaN;
		float grow = 1.0F;
	}

	private static final Map<Integer, State> STATES = new HashMap<>();
	private static Pose local = Pose.NONE;
	private static long lastCleanup;

	/** Your own hand's shape (for the first-person arm), as of the last time you were drawn. */
	public static Pose local() {
		return local;
	}

	/** Moves a player's hand along and returns its shape this frame. */
	public static Pose update(final Player player, final float partialTicks) {
		final long nanos = System.nanoTime();
		if (nanos - lastCleanup > 5_000_000_000L) {
			lastCleanup = nanos;
			final Iterator<State> it = STATES.values().iterator();
			while (it.hasNext()) {
				if (nanos - it.next().seenNanos > 10_000_000_000L) {
					it.remove();
				}
			}
		}
		final State s = STATES.computeIfAbsent(player.getId(), id -> new State());
		s.seenNanos = nanos;
		final float now = (player.level().getGameTime() + partialTicks) / 20.0F;
		final float dt = Float.isNaN(s.lastTime) ? 0.0F : Math.max(0.0F, Math.min(0.1F, now - s.lastTime));
		s.lastTime = now;

		final double y = player.getY();
		if (Double.isNaN(s.topY) || y > s.topY || player.onGround() || player.isInWater() || player.isFallFlying() || player.getAbilities().flying) {
			s.topY = y;
		}

		Kind wanted = Kind.NONE;
		final boolean maceFall = NanoLook.drawsCubes(player) && maceFall(player);
		if (maceFall) {
			// the mace head grows with the fall (and stays that big for the landing)
			final float drop = (float) (s.topY - y);
			s.grow = Math.max(s.grow, 1.0F + GROW_MAX * Math.max(0.0F, Math.min(1.0F, (drop - GROW_FROM) / GROW_OVER)));
		}
		if (NanoLook.drawsCubes(player) && (NanoTools.active(player) || maceFall)) {
			final Kind seen = maceFall ? Kind.MACE : doing(player, partialTicks);
			if (seen != Kind.NONE) {
				s.wanted = seen;
				s.lastActive = now;
			}
			if (now - s.lastActive < HOLD) {
				wanted = s.wanted;
			}
		} else {
			s.lastActive = -100.0F;
		}

		if (wanted != s.to) {
			// a new shape: start from whichever shape the hand mostly is right now
			if (s.t >= 0.5F) {
				s.from = s.to;
			}
			s.to = wanted;
			s.t = 0.0F;
			if (wanted != Kind.NONE && s.from == Kind.NONE) {
				shiftSound(player);
			}
		} else {
			s.t = Math.min(1.0F, s.t + dt * RATE);
			if (s.t >= 1.0F) {
				s.from = s.to;
			}
		}
		if (s.from != Kind.MACE && s.to != Kind.MACE) {
			s.grow = 1.0F;
		}
		final Pose pose = s.from == Kind.NONE && s.to == Kind.NONE
			? Pose.NONE
			: new Pose(s.from, s.to, s.t, player.getMainArm() == HumanoidArm.LEFT, s.grow);
		if (player == Minecraft.getInstance().player) {
			local = pose;
		}
		return pose;
	}

	/** What this player's swing is aimed at: a block's tool, a blade for a mob, or nothing. */
	private static Kind doing(final Player player, final float partialTicks) {
		final Minecraft minecraft = Minecraft.getInstance();
		final boolean mine = player == minecraft.player;
		final LivingEntity.SwingDescription swing = player.getCurrentSwing();
		final boolean swinging = player.isSwinging() && (swing == null || swing.hand() == InteractionHand.MAIN_HAND);
		final boolean digging = mine && minecraft.gameMode != null && minecraft.gameMode.isDestroying();
		if (!swinging && !digging) {
			return Kind.NONE;
		}
		final HitResult hit = mine ? minecraft.hitResult : aim(player, partialTicks);
		if (hit == null || hit.getType() == HitResult.Type.MISS) {
			return Kind.NONE;
		}
		if (hit instanceof EntityHitResult) {
			// (a spear inside that the empty hand jabs with: the spear)
			final boolean spear = mine ? !nanotechbody.form.NanoUse.jabSpear(player).isEmpty() : nanotechbody.form.InsideLook.jabsSpear(player);
			return spear ? Kind.SPEAR : Kind.SWORD;
		}
		if (hit instanceof BlockHitResult block) {
			return NanoTools.kindFor(player.level().getBlockState(block.getBlockPos()));
		}
		return Kind.NONE;
	}

	/**
	 * Falling onto a smash with a mace inside (1.8.0, see MaceSmash): the fist becomes the mace's head on the way down
	 * (your own fall as your game measures it; anyone else's from how fast they're dropping).
	 */
	private static boolean maceFall(final Player player) {
		final nanotechbody.form.NanoState nano = nanotechbody.form.NanoAttachments.get(player);
		if (nano.form() != nanotechbody.form.NanoForm.HUMAN || !nano.feature(nanotechbody.form.NanoFeatures.LANDING) || !player.getMainHandItem().isEmpty()
			|| player.onGround() || player.isFallFlying() || player.isInWater() || player.getAbilities().flying
			|| nanotechbody.form.InsideLook.of(player).get(nanotechbody.form.InsideKind.MACE).isEmpty()) {
			return false;
		}
		return player == Minecraft.getInstance().player ? player.fallDistance > 2.5 : player.yo - player.getY() > 0.35;
	}

	/** What another player is pointing at, the way their own game would see it. */
	private static @Nullable HitResult aim(final Player player, final float partialTicks) {
		final Vec3 eye = player.getEyePosition(partialTicks);
		final Vec3 look = player.getViewVector(partialTicks);
		final double reach = player.blockInteractionRange();
		final BlockHitResult block = player.level().clip(new ClipContext(eye, eye.add(look.scale(reach)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
		final double entityReach = player.entityInteractionRange();
		final Vec3 end = eye.add(look.scale(entityReach));
		final AABB search = player.getBoundingBox().expandTowards(look.scale(entityReach)).inflate(1.0);
		final EntityHitResult entity = ProjectileUtil.getEntityHitResult(
			player, eye, end, search, (Entity e) -> !e.isSpectator() && e.isPickable(), entityReach * entityReach
		);
		if (entity != null && (block.getType() == HitResult.Type.MISS || eye.distanceToSqr(entity.getLocation()) < eye.distanceToSqr(block.getLocation()))) {
			return entity;
		}
		return block;
	}

	private static void shiftSound(final Player player) {
		player.level()
			.playLocalSound(
				player.getX(),
				player.getY() + 1.0,
				player.getZ(),
				NanoSounds.TOOL_SHIFT,
				SoundSource.PLAYERS,
				0.3F,
				0.95F + player.getRandom().nextFloat() * 0.1F,
				false
			);
	}
}
