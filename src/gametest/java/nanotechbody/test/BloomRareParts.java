package nanotechbody.test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import nanotechbody.bloom.BloomKeys;
import nanotechbody.bloom.BloomPlace;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

/**
 * How common is the Nanite Bloom (Dec 17: a new world found none within /locate's 6,400 blocks)? NANOTECH_ONLY=bloomrare:
 * for 40 world seeds, the overworld's own climate noise sampled every 96 blocks out to 6,400 blocks round 0, 0 (at y 80),
 * and the biome each of a few rules for where the Bloom goes (BloomPlace) would put there: how much of the land is Bloom,
 * and how far the nearest Bloom is in each world.
 */
final class BloomRareParts {
	private BloomRareParts() {
	}

	private static void log(final String text) {
		System.out.println("[nanotech-test] bloomrare: " + text);
	}

	/** A rule: temperatures, humidities (bits), weirdness stretches (BloomPlace bits), and a name. */
	private record Rule(String name, int temperatures, int humidities, int stretches) {
	}

	private static final Rule[] RULES = {
		new Rule("now: temperate, plains+forest, mid", 1 << 2, 1 << 1 | 1 << 2, BloomPlace.MID),
		new Rule("cool+temperate, plains+forest, mid", 1 << 1 | 1 << 2, 1 << 1 | 1 << 2, BloomPlace.MID),
		new Rule("cool+temperate, plains+forest+birch, mid", 1 << 1 | 1 << 2, 1 << 1 | 1 << 2 | 1 << 3, BloomPlace.MID),
		new Rule("cool+temperate, plains+forest, mid+high", 1 << 1 | 1 << 2, 1 << 1 | 1 << 2, BloomPlace.MID | BloomPlace.HIGH),
		new Rule("cool+temperate+warm, plains+forest, mid", 1 << 1 | 1 << 2 | 1 << 3, 1 << 1 | 1 << 2, BloomPlace.MID),
		new Rule("cool+temperate+warm, plains+forest, mid+high", 1 << 1 | 1 << 2 | 1 << 3, 1 << 1 | 1 << 2, BloomPlace.MID | BloomPlace.HIGH),
		new Rule("cool+temperate, plains+forest+birch, mid+high", 1 << 1 | 1 << 2, 1 << 1 | 1 << 2 | 1 << 3, BloomPlace.MID | BloomPlace.HIGH),
		new Rule("cool+temperate, plains+forest, mid+far", 1 << 1 | 1 << 2, 1 << 1 | 1 << 2, BloomPlace.MID | BloomPlace.FAR),
	};

