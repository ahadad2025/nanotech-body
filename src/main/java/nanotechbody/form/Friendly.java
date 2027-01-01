package nanotechbody.form;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.golem.AbstractGolem;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;

/**
 * (1.19.5) Who the nanites' own powers leave alone, so a fight in a village (a raid) doesn't turn on the village:
 * villagers and wandering traders, golems (iron, snow, copper), allays, happy ghasts, anyone's tamed animals, and players
 * you can't hurt. The swarm shot never goes for them, the elytra's fireworks and the blasts don't hurt or throw them, and
 * the mace smash spares them. A golem (or any of them) that's after you isn't spared: the world knows that, a player's game
 * doesn't, so the swarm's aim leaves golems alone either way. Your own hands and weapons still hit whatever you hit.
 */
public final class Friendly {
	private Friendly() {
	}

	public static boolean spared(final Entity entity, final Player by) {
		if (entity instanceof Mob mob && mob.getTarget() == by) {
			return false;
		}
		if (entity instanceof AbstractVillager || entity instanceof Allay || entity instanceof HappyGhast
			|| entity instanceof AbstractGolem && !(entity instanceof Enemy)) {
			return true;
		}
		if (entity instanceof OwnableEntity pet && pet.getOwnerReference() != null) {
			return true;
		}
		return entity instanceof Player other && other != by && !by.canHarmPlayer(other);
	}

	/**
	 * (1.30.0) Teammates, for flying together: on the same scoreboard team (/team), or, where neither of you is on one, any
	 * other player (most worlds with friends never set teams up).
	 */
	public static boolean teammates(final Player a, final Player b) {
		if (a == b) {
			return false;
		}
		if (a.getTeam() == null && b.getTeam() == null) {
			return true;
		}
		return a.getTeam() != null && a.getTeam() == b.getTeam();
	}

	/** Is this out to hurt you or the village: a monster, or a mob that's after you? */
	public static boolean hostile(final Entity entity, final Player by) {
		return entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() == by;
	}

	/**
	 * (1.32.0) Does this fight you without being asked to: a monster (not a neutral one minding its own business, like an
	 * enderman, a zombified piglin or a piglin), or any mob that's after you? It's all a swarm may pick for itself.
	 */
	public static boolean fights(final Entity entity, final Player by) {
		if (!hostile(entity, by)) {
			return false;
		}
		final boolean neutral = entity instanceof net.minecraft.world.entity.NeutralMob
			|| entity instanceof net.minecraft.world.entity.monster.piglin.AbstractPiglin
				&& !(entity instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute); // (1.33.5) (a brute never minds its own business)
		return !neutral || entity instanceof Mob mob && (mob.getTarget() == by || mob.isAggressive());
	}
}
