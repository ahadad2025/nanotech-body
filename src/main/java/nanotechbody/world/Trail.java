package nanotechbody.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;
import java.util.Optional;
import nanotechbody.NanotechBody;
import nanotechbody.Versions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;

/**
 * The trail of whoever left the abandoned camps (1.33.0): a ruined portal their nanites mended with lattice, in the
 * Overworld and in the Nether; a camp in the Nether that got too hot for them; and their last camp, out on the End's
 * islands, listening for the Lost Signal. A torn page lies in each. (The stronghold's page is in WiredStronghold.) One
 * structure type for all of them, its "kind" in the structure's file; built by TrailPiece.
 */
public class Trail extends Structure {
	/** Which of the places. */
	public enum Kind implements StringRepresentable {
		PORTAL, NETHER_PORTAL, BURNT_CAMP, END_CAMP;

		public static final Codec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

		@Override
		public String getSerializedName() {
			return this.name().toLowerCase(Locale.ROOT);
		}
	}

	public static final MapCodec<Trail> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(settingsCodec(instance),
		Kind.CODEC.fieldOf("kind").forGetter(trail -> trail.kind)).apply(instance, Trail::new));

	public static final StructureType<Trail> TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "trail"), () -> CODEC);

	public static final StructurePieceType PIECE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "trail"), (StructurePieceType.ContextlessType) TrailPiece::new);

	/** The last camp keeps out of the way of the dragon's island. */
	private static final double PAST_THE_MIDDLE = 700.0;

	private final Kind kind;

	public Trail(final StructureSettings settings, final Kind kind) {
		super(settings);
		this.kind = kind;
	}

	/** (Touching the class registers them.) */
	static void init() {
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(final GenerationContext context) {
		final ChunkPos chunk = context.chunkPos();
		final Optional<BlockPos> middle = switch (this.kind) {
			case PORTAL -> DryLand.near(context, chunk.getMinBlockX() + 8, chunk.getMinBlockZ() + 8, 6);
			case NETHER_PORTAL -> inTheNether(context, 5);
			case BURNT_CAMP -> inTheNether(context, 4);
			case END_CAMP -> inTheEnd(context);
		};
		return middle.map(at -> new GenerationStub(at, pieces -> pieces.addPiece(
			new TrailPiece(context.random(), at.getX() - 5, at.getY(), at.getZ() - 4, this.kind))));
	}

	/** A floor with room over it, as level as can be found around here (its first free block). */
	private static Optional<BlockPos> inTheNether(final GenerationContext context, final int half) {
		final ChunkPos chunk = context.chunkPos();
		final WorldgenRandom random = context.random();
		BlockPos best = null;
		int least = 5;
		for (int i = 0; i < 8; i++) {
			final int x = chunk.getMinBlockX() + random.nextInt(16);
			final int z = chunk.getMinBlockZ() + random.nextInt(16);
			final int y = Versions.floorBelow(context, x, z, 38 + random.nextInt(62), 9);
			if (y < 33) {
				continue;
			}
			int low = y;
			int high = y;
			for (int side = 0; side < 4; side++) {
				final int there = Versions.floorBelow(context, x + (side == 0 ? half : side == 1 ? -half : 0), z + (side == 2 ? half : side == 3 ? -half : 0),
					y + 6, 4);
				low = Math.min(low, there);
				high = Math.max(high, there);
			}
			if (low > 32 && high - low < least) {
				least = high - low;
				best = new BlockPos(x, (y + low + 1) / 2, z);
			}
		}
		return Optional.ofNullable(best);
	}

	/** Nearly level ground on one of the outer islands. */
	private static Optional<BlockPos> inTheEnd(final GenerationContext context) {
		final ChunkPos chunk = context.chunkPos();
		final WorldgenRandom random = context.random();
		if (Math.hypot(chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()) < PAST_THE_MIDDLE) {
			return Optional.empty();
		}
		for (int i = 0; i < 6; i++) {
			final int x = chunk.getMinBlockX() + random.nextInt(16);
			final int z = chunk.getMinBlockZ() + random.nextInt(16);
			int low = Integer.MAX_VALUE;
			int high = Integer.MIN_VALUE;
			for (int spot = 0; spot < 9 && low > 40; spot++) {
				final int y = context.chunkGenerator().getFirstFreeHeight(x + (spot % 3 - 1) * 5, z + (spot / 3 - 1) * 5, Heightmap.Types.WORLD_SURFACE_WG,
					context.heightAccessor(), context.randomState());
				low = Math.min(low, y);
				high = Math.max(high, y);
			}
			if (low > 40 && high - low <= 3) {
				return Optional.of(new BlockPos(x, (low + high + 1) / 2, z));
			}
		}
		return Optional.empty();
	}

	@Override
	public StructureType<?> type() {
		return TYPE;
	}
}
