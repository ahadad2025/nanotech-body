package nanotechbody.client.hive;

import nanotechbody.hive.HiveContent;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** The Hive on the game's side (1.29.0): how its swarm and the swarm's cubes are drawn. */
public final class HiveClient {
	private HiveClient() {
	}

	public static void init() {
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, HiveContent.HIVE_SWARM, HiveSwarmRenderer::new);
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, HiveContent.HIVE_CUBE, HiveCubeRenderer::new);
	}
}
