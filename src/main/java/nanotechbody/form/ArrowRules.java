package nanotechbody.form;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.phys.Vec3;

/**
 * Arrows slip through a nanite body the way the body slips through bars (see SlipRules): it never even touches you. The
 * cubes open a hole as it reaches you, it flies on through at full speed and out the other side, and the hole closes up
 * behind it. It's the same knack, so it takes the same shapes (your own body, suit on or off (the suit is nanites too),
 * the swarm, the glider, thrusters, the grapple, climbing: not a ball, a block or a mob copy), and cold stops it like the
 * rest (see ChillRules). Each arrow costs a little energy; out of energy, arrows hit you again.
 *
 * Not everything shot at you is an arrow you can let through: a trident is too big, a Nanite Arrow or a Tracker Arrow
 * is nanites too (it catches hold), and a Stray's arrow is cold (it chills you, and hits).
 *
 * Cold, here: a snowball, a Frostbite's ice ball (26.4), a Stray's arrow.
 */
public final class ArrowRules {
	private ArrowRules() {
	}

	/** Energy each arrow takes to let through (where powers cost energy). */
	public static final float COST = 4.0F;

	/** Could this arrow slip through this player right now (energy aside)? */
	public static boolean slipsThrough(final Player player, final AbstractArrow arrow) {
		if (player.isSpectator() || player.isPassenger() || arrow instanceof ThrownTrident || arrow instanceof nanotechbody.gadget.TrackerArrow
			|| arrow instanceof nanotechbody.gadget.NaniteArrow || strays(arrow)) {
			return false;
		}
		final NanoState state = NanoAttachments.get(player);
		return state.feature(NanoFeatures.ARROWS) && SlipRules.slipForm(state.form());
	}

	/** In a player's own game: show an arrow slipping through someone (the hole in their cubes; set by the game's own side). */
	public static volatile Parted clientParted = (player, arrow, at) -> {
	};

	public interface Parted {
		void parted(Player player, AbstractArrow arrow, Vec3 at);
	}

	/**
	 * This arrow, about to reach this player here: does it slip through instead (on the world's side, paid for)? If so it
	 * flies on as if they weren't there, and never hits them after.
	 */
	public static boolean passes(final AbstractArrow arrow, final Player player, final Vec3 at) {
		final boolean through;
		if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
			through = nanotechbody.server.ArrowServer.through(serverPlayer, arrow, at);
		} else if (arrow.level().isClientSide() && clientThinksThrough(player, arrow)) {
			through = true;
			clientParted.parted(player, arrow, at);
		} else {
			through = false;
		}
		if (through) {
			final nanotechbody.mixin.AbstractArrowAccessor access = (nanotechbody.mixin.AbstractArrowAccessor) arrow;
			if (access.nanotech$ignored() == null) {
				access.nanotech$setIgnored(new it.unimi.dsi.fastutil.ints.IntOpenHashSet(2));
			}
			access.nanotech$ignored().add(player.getId());
		}
		return through;
	}

	/** In a player's own game (it flies on smoothly there too): your own energy counts; someone else's, the world decides. */
	public static boolean clientThinksThrough(final Player player, final AbstractArrow arrow) {
		if (!FormRules.clientHasPowers.getAsBoolean() || !slipsThrough(player, arrow)) {
			return false;
		}
		return !player.isLocalPlayer() || !EnergyRules.fair(player) || NanoAttachments.energy(player) >= COST - 1.0E-3F;
	}

	/** Shot by a Stray (its arrows are cold)? */
	private static boolean strays(final AbstractArrow arrow) {
		return arrow.getOwner() instanceof net.minecraft.world.entity.monster.skeleton.Stray;
	}

	/** Is this cold (a snowball, an ice ball, a Stray's arrow)? */
	public static boolean cold(final Projectile projectile) {
		return nanotechbody.Versions.coldProjectile(projectile) || projectile instanceof AbstractArrow arrow && strays(arrow);
	}

	/** What it was, for the log. */
	public static String coldName(final Projectile projectile) {
		return projectile instanceof AbstractArrow ? "a Stray's arrow" : projectile.getType().getDescription().getString().toLowerCase(java.util.Locale.ROOT);
	}

	/** Caught on a shield held up toward it? */
	public static boolean blocked(final Player player, final Projectile projectile) {
		if (!player.isBlocking()) {
			return false;
		}
		final Vec3 look = player.getViewVector(1.0F);
		final Vec3 toward = projectile.position().subtract(player.position());
		return new Vec3(toward.x, 0.0, toward.z).normalize().dot(new Vec3(look.x, 0.0, look.z).normalize()) > 0.0;
	}
}
