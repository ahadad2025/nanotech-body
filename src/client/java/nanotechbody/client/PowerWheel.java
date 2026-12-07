package nanotechbody.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import nanotechbody.client.look.ScanPulse;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.DecoyRules;
import nanotechbody.form.FormRules;
import nanotechbody.form.Gestures;
import nanotechbody.form.KineticRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.SizeRules;
import nanotechbody.form.SuitEnchants;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * The power wheel: hold its key (Left Alt unless you change it) and everything you can do in the form you're in sits
 * in a ring around the crosshair. Point at one and let go of the key to use it, or click it. A quick tap leaves the
 * wheel open until you pick one, press the key again or press Esc. What won't work right now is greyed out, and
 * pointing at it says why. You can keep moving while it's open; only the camera holds still.
 *
 * With enchantments soaked into your suit, the wheel has more pages (scroll, Tab or the arrow keys, or click their names
 * along the top): one for each part of you they work on (armor, hands, landing, blast). Picking one there switches it on
 * or off; switching one on switches off anything on the same part it can't go with (Sharpness and Smite, say).
 */
public final class PowerWheel extends Screen {
	/**
	 * One thing on the wheel: what it's called, what it does, why it won't work right now (or null), its picture, and using
	 * it; for a suit enchantment, whether it's on ({@code lit}, null for everything else) and what picking it does.
	 */
	record Slot(String name, String does, @Nullable String whyNot, ItemStack icon, Runnable use, @Nullable String shortcut,
		@Nullable Boolean lit, @Nullable String note) {
		Slot(final String name, final String does, final @Nullable String whyNot, final ItemStack icon, final Runnable use) {
			this(name, does, whyNot, icon, use, null, null, null);
		}

		Slot(final String name, final String does, final @Nullable String whyNot, final ItemStack icon, final Runnable use, final @Nullable String shortcut) {
			this(name, does, whyNot, icon, use, shortcut, null, null);
		}

		/** The same, with how to do it without the wheel (shown under what it does, so the wheel teaches the quick way). */
		Slot quick(final @Nullable String how) {
			return new Slot(this.name, this.does, this.whyNot, this.icon, this.use, how, this.lit, this.note);
		}
	}

	/** One page of the wheel: your powers, or the suit enchantments on one part of you. */
	record Tab(String title, List<Slot> slots, SuitEnchants.@Nullable Part part) {
	}

	/** How far from the middle the pointer has to be before it points at anything (GUI pixels). */
	private static final int DEAD_ZONE = 16;
	/** A tap shorter than this (ticks) leaves the wheel open; held longer and let go pointing at nothing, it closes. */
	private static final int TAP = 8;
	private static final int SLOT = 22;
	private static final int AQUA = 0xFF7FE8FF;

	private List<Tab> tabs;
	private int tab;
	private List<Slot> slots;
	private int hovered = -1;
	private int ticks;
	/** Still holding the key that opened it (letting go uses what you point at). */
	private boolean held = true;

	private PowerWheel(final List<Tab> tabs) {
		super(Component.literal("Power wheel"));
		this.tabs = tabs;
		this.tab = 0;
		this.slots = tabs.get(0).slots();
	}

