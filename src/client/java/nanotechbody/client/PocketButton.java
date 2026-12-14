package nanotechbody.client;

import nanotechbody.Txt;
import nanotechbody.client.mixin.ContainerScreenAccessor;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.net.NanoPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.world.item.ItemStack;

/**
 * A small button at the top right of your inventory, with a shulker box inside your nanites: it opens the box as a
 * pocket (see PocketServer), its 27 slots above your inventory.
 */
public final class PocketButton extends AbstractButton {
	/** Where it sits on the inventory's panel (it follows the panel when the recipe book moves it). */
	private static final int X = 154;
	private static final int Y = 5;

	private final AbstractContainerScreen<?> screen;
	private final ItemStack icon;

	private PocketButton(final AbstractContainerScreen<?> screen, final ItemStack box) {
		super(0, 0, 18, 18, Txt.t("pocket.button", "Pocket"));
		this.screen = screen;
		this.icon = box.copyWithCount(1);
		this.setTooltip(Tooltip.create(Txt.t("pocket.button_tip", "Your pocket: the shulker box inside you (%s)", box.getHoverName())));
		this.place();
	}

	/** On opening the inventory: the button, if there's a box inside. */
	public static void add(final Minecraft minecraft, final net.minecraft.client.gui.screens.Screen screen) {
		if (!(screen instanceof InventoryScreen inventory) || minecraft.player == null || !NanoInput.worldHasMod()
			|| !NanoAttachments.get(minecraft.player).absorbed()) {
			return;
		}
		final ItemStack box = Inside.of(minecraft.player).get(InsideKind.SHULKER_BOX);
		if (!box.isEmpty()) {
			net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(new PocketButton(inventory, box));
		}
	}

	private void place() {
		final ContainerScreenAccessor panel = (ContainerScreenAccessor) this.screen;
		this.setPosition(panel.nanotech$leftPos() + X, panel.nanotech$topPos() + Y);
	}

	@Override
	public void onPress(final InputWithModifiers input) {
		NanoInput.send(new NanoPayloads.InsideAct(NanoPayloads.InsideAct.POCKET, 0));
	}

	@Override
	protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partialTick) {
		this.place();
		this.extractDefaultSprite(graphics);
		graphics.item(this.icon, this.getX() + 1, this.getY() + 1);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
