package nanotechbody.client.bloom;

import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.bloom.LatticeStrand;
import nanotechbody.bloom.Storms;
import nanotechbody.burnt.Burnt;
import nanotechbody.client.look.SentryView;
import nanotechbody.lost.Lost;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;

/** The Nanite Bloom on the game's side (1.19.5): how its life is drawn. */
public final class BloomClient {
	private BloomClient() {
	}

	public static void init() {
		BloomModels.init();
		SentryView.init();
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.GLIMMER, GlimmerRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.TUMBLER, TumblerRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.SHARDLING, ShardlingRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.SHARD, ShardRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, nanotechbody.bloom.Bloom.SHARD_ARROW_ENTITY, ShardArrowRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.SENTRY, SentryRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.TAME_SENTRY, SentryRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.BLOOMBACK, BloombackRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, BloomMobs.LURKER, LurkerRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Burnt.CINDER, CinderRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Burnt.SLAG, SlagRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, Lost.ECHO, EchoRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, LatticeStrand.TYPE, LatticeStrandRenderer::new);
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
