package nanotechbody.mixin;

import nanotechbody.bloom.LatticeLines;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerLevel.class)
public abstract class LatticeLoadedMixin {
	@Inject(method = "startTickingChunk", at = @At("TAIL"))
	private void nanotech$lattice(final LevelChunk chunk, final CallbackInfo ci) {
		LatticeLines.loaded((ServerLevel) (Object) this, chunk);
	}
}
