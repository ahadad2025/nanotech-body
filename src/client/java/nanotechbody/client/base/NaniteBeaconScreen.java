package nanotechbody.client.base;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.beacon.BeaconPowers;
import nanotechbody.beacon.NaniteBeaconMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * A Nanite Beacon's screen (1.19.5), laid out like a beacon's: the powers by pyramid size on the left (Speed and
 * Haste, Resistance and Jump Boost, Strength), the full pyramid's on the right (Regeneration, the custom effect, who
 * it's for, the potion slot), and the payment slot below with the five ingots it takes. Pick a power (or Custom), put
 * an ingot in, and confirm: the screen stays open, and what's on glows. Its look is the nanites' (dark blue, cyan).
 */
public final class NaniteBeaconScreen extends AbstractContainerScreen<NaniteBeaconMenu> {
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "textures/gui/container/nanite_beacon.png");
	private static final Identifier BUTTON = Identifier.withDefaultNamespace("container/beacon/button");
	private static final Identifier BUTTON_DISABLED = Identifier.withDefaultNamespace("container/beacon/button_disabled");
	private static final Identifier BUTTON_SELECTED = Identifier.withDefaultNamespace("container/beacon/button_selected");
	private static final Identifier BUTTON_HIGHLIGHTED = Identifier.withDefaultNamespace("container/beacon/button_highlighted");
	private static final Identifier CONFIRM = Identifier.withDefaultNamespace("container/beacon/confirm");
	private static final Identifier CANCEL = Identifier.withDefaultNamespace("container/beacon/cancel");
	private static final Identifier BUTTON_ON = sprite("button_on");
	private static final Identifier POTION = sprite("potion");
	private static final Identifier POTION_SLOT = sprite("potion_slot");
	private static final Identifier SIGNAL = sprite("signal");
	private static final Identifier[] WHO = {sprite("who_you"), sprite("who_friends"), sprite("who_everyone")};
	private static final int LABEL = 0xFFE0E0E0;
	/** What's picked to confirm: a power (0-5), the custom effect, or nothing. */
	private static final int NONE = -1;

	private final List<BeaconButton> buttons = new ArrayList<>();
	private int picked = NONE;

	public NaniteBeaconScreen(final NaniteBeaconMenu menu, final Inventory inventory, final Component title) {
		super(menu, inventory, title, 230, 219);
	}

	private static Identifier sprite(final String name) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "container/nanite_beacon/" + name);
	}

	@Override
	protected void init() {
		super.init();
		this.buttons.clear();
		// the left: tiers 1 to 3, as a beacon's primary powers
		final int[][] tiers = {{0, 1}, {2, 3}, {4}};
		for (int tier = 0; tier < tiers.length; tier++) {
			final int count = tiers[tier].length;
			final int wide = count * 22 + (count - 1) * 2;
			for (int c = 0; c < count; c++) {
				this.add(new PowerButton(this.leftPos + 76 + c * 24 - wide / 2, this.topPos + 22 + tier * 25, tiers[tier][c]));
			}
		}
		// the right: the full pyramid's (Regeneration and the custom effect), who it's for, and the potion slot below Custom
		this.add(new PowerButton(this.leftPos + 144, this.topPos + 47, 5));
		this.add(new CustomButton(this.leftPos + 168, this.topPos + 47));
		this.add(new WhoButton(this.leftPos + 144, this.topPos + 72));
		this.add(new ConfirmButton(this.leftPos + 164, this.topPos + 107));
		this.add(new CancelButton(this.leftPos + 190, this.topPos + 107));
		this.update();
	}

	private <T extends AbstractButton & BeaconButton> void add(final T button) {
		this.addRenderableWidget(button);
		this.buttons.add(button);
	}

	@Override
	public void containerTick() {
		super.containerTick();
		this.update();
	}

	private void update() {
		if (this.picked >= 0 && this.picked < BeaconPowers.POWERS.size() && this.menu.paid(this.picked)) {
			this.picked = NONE; // (paid for: done)
		}
		for (BeaconButton button : this.buttons) {
			button.update();
		}
	}

	private boolean creative() {
		return this.minecraft.player != null && this.minecraft.player.getAbilities().instabuild;
	}

	/** Could confirm go through now (the server checks again)? */
	private boolean ready() {
		if (!this.menu.mayChange() || this.picked == NONE || !this.menu.hasPayment() && !this.creative()) {
			return false;
		}
		if (this.picked == NaniteBeaconMenu.BUTTON_CUSTOM) {
			return this.menu.levels() >= BeaconPowers.CUSTOM_NEEDS && BeaconPowers.refusal(this.menu.potion()) == null;
		}
		return !this.menu.paid(this.picked) && this.menu.levels() >= BeaconPowers.NEEDS[this.picked];
	}

	@Override
	protected void extractLabels(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY) {
		graphics.centeredText(this.font, Txt.t("beacon.screen.powers", "Powers"), 62, 10, LABEL);
		graphics.centeredText(this.font, Txt.t("beacon.screen.full", "Full pyramid"), 169, 10, LABEL);
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
		super.extractBackground(graphics, mouseX, mouseY, partial);
		final int x = this.leftPos;
		final int y = this.topPos;
		graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
		// the pyramids it doesn't have yet, dimmed
		final int levels = this.menu.levels();
		for (int tier = 0; tier < 3; tier++) {
			if (levels < tier + 1) {
				final int rowY = y + 22 + tier * 25;
				graphics.fill(x + 12, rowY - 1, x + 42, rowY + 22, 0xB00A141C);
			}
		}
		if (levels < BeaconPowers.CUSTOM_NEEDS) {
			graphics.fill(x + 150, y + 13, x + 190, y + 42, 0xB00A141C);
		}
		graphics.item(new ItemStack(Items.NETHERITE_INGOT), x + 20, y + 109);
		graphics.item(new ItemStack(Items.EMERALD), x + 41, y + 109);
		graphics.item(new ItemStack(Items.DIAMOND), x + 63, y + 109);
		graphics.item(new ItemStack(Items.GOLD_INGOT), x + 86, y + 109);
		graphics.item(new ItemStack(Items.IRON_INGOT), x + 108, y + 109);
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, POTION_SLOT, x + NaniteBeaconMenu.POTION_X - 1, y + NaniteBeaconMenu.POTION_Y - 1, 18, 18);
		if (this.menu.potion().isEmpty()) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, POTION, x + NaniteBeaconMenu.POTION_X, y + NaniteBeaconMenu.POTION_Y, 16, 16);
		}
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SIGNAL, x + 10, y + 8, 11, 11);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		if (mouseX >= this.leftPos + 9 && mouseX < this.leftPos + 22 && mouseY >= this.topPos + 7 && mouseY < this.topPos + 20) {
			graphics.setTooltipForNextFrame(this.font.split(this.signalText(), 220), mouseX, mouseY);
		}
	}

	/** What its signal does, who made it, and how far it reaches players without nanites. */
	private Component signalText() {
		final int levels = this.menu.levels();
		final MutableComponent out = Component.empty();
		out.append(this.title.copy().withStyle(ChatFormatting.AQUA)).append("\n");
		if (levels <= 0) {
			return out.append(Txt.t("beacon.screen.no_pyramid2", "It needs a pyramid under it, as a beacon does, and a clear sky above."));
		}
		return out.append(Txt.t("beacon.screen.signal",
			"Every 4 seconds its signal goes out to the players it's for: with nanites in them, they get its powers anywhere; without, within %s blocks.",
			levels * 10 + 20));
	}

	private interface BeaconButton {
		void update();
	}

	/** A button drawn as a beacon's (22 square), with an icon. */
	private abstract static class SquareButton extends AbstractButton implements BeaconButton {
		protected boolean selected;
		protected boolean on;

		SquareButton(final int x, final int y, final Component label) {
			super(x, y, 22, 22, label);
		}

		@Override
		public void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
			final Identifier sprite = !this.active ? BUTTON_DISABLED : this.selected ? BUTTON_SELECTED : this.isHoveredOrFocused() ? BUTTON_HIGHLIGHTED : BUTTON;
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, this.getX(), this.getY(), this.width, this.height);
			if (this.on && !this.selected) {
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BUTTON_ON, this.getX(), this.getY(), this.width, this.height);
			}
			this.icon(graphics);
		}

		protected abstract void icon(GuiGraphicsExtractor graphics);

		@Override
		public void updateWidgetNarration(final NarrationElementOutput output) {
			this.defaultButtonNarrationText(output);
		}
	}

	private final class PowerButton extends SquareButton {
		private final int power;
		private final Identifier sprite;

		PowerButton(final int x, final int y, final int power) {
			super(x, y, Component.translatable(BeaconPowers.POWERS.get(power).value().getDescriptionId()));
			this.power = power;
			this.sprite = Hud.getMobEffectSprite(BeaconPowers.POWERS.get(power));
			this.setTabOrderGroup(3);
		}

		@Override
		public void onPress(final InputWithModifiers input) {
			if (!NaniteBeaconScreen.this.menu.paid(this.power)) {
				NaniteBeaconScreen.this.picked = this.power;
				NaniteBeaconScreen.this.update();
			}
		}

		@Override
		protected void icon(final GuiGraphicsExtractor graphics) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, this.sprite, this.getX() + 2, this.getY() + 2, 18, 18);
		}

		@Override
		public void update() {
			final NaniteBeaconMenu menu = NaniteBeaconScreen.this.menu;
			final int needs = BeaconPowers.NEEDS[this.power];
			this.on = menu.paid(this.power);
			this.active = menu.levels() >= needs && (menu.mayChange() || this.on);
			this.selected = NaniteBeaconScreen.this.picked == this.power;
			final MutableComponent name = Component.translatable(BeaconPowers.POWERS.get(this.power).value().getDescriptionId());
			final Component state = this.on ? Txt.t("beacon.screen.is_on", "On: it sends this").withStyle(ChatFormatting.AQUA)
				: menu.levels() < needs ? Txt.t("beacon.screen.needs2", "Needs a pyramid %s high", needs).withStyle(ChatFormatting.GRAY)
				: !menu.mayChange() ? Txt.t("beacon.screen.not_yours", "Only its maker and their friends can change it").withStyle(ChatFormatting.GRAY)
				: Txt.t("beacon.screen.pay_for", "Pick it, put an ingot in, and confirm").withStyle(ChatFormatting.GRAY);
			this.setTooltip(Tooltip.create(name.append("\n").append(state)));
		}
	}

	private final class CustomButton extends SquareButton {
		CustomButton(final int x, final int y) {
			super(x, y, Txt.t("beacon.screen.custom", "Custom effect"));
			this.setTabOrderGroup(3);
		}

		@Override
		public void onPress(final InputWithModifiers input) {
			NaniteBeaconScreen.this.picked = NaniteBeaconMenu.BUTTON_CUSTOM;
			NaniteBeaconScreen.this.update();
		}

		@Override
		protected void icon(final GuiGraphicsExtractor graphics) {
			final List<BeaconPowers.Custom> custom = NaniteBeaconScreen.this.menu.custom();
			if (custom.isEmpty()) {
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, POTION, this.getX() + 3, this.getY() + 3, 16, 16);
			} else {
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(custom.get(0).effect()), this.getX() + 2, this.getY() + 2, 18, 18);
			}
		}

		@Override
		public void update() {
			final NaniteBeaconMenu menu = NaniteBeaconScreen.this.menu;
			final List<BeaconPowers.Custom> custom = menu.custom();
			this.on = !custom.isEmpty();
			this.active = menu.levels() >= BeaconPowers.CUSTOM_NEEDS && (menu.mayChange() || this.on);
			this.selected = NaniteBeaconScreen.this.picked == NaniteBeaconMenu.BUTTON_CUSTOM;
			final MutableComponent text = Txt.t("beacon.screen.custom", "Custom effect").copy();
			text.append("\n").append(custom.isEmpty() ? Txt.t("beacon.screen.custom_none", "None yet").withStyle(ChatFormatting.GRAY)
				: nanotechbody.base.NaniteBeacons.describe(custom).copy().withStyle(ChatFormatting.AQUA));
			text.append("\n").append((menu.levels() < BeaconPowers.CUSTOM_NEEDS
				? Txt.t("beacon.screen.needs2", "Needs a pyramid %s high", BeaconPowers.CUSTOM_NEEDS)
				: Txt.t("beacon.screen.custom_how", "Pick it, put a potion in the slot below and an ingot in, and confirm. It replaces the one before, which is gone."))
				.withStyle(ChatFormatting.GRAY));
			this.setTooltip(Tooltip.create(text));
		}
	}

	private final class WhoButton extends SquareButton {
		WhoButton(final int x, final int y) {
			super(x, y, Txt.t("beacon.screen.who", "Who gets them"));
			this.setTabOrderGroup(4);
		}

		@Override
		public void onPress(final InputWithModifiers input) {
			final int next = (NaniteBeaconScreen.this.menu.audience() + 1) % 3;
			NaniteBeaconScreen.this.minecraft.gameMode.handleInventoryButtonClick(NaniteBeaconScreen.this.menu.containerId,
				NaniteBeaconMenu.BUTTON_AUDIENCE + next);
		}

		@Override
		protected void icon(final GuiGraphicsExtractor graphics) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, WHO[Math.floorMod(NaniteBeaconScreen.this.menu.audience(), 3)], this.getX() + 3, this.getY() + 3, 16, 16);
		}

		@Override
		public void update() {
			final NaniteBeaconMenu menu = NaniteBeaconScreen.this.menu;
			this.active = menu.mayChange();
			final Component who = switch (Math.floorMod(menu.audience(), 3)) {
				case 0 -> Txt.t("base.screen.audience.0", "Only you");
				case 1 -> Txt.t("base.screen.audience.1", "You and your friends");
				default -> Txt.t("base.screen.audience.2", "Everyone");
			};
			this.setTooltip(Tooltip.create(Txt.t("beacon.screen.who", "Who gets them").copy().append(": ").append(who.copy().withStyle(ChatFormatting.AQUA))
				.append("\n").append(Txt.t("beacon.screen.who_how", "Click to change. Friends are the ones you let into your base.").withStyle(ChatFormatting.GRAY))));
		}
	}

	private final class ConfirmButton extends SquareButton {
		ConfirmButton(final int x, final int y) {
			super(x, y, CommonComponents.GUI_DONE);
			this.setTooltip(Tooltip.create(Txt.t("beacon.screen.confirm", "Confirm: spend the ingot")));
			this.setTabOrderGroup(7);
		}

		@Override
		public void onPress(final InputWithModifiers input) {
			final int picked = NaniteBeaconScreen.this.picked;
			if (picked != NONE && NaniteBeaconScreen.this.ready()) {
				NaniteBeaconScreen.this.minecraft.gameMode.handleInventoryButtonClick(NaniteBeaconScreen.this.menu.containerId, picked);
				NaniteBeaconScreen.this.picked = NONE;
			}
		}

		@Override
		protected void icon(final GuiGraphicsExtractor graphics) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, CONFIRM, this.getX() + 2, this.getY() + 2, 18, 18);
		}

		@Override
		public void update() {
			this.active = NaniteBeaconScreen.this.ready();
		}
	}

	private final class CancelButton extends SquareButton {
		CancelButton(final int x, final int y) {
			super(x, y, CommonComponents.GUI_CANCEL);
			this.setTooltip(Tooltip.create(CommonComponents.GUI_CANCEL));
			this.setTabOrderGroup(7);
		}

		@Override
		public void onPress(final InputWithModifiers input) {
			NaniteBeaconScreen.this.minecraft.player.closeContainer();
		}

		@Override
		protected void icon(final GuiGraphicsExtractor graphics) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, CANCEL, this.getX() + 2, this.getY() + 2, 18, 18);
		}

		@Override
		public void update() {
		}
	}
}
