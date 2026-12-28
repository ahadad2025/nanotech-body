package nanotechbody.form;

import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Flowing over rough ground: a nanite body pours up steps instead of stopping at them. Walking, it flows up anything
 * a block and a bit high (no jumping at every rise in a forest or on a hill); sprinting, or walking into a ledge and
 * pushing on for a moment, ledges up to about as tall as you are. Crouching keeps the game's own small step (so
 * crouching at an edge still holds you there), and so does anything that isn't walking on the ground (flying, riding,
 * swimming).
 *
 * Jumping at a ledge you could flow up on foot, the body pours up over its edge as you reach it (once a jump), so
 * jumping never gets you stuck where walking wouldn't.
 *
 * Chilled (see ChillRules), the nanites are too stiff for any of the big pouring: they still flow up a block, but
 * no ledges and no pouring up over an edge from a jump.
 *
 * It's how far {@code maxUpStep} lets you go (see LivingEntityMixin); your own game works out the pushing.
 */
public final class FlowRules {
	private FlowRules() {
	}

	/** How high the body flows up walking, and sprinting (blocks, at normal size). */
	public static final float WALK_STEP = 1.25F;
	public static final float SPRINT_STEP = 2.1F;
	/** A ball rolls up anything a block and a bit high too. */
	public static final float BALL_STEP = 1.25F;
	/** Walking into a ledge and pushing on this long (ticks) pours you up it like sprinting does. */
	public static final int LEDGE_AFTER = 6;

	/** Jumping at a ledge: how far above your feet its top can be for the body to pour up over it (blocks, at normal size). */
	public static final float MANTLE_REACH = 1.1F;
	/** How hard it lifts you over (the speed of a jump). */
	private static final double MANTLE_LIFT = 0.42;

	/** How long your own player has been pushing into a ledge (your own game keeps this). */
	private static float ledgeTicks;
	private static final double SLANT = 0.6;
	private static final float SLIDING = 0.6F;
	private static int toLedge;
	private static final int TO_LEDGE = 3;
	private static final double SQUARELY = 0.8;
	/** Poured up over a ledge already since leaving the ground (once a jump, so walls can't be climbed this way). */
	private static boolean mantled;

	/** Once a tick, before your own player moves: still pushing into a ledge? Jumped at one you can pour up? */
	public static void clientTick(final Player player, final net.minecraft.world.phys.Vec3 travelInput) {
		final boolean keys = travelInput.x * travelInput.x + travelInput.z * travelInput.z > 0.0025;
		final boolean pushing = player.onGround() && player.horizontalCollision && !player.isShiftKeyDown() && keys
			&& player.getDeltaMovement().horizontalDistanceSqr() < 0.05 * 0.05;
		Vec3 going = player.getDeltaMovement();
		Vec3 wish = player.onGround() && !player.isShiftKeyDown() && keys ? wish(player, travelInput) : Vec3.ZERO;
		boolean slides = !pushing
			&& player.horizontalCollision
			&& (Math.abs(wish.x) > 0.6 && Math.abs(going.x) < 0.01 || Math.abs(wish.z) > 0.6 && Math.abs(going.z) < 0.01);
		ledgeTicks = pushing ? ledgeTicks + 1.0F : (slides ? ledgeTicks + 0.6F : 0.0F);
		toLedge = !player.isSprinting() && canFlow(player) && twoHigh(player, wish, going.horizontalDistance() / 0.546) ? toLedge + 1 : 0;
		if (player.onGround()) {
			mantled = false;
			return;
		}
		// in the air (a jump at a ledge too tall to jump up): the body pours up over the edge, the way it flows up
		// that ledge on foot, so jumping at it never gets you stuck where walking wouldn't
		if (!mantled && keys && player.horizontalCollision && !player.isShiftKeyDown() && player.getDeltaMovement().y < 0.15 && canFlow(player)) {
			final float yaw = player.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD;
			final double sin = net.minecraft.util.Mth.sin(yaw);
			final double cos = net.minecraft.util.Mth.cos(yaw);
			double wx = travelInput.x * cos - travelInput.z * sin;
			double wz = travelInput.z * cos + travelInput.x * sin;
			final double length = Math.sqrt(wx * wx + wz * wz);
			wx /= length;
			wz /= length;
			final net.minecraft.world.phys.AABB box = player.getBoundingBox();
			final net.minecraft.world.phys.AABB ahead = box.move(wx * 0.25, 0.0, wz * 0.25);
			double top = Double.NEGATIVE_INFINITY;
			for (net.minecraft.world.phys.shapes.VoxelShape shape : player.level().getBlockCollisions(player, ahead)) {
				top = Math.max(top, shape.max(net.minecraft.core.Direction.Axis.Y));
			}
			final double above = top - box.minY;
			if (above > 0.05 && above <= MANTLE_REACH * player.getScale()
				&& player.level().noCollision(player, box.move(wx * 0.3, above + 0.02, wz * 0.3))) {
				mantled = true;
				final net.minecraft.world.phys.Vec3 motion = player.getDeltaMovement();
				player.setDeltaMovement(motion.x, Math.max(motion.y, MANTLE_LIFT), motion.z);
			}
		}
	}

