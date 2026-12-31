package nanotechbody.client.mixin;

import nanotechbody.form.SwarmRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * As a swarm you have no hands: no hitting, breaking, placing or using items until you pull back together. Nor as your
 * shield wall (1.8.0): you're the wall, until you let go.
 */
@Mixin(Minecraft.class)
public abstract class SwarmHandsMixin {
	@Shadow
	public @Nullable LocalPlayer player;

	private boolean nanotech$noHands() {
		return this.player != null && (SwarmRules.flying(this.player)
			|| nanotechbody.form.NanoAttachments.get(this.player).form() == nanotechbody.form.NanoForm.WALL);
	}

	@Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
	private void nanotech$swarmNoAttack(final CallbackInfoReturnable<Boolean> cir) {
		if (nanotech$noHands()) {
			nanotechbody.client.NanoInput.label(nanotechbody.Txt.s("label.no_hands", "You have no hands in this shape"));
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
	private void nanotech$swarmNoBreaking(final boolean down, final CallbackInfo ci) {
		if (nanotech$noHands()) {
			ci.cancel();
		}
	}

	@Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
	private void nanotech$swarmNoUsing(final CallbackInfo ci) {
		if (nanotech$noHands()) {
			nanotechbody.client.NanoInput.label(nanotechbody.Txt.s("label.no_hands", "You have no hands in this shape"));
			ci.cancel();
		}
	}
}
