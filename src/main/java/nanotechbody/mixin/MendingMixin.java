package nanotechbody.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Mending on the suit's hands: experience you pick up mends the tools and swords your hand copies first (see
 * SuitEnchanting.mend), then Mending on what's inside your nanites (InsideServer.mendWithExperience), then your energy
 * (1.31.0: SuitEnchanting.mendEnergy); what's left goes on as usual (to Mending on what you hold and wear, then to you).
 */
@Mixin(ExperienceOrb.class)
public abstract class MendingMixin {
	@ModifyVariable(method = "repairPlayerItems", at = @At("HEAD"), argsOnly = true)
	private int nanotech$mendBorrowed(final int amount, @Local(argsOnly = true) final ServerPlayer player) {
		// (then Mending on something inside your nanites, the way Mending on something you wear works)
		// (1.31.0: and what's left after that tops up your energy, half of it at most: SuitEnchanting.mendEnergy)
		return nanotechbody.server.SuitEnchanting.mendEnergy(player,
			nanotechbody.server.InsideServer.mendWithExperience(player, nanotechbody.server.SuitEnchanting.mend(player, amount)));
	}
}
