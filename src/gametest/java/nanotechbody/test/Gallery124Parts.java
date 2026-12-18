package nanotechbody.test;

import java.util.Locale;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.bloom.Bloomback;
import nanotechbody.bloom.Lurker;
import nanotechbody.form.NanoForm;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;

/**
 * 1.24.0's quick test (NANOTECH_ONLY=mobs124): the Bloom's mobs as blocky models in a row (by day and by night), a shut
 * Lurker beside a real block of Bloom Moss, monsters allowed in the Bloom's glow at night (and not by day), and how far the
 * nearest Bloom and Bloom Heart are.
 */
final class Gallery124Parts {
	private Gallery124Parts() {
	}

	private static final int X = -56000;
	private static final double CX = X + 0.5;
	private static final double CZ = 0.5;
	private static final int GROUND = ActionScreenshots.GROUND;

	private static void log(final String text) {
		System.out.println("[nanotech-test] mobs124: " + text);
	}

	private static <T extends Mob> T place(final ServerLevel level, final EntityType<T> type, final double x, final double y, final double z) {
		final T mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(x, y, z, 180.0F, 0.0F);
		mob.setYHeadRot(180.0F);
		mob.yBodyRot = 180.0F;
		mob.setNoAi(true);
		mob.setPersistenceRequired();
		level.addFreshEntity(mob);
		return mob;
	}

	static void mobs(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 10", CX, GROUND, CZ));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 12) + " " + GROUND + " -8 " + (X + 12) + " " + (GROUND + 12) + " 24 minecraft:air");
		server.runCommand("fill " + (X - 12) + " " + (GROUND - 1) + " -8 " + (X + 12) + " " + (GROUND - 1) + " 24 nanotechbody:bloom_moss");
		server.runCommand("fillbiome " + (X - 12) + " " + (GROUND - 4) + " -8 " + (X + 12) + " " + (GROUND + 12) + " 24 nanotechbody:nanite_bloom");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("time set noon");
		server.runCommand("gamemode creative @a");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final double z = CZ + 5.0;
			place(level, BloomMobs.TUMBLER, CX - 4.2, GROUND, z);
			place(level, BloomMobs.GLIMMER, CX - 2.8, GROUND + 0.6, z);
			place(level, BloomMobs.SHARDLING, CX - 1.4, GROUND + 0.4, z);
			place(level, BloomMobs.SENTRY, CX + 0.2, GROUND + 0.3, z + 0.5);
			place(level, BloomMobs.BLOOMBACK, CX + 2.0, GROUND, z);
			place(level, BloomMobs.LURKER, CX + 4.0, GROUND, z).setHidden(false);
			// the second row: a Bloomback brushed bare, a little one, and a shut Lurker beside a real block of Bloom Moss
			place(level, BloomMobs.BLOOMBACK, CX - 3.0, GROUND, z + 3.0).setBare(true);
			place(level, BloomMobs.BLOOMBACK, CX - 1.2, GROUND, z + 3.0).setBaby(true);
			place(level, BloomMobs.LURKER, CX + 1.5, GROUND, z + 3.0).setHidden(true);
			level.setBlockAndUpdate(new BlockPos(X + 3, GROUND, (int) Math.floor(z + 3.0)), Bloom.BLOOM_MOSS.defaultBlockState());
		});
		context.waitTicks(40);
		ActionScreenshots.snap(context, "mobs124-day");
		server.runCommand("time set midnight");
		context.waitTicks(20);
		ActionScreenshots.snap(context, "mobs124-night");
		// up close from the side: the open Lurker and the Bloomback
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 60 15", CX + 6.5, GROUND, CZ + 3.0));
		server.runCommand("time set noon");
		context.waitTicks(20);
		ActionScreenshots.snap(context, "mobs124-side");
		// up close: the Tumbler, the Shardling and the Glimmer, and the shut Lurker beside a real block of moss
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 35 30", CX - 2.9, GROUND, CZ + 3.2));
		context.waitTicks(20);
		ActionScreenshots.snap(context, "mobs124-close");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 25", CX + 2.5, GROUND, CZ + 5.4));
		context.waitTicks(20);
		ActionScreenshots.snap(context, "mobs124-disguise");
		server.runCommand("kill @e[type=!player]");
		// monsters in the Bloom's glow: cube blooms all round a spot (block light 3 or 4 there)
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int dx = -3; dx <= 3; dx++) {
				for (int dz = -3; dz <= 3; dz++) {
					if ((dx + dz) % 3 == 0 && (dx != 0 || dz != 0)) {
						level.setBlockAndUpdate(new BlockPos(X + dx, GROUND, 12 + dz), Bloom.CUBE_BLOOM.defaultBlockState());
					}
				}
			}
		});
		context.waitTicks(20);
		for (String when : new String[] {"midnight", "noon"}) {
			server.runCommand("time set " + when);
			context.waitTicks(5);
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final BlockPos at = new BlockPos(X, GROUND, 12);
				final StringBuilder line = new StringBuilder(String.format(Locale.ROOT, "at %s (block light %d, in the Bloom %s): ", when,
					level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, at), level.getBiome(at).is(Bloom.BIOME)));
				for (EntityType<? extends Mob> type : java.util.List.<EntityType<? extends Mob>>of(BloomMobs.SHARDLING, BloomMobs.SENTRY, BloomMobs.LURKER,
					net.minecraft.world.entity.EntityTypes.ZOMBIE)) {
					int ok = 0;
					for (int i = 0; i < 200; i++) {
						if (SpawnPlacements.checkSpawnRules(type, level, EntitySpawnReason.NATURAL, at, level.getRandom())) {
							ok++;
						}
					}
					line.append(type.getDescription().getString()).append(' ').append(ok).append("/200  ");
				}
				log(line + (when.equals("midnight") ? "(expect all above 0; the Sentry about a third)" : "(expect all 0)"));
			});
		}
		// how far the nearest Bloom and Bloom Heart are from here
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final BlockPos from = new BlockPos(0, 80, 0);
			final var biome = level.findClosestBiome3d(b -> b.is(Bloom.BIOME), from, 6400, 32, 64);
			log("nearest Bloom from 0, 0: " + (biome == null ? "none within 6,400" : biome.getFirst().toShortString() + String.format(Locale.ROOT,
				" (%.0f blocks)", Math.sqrt(biome.getFirst().distSqr(from)))));
			final var structures = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
			final var heart = structures.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
				net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", "bloom_heart")));
			if (heart.isPresent()) {
				final var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(heart.get()), from,
					100, false);
				log("nearest Bloom Heart from 0, 0: " + (found == null ? "none" : found.getFirst().toShortString() + String.format(Locale.ROOT,
					" (%.0f blocks)", Math.sqrt(found.getFirst().distSqr(from)))));
				if (biome != null) {
					final var near = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(heart.get()),
						biome.getFirst(), 100, false);
					log("nearest Bloom Heart from that Bloom: " + (near == null ? "none" : near.getFirst().toShortString() + String.format(Locale.ROOT,
						" (%.0f blocks)", Math.sqrt(near.getFirst().distSqr(biome.getFirst())))));
				}
			}
		});
		server.runCommand("time set noon");
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		log("done");
	}
}