	/** Opens the wheel with what you can do right now (and pages for your suit's enchantments, if it has any). */
	public static void open(final Minecraft minecraft, final LocalPlayer player) {
		final List<Tab> tabs = tabsFor(player);
		if (tabs.isEmpty()) {
			NanoInput.label("Every power is switched off (press " + NanoInput.MENU_KEY.getTranslatedKeyMessage().getString() + ")");
			return;
		}
		minecraft.gui.setScreen(new PowerWheel(tabs));
		if (!NanoSettings.wheelUsed) {
			NanoSettings.wheelUsed = true;
			NanoSettings.save();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}

	@Override
	protected void init() {
		// opening a screen lets go of every key: the ones you're still holding down to move keep working, and a crouch or
		// sprint you toggled on stays on
		KeyMapping.restoreToggleStatesOnScreenClosed();
		for (KeyMapping key : moveKeys(this.minecraft)) {
			if (key == this.minecraft.options.keyShift && this.minecraft.options.toggleCrouch().get()
				|| key == this.minecraft.options.keySprint && this.minecraft.options.toggleSprint().get()) {
				continue;
			}
			final InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(key);
			if (bound.getType() == InputConstants.Type.KEYBOARD && bound.getValue() != InputConstants.UNKNOWN.getValue()) {
				key.setDown(InputConstants.isKeyDown(bound.getValue()));
			}
		}
	}

	private static KeyMapping[] moveKeys(final Minecraft minecraft) {
		return new KeyMapping[] {minecraft.options.keyUp, minecraft.options.keyDown, minecraft.options.keyLeft, minecraft.options.keyRight,
			minecraft.options.keyJump, minecraft.options.keyShift, minecraft.options.keySprint};
	}

	@Override
	public void tick() {
		this.ticks++;
		final LocalPlayer player = this.minecraft.player;
		if (player == null || !player.isAlive()) {
			this.onClose();
			return;
		}
		// what you can do changes as you go (you land, you're charged up, the decoy comes back, an enchantment goes on)
		final String showing = this.tabs.get(this.tab).title();
		this.tabs = tabsFor(player);
		if (this.tabs.isEmpty()) {
			this.onClose();
			return;
		}
		this.tab = 0;
		for (int i = 0; i < this.tabs.size(); i++) {
			if (this.tabs.get(i).title().equals(showing)) {
				this.tab = i;
			}
		}
		this.slots = this.tabs.get(this.tab).slots();
		if (this.held) {
			final InputConstants.Key bound = KeyMappingHelper.getBoundKeyOf(NanoInput.WHEEL_KEY);
			if (bound.getType() == InputConstants.Type.KEYBOARD && !InputConstants.isKeyDown(bound.getValue())) {
				this.letGo();
			}
		}
	}

	/** You let go of the wheel's key: use what you point at. A quick tap pointing at nothing leaves the wheel open. */
	private void letGo() {
		this.held = false;
		if (this.hovered >= 0 && this.hovered < this.slots.size()) {
			this.choose(this.hovered);
		} else if (this.ticks > TAP) {
			this.onClose();
		}
	}

	private void choose(final int index) {
		this.onClose();
		if (index < 0 || index >= this.slots.size()) {
			return;
		}
		final Slot slot = this.slots.get(index);
		if (slot.whyNot() != null) {
			NanoInput.label(slot.whyNot());
			return;
		}
		slot.use().run();
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (NanoInput.WHEEL_KEY.matches(event)) {
			if (!this.held) {
				this.choose(this.hovered); // opened with a tap: the key again uses what you point at (or just closes)
			}
			return true;
		}
		// the pages: Tab (Shift+Tab back), or the arrow keys
		if (event.key() == InputConstants.KEY_TAB || event.isRight() || event.isLeft()) {
			this.turn(event.isLeft() || event.key() == InputConstants.KEY_TAB && event.hasShiftDown() ? -1 : 1);
			return true;
		}
		for (KeyMapping key : moveKeys(this.minecraft)) {
			if (key.matches(event)) {
				key.setDown(true);
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(final KeyEvent event) {
		if (this.held && NanoInput.WHEEL_KEY.matches(event)) {
			this.letGo();
			return true;
		}
		return super.keyReleased(event);
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (this.held && NanoInput.WHEEL_KEY.matchesMouse(event)) {
			return true;
		}
		final int page = this.tabAt(event.x(), event.y());
		if (page >= 0) {
			this.showTab(page);
			return true;
		}
		final int index = this.pointedAt(event.x(), event.y());
		if (index >= 0 && index < this.slots.size() && this.slots.get(index).lit() != null) {
			this.slots.get(index).use().run(); // an enchantment: switch it and stay open, to switch another
			return true;
		}
		this.choose(index);
		return true;
	}

	@Override
	public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
		if (scrollY != 0.0) {
			this.turn(scrollY < 0.0 ? 1 : -1);
		}
		return true;
	}

	/** To the next page (or back a page), round and round. */
	private void turn(final int by) {
		if (this.tabs.size() > 1) {
			this.showTab(Math.floorMod(this.tab + by, this.tabs.size()));
		}
	}

	private void showTab(final int page) {
		if (page != this.tab && page >= 0 && page < this.tabs.size()) {
			this.tab = page;
			this.slots = this.tabs.get(page).slots();
			this.hovered = -1;
			if (this.minecraft != null && this.minecraft.player != null) {
				this.minecraft.player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 0.25F, 1.6F);
			}
		}
	}

	/** The pages' names along the top: where each one is (x, y, width), for drawing and clicking. */
	private int[][] tabBoxes() {
		final int[][] boxes = new int[this.tabs.size()][];
		if (this.tabs.size() < 2) {
			return boxes;
		}
		int total = 0;
		for (Tab one : this.tabs) {
			total += this.font.width(one.title()) + 10;
		}
		total += 3 * (this.tabs.size() - 1);
		int x = this.width / 2 - total / 2;
		final int y = Math.max(2, this.height / 2 - this.radius() - SLOT / 2 - 18);
		for (int i = 0; i < this.tabs.size(); i++) {
			final int wide = this.font.width(this.tabs.get(i).title()) + 10;
			boxes[i] = new int[] {x, y, wide};
			x += wide + 3;
		}
		return boxes;
	}

	private int tabAt(final double mouseX, final double mouseY) {
		final int[][] boxes = this.tabBoxes();
		for (int i = 0; i < boxes.length; i++) {
			if (boxes[i] != null && mouseX >= boxes[i][0] && mouseX < boxes[i][0] + boxes[i][2] && mouseY >= boxes[i][1] && mouseY < boxes[i][1] + 13) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		if (this.held && NanoInput.WHEEL_KEY.matchesMouse(event)) {
			this.letGo();
			return true;
		}
		return super.mouseReleased(event);
	}

	/** The names on the wheel right now, clockwise from the top (for tests). */
	public List<String> names() {
		return this.slots.stream().map(Slot::name).toList();
	}

	/** The pages' names (for tests). */
	public List<String> tabNames() {
		return this.tabs.stream().map(Tab::title).toList();
	}

	/** Shows the page with this name (for tests). */
	public boolean showTab(final String title) {
		for (int i = 0; i < this.tabs.size(); i++) {
			if (this.tabs.get(i).title().equals(title)) {
				this.showTab(i);
				return true;
			}
		}
		return false;
	}

	/** Picks the slot with this name the way a click does (for tests). */
	public boolean click(final String name) {
		for (int i = 0; i < this.slots.size(); i++) {
			if (this.slots.get(i).name().equals(name)) {
				if (this.slots.get(i).lit() != null) {
					this.slots.get(i).use().run();
				} else {
					this.choose(i);
				}
				return true;
			}
		}
		return false;
	}

	/** What the slot with this name says it does, and why it can't be picked if it can't (for tests). */
	public @Nullable String describe(final String name) {
		for (Slot slot : this.slots) {
			if (slot.name().equals(name)) {
				return slot.does() + (slot.note() != null ? " " + slot.note() : "") + (slot.whyNot() != null ? " [" + slot.whyNot() + "]" : "");
			}
		}
		return null;
	}

	/** Where the slot with this name sits on screen (GUI pixels), or null if it isn't on the wheel (for tests). */
	public int @Nullable [] slotCenter(final String name) {
		for (int i = 0; i < this.slots.size(); i++) {
			if (this.slots.get(i).name().equals(name)) {
				final double angle = -Math.PI / 2.0 + Math.PI * 2.0 * i / this.slots.size();
				return new int[] {this.width / 2 + (int) Math.round(Math.cos(angle) * this.radius()),
					this.height / 2 + (int) Math.round(Math.sin(angle) * this.radius())};
			}
		}
		return null;
	}

	/** The slot the pointer is toward (by its direction from the middle), or -1 if it's still in the middle. */
	private int pointedAt(final double mouseX, final double mouseY) {
		final double dx = mouseX - this.width / 2.0;
		final double dy = mouseY - this.height / 2.0;
		if (dx * dx + dy * dy < DEAD_ZONE * DEAD_ZONE || this.slots.isEmpty()) {
			return -1;
		}
		double angle = Math.atan2(dy, dx) + Math.PI / 2.0; // 0 straight up, going clockwise
		if (angle < 0.0) {
			angle += Math.PI * 2.0;
		}
		return (int) Math.round(angle / (Math.PI * 2.0) * this.slots.size()) % this.slots.size();
	}

	private int radius() {
		return Math.max(48, Math.min(80, this.height / 2 - 52));
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float a) {
		graphics.fill(0, 0, this.width, this.height, 0x28000000);
		this.minecraft.gui.hud.extractDeferredSubtitles();
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float a) {
		this.hovered = this.pointedAt(mouseX, mouseY);
		final int cx = this.width / 2;
		final int cy = this.height / 2;
		final int radius = this.radius();
		final int count = this.slots.size();
		final int[][] at = new int[count][];
		for (int i = 0; i < count; i++) {
			final double angle = -Math.PI / 2.0 + Math.PI * 2.0 * i / count;
			at[i] = new int[] {cx + (int) Math.round(Math.cos(angle) * radius), cy + (int) Math.round(Math.sin(angle) * radius)};
		}
		// the pages along the top (when there's more than one)
		final int[][] boxes = this.tabBoxes();
		for (int i = 0; i < boxes.length; i++) {
			if (boxes[i] == null) {
				continue;
			}
			final boolean showing = i == this.tab;
			graphics.fill(boxes[i][0], boxes[i][1], boxes[i][0] + boxes[i][2], boxes[i][1] + 13, showing ? 0xF0205870 : 0xC0182024);
			graphics.outline(boxes[i][0], boxes[i][1], boxes[i][2], 13, showing ? AQUA : 0xFF3A4A52);
			graphics.centeredText(this.font, this.tabs.get(i).title(), boxes[i][0] + boxes[i][2] / 2, boxes[i][1] + 3, showing ? AQUA : 0xFFA0A8B0);
		}
		// the boxes, then the pictures in them, then a veil over the ones that won't work right now (or are switched off)
		for (int i = 0; i < count; i++) {
			final Slot slot = this.slots.get(i);
			final boolean on = i == this.hovered;
			final boolean lit = Boolean.TRUE.equals(slot.lit());
			final int x = at[i][0] - SLOT / 2;
			final int y = at[i][1] - SLOT / 2;
			graphics.fill(x, y, x + SLOT, y + SLOT, on ? (slot.whyNot() == null ? 0xF0205870 : 0xF0503030) : lit ? 0xE8163848 : 0xE8182024);
			graphics.outline(x, y, SLOT, SLOT, on ? (slot.whyNot() == null ? AQUA : 0xFFD08080) : lit ? 0xFF3FA8BF : 0xFF3A4A52);
		}
		for (int i = 0; i < count; i++) {
			graphics.item(this.slots.get(i).icon(), at[i][0] - 8, at[i][1] - 8);
		}
		graphics.nextStratum();
		for (int i = 0; i < count; i++) {
			final Slot slot = this.slots.get(i);
			if (slot.whyNot() != null || Boolean.FALSE.equals(slot.lit())) {
				final int x = at[i][0] - SLOT / 2 + 1;
				final int y = at[i][1] - SLOT / 2 + 1;
				graphics.fill(x, y, x + SLOT - 2, y + SLOT - 2, slot.whyNot() != null ? 0xA0182024 : 0x90182024);
			}
			if (Boolean.TRUE.equals(slot.lit())) {
				// on: a little light in the corner
				final int x = at[i][0] + SLOT / 2 - 5;
				final int y = at[i][1] - SLOT / 2 + 2;
				graphics.fill(x, y, x + 3, y + 3, AQUA);
			}
		}
		// the name of the one you point at, by its box, and what it does (or why not) in the middle
		final String key = NanoInput.WHEEL_KEY.getTranslatedKeyMessage().getString();
		final List<FormattedCharSequence> lines = new ArrayList<>();
		final int wide = Math.min(radius * 2 - SLOT * 2 - 8, 140);
		final String title;
		final int titleColor;
		final Tab page = this.tabs.get(this.tab);
		// an enchantment page: the name (and on or off) in the middle, what it does in a panel beside the ring when there's
		// room for one (there's more to say than fits in the middle)
		final int panelLeft = cx + radius + SLOT / 2 + 10;
		final int panelWide = Math.min(170, this.width - panelLeft - 8);
		final boolean panel = page.part() != null && panelWide >= 90;
		final List<FormattedCharSequence> side = new ArrayList<>();
		if (this.hovered >= 0 && this.hovered < count) {
			final Slot slot = this.slots.get(this.hovered);
			title = slot.name();
			titleColor = slot.whyNot() == null && !Boolean.FALSE.equals(slot.lit()) ? AQUA : 0xFFD0D0D0;
			if (panel) {
				lines.addAll(this.font.split(Component.literal(Boolean.TRUE.equals(slot.lit()) ? "On" : "Off")
					.withColor(Boolean.TRUE.equals(slot.lit()) ? 0x7FE8FF : 0xA0A0A0), wide));
				side.addAll(this.font.split(Component.literal(slot.does()), panelWide));
				if (slot.note() != null) {
					side.add(FormattedCharSequence.EMPTY);
					side.addAll(this.font.split(Component.literal(slot.note()).withColor(Boolean.TRUE.equals(slot.lit()) ? 0x7FE8FF : 0xC8B0FF), panelWide));
				}
			} else {
				lines.addAll(this.font.split(Component.literal(slot.does()), wide));
				if (slot.note() != null) {
					lines.addAll(this.font.split(Component.literal(slot.note()).withColor(Boolean.TRUE.equals(slot.lit()) ? 0x7FE8FF : 0xC8B0FF), wide));
				}
			}
			if (slot.whyNot() != null) {
				lines.addAll(this.font.split(Component.literal(slot.whyNot()).withColor(0xFFB0B0), wide));
			}
			if (slot.shortcut() != null) {
				lines.addAll(this.font.split(Component.literal("Quick way: " + slot.shortcut()).withColor(0x9AA8B0), wide));
			}
		} else if (page.part() != null) {
			title = page.title();
			titleColor = 0xFFC8A0FF;
			final String how = this.held ? "Point at one and let go of " + key + " to switch it on or off" : "Click one to switch it on or off";
			if (panel) {
				lines.addAll(this.font.split(Component.literal("Suit enchantments"), wide));
				side.addAll(this.font.split(Component.literal(partWhere(page.part())), panelWide));
				side.add(FormattedCharSequence.EMPTY);
				side.addAll(this.font.split(Component.literal(how).withColor(0x9AA8B0), panelWide));
				side.addAll(this.font.split(Component.literal(NEXT_PAGE).withColor(0x9AA8B0), panelWide));
			} else {
				lines.addAll(this.font.split(Component.literal(partWhere(page.part())), wide));
				lines.addAll(this.font.split(Component.literal(how).withColor(0x9AA8B0), wide));
				lines.addAll(this.font.split(Component.literal(NEXT_PAGE).withColor(0x9AA8B0), wide));
			}
		} else {
			title = "Power wheel";
			titleColor = AQUA;
			lines.addAll(this.font.split(Component.literal(this.held ? "Point at one and let go of " + key + " to use it"
				: "Click one, or press " + key + " again to close"), wide));
			if (this.tabs.size() > 1) {
				lines.addAll(this.font.split(Component.literal("Scroll for your suit's enchantments").withColor(0xC8A0FF), wide));
			}
		}
		final int lineHeight = this.font.lineHeight + 1;
		int y = cy - (lineHeight * (lines.size() + 1)) / 2;
		int textWide = this.font.width(title);
		for (FormattedCharSequence line : lines) {
			textWide = Math.max(textWide, this.font.width(line));
		}
		graphics.fill(cx - textWide / 2 - 4, y - 3, cx + textWide / 2 + 4, y + lineHeight * (lines.size() + 1) + 1, 0x90000000);
		graphics.centeredText(this.font, title, cx, y, titleColor);
		y += lineHeight;
		for (FormattedCharSequence line : lines) {
			graphics.centeredText(this.font, line, cx, y, 0xFFFFFFFF);
			y += lineHeight;
		}
		if (!side.isEmpty()) {
			int sideWide = 0;
			for (FormattedCharSequence line : side) {
				sideWide = Math.max(sideWide, this.font.width(line));
			}
			int sy = cy - lineHeight * side.size() / 2;
			graphics.fill(panelLeft - 5, sy - 5, panelLeft + sideWide + 5, sy + lineHeight * side.size() + 3, 0xE8101418);
			graphics.outline(panelLeft - 5, sy - 5, sideWide + 10, lineHeight * side.size() + 8, 0xFF3A4A52);
			for (FormattedCharSequence line : side) {
				graphics.text(this.font, line, panelLeft, sy, 0xFFFFFFFF);
				sy += lineHeight;
			}
		}
	}

	private static final String NEXT_PAGE = "Scroll (or press Tab) for the next page.";

	/** Where a page's enchantments work, in a line. */
	private static String partWhere(final SuitEnchants.Part part) {
		return switch (part) {
			case ARMOR -> "On the suit's armor pieces, while the suit is on.";
			case HANDS -> "On your empty hand: its tools when you dig, its blade when you hit.";
			case LANDING -> "On the superhero landing (hold crouch as you land a big fall).";
			case BLAST -> "On the kinetic blast (and the charge it builds up).";
		};
	}

	/** The wheel's pages: your powers, then the suit's enchantments, a page for each part of you that has some. */
	static List<Tab> tabsFor(final LocalPlayer player) {
		final List<Tab> tabs = new ArrayList<>();
		final List<Slot> powers = slotsFor(player);
		if (!powers.isEmpty()) {
			tabs.add(new Tab("Powers", powers, null));
		}
		if (NanoAttachments.get(player).absorbed()) {
			for (SuitEnchants.Part part : SuitEnchants.Part.values()) {
				final List<Slot> enchantments = enchantSlots(player, part);
				if (!enchantments.isEmpty()) {
					tabs.add(new Tab(part.title(), enchantments, part));
				}
			}
		}
		return tabs;
	}

	/** The suit's enchantments that work on this part of you, in the game's order (ones that clash sit side by side). */
	static List<Slot> enchantSlots(final LocalPlayer player, final SuitEnchants.Part part) {
		final ItemEnchantments all = SuitEnchants.of(player);
		final List<Holder<Enchantment>> mine = new ArrayList<>();
		for (Holder<Enchantment> enchantment : all.keySet()) {
			if (SuitEnchants.part(enchantment) == part) {
				mine.add(enchantment);
			}
		}
		mine.sort(java.util.Comparator.comparingInt(SuitEnchants::order).thenComparing(one -> one.value().description().getString()));
		final List<Slot> slots = new ArrayList<>();
		for (Holder<Enchantment> enchantment : mine) {
			final boolean on = SuitEnchants.isOn(player, enchantment);
			final String name = Enchantment.getFullname(enchantment, all.getLevel(enchantment)).getString();
			String note;
			if (on) {
				note = "On: pick it to switch it off.";
			} else {
				final List<String> clashing = new ArrayList<>();
				for (Holder<Enchantment> other : mine) {
					if (SuitEnchants.clash(other, enchantment) && SuitEnchants.isOn(player, other)) {
						clashing.add(other.value().description().getString());
					}
				}
				note = clashing.isEmpty() ? "Off: pick it to switch it on."
					: "Off: pick it to switch it on, and " + String.join(" and ", clashing) + " goes off (they can't both be on).";
			}
			if (part == SuitEnchants.Part.ARMOR && !NanoAttachments.get(player).suited()) {
				note += " It works while the suit is on.";
			}
			slots.add(new Slot(name, SuitEnchants.does(enchantment), null, enchantIcon(enchantment, on),
				() -> NanoInput.send(new NanoPayloads.SuitEnchant(enchantment, !on)), null, on, note));
		}
		return slots;
	}

	/** A picture for each enchantment, glinting while it's on (an enchanted book for ones the wheel doesn't know). */
	private static ItemStack enchantIcon(final Holder<Enchantment> enchantment, final boolean on) {
		final Item item = enchantment.unwrapKey().map(ICONS::get).orElse(Items.ENCHANTED_BOOK);
		final ItemStack icon = new ItemStack(item);
		icon.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, on);
		return icon;
	}

	private static final java.util.Map<net.minecraft.resources.ResourceKey<Enchantment>, Item> ICONS = java.util.Map.<net.minecraft.resources.ResourceKey<Enchantment>, Item>ofEntries(
		java.util.Map.entry(Enchantments.PROTECTION, Items.IRON_CHESTPLATE),
		java.util.Map.entry(Enchantments.FIRE_PROTECTION, Items.BLAZE_POWDER),
		java.util.Map.entry(Enchantments.BLAST_PROTECTION, Items.TNT),
		java.util.Map.entry(Enchantments.PROJECTILE_PROTECTION, Items.ARROW),
		java.util.Map.entry(Enchantments.THORNS, Items.CACTUS),
		java.util.Map.entry(Enchantments.RESPIRATION, Items.TURTLE_HELMET),
		java.util.Map.entry(Enchantments.AQUA_AFFINITY, Items.PRISMARINE_SHARD),
		java.util.Map.entry(Enchantments.SWIFT_SNEAK, Items.ECHO_SHARD),
		java.util.Map.entry(Enchantments.FEATHER_FALLING, Items.FEATHER),
		java.util.Map.entry(Enchantments.DEPTH_STRIDER, Items.NAUTILUS_SHELL),
		java.util.Map.entry(Enchantments.FROST_WALKER, Items.ICE),
		java.util.Map.entry(Enchantments.SOUL_SPEED, Items.SOUL_SAND),
		java.util.Map.entry(Enchantments.EFFICIENCY, Items.GOLDEN_PICKAXE),
		java.util.Map.entry(Enchantments.FORTUNE, Items.DIAMOND),
		java.util.Map.entry(Enchantments.SILK_TOUCH, Items.GLASS),
		java.util.Map.entry(Enchantments.SHARPNESS, Items.IRON_SWORD),
		java.util.Map.entry(Enchantments.SMITE, Items.BONE),
		java.util.Map.entry(Enchantments.BANE_OF_ARTHROPODS, Items.SPIDER_EYE),
		java.util.Map.entry(Enchantments.IMPALING, Items.TROPICAL_FISH),
		java.util.Map.entry(Enchantments.FIRE_ASPECT, Items.BLAZE_ROD),
		java.util.Map.entry(Enchantments.KNOCKBACK, Items.PISTON),
		java.util.Map.entry(Enchantments.LOOTING, Items.EMERALD),
		java.util.Map.entry(Enchantments.SWEEPING_EDGE, Items.GOLDEN_SWORD),
		java.util.Map.entry(Enchantments.UNBREAKING, Items.ANVIL),
		java.util.Map.entry(Enchantments.MENDING, Items.EXPERIENCE_BOTTLE),
		java.util.Map.entry(Enchantments.DENSITY, Items.HEAVY_CORE),
		java.util.Map.entry(Enchantments.BREACH, Items.CHAINMAIL_CHESTPLATE),
		java.util.Map.entry(Enchantments.WIND_BURST, Items.BREEZE_ROD),
		java.util.Map.entry(Enchantments.POWER, Items.BOW),
		java.util.Map.entry(Enchantments.PUNCH, Items.SLIME_BALL),
		java.util.Map.entry(Enchantments.FLAME, Items.FIRE_CHARGE),
		java.util.Map.entry(Enchantments.CHANNELING, Items.TRIDENT),
		java.util.Map.entry(Enchantments.QUICK_CHARGE, Items.CROSSBOW),
		java.util.Map.entry(Enchantments.MULTISHOT, Items.FIREWORK_STAR),
		java.util.Map.entry(Enchantments.PIERCING, Items.SPECTRAL_ARROW)
	);

	/** What's on the wheel in the form you're in: getting back to your own body first, then forms, then powers. */
	static List<Slot> slotsFor(final LocalPlayer player) {
		final NanoState state = NanoAttachments.get(player);
		final NanoForm form = state.form();
		final List<Slot> slots = new ArrayList<>();
		final boolean grounded = player.onGround();
		final boolean wet = player.isInWater();
		final boolean riding = player.isPassenger();
		final String busy = riding ? "Not while riding something" : wet ? "Not in water" : null;
		final String crouch = key(Minecraft.getInstance().options.keyShift);
		final String jump = key(Minecraft.getInstance().options.keyJump);

		// back to your own body
		switch (form) {
			case BALL -> slots.add(new Slot("Stand up", "Back on your feet.", null, icon(Items.SLIME_BALL), () -> act(NanoPayloads.Action.UNBALL))
				.quick("tap " + crouch));
			case SWARM -> slots.add(new Slot("Pull together", "Back into your body.", null, icon(Items.AMETHYST_SHARD),
				() -> act(NanoPayloads.Action.UNSWARM)).quick(crouch + " + " + jump));
			case THRUST -> slots.add(new Slot("Thrusters off", "Cut the jets (the glider or a soft landing catches you).", null,
				icon(Items.FIREWORK_ROCKET), () -> act(NanoPayloads.Action.UNTHRUST)).quick(jump + " twice"));
			case CLIMB -> slots.add(new Slot("Let go", "Let go of the wall.", null, icon(Items.LADDER), () -> act(NanoPayloads.Action.UNCLIMB))
				.quick(crouch));
			case MOB -> slots.add(new Slot("Change back", "Back into your own body.", null, icon(Items.PLAYER_HEAD),
				() -> act(NanoPayloads.Action.UNMOB)).quick("double-tap " + crouch + " looking away"));
			case BLOCK -> slots.add(new Slot("Change back", "Back into your own body.", null, icon(Items.PLAYER_HEAD),
				() -> act(NanoPayloads.Action.UNDISGUISE)).quick("double-tap " + crouch));
			case WALL -> slots.add(new Slot("Pull the wall in", "Back into your body.", null, icon(Items.SHIELD),
				() -> act(NanoPayloads.Action.UNWALL)).quick("let go of " + key(NanoInput.WALL_KEY)));
			case GRAPPLE -> slots.add(new Slot("Let go", "Let go of the grapple arm's hold.", null, icon(Items.LEAD),
				() -> act(NanoPayloads.Action.UNGRAPPLE)).quick(jump + " or " + crouch));
			default -> {
			}
		}

		// forms
		if (form == NanoForm.HUMAN) {
			if (state.feature(NanoFeatures.BALL)) {
				slots.add(new Slot("Ball", "Roll up into a ball: fast, bouncy, and no fall damage.", busy, icon(Items.SLIME_BALL),
					() -> act(NanoPayloads.Action.BALL_KEY)).quick(quick(Gestures.BALL, "sprint, then " + crouch, NanoInput.BALL_KEY)));
			}
			if (state.feature(NanoFeatures.SWARM)) {
				slots.add(priced(player, new Slot("Scout swarm", "Come apart into a cloud of cubes and fly through tiny gaps.", riding ? busy : null,
					icon(Items.AMETHYST_SHARD), () -> act(NanoPayloads.Action.SWARM)).quick(quick(Gestures.SWARM, crouch + " + " + jump, NanoInput.SWARM_KEY)),
					nanotechbody.form.EnergyRules.SWARM_START, nanotechbody.form.EnergyRules.SWARM * 20.0F));
			}
		}
		if ((form == NanoForm.HUMAN || form == NanoForm.GLIDER) && state.feature(NanoFeatures.THRUST)) {
			slots.add(priced(player, new Slot("Thrusters", "Fly where you look (from the ground you hop up first).",
				busy != null ? busy : FormRules.hasRealGlider(player) ? "Not while wearing an elytra" : null,
				icon(Items.FIREWORK_ROCKET), () -> NanoInput.thrustKey(player, NanoAttachments.get(player)))
				.quick(quick(Gestures.THRUST, jump + " twice in the air, holding the second", NanoInput.THRUST_KEY)),
				"Costs " + PowerGuide.energy(nanotechbody.form.EnergyRules.THRUST_START, nanotechbody.form.EnergyRules.THRUST * 20.0F) + " ("
					+ amount(nanotechbody.form.EnergyRules.THRUST_BOOST * 20.0F) + " on the boosters).", nanotechbody.form.EnergyRules.THRUST_START));
		}
		if (form == NanoForm.HUMAN) {
			if (state.feature(NanoFeatures.GLIDER)) {
				slots.add(new Slot("Glider", "Spread out into wings and glide where you look.",
					busy != null ? busy : grounded ? "Jump first: it opens in the air" : null, icon(Items.FEATHER), () -> act(NanoPayloads.Action.GLIDE))
					.quick(quick(Gestures.GLIDE, jump + " while falling", NanoInput.GLIDE_KEY)));
			}
			if (state.feature(NanoFeatures.CLIMB)) {
				slots.add(new Slot("Wall climber", "Grab the wall in front of you and climb it.",
					riding ? busy : wallAhead(player) ? null : "Face a tall wall, right up close", icon(Items.LADDER), () -> act(NanoPayloads.Action.CLIMB))
					.quick(quick(Gestures.CLIMB, "run and " + jump + " at a wall", NanoInput.CLIMB_KEY)));
			}
			if (state.feature(NanoFeatures.BRIDGE)) {
				final float perBlock = nanotechbody.form.EnergyRules.BRIDGE_PER_BLOCK;
				slots.add(priced(player, new Slot("Bridge", "Stretch out a bridge the way you look, up to " + nanotechbody.server.NanoServer.BRIDGE_SPAN
					+ " blocks: across a gap or water, or up or down to the spot you look at.",
					riding ? busy : grounded ? null : "Stand on something first", icon(Items.SCAFFOLDING), () -> act(NanoPayloads.Action.BRIDGE))
					.quick(quick(Gestures.BRIDGE, crouch + " at an edge and keep pushing forward", NanoInput.BRIDGE_KEY)),
					perBlock >= 1.0F ? "Costs " + amount(perBlock) + " energy a block." : "Costs 1 energy for every " + amount(1.0F / perBlock) + " blocks.",
					perBlock));
			}
		}
		if (form == NanoForm.HUMAN || form == NanoForm.SQUEEZE || form == NanoForm.MOB) {
			final Slot copy = copySlot(player, state);
			if (copy != null) {
				final Slot quickCopy = copy.quick(quick(Gestures.TAPS, "double-tap " + crouch, NanoInput.COPY_KEY));
				// a mob copy costs energy (a skin copy and a block disguise are free)
				slots.add(NanoInput.copyTarget(player) instanceof Avatar || NanoInput.copyTarget(player) == null ? quickCopy
					: priced(player, quickCopy, nanotechbody.form.EnergyRules.MOB_START, nanotechbody.form.EnergyRules.MOB * 20.0F));
			}
		}
		if (form == NanoForm.HUMAN && state.feature(NanoFeatures.WALL)) {
			slots.add(priced(player, new Slot("Shield wall", "Spread out into a wall in front of you. Pick it again (or press "
				+ NanoInput.WALL_KEY.getTranslatedKeyMessage().getString() + ") to pull it in.",
				busy != null ? busy : player.isFallFlying() || !grounded ? "Stand on the ground" : null, icon(Items.SHIELD), () -> act(NanoPayloads.Action.WALL))
				.quick("hold " + key(NanoInput.WALL_KEY)), nanotechbody.form.EnergyRules.WALL_START, nanotechbody.form.EnergyRules.WALL * 20.0F));
		}
		if ((form == NanoForm.HUMAN || form == NanoForm.GLIDER || form == NanoForm.THRUST || form == NanoForm.CLIMB || form == NanoForm.GRAPPLE)
			&& state.feature(NanoFeatures.GRAPPLE)) {
			final BlockHitResult aim = NanoInput.grappleAim(player);
			slots.add(priced(player, new Slot("Grapple arm", "Shoot an arm at the block you're looking at and reel yourself in.",
				busy != null ? busy : aim == null ? "Look at a block up to 32 blocks away" : null, icon(Items.LEAD), () -> {
					final BlockHitResult target = NanoInput.grappleAim(player);
					if (target != null) {
						NanoInput.send(new NanoPayloads.Grapple(target.getLocation()));
					}
				}).quick("right-click far away with an empty hand"), nanotechbody.form.EnergyRules.GRAPPLE, 0.0F));
		}

		// powers on top of the form
		final boolean decoyOut = DecoyRules.out(player);
		if (decoyOut || state.feature(NanoFeatures.DECOY) && DecoyRules.sendsFrom(form)) {
			final Slot decoy = new Slot(decoyOut ? "Call the decoy back" : "Decoy", decoyOut ? "Your decoy comes back to you." :
				"Send out a copy of you that runs off and draws mobs away. You go see-through.", null, icon(Items.ARMOR_STAND),
				() -> act(NanoPayloads.Action.DECOY)).quick(press(NanoInput.DECOY_KEY));
			slots.add(decoyOut ? decoy : priced(player, decoy, nanotechbody.form.EnergyRules.DECOY, 0.0F));
		}
		final int size = SizeRules.size(player);
		if (size != SizeRules.NORMAL) {
			slots.add(new Slot("Your own size", "Back to your own size.", null, icon(Items.IRON_INGOT), () -> act(NanoPayloads.Action.SIZE))
				.quick(press(NanoInput.SIZE_KEY)));
		} else if (state.feature(NanoFeatures.SIZE) && SizeRules.keepsSize(form)) {
			final String noRoom = form == NanoForm.CLIMB ? "No room on a wall: grow first, then climb" : null;
			slots.add(priced(player, new Slot("Giant", "Grow two and a half times as big: longer reach, harder hits.", noRoom, icon(Items.IRON_BLOCK),
				() -> act(NanoPayloads.Action.SIZE_GIANT)).quick(press(NanoInput.SIZE_KEY)), nanotechbody.form.EnergyRules.GIANT_START, nanotechbody.form.EnergyRules.GIANT * 20.0F));
			slots.add(priced(player, new Slot("Tiny", "Shrink small enough to walk through a hole a block high.", noRoom, icon(Items.IRON_NUGGET),
				() -> act(NanoPayloads.Action.SIZE_TINY)).quick(NanoInput.SIZE_KEY.isUnbound() ? null : crouch + " + " + key(NanoInput.SIZE_KEY)),
				nanotechbody.form.EnergyRules.TINY_START, 0.0F));
		}
		if (state.feature(NanoFeatures.KINETIC) && KineticRules.releasesFrom(form)) {
			final boolean charged = NanoAttachments.charge(player) >= KineticRules.MIN_RELEASE;
			slots.add(new Slot("Kinetic blast", "Let out the hits you've soaked up in a blast in front of you.",
				charged ? null : "Take some hits first to charge up", icon(Items.WIND_CHARGE), () -> act(NanoPayloads.Action.KINETIC_KEY))
				.quick(quick(Gestures.BLAST, crouch + " + punch", NanoInput.BLAST_KEY)));
		}
		if (state.feature(NanoFeatures.SCAN)) {
			slots.add(priced(player, new Slot("Scan pulse", "Light up ores and creatures nearby, through walls.", ScanPulse.ready() ? null : "Still recharging",
				icon(Items.SPYGLASS), () -> {
					if (ScanPulse.ready()) {
						ScanPulse.start(Minecraft.getInstance());
					}
				}).quick(press(NanoInput.SCAN_KEY)), nanotechbody.form.EnergyRules.SCAN, 0.0F));
		}
		if (state.suited() || state.feature(NanoFeatures.SUIT)) {
			slots.add(new Slot(state.suited() ? "Suit off" : "Suit up", state.suited() ? "Take the nanite armor off."
				: "Nanite armor, a helmet display, night vision and more.", null, icon(Items.IRON_CHESTPLATE), () -> act(NanoPayloads.Action.SUIT))
				.quick(press(NanoInput.SUIT_KEY)));
		}
		if (state.mimic().isPresent()) {
			slots.add(new Slot("Your own skin", "Stop copying their skin.", null, icon(Items.NAME_TAG), () -> act(NanoPayloads.Action.UNMIMIC)));
		}
		return slots;
	}

	/**
	 * Where powers cost energy: what a power costs, added after what it does, and "Not enough energy" as the reason it
	 * can't be picked when there isn't enough to start it (a reason it already had wins).
	 */
	private static Slot priced(final LocalPlayer player, final Slot slot, final float start, final float perSecond) {
		if (!nanotechbody.form.EnergyRules.fair(player)) {
			return slot;
		}
		final String cost = perSecond <= 0.0F ? "Costs " + amount(start) + " energy."
			: "Costs " + amount(start) + " energy, then " + (perSecond >= 1.0F ? amount(perSecond) + " a second." : "1 every " + amount(1.0F / perSecond) + " seconds.");
		return priced(player, slot, cost, start);
	}

	private static Slot priced(final LocalPlayer player, final Slot slot, final String cost, final float start) {
		if (!nanotechbody.form.EnergyRules.fair(player)) {
			return slot;
		}
		final String why = slot.whyNot() != null ? slot.whyNot() : nanotechbody.form.EnergyRules.affords(player, start) ? null
			: "Not enough energy (needs " + amount(start) + ", you have " + (int) nanotechbody.form.NanoAttachments.energy(player) + ")";
		return new Slot(slot.name(), slot.does() + " " + cost, why, slot.icon(), slot.use(), slot.shortcut());
	}

	private static String amount(final float value) {
		return value == Math.rint(value) ? Integer.toString((int) value) : String.format(java.util.Locale.ROOT, "%.1f", value);
	}

	/** Copy or disguise as what you're looking at (null if that power is off for whatever it is, or there's nothing to copy as a mob copy). */
	private static @Nullable Slot copySlot(final LocalPlayer player, final NanoState state) {
		final Entity target = NanoInput.copyTarget(player);
		final Runnable use = () -> NanoInput.doubleTap(player, NanoAttachments.get(player));
		if (target instanceof Avatar) {
			return state.feature(NanoFeatures.MIMIC) && state.form() == NanoForm.HUMAN
				? new Slot("Copy " + target.getName().getString(), "Take on their skin.", null, icon(Items.PLAYER_HEAD), use) : null;
		}
		if (target != null) {
			if (!state.feature(NanoFeatures.MOB_COPY) || state.form() == NanoForm.SQUEEZE) {
				return null;
			}
			final ItemStack egg = SpawnEggItem.byId(target.getType()).map(holder -> new ItemStack(holder.value())).orElse(icon(Items.ARMOR_STAND));
			return new Slot("Copy the " + target.getName().getString().toLowerCase(java.util.Locale.ROOT), "Become a nanite copy of it.", null, egg, use);
		}
		if (state.form() == NanoForm.MOB || !state.feature(NanoFeatures.BLOCK)) {
			return null;
		}
		final HitResult hit = player.pick(NanoServer.DISGUISE_RANGE, 1.0F, false);
		if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult blockHit) {
			final BlockState block = player.level().getBlockState(blockHit.getBlockPos());
			final Item item = block.getBlock().asItem();
			return new Slot("Disguise as " + block.getBlock().getName().getString().toLowerCase(java.util.Locale.ROOT),
				"Turn into that block. Tap crouch to lock onto the grid.", null, item == Items.AIR ? icon(Items.GRASS_BLOCK) : new ItemStack(item), use);
		}
		return new Slot("Copy", "Look at a mob, a player or a block to copy it.", "Look at a mob, a player or a block", icon(Items.PLAYER_HEAD), use);
	}

	/** Is there a wall in front of you, tall enough and faced squarely enough for the wall climber to take hold? */
	private static boolean wallAhead(final LocalPlayer player) {
		if (!ClimbRules.canHold(player)) {
			return false;
		}
		final ClimbRules.Wall wall = ClimbRules.wall(player);
		return wall != null && ClimbRules.facing(player, wall) > NanoServer.CLIMB_FACING && ClimbRules.tallWall(player, wall);
	}

	private static String key(final KeyMapping mapping) {
		return mapping.getTranslatedKeyMessage().getString();
	}

	/** The quick way for a power with a gesture: the gesture if it's switched on, else its own key if set (null: neither). */
	private static @Nullable String quick(final int gesture, final String gestureText, final KeyMapping own) {
		return NanoSettings.gesture(gesture) ? gestureText : press(own);
	}

	/** "press H", or null if the key isn't set. */
	private static @Nullable String press(final KeyMapping own) {
		return own.isUnbound() ? null : "press " + key(own);
	}

	private static ItemStack icon(final Item item) {
		return new ItemStack(item);
	}

	private static void act(final int action) {
		NanoInput.send(new NanoPayloads.Action(action));
	}
}
