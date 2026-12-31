package nanotechbody.form;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** (1.33.3) Is there anything for your kinetic blast to hit, in front of you and within its reach? Your own game asks this too. */
public final class BlastReach {
	private BlastReach() {
	}

	/** A creature, or something an arrow would hit (the same as the world looks for, see NanoServer.blastReaches). */
	public static boolean finds(final Player player) {
		final float power = KineticRules.power(NanoAttachments.charge(player));
		final SuitEnchants.Part part = SuitEnchants.Part.BLAST;
		final int piercing = SuitEnchants.level(player, part, net.minecraft.world.item.enchantment.Enchantments.PIERCING);
		final int multishot = SuitEnchants.level(player, part, net.minecraft.world.item.enchantment.Enchantments.MULTISHOT);
		final double range = KineticRules.range(power) * (1.0 + 0.15 * piercing);
		final double cosHalf = Math.cos(Math.toRadians(multishot > 0 ? KineticRules.MULTISHOT_HALF_ANGLE : KineticRules.HALF_ANGLE));
		final Vec3 eye = player.getEyePosition();
		final Vec3 look = player.getLookAngle();
		for (final Entity thing : player.level().getEntities(player, player.getBoundingBox().inflate(range), e -> e != player && e.isAlive() && !e.isSpectator()
			&& (ShotHits.hittable(e) || e instanceof LivingEntity && !(e instanceof net.minecraft.world.entity.decoration.ArmorStand)))) {
			final Vec3 to = thing.getBoundingBox().getCenter().subtract(eye);
			final double distance = to.length();
			if (distance <= range && (distance <= 1.5 || to.normalize().dot(look) >= cosHalf)) {
				return true;
			}
		}
		return false;
	}
}
