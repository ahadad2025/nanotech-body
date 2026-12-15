package nanotechbody.client;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.JunkServer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/**
 * What counts as junk (1.12.0, see server JunkServer): nine slots. Hold something and click a slot to make it junk;
 * right-click a slot to empty it. Sent to the world as you change it.
 */
public final class JunkScreen extends Screen {
	private final @Nullable Screen last;
	private final List<Item> kinds = new ArrayList<>();
	private static final int SLOT = 22;
	/** What your nanites have eaten today, by kind (as the world last said). */
	private static final java.util.Map<Item, Integer> TODAY = new java.util.LinkedHashMap<>();

	public static void ate(final NanoPayloads.JunkAte message) {
		TODAY.put(message.item(), message.today());
	}

	public static void clear() {
		TODAY.clear();
	}

	public JunkScreen(final @Nullable Screen last) {
		super(Txt.t("junk.screen.title", "What counts as junk"));
		this.last = last;
		final var player = Minecraft.getInstance().player;
		if (player != null) {
			this.kinds.addAll(JunkServer.junk(player));
		}
	}

	private int left() {
		return this.width / 2 - JunkServer.KINDS * SLOT / 2;
	}

	private int top() {
		return this.height / 2 - 10;
	}

	@Override
	protected void init() {
		final int cx = this.width / 2;
		this.addRenderableWidget(Button.builder(Txt.t("junk.screen.defaults", "Back to the usual"), button -> {
			this.kinds.clear();
			this.kinds.addAll(JunkServer.DEFAULTS);
			this.send();
		}).bounds(cx - 102, this.top() + SLOT + 16, 100, 20).build());
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).bounds(cx + 2, this.top() + SLOT + 16, 100, 20).build());
	}

	private void send() {
		NanoInput.send(new NanoPayloads.JunkSet(List.copyOf(this.kinds)));
	}

	/** Which slot is at this point (-1: none). */
	private int slotAt(final double x, final double y) {
		if (y < this.top() || y >= this.top() + SLOT - 2 || x < this.left()) {
			return -1;
		}
		final int slot = (int) ((x - this.left()) / SLOT);
		return slot < JunkServer.KINDS && x - this.left() - slot * SLOT < SLOT - 2 ? slot : -1;
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		final int slot = this.slotAt(event.x(), event.y());
		final var player = Minecraft.getInstance().player;
		if (slot < 0 || player == null) {
			return false;
		}
		if (event.button() == 1) {
			if (slot < this.kinds.size()) {
				this.kinds.remove(slot);
				this.send();
			}
			return true;
		}
		final ItemStack held = player.getMainHandItem();
		if (held.isEmpty() || held.getItem() == Items.AIR || this.kinds.contains(held.getItem())) {
			return true;
		}
		if (slot < this.kinds.size()) {
			this.kinds.set(slot, held.getItem());
		} else {
			this.kinds.add(held.getItem());
		}
		this.send();
		return true;
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		final int cx = this.width / 2;
		// (the lines wrap on a narrow screen, and the title moves up over them)
		final int wrap = Math.max(120, Math.min(this.width - 24, 420));
		final List<net.minecraft.util.FormattedCharSequence> what = this.font.split(
			Txt.t("junk.screen.what", "With Eat junk on, you keep one stack of each kind; what you pick up past that is eaten."), wrap);
		final List<net.minecraft.util.FormattedCharSequence> how = this.font.split(
			Txt.t("junk.screen.how", "Hold something and click a slot to make it junk; right-click a slot to empty it."), wrap);
		int lineY = this.top() - 6 - (what.size() + how.size()) * (this.font.lineHeight + 3);
		graphics.centeredText(this.font, this.title.copy().withStyle(ChatFormatting.BOLD), cx, lineY - 16, 0xFF7FE8FF);
		for (net.minecraft.util.FormattedCharSequence line : what) {
			graphics.centeredText(this.font, line, cx, lineY, 0xFFC0C8D0);
			lineY += this.font.lineHeight + 3;
		}
		for (net.minecraft.util.FormattedCharSequence line : how) {
			graphics.centeredText(this.font, line, cx, lineY, 0xFF909CA4);
			lineY += this.font.lineHeight + 3;
		}
		for (int i = 0; i < JunkServer.KINDS; i++) {
			final int x = this.left() + i * SLOT;
			final int y = this.top();
			graphics.fill(x, y, x + SLOT - 2, y + SLOT - 2, 0xC0101820);
			graphics.fill(x, y, x + SLOT - 2, y + 1, 0xFF3A5A66);
			if (i < this.kinds.size()) {
				graphics.item(new ItemStack(this.kinds.get(i)), x + 2, y + 2);
			}
		}
		// what's been eaten today, so nothing goes without a trace
		final StringBuilder today = new StringBuilder();
		for (java.util.Map.Entry<Item, Integer> entry : TODAY.entrySet()) {
			today.append(today.isEmpty() ? "" : ", ").append(entry.getValue()).append(' ').append(new ItemStack(entry.getKey()).getHoverName().getString());
		}
		int below = this.top() + SLOT + 44;
		for (net.minecraft.util.FormattedCharSequence line : this.font.split(today.isEmpty() ? Txt.t("junk.screen.none_today", "Nothing eaten today")
			: Txt.t("junk.screen.today", "Eaten today: %s", today.toString()), wrap)) {
			graphics.centeredText(this.font, line, cx, below, 0xFF909CA4);
			below += this.font.lineHeight + 1;
		}
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(this.last);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
