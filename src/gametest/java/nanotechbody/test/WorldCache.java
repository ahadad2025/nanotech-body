package nanotechbody.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Land made in an earlier run, put into a new world of the same seed before anyone goes there, so a test in a real place
 * doesn't wait minutes for it to be made again: the region files in the folder NANOTECH_CACHE names (none: nothing happens).
 */
final class WorldCache {
	private WorldCache() {
	}

	static void restore(final TestServerContext server) {
		final String folder = System.getenv().getOrDefault("NANOTECH_CACHE", "");
		if (folder.isEmpty()) {
			return;
		}
		server.runOnServer(s -> {
			final Path world = s.getWorldPath(LevelResource.ROOT).resolve("dimensions/minecraft/overworld");
			int copied = 0;
			for (String kind : new String[] {"region", "poi"}) {
				final Path from = Path.of(folder).resolve(kind);
				if (!Files.isDirectory(from)) {
					continue;
				}
				try (Stream<Path> files = Files.list(from)) {
					Files.createDirectories(world.resolve(kind));
					for (Path file : files.toList()) {
						final Path to = world.resolve(kind).resolve(file.getFileName().toString());
						if (!Files.exists(to)) {
							Files.copy(file, to);
							copied++;
						}
					}
				} catch (IOException e) {
					throw new RuntimeException(e);
				}
			}
			System.out.println("[nanotech-test] land from an earlier run put in: " + copied + " files");
		});
	}
}
