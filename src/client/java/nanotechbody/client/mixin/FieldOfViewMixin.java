package nanotechbody.client.mixin;

import nanotechbody.NanoMath;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import nanotechbody.form.BallRules;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * As a ball, the view widens a little with how fast you're actually rolling (instead of with sprinting); on thrusters, or swinging
 * on the grapple arm, with how fast you fly. Then (1.21.0) the visor's zoom closes it in (declared last, so it scales what the others worked out).
 */
@Mixin(AbstractClientPlayer.class)
public abstract class FieldOfViewMixin {
	@ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("RETURN"))
	private float nanotech$ballSpeedView(final float original, final boolean firstPerson, final float effectScale) {
		final AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;
		if (nanotechbody.form.ThrustRules.flying(player) && !player.isUsingItem()) {
			// on thrusters: wider the faster you fly, most of it on the boosters
			final Vec3 motion = player.getDeltaMovement();
			final float power = nanotechbody.form.ThrustRules.power(motion.length());
			final float wide = 1.0F + 0.05F * Math.min(power, 1.0F) + 0.1F * Math.max(power - 1.0F, 0.0F);
			return Mth.lerp(effectScale, 1.0F, wide);
		}
		if (player.isLocalPlayer() && !player.isUsingItem() && (nanotechbody.form.GrappleRules.flying || nanotechbody.form.GrappleRules.grappling(player))) {
			// (1.32.0) swinging on the grapple arm's strand, and flying on from it: wider the faster you go
			final float fast = (float) Math.clamp((player.getDeltaMovement().length() - 0.6) / 1.6, 0.0, 1.0);
			return original * Mth.lerp(effectScale, 1.0F, 1.0F + 0.13F * fast);
		}
		if (!BallRules.rolling(player) || player.isUsingItem()) {
			return original;
		}
		final Vec3 motion = player.getDeltaMovement();
		final double speed = Math.sqrt(motion.x * motion.x + motion.z * motion.z);
		final float wide = 1.0F + 0.14F * (float) NanoMath.clamp((speed - 0.12) / 0.3, 0.0, 1.0);
		return Mth.lerp(effectScale, 1.0F, wide);
	}

	@ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("RETURN"))
	private float nanotech$visorZoom(final float original, final boolean firstPerson, final float effectScale) {
		// (1.21.0) the visor's zoom closes the view in (a spyglass's own view stays as it is)
		final AbstractClientPlayer player = (AbstractClientPlayer) (Object) this;
		if (!firstPerson || player.isScoping() || player != net.minecraft.client.Minecraft.getInstance().player) {
			return original;
		}
		return original * nanotechbody.client.look.VisorZoom.factor();
	}
}
