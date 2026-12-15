package nanotechbody.mixin;

import nanotechbody.base.Domes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No hostile mob spawns by itself inside a dome switched on (phantoms included: they use the same check). */
@Mixin(NaturalSpawner.class)
public abstract class DomeSpawnMixin {
	@Inject(method = "isValidSpawnPostitionForType", at = @At("HEAD"), cancellable = true)
	private static void nanotech$dome(final ServerLevel level, final MobCategory mobCategory, final StructureManager structureManager,
		final ChunkGenerator generator, final MobSpawnSettings.SpawnerData currentSpawnData, final BlockPos.MutableBlockPos pos,
		final double nearestPlayerDistanceSqr, final CallbackInfoReturnable<Boolean> cir) {
		if (currentSpawnData.type().getCategory() == MobCategory.MONSTER && Domes.guardAt(level, pos) != null) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "isValidEmptySpawnBlock", at = @At("HEAD"), cancellable = true)
	private static void nanotech$domePhantoms(final BlockGetter level, final BlockPos pos, final BlockState blockState,
		final FluidState fluidState, final EntityType<?> type, final CallbackInfoReturnable<Boolean> cir) {
		if (type.getCategory() == MobCategory.MONSTER && level instanceof ServerLevel server && Domes.guardAt(server, pos) != null) {
			cir.setReturnValue(false);
		}
	}
}
