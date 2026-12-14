package nanotechbody.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * With nanites in you, the armor you wear counts as taken in (see Inside.worn): a small cyan mark in the corner of
 * your own armor slots that hold something says so.
 */
@Mixin(SlotWidget.class)
public abstract class InsideArmorSlotMixin {
	@Shadow
	@Final
	private Slot slot;

	@Inject(method = "extractWidgetRenderState", at = @At("TAIL"))
	private void nanotech$takenInMark(final GuiGraphicsExtractor graphics, final CallbackInfo ci) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (!(this.slot instanceof ArmorSlot) || minecraft.player == null || this.slot.container != minecraft.player.getInventory()
			|| !this.slot.hasItem() || !nanotechbody.form.NanoAttachments.get(minecraft.player).absorbed()) {
			return;
		}
		final SlotWidget widget = (SlotWidget) (Object) this;
		final int x = widget.getX() + widget.getWidth() - 4;
		final int y = widget.getY() + 1;
		graphics.nextStratum();
		graphics.fill(x, y, x + 3, y + 3, 0xFF7FE8FF);
	}
}
