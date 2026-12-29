package nanotechbody.client;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import nanotechbody.base.BaseItems;
import nanotechbody.bloom.Bloom;
import nanotechbody.burnt.Burnt;
import nanotechbody.client.MenuTab.Inside;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.Upgrades.Track;
import nanotechbody.gadget.Gadgets;
import nanotechbody.item.NanoItems;
import nanotechbody.lost.Lost;
import nanotechbody.server.UpgradeServer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.TooltipFlag.Default;

/**
 * The Nanotech Handbook (1.11.0, design 7): a tab for each chapter (1.19.0: they were buttons down a narrow left column,
 * too narrow for their names), the chosen one's entries under them (scroll for more). What you haven't found yet is
 * "???" with a hint where to look: gadgets as you first carry one, the powers once your nanites are in. Written from
 * what the items and the powers screen already say, in your language. As big as the screen allows, up to a book's size.
 */
public final class HandbookScreen extends Screen {
	private static final int MOST_WIDE = 420;
	private static final int MOST_TALL = 260;
	/** The page's size, for this screen (set in init). */
	private int wide = 320;
	private int tall = 210;
	private final List<MenuTab> tabs = new ArrayList<>();

	/** The gadgets in the book, in the order they're usually found. */
	private static List<Item> gadgets() {
		return List.of(
			NanoItems.SEED_NANITES,
			Gadgets.GLOW_NANITES,
			NanoItems.NANITE_FOAM,
			Gadgets.RECALL_TONIC,
			Gadgets.RECALL_VIAL_AND_HUB,
			Gadgets.NANITE_DIGGER,
			Gadgets.TRACKER_DART,
			Gadgets.TRACKER_ARROW,
			Gadgets.NANITE_TAG,
			Gadgets.NANITE_BRUSH,
			Gadgets.NANITEBALL,
			Gadgets.NANITE_ARROW,
			NanoItems.MENDING_NANITES,
			NanoItems.MEDICAL_NANITES,
			NanoItems.NANITE_MAGNET,
			Gadgets.SWARM_COMPASS,
			BaseItems.ITEM,
			Bloom.CUBE_CACHE_ITEM,
			Bloom.LATTICE_ITEM,
			Bloom.SENTRY_EYE_ITEM,
			Bloom.MOSS_TRAP_ITEM,
			Bloom.BURNT_SENTRY_ITEM,
			Burnt.HOT_SLAG,
			Burnt.HEAT_COIL,
			Lost.STRAY_MEMORY
		);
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

	/** A chapter's name on its tab (short: four have to fit across the smallest screen). */
	private static Component chapterName(final int index) {
		return switch (index) {
			case 0 -> Txt.t("handbook.tab.gadgets", "Gadgets");
			case 1 -> Txt.t("handbook.tab.nanites", "Nanites");
			case 2 -> Txt.t("handbook.tab.powers", "Powers");
			default -> Txt.t("handbook.tab.inside", "Inside you");
		};
	}

	/** The chapter's whole name, over its entries. */
	private static Component chapterTitle(final int index) {
		return switch (index) {
			case 0 -> Txt.t("handbook.chapter.gadgets", "Seed Nanites and gadgets");
			case 1 -> Txt.t("handbook.chapter.nanites", "Nanites");
			case 2 -> Txt.t("handbook.chapter.powers", "Forms and powers");
			default -> Txt.t("handbook.chapter.inside", "What's inside you");
		};
	}

	private void show(final int chapter) {
		if (chapter != this.chapter) {
			this.chapter = chapter;
			this.scroll = 0;
			this.rebuildWidgets();
		}
	}

	@Override
	protected void init() {
		this.wide = Math.min(MOST_WIDE, Math.max(300, this.width - 16));
		this.tall = Math.min(MOST_TALL, Math.max(200, this.height - 16));
		final int x = (this.width - this.wide) / 2;
		final int y = (this.height - this.tall) / 2;
		final int each = (this.wide - 12) / 4;
		this.tabs.clear();
		for (int i = 0; i < 4; i++) {
			final int index = i;
			final MenuTab tab = new MenuTab(chapterName(i), each, () -> this.chapter == index, () -> this.show(index), MenuTab.Inside.NONE);
			tab.setPosition(x + 6 + i * each, y + 20);
			this.tabs.add(this.addRenderableWidget(tab));
		}
		this.addRenderableWidget(Button.builder(net.minecraft.network.chat.CommonComponents.GUI_DONE, b -> this.onClose())
			.bounds(this.width / 2 - 50, y + this.tall - 26, 100, 20).build());
		this.lines = layout(this.chapter, this.wide - 24);
	}

	/** Ctrl + Tab (Shift for back) and Ctrl + 1 to 4 go through the chapters, as the powers screen's tabs do. */
	@Override
	public boolean keyPressed(final net.minecraft.client.input.KeyEvent event) {
		if (event.hasControlDownWithQuirk()) {
			if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
				this.show(Math.floorMod(this.chapter + (event.hasShiftDown() ? -1 : 1), 4));
				return true;
			}
			if (event.key() >= com.mojang.blaze3d.platform.InputConstants.KEY_1 && event.key() < com.mojang.blaze3d.platform.InputConstants.KEY_1 + 4) {
				this.show(event.key() - com.mojang.blaze3d.platform.InputConstants.KEY_1);
				return true;
			}
		}
		return super.keyPressed(event);
	}

