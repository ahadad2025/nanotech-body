package nanotechbody.client.mixin;

import java.util.Map;
import java.util.UUID;
import nanotechbody.client.look.SuitHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
public class BossUnderCompassMixin {
	@Shadow
	@Final
	private Map<UUID, LerpingBossEvent> events;

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void nanotech$under(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(0.0F, SuitHud.underCompass(this.events.size()));
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void nanotech$back(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		graphics.pose().popMatrix();
	}
}
