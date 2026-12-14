package nanotechbody.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.ArmorSlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * With nanites in you, the armor you wear counts as taken in (see Inside.worn): a small cyan mark in the corner of
 * your own armor slots that hold something says so. (26.3: slots are drawn by the screen, already moved to its corner.)
 */
@Mixin(AbstractContainerScreen.class)
public abstract class InsideArmorSlotMixin {
	@Inject(method = "extractSlot", at = @At("TAIL"))
	private void nanotech$takenInMark(final GuiGraphicsExtractor graphics, final Slot slot, final int mouseX, final int mouseY, final CallbackInfo ci) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (!(slot instanceof ArmorSlot) || minecraft.player == null || slot.container != minecraft.player.getInventory()
			|| !slot.hasItem() || !nanotechbody.form.NanoAttachments.get(minecraft.player).absorbed()) {
			return;
		}
		final int x = slot.x + 16 - 3;
		final int y = slot.y;
		graphics.nextStratum();
		graphics.fill(x, y, x + 3, y + 3, 0xFF7FE8FF);
	}
}