	/** The chapter's text, wrapped to the page. */
	private List<FormattedCharSequence> layout(final int index, final int width) {
		final List<FormattedCharSequence> out = new ArrayList<>();
		final Minecraft minecraft = Minecraft.getInstance();
		out.addAll(this.font.split(chapterTitle(index).copy().withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD), width));
		out.add(FormattedCharSequence.EMPTY);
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
				text(out, Txt.t("handbook.upgrades.how", "Feed your nanites to make them stronger: hold the food and crouch + the suit key, or pick one"
					+ " on the power wheel's Upgrades page or the powers screen's Nanites tab. Three levels each; they stay with your nanites,"
					+ " even when you die. They count where powers cost energy."), width);
				for (nanotechbody.form.Upgrades.Track track : nanotechbody.form.Upgrades.Track.values()) {
					text(out, Txt.t("handbook.upgrades.track", "%s: %s, %s, %s, then %s at a time; at its best, %s", nanotechbody.server.UpgradeServer.name(track),
						new ItemStack(track.food).getHoverName(), track.cost(0), track.cost(1), track.cost(2),
						nanotechbody.server.UpgradeServer.effect(track, nanotechbody.form.Upgrades.TOP)), width);
				}
				// 1.29.0: level IV
				text(out, Txt.t("handbook.upgrades.heart", "Level IV: a Swarm Heart, which The Unbound (the Hive's boss) leaves each time it's beaten, takes one of them"
					+ " from III to IV."), width);
				// 1.30.0: suit to suit
				out.add(FormattedCharSequence.EMPTY);
				entry(out, Txt.t("handbook.nanites.friends", "With friends"), width);
				text(out, Txt.t("handbook.friends.share", "Share energy: empty-handed, look at a friend with nanites in them (within 8 blocks) and press"
					+ " crouch + the suit key. Your cubes stream across: 10 energy a second out of your bar, 8 into theirs. Press it again to stop;"
					+ " it stops by itself when they're full, you're down to 10, or you move apart."), width);
				text(out, Txt.t("handbook.friends.flock", "Flying together: on thrusters or as the swarm within 6 blocks of a teammate who's flying"
					+ " too, flying costs a quarter less."), width);
				text(out, Txt.t("handbook.friends.team", "On a team (/team), switch on Team colors on Your look's Lights page, and your suit's lights"
					+ " shine in the team's color. Markers you share show on teammates' visors in your color."), width);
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

	/** The text's rows: from under the tabs to over Done. */
	private int rows() {
		return (this.tall - 52 - 32) / (this.font.lineHeight + 1);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		this.scroll = Math.max(0, Math.min(Math.max(0, this.lines.size() - rows()), this.scroll - (int) Math.signum(scrollY) * 3));
		return true;
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
		final int x = (this.width - this.wide) / 2;
		final int y = (this.height - this.tall) / 2;
		graphics.fill(x, y, x + this.wide, y + this.tall, 0xE0101820);
		MenuTab picked = null;
		for (MenuTab tab : this.tabs) {
			if (tab.picked()) {
				picked = tab;
			}
		}
		// (the line the tabs stand on, open under the picked one)
		MenuTab.headerLine(graphics, x + 2, y + 20 + MenuTab.HIGH - 2, this.wide - 4, picked);
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.centeredText(this.font, this.title.copy().withStyle(ChatFormatting.BOLD), this.width / 2, y + 7, 0xFF7FE8FF);
		int row = y + 20 + MenuTab.HIGH + 6;
		final int end = Math.min(this.lines.size(), this.scroll + rows());
		for (int i = this.scroll; i < end; i++) {
			graphics.text(this.font, this.lines.get(i), x + 12, row, 0xFFFFFFFF, false);
			row += this.font.lineHeight + 1;
		}
		if (this.lines.size() > rows()) {
			// (more under: an arrow; at the end, how far down you are)
			graphics.text(this.font, Component.literal(end < this.lines.size() ? "▼" : "▲"), x + this.wide - 14, y + this.tall - 20, 0xFF7FE8FF, false);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
