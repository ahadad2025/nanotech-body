package nanotechbody.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** ...and in third person: the hand's copy in your main hand while you use it (see HandUseLookMixin). */
@Mixin(ArmedEntityRenderState.class)
public abstract class HandUseBodyLookMixin {
	@WrapOperation(method = "extractArmedEntityRenderState",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getItemHeldByArm(Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/world/item/ItemStack;"))
	private static ItemStack nanotech$handUseHeld(final LivingEntity entity, final HumanoidArm arm, final Operation<ItemStack> original) {
		final ItemStack really = original.call(entity, arm);
		return arm == entity.getMainArm() ? nanotechbody.form.NanoUse.shownInHand(entity, really) : really;
	}
}
