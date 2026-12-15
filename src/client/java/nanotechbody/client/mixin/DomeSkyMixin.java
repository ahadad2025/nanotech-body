package nanotechbody.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import nanotechbody.client.base.DomeSky;
import net.minecraft.client.ClientClockManager;
import net.minecraft.world.clock.ClockInstance;
import net.minecraft.world.clock.ClockManager;
import net.minecraft.world.timeline.AttributeTrackSampler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** On this game only, inside a dome with its sky set: the time-of-day the sky (and its light) is drawn with is shifted. */
@Mixin(AttributeTrackSampler.class)
public abstract class DomeSkyMixin {
	@Shadow
	@Final
	private ClockManager clockManager;

	@WrapOperation(method = {"sampleArgument", "applyTimeBased"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/clock/ClockInstance;totalTicks()J"))
	private long nanotech$dome(final ClockInstance clock, final Operation<Long> original) {
		final long ticks = original.call(clock);
		return this.clockManager instanceof ClientClockManager ? ticks + DomeSky.shift() : ticks;
	}
}
