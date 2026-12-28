package nanotechbody.mixin;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Half of the strongholds have nanites in their walls (1.33.0; see WiredStronghold): put in right after the game has built its part. */
@Mixin(StructureStart.class)
public abstract class StructureStartMixin {
	@Inject(method = "placeInChunk", at = @At("TAIL"))
	private void nanotech$wires(final WorldGenLevel level, final StructureManager structures, final ChunkGenerator generator, final RandomSource random,
		final BoundingBox box, final ChunkPos chunk, final CallbackInfo ci) {
		nanotechbody.world.WiredStronghold.place(level, (StructureStart) (Object) this, box);
	}
}
