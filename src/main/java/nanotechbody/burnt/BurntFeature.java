package nanotechbody.burnt;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

public record BurntFeature(int kind) implements Feature {
	private static final String[] NAMES = new String[]{"burnt_surface", "slag_lumps", "burnt_spire", "burnt_cubes", "burnt_sentry"};
	private static final MapCodec<BurntFeature>[] CODECS = new MapCodec[NAMES.length];

	static void init() {
		for (int k = 0; k < NAMES.length; k++) {
			int kind = k;
			CODECS[k] = MapCodec.unit(() -> new BurntFeature(kind));
			Registry.register(BuiltInRegistries.FEATURE_TYPE, Identifier.fromNamespaceAndPath("nanotechbody", NAMES[k]), CODECS[k]);
		}
	}

	@Override
	public MapCodec<BurntFeature> codec() {
		return CODECS[this.kind];
	}

	@Override
	public boolean place(WorldGenLevel level, ChunkGenerator chunkGenerator, RandomSource random, BlockPos origin) {
		return switch (this.kind) {
			case 0 -> BurntShapes.surface(level, origin);
			case 1 -> BurntShapes.lumps(level, random, origin);
			case 2 -> BurntShapes.spire(level, random, origin);
			case 3 -> BurntShapes.floating(level, random, origin);
			default -> BurntShapes.sentry(level, random, origin);
		};
	}
}
