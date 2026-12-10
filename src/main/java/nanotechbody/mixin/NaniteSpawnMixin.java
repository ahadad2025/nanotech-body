package nanotechbody.mixin;

import nanotechbody.mob.NaniteMobs;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A mob coming into the world on its own: is it a nanite mob? (see NaniteMobs) */
@Mixin(Mob.class)
public abstract class NaniteSpawnMixin {
	@Inject(method = "finalizeSpawn", at = @At("RETURN"))
	private void nanotech$naniteRoll(final ServerLevelAccessor level, final DifficultyInstance difficulty, final EntitySpawnReason reason,
		final SpawnGroupData data, final CallbackInfoReturnable<SpawnGroupData> cir) {
		NaniteMobs.spawned((Mob) (Object) this, level, reason);
	}
}
