package nanotechbody.server;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import nanotechbody.NanoSounds;
import nanotechbody.NanotechBody;
import nanotechbody.form.ArrowRules;
import nanotechbody.net.NanoPayloads;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;

/** Arrows slipping through nanite bodies (see ArrowRules), on the world's side: paid for, heard, and shown to everyone near. */
public final class ArrowServer {
	private ArrowServer() {
	}

	/** For the tests: how many arrows have slipped through anyone since the world started. */
	public static int passed;

	/** Does this arrow, hitting this player here, slip through (paid for now, if so)? */
	public static boolean through(final ServerPlayer player, final AbstractArrow arrow, final Vec3 at) {
		if (!ArrowRules.slipsThrough(player, arrow) || !NanoServer.drain(player, ArrowRules.COST)) {
			return false;
		}
		passed++;
		final Vec3 way = arrow.getDeltaMovement();
		player.level().playSound(null, at.x, at.y, at.z, NanoSounds.SCATTER, SoundSource.PLAYERS, 0.45F, 1.75F + player.getRandom().nextFloat() * 0.2F);
		// everyone near sees the cubes part round it (and the player too, in third person)
		final NanoPayloads.ArrowThrough shown = new NanoPayloads.ArrowThrough(player.getId(), arrow.getId(), (float) at.x, (float) at.y, (float) at.z,
			(float) way.x, (float) way.y, (float) way.z);
		final java.util.Set<ServerPlayer> watchers = new java.util.HashSet<>(PlayerLookup.tracking(player));
		watchers.add(player);
		for (ServerPlayer watcher : watchers) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.ArrowThrough.TYPE)) {
				ServerPlayNetworking.send(watcher, shown);
			}
		}
		NanotechBody.event("[nanotech] an arrow slipped through {} ({} energy left)", player.getName().getString(),
			String.format("%.1f", nanotechbody.form.NanoAttachments.energy(player)));
		return true;
	}
}
