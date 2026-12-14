package nanotechbody.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** ...with the arms posed the way that thing is used (the bow drawn, the shield raised), as one in hand would be. */
@Mixin(AvatarRenderer.class)
public abstract class HandUsePoseMixin {
	@WrapOperation(method = {"getArmPose(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/client/model/HumanoidModel$ArmPose;",
		"extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Avatar;getItemInHand(Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/item/ItemStack;"),
		require = 1)
	private static ItemStack nanotech$handUsePose(final Avatar avatar, final InteractionHand hand, final Operation<ItemStack> original) {
		final ItemStack really = original.call(avatar, hand);
		return hand == InteractionHand.MAIN_HAND ? nanotechbody.form.NanoUse.shownInHand(avatar, really) : really;
	}
}
