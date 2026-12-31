package nanotechbody.client.mixin;

import java.util.function.Supplier;
import nanotechbody.client.NanoInput;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** (1.33.3) The world's own texts name our keys, too ("N puts the suit on"). With no key set, the game would write "Not Bound puts the suit on": they say which power's key it is instead. */
@Mixin(KeyMapping.class)
public abstract class KeyNameMixin {
	@Inject(method = "createNameSupplier", at = @At("RETURN"), cancellable = true)
	private static void nanotech$nameWithoutKey(final String name, final CallbackInfoReturnable<Supplier<Component>> cir) {
		if (!name.startsWith("key.nanotechbody.")) {
			return;
		}
		final Supplier<Component> game = cir.getReturnValue();
		cir.setReturnValue(() -> {
			for (KeyMapping key : NanoInput.ALL_KEYS) {
				if (key.getName().equals(name) && key.isUnbound()) {
					return Component.literal(NanoInput.keyName(key));
				}
			}
			return game.get();
		});
	}
}
