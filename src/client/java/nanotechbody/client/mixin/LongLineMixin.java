package nanotechbody.client.mixin;

import java.util.List;
import nanotechbody.client.look.LongLine;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** (1.33.3) A line of the mod's over the hotbar that's wider than the screen: the game draws it row by row, the last one where it always is. */
@Mixin(Hud.class)
public abstract class LongLineMixin {
	@Shadow
	protected abstract void extractOverlayMessage(GuiGraphicsExtractor graphics, DeltaTracker delta);

	@Inject(method = "extractOverlayMessage", at = @At("HEAD"), cancellable = true)
	private void nanotech$rows(final GuiGraphicsExtractor graphics, final DeltaTracker delta, final CallbackInfo ci) {
		final HudAccessor hud = (HudAccessor)(Object)this;
		final Component whole = hud.nanotech$getOverlayMessage();
		final List<Component> rows = hud.nanotech$getOverlayMessageTime() <= 0 ? null : LongLine.rows(whole, graphics.guiWidth());
		if (rows == null) {
			return;
		}
		LongLine.drawing = true;
		try {
			for (int row = 0; row < rows.size(); row++) {
				hud.nanotech$setOverlayMessage(rows.get(row));
				graphics.pose().pushMatrix();
				graphics.pose().translate(0.0F, 10.0F * (row + 1 - rows.size()));
				this.extractOverlayMessage(graphics, delta);
				graphics.pose().popMatrix();
			}
		} finally {
			hud.nanotech$setOverlayMessage(whole);
			LongLine.drawing = false;
		}
		ci.cancel();
	}
}
