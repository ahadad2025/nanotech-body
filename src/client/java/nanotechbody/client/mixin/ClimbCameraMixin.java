package nanotechbody.client.mixin;

import nanotechbody.client.look.ClimbView;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Your view in the nanite body's shapes: climbing in first person it slides back a little off the wall (see
 * {@link ClimbView}); riding your bridge's wave, in your shield wall, saying it big, it goes with the shape.
 */
@Mixin(Camera.class)
public abstract class ClimbCameraMixin {
	@Shadow
	private boolean detached;

	@Shadow
	private @Nullable Entity entity;

	@Shadow
	private Vec3 position;

	@Shadow
	protected abstract void setPosition(Vec3 position);

	@Shadow
	protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void nanotech$climbView(final float partialTicks, final CallbackInfo ci) {
		final Vec3 offset = ClimbView.offset(this.entity, this.detached, this.position);
		if (offset != null) {
			this.setPosition(this.position.add(offset));
		}
		// a superhero landing, in first person: the view dips as you drop onto one knee (not with View Bobbing off: that's
		// the game's own setting for anyone who'd rather the view didn't move by itself)
		if (!this.detached && net.minecraft.client.Minecraft.getInstance().options.bobView().get()) {
			final float dip = nanotechbody.client.look.LandingLook.viewDip(nanotechbody.client.look.LandingLook.own(this.entity));
			if (dip > 0.0F) {
				this.setPosition(this.position.add(0.0, -dip, 0.0));
			}
		}
		// pouring up a step: the view rises onto it over a moment instead of popping up
		final float flow = nanotechbody.client.look.FlowLook.offset(this.entity, partialTicks);
		if (flow != 0.0F) {
			this.setPosition(this.position.add(0.0, flow, 0.0));
		}
		// riding your bridge's wave: the view just behind and above it (see BridgeRide)
		if (this.entity != null) {
			final float yaw = this.entity.getViewYRot(partialTicks);
			final Vec3 wave = nanotechbody.client.look.BridgeRide.view(this.entity, this.position, yaw);
			if (wave != null) {
				this.setRotation(yaw, this.entity.getViewXRot(partialTicks)); // (never the mirrored, facing-you view)
				this.setPosition(wave);
				this.detached = true;
				return;
			}
		}
		// saying it big: the view floats out in front of your letters, and back as they pour back in (see SayView)
		if (this.entity != null) {
			final nanotechbody.client.look.SayView.View say = nanotechbody.client.look.SayView.view(this.entity, this.position,
				this.entity.getViewYRot(partialTicks), this.entity.getViewXRot(partialTicks), this.detached);
			if (say != null) {
				this.setRotation(say.yaw(), say.pitch());
				this.setPosition(say.position());
				this.detached = true;
				return;
			}
		}
		// swinging on the grapple arm in third person: it follows the way you came instead of snapping in and out (see SwingCamera)
		if (this.detached && this.entity != null) {
			final Vec3 swing = nanotechbody.client.look.SwingCamera.view(this.entity, this.position,
				Vec3.directionFromRotation(this.entity.getViewXRot(partialTicks), this.entity.getViewYRot(partialTicks)));
			if (swing != null) {
				this.setPosition(swing);
			}
		}
		// stepping into your shield wall, sliding it on, pulling back out: the view eases over the step
		if (!this.detached) {
			final Vec3 eased = nanotechbody.client.look.WallView.ease(this.entity, this.position);
			if (eased != null) {
				this.setPosition(this.position.add(eased));
			}
		}
		// your own bridge (and body text) are things you need to see, even in first person
		// (this only draws your cubes; the view stays exactly where your eyes are)
		if (!this.detached && ClimbView.showOwnShape(this.entity)) {
			this.detached = true;
		}
	}
}
