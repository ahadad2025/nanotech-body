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
	}
}
