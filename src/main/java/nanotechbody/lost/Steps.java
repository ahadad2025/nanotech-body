package nanotechbody.lost;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import nanotechbody.Versions;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What each player did in the last four seconds, tick by tick: for the Echoes, and for the step back their Stray Memory teaches. */
public final class Steps {
	/** Four seconds (ticks). */
	public static final int BACK = 80;
	private static final Map<UUID, Steps.Trail> TRAILS = new HashMap<>();

	private Steps() {
	}

	private static Steps.Trail trail(final UUID id) {
		return TRAILS.computeIfAbsent(id, one -> new Steps.Trail());
	}

	static void tick(final MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			Steps.Trail trail = trail(player.getUUID());
			Steps.Step last = trail.many > 0 ? trail.steps[(trail.next + BACK) % (BACK + 1)] : null;
			if (!player.isAlive() || player.isSpectator() || last != null && last.world() != player.level().dimension()) {
				trail.many = 0;
				if (!player.isAlive() || player.isSpectator()) {
					continue;
				}
			}

			float swing = Versions.swinging(player);
			boolean swung = swing >= 0.0F && (trail.swing < 0.0F || swing < trail.swing);
			trail.swing = swing;
			trail.steps[trail.next] = new Steps.Step(
				player.level().dimension(), player.position(), player.getYRot(), player.getXRot(), player.isCrouching(), swung, trail.shot
			);
			trail.shot = false;
			trail.next = (trail.next + 1) % (BACK + 1);
			trail.many = Math.min(trail.many + 1, BACK + 1);
		}
	}

	public static Steps.@Nullable Step ago(final UUID player, final int ticks) {
		Steps.Trail trail = TRAILS.get(player);
		return trail != null && trail.many > ticks && ticks <= BACK ? trail.steps[(trail.next + 2 * BACK + 1 - ticks) % (BACK + 1)] : null;
	}

	public static void shot(final UUID player) {
		trail(player).shot = true;
	}

	public static void forget(final Player player) {
		TRAILS.remove(player.getUUID());
		StepBack.forget(player.getUUID());
	}

	public record Step(ResourceKey<Level> world, Vec3 at, float yaw, float pitch, boolean crouching, boolean swung, boolean shot) {
	}

	private static final class Trail {
		final Steps.Step[] steps = new Steps.Step[BACK + 1];
		int next;
		int many;
		float swing = -1.0F;
		boolean shot;
	}
}
