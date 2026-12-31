package nanotechbody.client;

import java.util.List;
import nanotechbody.Txt;
import nanotechbody.form.Inside;
import nanotechbody.net.NanoPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

/**
 * Taking your nanites out with more inside them than your inventory has room for (see Inside.wontFit): asked first, with
 * a choice of dropping what doesn't fit, keeping it with the nanites (on the Nanites item), or not taking them out.
 * The chat command asks the same in chat (ask).
 */
public final class TakeOutWarning extends Screen {
	private static final int BUTTON_WIDE = 220;

	private TakeOutWarning() {
		super(Txt.t("take_out_warning.title", "WARNING!!"));
	}

	/** (1.33.3) In the air with more than three blocks under you, on nothing that holds you: without the nanites you'd fall. */
	private static boolean highUp(final net.minecraft.client.player.LocalPlayer player) {
		return !player.onGround() && !player.getAbilities().flying && !player.isInWater() && !player.isPassenger()
			&& player.level().noCollision(player, player.getBoundingBox().expandTowards(0.0, -3.2, 0.0));
	}

	/**
	 * Taking your nanites out (the power wheel, the powers screen): straight away when everything fits or stays with them
	 * anyway, otherwise asked first.
	 */
	public static void takeOut(final Minecraft minecraft) {
		if (minecraft.player != null && highUp(minecraft.player)) {
			NanoInput.label(Txt.s("wheel.why_not.land", "Land first: it needs the ground"));
			return;
		}
		if (minecraft.player != null && Inside.wontFit(minecraft.player)) {
			minecraft.gui.setScreen(new TakeOutWarning());
			return;
		}
		NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.EXPEL));
	}

	/** The chat command's way: the same question in chat, the answers to click. Returns false when it isn't needed. */
	public static boolean ask(final Minecraft minecraft) {
		if (minecraft.player == null || !Inside.wontFit(minecraft.player)) {
			return false;
		}
		final MutableComponent line = Txt.t("take_out_warning.title", "WARNING!!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
			.append(Component.literal(" ").append(message()).withStyle(ChatFormatting.GOLD));
		minecraft.gui.hud.getChat().addClientSystemMessage(line);
		minecraft.gui.hud.getChat().addClientSystemMessage(Component.empty()
			.append(link(Txt.t("take_out_warning.yes_drop", "Yes, drop the extras"), "/nano expel drop", ChatFormatting.RED))
			.append(Component.literal("  "))
			.append(link(Txt.t("take_out_warning.keep", "Keep the extras with my nanites"), "/nano expel keep", ChatFormatting.AQUA))
			.append(Component.literal("  "))
			.append(link(Txt.t("take_out_warning.no", "No"), "/nano expel no", ChatFormatting.GRAY)));
		return true;
	}

	private static Component link(final MutableComponent text, final String command, final ChatFormatting color) {
		return Component.literal("[").append(text).append("]").withStyle(style -> style.withColor(color).withUnderlined(true)
			.withClickEvent(new ClickEvent.RunCommand(command)).withHoverEvent(new HoverEvent.ShowText(Component.literal(command))));
	}

	private static MutableComponent message() {
		return Txt.t("take_out_warning.message", "You do not have enough space in your inventory to carry all the things inside your nanites. The ones that"
			+ " don't fit will be dropped at your feet. Are you sure you want to take your Nanites out?");
	}

	/** Where the text starts, and where the buttons start under it (worked out from how many lines the text wraps to). */
	private int textTop;
	private int buttonsTop;

	private int wrap() {
		return Math.min(300, this.width - 40);
	}

	@Override
	protected void init() {
		final int lines = this.font.split(message(), this.wrap()).size();
		final int textHigh = 26 + lines * (this.font.lineHeight + 1) + 12;
		final int all = textHigh + 8 + 3 * 24;
		this.textTop = Math.max(8, (this.height - all) / 2);
		this.buttonsTop = this.textTop + textHigh + 8;
		final int x = (this.width - BUTTON_WIDE) / 2;
		int y = this.buttonsTop;
		this.addRenderableWidget(Button.builder(Txt.t("take_out_warning.yes_drop", "Yes, drop the extras"), button -> {
			this.onClose();
			NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.EXPEL_DROP));
		}).bounds(x, y, BUTTON_WIDE, 20).build());
		y += 24;
		this.addRenderableWidget(Button.builder(Txt.t("take_out_warning.keep", "Keep the extras with my nanites"), button -> {
			this.onClose();
			NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.EXPEL_KEEP));
		}).bounds(x, y, BUTTON_WIDE, 20).build());
		y += 24;
		this.addRenderableWidget(Button.builder(Txt.t("take_out_warning.no", "No"), button -> this.onClose()).bounds(x, y, BUTTON_WIDE, 20).build());
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		final int cx = this.width / 2;
		int y = this.textTop;
		// the warning, twice the size, in red
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx, y);
		graphics.pose().scale(2.0F, 2.0F);
		graphics.centeredText(this.font, this.title.copy().withStyle(ChatFormatting.BOLD), 0, 0, 0xFFFF4040);
		graphics.pose().popMatrix();
		y += 26;
		final List<FormattedCharSequence> lines = this.font.split(message(), this.wrap());
		for (FormattedCharSequence line : lines) {
			graphics.centeredText(this.font, line, cx, y, 0xFFFFFFFF);
			y += this.font.lineHeight + 1;
		}
		if (this.minecraft.player != null) {
			final Inside inside = Inside.of(this.minecraft.player);
			graphics.centeredText(this.font, Txt.t("take_out_warning.counts", "%s things inside, %s empty slots (the Nanites item needs one too)",
				inside.count(), Inside.freeSlots(this.minecraft.player)).withColor(0xA0A8B0), cx, y + 2, 0xFFA0A8B0);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
