package nanotechbody.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationStub;
import net.minecraft.world.level.levelgen.structure.Structure.StructureSettings;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * An abandoned nanite camp (1.14.0, design 35): a researcher's camp, in forests, taigas, plains and meadows, about one every
 * thousand or two blocks. A collapsed white tent around a workbench, a chest, a lectern with their Field notes, and a cracked
 * growth tank with cubes still drifting in it. One in ten is a small bunker deep underground instead ("underground": its
 * own structure in the same set, so the rock closes in around it rather than being cleared off it), guarded by two nanite
 * zombies, with better things in its chest. (Placed by code, block by block: see NaniteCampPiece.)
 */
public class NaniteCampStructure extends Structure {
	public static final MapCodec<NaniteCampStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(settingsCodec(instance),
		Codec.BOOL.optionalFieldOf("underground", false).forGetter(structure -> structure.underground)).apply(instance, NaniteCampStructure::new));

	private final boolean underground;

	public NaniteCampStructure(final StructureSettings settings, final boolean underground) {
		super(settings);
		this.underground = underground;
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(final GenerationContext context) {
		WorldgenRandom random = context.random();
		ChunkPos chunk = context.chunkPos();
		int x = chunk.getMinBlockX() + 4;
		int z = chunk.getMinBlockZ() + 4;
		int surface = context.chunkGenerator().getFirstFreeHeight(x + 4, z + 4, Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
		if (this.underground) {
			int y = Math.min(2 + random.nextInt(24), surface - 12);
			return y < context.heightAccessor().getMinY() + 2
				? Optional.empty()
				: Optional.of(new GenerationStub(new BlockPos(x + 4, y, z + 4), pieces -> pieces.addPiece(new NaniteCampPiece(random, x, y, z, true))));
		} else {
			return DryLand.near(context, x + 4, z + 4, 5)
				.map(at -> new GenerationStub(at, pieces -> pieces.addPiece(new NaniteCampPiece(random, at.getX() - 4, at.getY(), at.getZ() - 4, false))));
		}
	}

	@Override
	public StructureType<?> type() {
		return NanoStructures.CAMP;
	}
}
