package nanotechbody.client;

import nanotechbody.form.NanoAttachments;
import net.minecraft.world.entity.player.Player;

/** Who is drawn as nanite cubes. */
public final class NanoLook {
	private NanoLook() {
	}

	/**
	 * Players who absorbed nanites. In a world without the mod nobody can absorb anything,
	 * so there the look is just a cosmetic for everyone (like the early test builds).
	 */
	public static boolean cubes(final Player player) {
		return NanoSettings.enabled && (!NanoInput.worldHasMod() || NanoAttachments.get(player).absorbed());
	}

	/**
	 * Drawn as cubes right now: the cube look, except a finished copy of someone else's skin (see MimicLook.perfect),
	 * unless they're blending in (the chameleon needs the cubes, in whatever skin they're wearing).
	 */
	public static boolean drawsCubes(final Player player) {
		return cubes(player) && (!nanotechbody.client.look.MimicLook.perfect(player) || nanotechbody.form.ChameleonRules.blending(player));
	}

	/**
	 * Giant: the cubes spread out rather than grow, so a giant is see-through (each cube this share of the size it would
	 * be if it grew with the body: about its normal size). Packed in (smaller than normal), they shrink with the body.
	 */
	public static float spread(final float scale) {
		return scale > 1.02F ? Math.max(0.45F, 1.2F / scale) : 1.0F;
	}

	// ------------------------------------------------------------------ the game's accessibility settings

	/**
	 * How fast enchantment shimmers move, from the game's Glint Speed setting (1 at the game's usual setting, 0 when
	 * it's turned all the way down: the shimmer stays still, the way the game's own glint does).
	 */
	public static float glintSpeed() {
		final net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
		return minecraft.options == null ? 1.0F : (float) (minecraft.options.glintSpeed().get() / 0.5);
	}

	/** How bright enchantment shimmers are, from the game's Glint Strength setting (1 at the usual setting, 0 for none). */
	public static float glintStrength() {
		final net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
		return minecraft.options == null ? 1.0F : (float) (minecraft.options.glintStrength().get() / 0.75);
	}

	/** Hide Lightning Flashes is on: big bright flashes (the suit's change, a book soaking in, bursts) are kept soft. */
	public static boolean calm() {
		final net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
		return minecraft.options != null && minecraft.options.hideLightningFlash().get();
	}

	/** A flash's brightness, softened when Hide Lightning Flashes is on. */
	public static float flash(final float strength) {
		return calm() ? strength * 0.3F : strength;
	}
}
