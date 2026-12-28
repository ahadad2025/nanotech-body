package nanotechbody.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * (1.31.0) The Unbound unbinds nanites, and a nanite body knits itself back together with them: shaken loose by its spear,
 * you can't heal at all until it passes; anywhere near it while it's up, you heal at a quarter of the speed (any healing: food,
 * Regeneration, Saturation). Without nanites in you it's nothing to you (see HiveRules.healing).
 */
@Mixin(LivingEntity.class)
public abstract class UnboundHealMixin {
	@ModifyVariable(method = "heal", at = @At("HEAD"), argsOnly = true)
	private float nanotech$unbound(final float amount) {
		if (amount <= 0.0F || !((Object) ((Object) this) instanceof Player player) || player.level().isClientSide()) {
			return amount;
		}
		return amount * nanotechbody.hive.HiveRules.healing(player);
	}

	/** (26.4: healing from food goes its own way, not through heal) */
	@ModifyVariable(method = "healNaturally", at = @At("HEAD"), argsOnly = true, require = 0)
	private float nanotech$unboundNaturally(final float amount) {
		return this.nanotech$unbound(amount);
	}
}
