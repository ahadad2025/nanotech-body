package nanotechbody.client.bloom;

import nanotechbody.bloom.BloomMobs;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** The Nanite Bloom on the game's side (1.19.5): how its life is drawn. */
public final class BloomClient {
	private BloomClient() {
	}

	public static void init() {
		BloomModels.init();
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.GLIMMER, GlimmerRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.TUMBLER, TumblerRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.SHARDLING, ShardlingRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.SHARD, ShardRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, nanotechbody.bloom.Bloom.SHARD_ARROW_ENTITY, ShardArrowRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.SENTRY, SentryRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.BLOOMBACK, BloombackRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.LURKER, LurkerRenderer::new);
	}
}