	static void rare(final ClientGameTestContext context, final TestServerContext server) {
		final int seeds = Integer.parseInt(System.getenv().getOrDefault("NANOTECH_RARE_SEEDS", "40"));
		final int step = 96;
		final int radius = 6400;
		final List<Climate.ParameterList<ResourceKey<Biome>>> lists = new ArrayList<>();
		server.runOnServer(s -> {
			final int t = BloomPlace.temperatures;
			final int h = BloomPlace.humidities;
			final int w = BloomPlace.stretches;
			for (Rule rule : RULES) {
				BloomPlace.temperatures = rule.temperatures();
				BloomPlace.humidities = rule.humidities();
				BloomPlace.stretches = rule.stretches();
				lists.add(overworld());
			}
			BloomPlace.temperatures = t;
			BloomPlace.humidities = h;
			BloomPlace.stretches = w;
		});
		final long[] bloom = new long[RULES.length];
		final long[] land = new long[1];
		final double[][] nearest = new double[RULES.length][seeds];
		final long started = System.currentTimeMillis();
		for (int n = 0; n < seeds; n++) {
			final int index = n;
			final long seed = n == 0 ? 1195L : 1000L + n * 7919L;
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final net.minecraft.world.level.levelgen.NoiseGeneratorSettings settings = s.registryAccess().lookupOrThrow(Registries.NOISE_SETTINGS)
					.getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD).value();
				final RandomState state = RandomState.createForTesting(s.registryAccess().lookupOrThrow(Registries.NOISE), seed, settings);
				final Climate.Sampler sampler = state.createClimateSampler(SamplerContext.EMPTY_UNCACHED);
				if (index == 0) {
					log("the world's generator: " + level.getChunkSource().getGenerator().getClass().getSimpleName() + "; a sample at 0, 0: "
						+ sampler.sample(0, QuartPos.fromBlock(80), 0) + " -> " + lists.getFirst().findValue(sampler.sample(0, QuartPos.fromBlock(80), 0)));
				}
				for (int r = 0; r < RULES.length; r++) {
					nearest[r][index] = Double.MAX_VALUE;
				}
				for (int x = -radius; x <= radius; x += step) {
					for (int z = -radius; z <= radius; z += step) {
						final double away = Math.sqrt((double) x * x + (double) z * z);
						if (away > radius) {
							continue;
						}
						final Climate.TargetPoint target = sampler.sample(QuartPos.fromBlock(x), QuartPos.fromBlock(80), QuartPos.fromBlock(z));
						final ResourceKey<Biome> plain = lists.getFirst().findValue(target);
						final String path = plain.identifier().getPath();
						if (path.contains("ocean") || path.contains("river") || path.contains("beach") || path.contains("shore")) {
							continue;
						}
						land[0]++;
						for (int r = 0; r < RULES.length; r++) {
							final ResourceKey<Biome> biome = r == 0 ? plain : lists.get(r).findValue(target);
							if (biome == BloomKeys.BIOME) {
								bloom[r]++;
								nearest[r][index] = Math.min(nearest[r][index], away);
							}
						}
					}
				}
				final StringBuilder line = new StringBuilder("seed " + seed + ": nearest");
				for (int r = 0; r < RULES.length; r++) {
					line.append(r == 0 ? " " : ", ").append(nearest[r][index] == Double.MAX_VALUE ? "none" : String.valueOf(Math.round(nearest[r][index])));
				}
				log(line.toString());
			});
		}
		log("sampled " + land[0] + " land points in " + (System.currentTimeMillis() - started) / 1000 + " s");
		for (int r = 0; r < RULES.length; r++) {
			final double[] sorted = nearest[r].clone();
			Arrays.sort(sorted);
			int none = 0;
			int within1000 = 0;
			int within2000 = 0;
			for (double d : sorted) {
				if (d == Double.MAX_VALUE) {
					none++;
				} else {
					within1000 += d <= 1000 ? 1 : 0;
					within2000 += d <= 2000 ? 1 : 0;
				}
			}
			log(String.format(Locale.ROOT, "rule %d (%s): %.2f%% of the land; nearest: median %s, 90%% within %s; within 1,000 blocks in %d of %d worlds,"
				+ " within 2,000 in %d, none within 6,400 in %d", r, RULES[r].name(), 100.0 * bloom[r] / Math.max(1, land[0]),
				show(sorted[seeds / 2]), show(sorted[Math.min(seeds - 1, (int) Math.ceil(seeds * 0.9) - 1)]), within1000, seeds, within2000, none));
		}
		log("done");
	}

	/**
	 * NANOTECH_ONLY=bloomreal (in a normal world: NANOTECH_WORLD=normal): is the Bloom in this world's own biome map, where does
	 * /locate's own search find the nearest one, and where does a map built fresh (as bloomrare's) say it should be?
	 */
	static void real(final ClientGameTestContext context, final TestServerContext server) {
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final net.minecraft.world.level.biome.BiomeSource source = level.getChunkSource().getGenerator().getBiomeSource();
			final boolean possible = source.possibleBiomes().stream().anyMatch(h -> h.is(BloomKeys.BIOME));
			log("this world: seed " + level.getSeed() + ", " + level.getChunkSource().getGenerator().getClass().getSimpleName() + ", "
				+ source.getClass().getSimpleName() + " with " + source.possibleBiomes().size() + " biomes; the Bloom one of them: " + possible);
			final net.minecraft.core.BlockPos from = s.getPlayerList().getPlayers().getFirst().blockPosition();
			final long t0 = System.currentTimeMillis();
			final var found = level.findClosestBiome3d(h -> h.is(BloomKeys.BIOME), from, 6400, 32, 64);
			log("as /locate looks from " + from.toShortString() + ": " + (found == null ? "none within 6,400" : found.getFirst().toShortString() + " ("
				+ Math.round(Math.sqrt(found.getFirst().distToLowCornerSqr(from.getX(), found.getFirst().getY(), from.getZ()))) + " blocks)") + " in "
				+ (System.currentTimeMillis() - t0) + " ms");
			// a fresh map, as bloomrare's, sampled with this world's own noise
			final Climate.ParameterList<ResourceKey<Biome>> fresh = overworld();
			final Climate.Sampler sampler = level.getChunkSource().randomState().createClimateSampler(SamplerContext.EMPTY_UNCACHED);
			final var resolver = source.createResolver(sampler);
			double nearest = Double.MAX_VALUE;
			int bestX = 0;
			int bestZ = 0;
			int agree = 0;
			int differ = 0;
			for (int x = -6400; x <= 6400; x += 64) {
				for (int z = -6400; z <= 6400; z += 64) {
					final double away = Math.sqrt((double) x * x + (double) z * z);
					if (away > 6400) {
						continue;
					}
					final int bx = from.getX() + x;
					final int bz = from.getZ() + z;
					final ResourceKey<Biome> freshBiome = fresh.findValue(sampler.sample(QuartPos.fromBlock(bx), QuartPos.fromBlock(80), QuartPos.fromBlock(bz)));
					final boolean worldSays = resolver.getNoiseBiome(QuartPos.fromBlock(bx), QuartPos.fromBlock(80), QuartPos.fromBlock(bz)).is(freshBiome);
					if (worldSays) {
						agree++;
					} else {
						differ++;
					}
					if (freshBiome == BloomKeys.BIOME && away < nearest) {
						nearest = away;
						bestX = bx;
						bestZ = bz;
					}
				}
			}
			log("a fresh map says the nearest Bloom is " + (nearest == Double.MAX_VALUE ? "none within 6,400" : bestX + ", " + bestZ + " (" + Math.round(nearest)
				+ " blocks)") + "; the world's own map agrees with it at " + agree + " of " + (agree + differ) + " points");
			if (nearest != Double.MAX_VALUE) {
				log("  the world's own map at that spot: " + resolver.getNoiseBiome(QuartPos.fromBlock(bestX), QuartPos.fromBlock(80), QuartPos.fromBlock(bestZ))
					.unwrapKey().map(k -> k.identifier().toString()).orElse("?"));
			}
		});
		log("done");
	}

	/** The overworld's biome map as the game builds it (OverworldBiomeBuilder.addBiomes, as the overworld preset does). */
	private static Climate.ParameterList<ResourceKey<Biome>> overworld() {
		try {
			final java.lang.reflect.Method add = net.minecraft.world.level.biome.OverworldBiomeBuilder.class.getDeclaredMethod("addBiomes",
				java.util.function.Consumer.class);
			add.setAccessible(true);
			final List<com.mojang.datafixers.util.Pair<Climate.ParameterPoint, ResourceKey<Biome>>> points = new ArrayList<>();
			add.invoke(new net.minecraft.world.level.biome.OverworldBiomeBuilder(),
				(java.util.function.Consumer<com.mojang.datafixers.util.Pair<Climate.ParameterPoint, ResourceKey<Biome>>>) points::add);
			return new Climate.ParameterList<>(points);
		} catch (final ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static String show(final double d) {
		return d == Double.MAX_VALUE ? "none" : String.valueOf(Math.round(d));
	}
}
