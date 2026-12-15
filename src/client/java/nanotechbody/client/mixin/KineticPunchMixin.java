package nanotechbody.client.mixin;

import nanotechbody.client.NanoInput;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Kinetic charge: a punch while crouching (at a mob or the air, not a block) lets the stored charge out. Every click of
 * the attack button comes through here, so a quick tap counts as much as a held one; the punch itself still happens.
 */
@Mixin(Minecraft.class)
public abstract class KineticPunchMixin {
	@Inject(method = "startAttack", at = @At("HEAD"))
	private void nanotech$kineticPunch(final CallbackInfoReturnable<Boolean> cir) {
		// (holding gathered water or carrying Seed Nanites' blocks, the click is theirs: throw, let go, send back)
		if (NanoInput.handsBusy((Minecraft) (Object) this)) {
			return;
		}
		NanoInput.kineticPunch((Minecraft) (Object) this);
		// (and a punch at a mob out of reach, not crouching: a swarm shot at it)
		NanoInput.swarmPunch((Minecraft) (Object) this);
	}
}
