package nanotechbody.client.bloom;

import nanotechbody.bloom.BloomMobs;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** The Nanite Bloom on the game's side (1.19.5): how its life is drawn. */
public final class BloomClient {
	private BloomClient() {
	}

	public static void init() {
		BloomModels.init();
		EntityRendererRegistry.register(BloomMobs.GLIMMER, GlimmerRenderer::new);
		EntityRendererRegistry.register(BloomMobs.TUMBLER, TumblerRenderer::new);
		EntityRendererRegistry.register(BloomMobs.SHARDLING, ShardlingRenderer::new);
		EntityRendererRegistry.register(BloomMobs.SHARD, ShardRenderer::new);
		EntityRendererRegistry.register(nanotechbody.bloom.Bloom.SHARD_ARROW_ENTITY, ShardArrowRenderer::new);
		EntityRendererRegistry.register(BloomMobs.SENTRY, SentryRenderer::new);
		EntityRendererRegistry.register(BloomMobs.BLOOMBACK, BloombackRenderer::new);
		EntityRendererRegistry.register(BloomMobs.LURKER, LurkerRenderer::new);
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(BloomClient::sparks);
	}

	/** (1.27.0) Out in a Bloom while it thunders, the nanites in you crackle with the storm: sparks dance over you now and then. */
	private static void sparks(final net.minecraft.client.Minecraft minecraft) {
		if (minecraft.level == null || minecraft.isPaused() || !minecraft.level.isThundering()) {
			return;
		}
		final net.minecraft.util.RandomSource random = minecraft.level.getRandom();
		for (net.minecraft.world.entity.player.Player player : minecraft.level.players()) {
			if (random.nextInt(4) == 0 && (minecraft.player == null || player.distanceToSqr(minecraft.player) < 48 * 48)
				&& nanotechbody.bloom.Storms.crackling(player)) {
				minecraft.level.addParticle(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, player.getRandomX(0.8),
					player.getY() + random.nextDouble() * player.getBbHeight(), player.getRandomZ(0.8), 0.0, 0.02, 0.0);
			}
		}
	}
}
