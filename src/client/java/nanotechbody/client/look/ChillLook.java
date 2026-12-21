package nanotechbody.client.look;

import nanotechbody.client.NanoLook;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;

/**
 * How a chilled nanite body looks (see ChillRules): the cubes go a frosty blue, and snowflakes drift off it, so everyone
 * around can see the cold has it (and when it thaws).
 */
public final class ChillLook {
	private ChillLook() {
	}

	/** How blue the cubes go at most (0 to 1). */
	private static final float MOST = 0.75F;
	/** Thawing: the frost fades over this many ticks at the end. */
	private static final float THAW = 8.0F;

	/** How frosted this body looks right now (0: not at all). */
	public static float frost(final NanoState state) {
		if (!state.chilled()) {
			return 0.0F;
		}
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return 0.0F;
		}
		final float left = state.chillEnds() - (minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
		return MOST * Math.clamp(left / THAW, 0.0F, 1.0F);
	}

	/** (1.30.1) ...and for this player's body: none while it's shaken loose (The Unbound's spear isn't the cold). */
	public static float frost(final NanoState state, final int entityId) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level != null && minecraft.level.getEntity(entityId) instanceof Player player && NanoAttachments.loose(player)) {
			return 0.0F;
		}
		return frost(state);
	}

	/** A cube's color (ARGB, multiplied with its picture) with this much frost on it: cooler, toward ice blue. */
	public static int frosted(final int argb, final float frost) {
		if (frost <= 0.0F) {
			return argb;
		}
		final int a = argb >>> 24;
		final int r = Math.round(((argb >> 16) & 0xFF) * (1.0F - 0.42F * frost));
		final int g = Math.round(((argb >> 8) & 0xFF) * (1.0F - 0.16F * frost));
		final int b = argb & 0xFF;
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/** How far toward white the frost turns the cubes at most (the white flash a creeper gets, 0 to 1). */
	private static final float WHITEN = 0.7F;

	/** A cube's overlay (the hurt red, the white flash) with this much frost on it: whiter, the red of a hit still showing. */
	public static int frostOverlay(final int overlay, final float frost) {
		if (frost <= 0.0F) {
			return overlay;
		}
		final int u = Math.max(overlay & 0xFFFF, net.minecraft.client.renderer.texture.OverlayTexture.u(frost / MOST * WHITEN));
		return net.minecraft.client.renderer.texture.OverlayTexture.pack(u, overlay >>> 16);
	}

	/** Once a tick: snowflakes drifting off every chilled body near you (not your own in first person: they'd be in your eyes). */
	public static void tick(final Minecraft minecraft) {
		if (minecraft.level == null || minecraft.player == null || !NanoSettings.enabled || minecraft.isPaused()) {
			return;
		}
		for (Player player : minecraft.level.players()) {
			final NanoState state = NanoAttachments.get(player);
			if (!state.chilled() || player.isInvisible() || !NanoLook.drawsCubes(player)
				|| player == minecraft.player && minecraft.options.getCameraType().isFirstPerson() || player.getRandom().nextInt(3) != 0) {
				continue;
			}
			final double x = player.getX() + (player.getRandom().nextDouble() - 0.5) * player.getBbWidth() * 1.3;
			final double y = player.getY() + player.getRandom().nextDouble() * player.getBbHeight();
			final double z = player.getZ() + (player.getRandom().nextDouble() - 0.5) * player.getBbWidth() * 1.3;
			if (NanoAttachments.loose(player)) {
				// (1.30.1) shaken loose: cubes jostling free instead of snowflakes
				minecraft.level.addParticle(new net.minecraft.core.particles.DustParticleOptions(0x5CF2E8, 0.6F), x, y, z, 0.0, 0.02, 0.0);
			} else {
				minecraft.level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0.0, -0.03, 0.0);
			}
		}
	}
}
