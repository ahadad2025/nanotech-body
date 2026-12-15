package nanotechbody.client;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import nanotechbody.gadget.Gadgets;
import nanotechbody.item.NanoItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * The Nanotech Handbook (1.11.0, design 7): chapters down the left, the chosen one's entries on the right (scroll for
 * more). What you haven't found yet is "???" with a hint where to look: gadgets as you first carry one, the powers once
 * your nanites are in. Written from what the items and the powers screen already say, in your language.
 */
public final class HandbookScreen extends Screen {
	private static final int WIDE = 320;
	private static final int TALL = 210;
	private static final int LEFT = 96;

	/** The gadgets in the book, in the order they're usually found. */
	private static List<Item> gadgets() {
		return List.of(NanoItems.SEED_NANITES, Gadgets.GLOW_NANITES, NanoItems.NANITE_FOAM, Gadgets.RECALL_TONIC, Gadgets.RECALL_VIAL_AND_HUB,
			Gadgets.NANITE_DIGGER, Gadgets.TRACKER_DART, Gadgets.TRACKER_ARROW, Gadgets.NANITE_TAG, Gadgets.NANITE_BRUSH, Gadgets.NANITEBALL,
			Gadgets.NANITE_ARROW, NanoItems.MENDING_NANITES, NanoItems.MEDICAL_NANITES, NanoItems.NANITE_MAGNET, nanotechbody.base.BaseItems.ITEM);
	}

	private int chapter;
	private int scroll;
	private List<FormattedCharSequence> lines = List.of();

	public HandbookScreen() {
		super(Txt.t("handbook.title", "Nanotech Handbook"));
	}

	public static void open() {
		Minecraft.getInstance().gui.setScreen(new HandbookScreen());
	}

