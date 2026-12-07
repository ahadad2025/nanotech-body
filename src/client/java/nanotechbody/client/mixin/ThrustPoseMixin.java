package nanotechbody.client.mixin;

import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.client.look.ThrustLook;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Flying on thrusters or reeled in by the grapple arm: once the game has posed a player, put them in that pose (see ThrustLook, GrappleLook). */
@Mixin(HumanoidModel.class)
public abstract class ThrustPoseMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
	private void nanotech$thrustPose(final HumanoidRenderState state, final CallbackInfo ci) {
		if (!(state instanceof FabricRenderState data)) {
			return;
		}
		final ThrustLook.Pose thrust = data.getData(CloudRegistry.THRUST);
		if (thrust != null && thrust.posed()) {
			ThrustLook.pose((HumanoidModel<?>) (Object) this, state, thrust);
		}
		// the grapple arm reaching for the spot it grabbed
		final nanotechbody.client.look.GrappleLook.Pose grapple = data.getData(CloudRegistry.GRAPPLE);
		if (grapple != null && grapple.any()) {
			nanotechbody.client.look.GrappleLook.pose((HumanoidModel<?>) (Object) this, state, grapple);
		}
		// the nano tool's other hand, darting out for what a dug block dropped
		final nanotechbody.client.look.GrabLook.Pose grab = data.getData(CloudRegistry.GRAB);
		if (grab != null && grab.any()) {
			nanotechbody.client.look.GrabLook.pose((HumanoidModel<?>) (Object) this, state, grab);
		}
		// a superhero landing: down on one knee
		final nanotechbody.client.look.LandingLook.Pose landing = data.getData(CloudRegistry.LANDING);
		if (landing != null && landing.any()) {
			nanotechbody.client.look.LandingLook.pose((HumanoidModel<?>) (Object) this, state, landing);
		}
	}
}
