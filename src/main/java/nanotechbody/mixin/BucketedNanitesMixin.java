package nanotechbody.mixin;

import nanotechbody.mob.NaniteMobs;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.animal.frog.Tadpole;
import net.minecraft.world.entity.monster.cubemob.SulfurCube;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({AbstractFish.class, Axolotl.class, Tadpole.class, SulfurCube.class})
public abstract class BucketedNanitesMixin {
	@Unique
	private static final String NANOTECH$NANITE = "nanotechbody_nanite";

	@Inject(method = "saveToBucketTag", at = @At("TAIL"))
	private void nanotech$keepNanites(final ItemStack bucket, final CallbackInfo ci) {
		if (((Object) this) instanceof Mob mob && NaniteMobs.is(mob)) {
			CustomData.update(DataComponents.BUCKET_ENTITY_DATA, bucket, tag -> tag.putBoolean("nanotechbody_nanite", true));
		}
	}

	@Inject(method = "loadFromBucketTag", at = @At("TAIL"))
	private void nanotech$nanitesAgain(final CompoundTag tag, final CallbackInfo ci) {
		if (((Object) this) instanceof Mob mob && tag.contains("nanotechbody_nanite")) {
			NaniteMobs.set(mob, true);
		}
	}
}