	/** Every so often: the gadgets you carry are found (for the book's entries). */
	public static void tick(final Minecraft minecraft) {
		if (minecraft.player == null || minecraft.player.tickCount % 40 != 0) {
			return;
		}
		final net.minecraft.world.entity.player.Inventory inventory = minecraft.player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			final ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(nanotechbody.NanotechBody.MOD_ID)) {
				NanoSettings.found(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
			}
		}
	}

	private static Component chapterName(final int index) {
		return switch (index) {
			case 0 -> Txt.t("handbook.chapter.gadgets", "Seed Nanites and gadgets");
			case 1 -> Txt.t("handbook.chapter.nanites", "Nanites");
			case 2 -> Txt.t("handbook.chapter.powers", "Forms and powers");
			default -> Txt.t("handbook.chapter.inside", "What's inside you");
		};
	}

	@Override
	protected void init() {
		final int x = (this.width - WIDE) / 2;
		final int y = (this.height - TALL) / 2;
		for (int i = 0; i < 4; i++) {
			final int index = i;
			final Button button = Button.builder(chapterName(i), b -> {
				this.chapter = index;
				this.scroll = 0;
				this.rebuildWidgets();
			}).bounds(x + 6, y + 24 + i * 24, LEFT - 10, 20).build();
			button.active = i != this.chapter;
			this.addRenderableWidget(button);
		}
		this.addRenderableWidget(Button.builder(net.minecraft.network.chat.CommonComponents.GUI_DONE, b -> this.onClose())
			.bounds(x + 6, y + TALL - 26, LEFT - 10, 20).build());
		this.lines = layout(this.chapter, WIDE - LEFT - 14);
	}

	/** The chapter's text, wrapped to the page. */
	private List<FormattedCharSequence> layout(final int index, final int width) {
		final List<FormattedCharSequence> out = new ArrayList<>();
		final Minecraft minecraft = Minecraft.getInstance();
		final boolean haveNanites = NanoAdvancements.done("part_of_you") || minecraft.player != null
			&& nanotechbody.form.NanoAttachments.get(minecraft.player).absorbed();
		switch (index) {
			case 0 -> {
				for (Item item : gadgets()) {
					final String id = BuiltInRegistries.ITEM.getKey(item).getPath();
					if (NanoSettings.found(id, false)) {
						final ItemStack stack = new ItemStack(item);
						entry(out, stack.getHoverName(), width);
						final List<Component> tooltip = stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(minecraft.level),
							minecraft.player, TooltipFlag.Default.NORMAL);
						for (int i = 1; i < tooltip.size(); i++) {
							text(out, tooltip.get(i), width);
						}
					} else {
						entry(out, Component.literal("???"), width);
						text(out, Txt.t("handbook.hint.gadget", "Made with Seed Nanites: see your recipe book (or find one)."), width);
					}
					out.add(FormattedCharSequence.EMPTY);
				}
			}
			case 1 -> {
				entry(out, Txt.t("handbook.nanites.getting", "Getting them"), width);
				text(out, Txt.t("screen.step.seeds", "Seed Nanites: a copper ingot, 4 iron nuggets and 4 redstone make 8. Some villagers and wandering traders sell them."), width);
				text(out, Txt.t("screen.step.nanites", "Nanites: 2 iron blocks, a diamond, a repeater, redstone, 2 gold nuggets and 2 iron nuggets"
					+ " (in your recipe book once you've held a diamond)."), width);
				out.add(FormattedCharSequence.EMPTY);
				entry(out, Txt.t("handbook.nanites.taking", "Taking them in"), width);
				text(out, Txt.t("screen.you_havent_absorbed_any_nanites", "No nanites in you right now (right-click the Nanites item to take them in)"), width);
				text(out, Txt.t("help.take_out", "Taking your nanites out: the power wheel, the powers screen or /nano expel (the Nanites item comes back"
					+ " with your suit's enchantments)."), width);
				out.add(FormattedCharSequence.EMPTY);
				entry(out, Txt.t("handbook.nanites.energy", "Energy"), width);
				text(out, Txt.t("screen.in_survival_powers_run_on", "In survival, powers run on energy: the bar over your hunger."), width);
				text(out, Txt.t("screen.it_refills_while_you_rest", "It refills while you rest. Point at a power to see its cost."), width);
				// 1.14.0: upgrades
				out.add(FormattedCharSequence.EMPTY);
				entry(out, Txt.t("handbook.nanites.upgrades", "Upgrades"), width);
				text(out, Txt.t("handbook.upgrades.how", "Feed your nanites to make them stronger: hold the food and crouch + the suit key, or pick a track"
					+ " on the Inside you page. Three levels a track; they stay with your nanites, even when you die. They count where powers"
					+ " cost energy."), width);
				for (nanotechbody.form.Upgrades.Track track : nanotechbody.form.Upgrades.Track.values()) {
					text(out, Txt.t("handbook.upgrades.track", "%s: %s, %s, %s, then %s at a time; at its best, %s", nanotechbody.server.UpgradeServer.name(track),
						new ItemStack(track.food).getHoverName(), track.cost(0), track.cost(1), track.cost(2),
						nanotechbody.server.UpgradeServer.effect(track, nanotechbody.form.Upgrades.MOST)), width);
				}
			}
			case 2 -> {
				if (!haveNanites) {
					entry(out, Component.literal("???"), width);
					text(out, Txt.t("handbook.hint.powers", "Take Nanites in to find out what your body can do."), width);
				} else {
					for (PowerGuide.Power power : PowerGuide.powers()) {
						entry(out, Component.literal(power.name()), width);
						text(out, Component.literal(power.how()).withStyle(ChatFormatting.YELLOW), width);
						text(out, Component.literal(power.more()), width);
						out.add(FormattedCharSequence.EMPTY);
					}
				}
			}
			default -> {
				if (!haveNanites) {
					entry(out, Component.literal("???"), width);
					text(out, Txt.t("handbook.hint.powers", "Take Nanites in to find out what your body can do."), width);
				} else {
					entry(out, Txt.t("handbook.inside.taking", "Taking things in"), width);
					text(out, NanotechBodyClient.takeInHelp(), width);
				}
			}
		}
		return out;
	}

	private void entry(final List<FormattedCharSequence> out, final Component title, final int width) {
		out.addAll(this.font.split(title.copy().withStyle(ChatFormatting.AQUA), width));
	}

	private void text(final List<FormattedCharSequence> out, final Component text, final int width) {
		out.addAll(this.font.split(text.copy().withStyle(text.getStyle().getColor() == null ? text.getStyle().withColor(0xD8DDE4) : text.getStyle()), width));
	}

	private int rows() {
		return (TALL - 30) / (this.font.lineHeight + 1);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		this.scroll = Math.max(0, Math.min(Math.max(0, this.lines.size() - rows()), this.scroll - (int) Math.signum(scrollY) * 3));
		return true;
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
		final int x = (this.width - WIDE) / 2;
		final int y = (this.height - TALL) / 2;
		graphics.fill(x, y, x + WIDE, y + TALL, 0xE0101820);
		graphics.fill(x + LEFT, y + 22, x + LEFT + 1, y + TALL - 6, 0xFF2A4050);
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.centeredText(this.font, this.title.copy().withStyle(ChatFormatting.BOLD), this.width / 2, y + 8, 0xFF7FE8FF);
		int row = y + 24;
		final int end = Math.min(this.lines.size(), this.scroll + rows());
		for (int i = this.scroll; i < end; i++) {
			graphics.text(this.font, this.lines.get(i), x + LEFT + 8, row, 0xFFFFFFFF, false);
			row += this.font.lineHeight + 1;
		}
		if (this.lines.size() > rows()) {
			graphics.text(this.font, Component.literal(this.scroll + end < this.lines.size() + this.scroll ? "▼" : ""), x + WIDE - 12, y + TALL - 14,
				0xFF7FE8FF, false);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