	private static Vec3 wish(final Player player, final Vec3 travelInput) {
		float yaw = player.getYRot() * (float) (Math.PI / 180.0);
		double x = travelInput.x * Mth.cos(yaw) - travelInput.z * Mth.sin(yaw);
		double z = travelInput.z * Mth.cos(yaw) + travelInput.x * Mth.sin(yaw);
		double length = Math.max(1.0, Math.sqrt(x * x + z * z));
		return new Vec3(x / length, 0.0, z / length);
	}

	private static boolean twoHigh(final Player player, final Vec3 wish, final double speed) {
		if (!(speed < 0.08) && !(Math.max(Math.abs(wish.x), Math.abs(wish.z)) < 0.8)) {
			double scale = player.getScale();
			AABB box = player.getBoundingBox().deflate(0.02);

			for (double far = 0.3; far < 0.35 + speed * 18.0; far += 0.3) {
				AABB there = box.move(wish.x * far, 0.0, wish.z * far);
				double top = Double.NEGATIVE_INFINITY;

				for (VoxelShape shape : player.level().getBlockCollisions(player, there)) {
					top = Math.max(top, shape.max(Axis.Y));
				}

				double high = top - player.getY();
				if (!(high <= 0.6)) {
					boolean straight = Math.abs(wish.x) >= Math.abs(wish.z)
						? !player.level().noCollision(player, box.move(wish.x * far, 0.0, 0.0))
						: !player.level().noCollision(player, box.move(0.0, 0.0, wish.z * far));
					return straight
						&& high > 1.25 * scale
						&& high <= 2.1F * scale
						&& player.level().noCollision(player, there.move(0.0, high + 0.05, 0.0))
						&& (!SlipRules.canSlip(player) || SlipRules.touching(player.level(), there, true, Math.abs(wish.x) >= Math.abs(wish.z) ? 1 : 4) == null);
				}
			}

			return false;
		} else {
			return false;
		}
	}

	/** Can this player's body flow (the power on, walking about in their own shape: not flying, riding or swimming)? */
	private static boolean canFlow(final Player player) {
		if (player.level().isClientSide() && !FormRules.clientHasPowers.getAsBoolean()) {
			return false;
		}
		final NanoState state = NanoAttachments.get(player);
		return state.feature(NanoFeatures.FLOW) && !state.chilled() && state.form() == NanoForm.HUMAN && !player.isPassenger() && !player.getAbilities().flying
			&& !player.isSwimming() && !player.isInWater() && !player.isFallFlying() && !player.isSpectator() && !player.onClimbable();
	}

	/** The step height to use: the game's own ({@code original}), or the flow's when that's higher. */
	public static float step(final Player player, final float original) {
		if (player.level().isClientSide() && !FormRules.clientHasPowers.getAsBoolean()) {
			return original;
		}

		NanoState state = NanoAttachments.get(player);
		if (state.feature(33554432L)
			&& !player.isShiftKeyDown()
			&& !player.isPassenger()
			&& !player.getAbilities().flying
			&& !player.isSwimming()
			&& !player.isSleeping()
			&& !player.isFallFlying()
			&& !player.isSpectator()) {
			float flow = switch (state.form()) {
				case HUMAN, BRIDGE -> state.chilled() || !player.isSprinting() && (!player.isLocalPlayer() || !(ledgeTicks >= 6.0F) && toLedge < 3) ? 1.25F : 2.1F;
				case BALL -> 1.25F;
				default -> 0.0F;
			};
			return Math.max(original, flow * player.getScale());
		} else {
			return original;
		}
	}
}
