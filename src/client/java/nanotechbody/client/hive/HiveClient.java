package nanotechbody.client.hive;

import nanotechbody.hive.HiveContent;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

/** The Hive on the game's side (1.29.0): how its swarm and the swarm's cubes are drawn. */
public final class HiveClient {
	private HiveClient() {
	}

	public static void init() {
		EntityRendererRegistry.register(HiveContent.HIVE_SWARM, HiveSwarmRenderer::new);
		EntityRendererRegistry.register(HiveContent.HIVE_CUBE, HiveCubeRenderer::new);
	}
}
