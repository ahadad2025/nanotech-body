package nanotechbody.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A beacon's pyramid size and its own two powers (a Nanite Beacon gives its powers itself, see base.NaniteBeacons). */
@Mixin(BeaconBlockEntity.class)
public interface BeaconAccessor {
	@Accessor("levels")
	int nanotech$levels();

	@Accessor("primaryPower")
	void nanotech$setPrimary(Holder<MobEffect> power);

	@Accessor("secondaryPower")
	void nanotech$setSecondary(Holder<MobEffect> power);
}
