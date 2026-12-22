package nanotechbody.bloom;

import nanotechbody.NanotechBody;
import nanotechbody.form.WorldPowers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;

/**
 * (1.32.0) The Nanite Bloom's own glow, as monsters see it: no light at all. In both of its biomes and in a Hive, the light
 * of the blocks that grew there (its leaves, lattice, flowers, stone, roots, pools and cores: the block tag
 * nanotechbody:bloom_glow) doesn't count when the game asks whether a spot is dark enough for a monster, so nights in the
 * Bloom are as dark for monsters as nights anywhere. One of them someone placed (the block remembers: see Placed) does
 * count, as does any other light (a torch, a Glimmer Jar, Glow Nanites, lava): they keep monsters away as they do
 * everywhere. A world can have it otherwise (/nanoworld bloomlight): "always" and all of that light counts, as anywhere;
 * "never" and none of it does, whoever placed it, wherever it is. Nothing looks any different: this is only what monsters
 * go by.
 */
public final class BloomLight {
	private BloomLight() {
	}

	/** The Bloom's own glowing blocks. */
	public static final TagKey<Block> OWN = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "bloom_glow"));
	/** As far as a block's light reaches (blocks). */
	private static final int REACH = 14;

	/** Is this one of the Bloom's two biomes? */
	public static boolean blooms(final Holder<Biome> biome) {
		return biome.is(BloomKeys.BIOME) || biome.is(BloomKeys.DEEP);
	}

	/** Does the Bloom's own glow not count here (in its biomes, or in a Hive; as this world's rule has it)? */
	public static boolean uncounted(final ServerLevelAccessor level, final BlockPos pos) {
		return switch (WorldPowers.bloomGlow) {
			case PLACED -> blooms(level.getBiome(pos)) || nanotechbody.hive.HiveRules.inHive(level, pos);
			case ALWAYS -> false;
			case NEVER -> true;
		};
	}

	/** A light that counts: any but the Bloom's own (and one of those, if someone placed it, unless this world says never). */
	private static boolean other(final BlockState state) {
		return state.getLightEmission() > 0 && (!state.is(OWN) || WorldPowers.bloomGlow != WorldPowers.BloomGlow.NEVER && Placed.is(state));
	}

	/**
	 * The light here that counts: 0 in the Bloom's own glow alone. (Never more than the light there really
	 * is, and worked out as if no wall were in the way: right outside a lit house, it's the side of safety it errs on.)
	 */
	public static int others(final ServerLevel level, final BlockPos pos) {
		final int here = level.getBrightness(LightLayer.BLOCK, pos);
		if (here <= 0) {
			return 0;
		}
		int most = 0;
		final int x = pos.getX();
		final int y = pos.getY();
		final int z = pos.getZ();
		for (int cx = SectionPos.blockToSectionCoord(x - REACH); cx <= SectionPos.blockToSectionCoord(x + REACH); cx++) {
			for (int cz = SectionPos.blockToSectionCoord(z - REACH); cz <= SectionPos.blockToSectionCoord(z + REACH); cz++) {
				final ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL, false);
				if (chunk == null) {
					continue;
				}
				for (int cy = SectionPos.blockToSectionCoord(y - REACH); cy <= SectionPos.blockToSectionCoord(y + REACH); cy++) {
					final int index = chunk.getSectionIndexFromSectionY(cy);
					if (index < 0 || index >= chunk.getSectionsCount()) {
						continue;
					}
					final LevelChunkSection section = chunk.getSection(index);
					// (what kinds of block are in it at all: nearly always, none that glow but the Bloom's own)
					if (section.hasOnlyAir() || !section.maybeHas(BloomLight::other)) {
						continue;
					}
					for (int i = 0; i < 4096; i++) {
						final int bx = i & 15;
						final int by = i >> 8 & 15;
						final int bz = i >> 4 & 15;
						final int far = Math.abs((cx << 4) + bx - x) + Math.abs((cy << 4) + by - y) + Math.abs((cz << 4) + bz - z);
						if (far > REACH) {
							continue;
						}
						final BlockState state = section.getBlockState(bx, by, bz);
						if (state.getLightEmission() - far > most && other(state)) {
							most = state.getLightEmission() - far;
							if (most >= here) {
								return here;
							}
						}
					}
				}
			}
		}
		return most;
	}

	/** How bright it is here to the Bloom's monsters: the sky's light at this hour, and any light but the Bloom's own. */
	public static int brightness(final ServerLevel level, final BlockPos pos) {
		return Math.max(others(level, pos), level.getBrightness(LightLayer.SKY, pos) - level.getSkyDarken());
	}

	/** Is it dark enough here for a monster: the game's own rule (Monster.isDarkEnoughToSpawn), the Bloom's own glow left out. */
	public static boolean dark(final ServerLevel level, final BlockPos pos, final RandomSource random) {
		final int sky = level.getBrightness(LightLayer.SKY, pos);
		if (sky > random.nextInt(32)) {
			return false;
		}
		final int others = others(level, pos);
		final DimensionType dimension = level.dimensionType();
		if (dimension.monsterSpawnBlockLightLimit() < 15 && others > dimension.monsterSpawnBlockLightLimit()) {
			return false;
		}
		return Math.max(others, sky - (level.isThundering() ? 10 : level.getSkyDarken())) <= dimension.monsterSpawnLightTest().sample(random);
	}
}
