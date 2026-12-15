package nanotechbody.water;

import nanotechbody.form.EnergyRules;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Gathering water with Riptide (see RiptideRules, HeldWater): from the rain falling on you, or from the sea (water you're
 * in, or look at, close by). The water is never taken from anywhere (the sea stays as it was), and never left anywhere
 * as real water: what's set is solid water (SolidWaterBlock), and what's thrown or let go splashes and is gone.
 */
public final class WaterRules {
	private WaterRules() {
	}

	/** How far off you can gather the sea from (blocks), and how far off held water floats (nearest, at first, farthest). */
	public static final double SEA_REACH = 6.0;
	public static final float NEAREST = 2.0F;
	public static final float HELD = 3.5F;
	public static final float FARTHEST = 8.0F;
	/** What it costs: gathering, throwing, and setting (each block). */
	public static final float GATHER_COST = 2.0F;
	public static final float THROW_COST = 2.0F;
	public static final float SET_COST_EACH = 0.2F;
	/** Swimming through the rain: a trickle, like the scout swarm (energy each tick). */
	public static final float RAIN_SWIM_COST = 0.5F / 20.0F;

	/** Does water boil away here (the Nether)? */
	public static boolean boilsAway(final Level level, final BlockPos pos) {
		return level.environmentAttributes().getValue(net.minecraft.world.attribute.EnvironmentAttributes.WATER_EVAPORATES, pos);
	}

	/** Rain to gather: it's raining on this player. */
	public static boolean rainHere(final Player player) {
		return nanotechbody.form.RiptideRules.inRain(player) && !boilsAway(player.level(), player.blockPosition());
	}

	/** The sea to gather: water this player is in, or looks at close by (none where water boils away). */
	public static boolean seaHere(final Player player) {
		if (boilsAway(player.level(), player.blockPosition())) {
			return false;
		}
		if (player.isInWater()) {
			return true;
		}
		final Vec3 eye = player.getEyePosition();
		final BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getViewVector(1.0F).scale(SEA_REACH)),
			ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
		return hit.getType() != HitResult.Type.MISS && player.level().getFluidState(hit.getBlockPos()).is(FluidTags.WATER);
	}

	/** Can this player gather water now (Riptide on, and rain or the sea here)? */
	public static boolean canGather(final Player player) {
		return nanotechbody.form.RiptideRules.on(player) && (rainHere(player) || seaHere(player));
	}

	/** Is there energy enough for this (or no costs here)? */
	public static boolean affords(final Player player, final float cost) {
		return EnergyRules.energy(player) >= cost - 1.0E-3F;
	}
}
