package nanotechbody.client;

import nanotechbody.Txt;
import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import nanotechbody.client.look.ScanPulse;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.DecoyRules;
import nanotechbody.form.FormRules;
import nanotechbody.form.FormSwitch;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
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
		@Nullable Boolean lit, @Nullable String note, boolean lent, @Nullable String tag, @Nullable String id) {
		Slot(final String name, final String does, final @Nullable String whyNot, final ItemStack icon, final Runnable use,
			final @Nullable String shortcut, final @Nullable Boolean lit, final @Nullable String note, final boolean lent, final @Nullable String tag) {
			this(name, does, whyNot, icon, use, shortcut, lit, note, lent, tag, null);
		}

		Slot(final String name, final String does, final @Nullable String whyNot, final ItemStack icon, final Runnable use,
			final @Nullable String shortcut, final @Nullable Boolean lit, final @Nullable String note, final boolean lent) {
			this(name, does, whyNot, icon, use, shortcut, lit, note, lent, null);
		}

		/**
		 * The same, marked as this power (1.9.0): what a quick tap of the wheel's key repeats, whatever the slot is called right
		 * now ("Copy the cow" and "Disguise as stone" are both the copy).
		 */
		Slot id(final String value) {
			return new Slot(this.name, this.does, this.whyNot, this.icon, this.use, this.shortcut, this.lit, this.note, this.lent, this.tag, value);
		}

		Slot(final String name, final String does, final @Nullable String whyNot, final ItemStack icon, final Runnable use,
			final @Nullable String shortcut, final @Nullable Boolean lit, final @Nullable String note) {
			this(name, does, whyNot, icon, use, shortcut, lit, note, false);
		}

		Slot(final String name, final String does, final @Nullable String whyNot, final ItemStack icon, final Runnable use) {
			this(name, does, whyNot, icon, use, null, null, null);
		}

		Slot(final String name, final String does, final @Nullable String whyNot, final ItemStack icon, final Runnable use, final @Nullable String shortcut) {
			this(name, does, whyNot, icon, use, shortcut, null, null);
		}

		/** The same, with how to do it without the wheel (shown under what it does, so the wheel teaches the quick way). */
		Slot quick(final @Nullable String how) {
			return new Slot(this.name, this.does, this.whyNot, this.icon, this.use, how, this.lit, this.note, this.lent, this.tag, this.id);
		}

		/** The same, but not usable right now, for this reason. */
		Slot blocked(final String why) {
			return new Slot(this.name, this.does, why, this.icon, this.use, this.shortcut, this.lit, this.note, false, this.tag, this.id);
		}

		/** The same, with a short label under its box (1.9.0: the switches on the Inside you page, which are easy to miss). */
		Slot tagged(final String label) {
			return new Slot(this.name, this.does, this.whyNot, this.icon, this.use, this.shortcut, this.lit, this.note, this.lent, label, this.id);
		}
	}

	/** One page of the wheel: your powers, what's inside you, or the suit enchantments on one part of you. */
	record Tab(String title, List<Slot> slots, SuitEnchants.@Nullable Part part, boolean inside) {
		Tab(final String title, final List<Slot> slots, final SuitEnchants.@Nullable Part part) {
			this(title, slots, part, false);
		}
	}

	/** How far past a slot's box the pointer still counts as on it (GUI pixels). */
	private static final int HOVER_MARGIN = 3;
	/** A tap shorter than this (ticks) leaves the wheel open; held longer and let go pointing at nothing, it closes. */
	private static final int TAP = 8;
	/** A tap this short (a quarter of a second) pointing at nothing repeats the last power picked (1.9.0). */
	private static final int REPEAT_TAP = 5;
	private static final int SLOT = 22;
	private static final int AQUA = 0xFF7FE8FF;
	/** The light on something lent by a thing inside you (not the suit's own to switch). */
	private static final int LENT = 0xFFC8B0FF;

	private List<Tab> tabs;
	private int tab;
	private List<Slot> slots;
	private int hovered = -1;
	private int ticks;
	/** Still holding the key that opened it (letting go uses what you point at). */
	private boolean held = true;

	private PowerWheel(final List<Tab> tabs) {
		super(Txt.t("wheel.title", "Power wheel"));
		this.tabs = tabs;
		this.tab = 0;
		this.slots = tabs.get(0).slots();
	}

	/** Opens the wheel with what you can do right now (and pages for your suit's enchantments, if it has any). */
	public static void open(final Minecraft minecraft, final LocalPlayer player) {
		nanotechbody.client.look.FirstSteps.done(nanotechbody.client.look.FirstSteps.WHEEL);
		final List<Tab> tabs = tabsFor(player);
		if (tabs.isEmpty()) {
			NanoInput.label(Txt.s("wheel.all_off", "Every power is switched off (press %s)", NanoInput.MENU_KEY.getTranslatedKeyMessage().getString()));
			return;
		}
		minecraft.gui.setScreen(new PowerWheel(tabs));
		if (!NanoSettings.wheelUsed) {
			NanoSettings.wheelUsed = true;
			NanoSettings.save();
		}
	}

	/** Opens the wheel on the Inside you page (crouch + the suit key with empty hands). */
	public static void openInside(final Minecraft minecraft, final LocalPlayer player) {
		final List<Tab> tabs = tabsFor(player);
		for (int i = 0; i < tabs.size(); i++) {
			if (tabs.get(i).inside()) {
				final PowerWheel wheel = new PowerWheel(tabs);
				wheel.tab = i;
				wheel.slots = tabs.get(i).slots();
				wheel.held = false; // (opened by a key press, not held open)
				minecraft.gui.setScreen(wheel);
				return;
			}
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

	/**
	 * You let go of the wheel's key: use what you point at. A quick tap pointing at nothing repeats the last power you
	 * picked (1.9.0, unless that's switched off), or, with nothing to repeat, leaves the wheel open.
	 */
	private void letGo() {
		this.held = false;
		if (this.hovered >= 0 && this.hovered < this.slots.size()) {
			this.choose(this.hovered);
		} else if (this.ticks <= REPEAT_TAP && this.minecraft != null && this.minecraft.player != null && NanoSettings.tapRepeats
			&& !NanoSettings.lastPower.isEmpty()) {
			this.onClose();
			repeatLast(this.minecraft, this.minecraft.player);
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
		if (slot.id() != null) {
			// what a quick tap of the wheel's key repeats from now on
			remember(slot);
		}
		slot.use().run();
	}

	/** The last power picked on the wheel, its icon for the energy bar's side (null until one's been picked this time). */
	public static @Nullable ItemStack lastIcon;

	private static void remember(final Slot slot) {
		lastIcon = slot.icon().copy();
		if (!slot.id().equals(NanoSettings.lastPower)) {
			NanoSettings.lastPower = slot.id();
			NanoSettings.save();
		}
	}

	/**
	 * A quick tap of the wheel's key (1.9.0): the last power picked on it again, if it can be used right now (else why not).
	 * False if there's nothing to repeat yet (the wheel then opens as before).
	 */
	public static boolean repeatLast(final Minecraft minecraft, final LocalPlayer player) {
		if (!NanoSettings.tapRepeats || NanoSettings.lastPower.isEmpty()) {
			return false;
		}
		final NanoState state = NanoAttachments.get(player);
		for (Slot slot : slotsFor(player, state)) {
			if (NanoSettings.lastPower.equals(slot.id())) {
				lastIcon = slot.icon().copy();
				if (slot.whyNot() != null) {
					NanoInput.label(slot.whyNot());
				} else {
					slot.use().run();
				}
				return true;
			}
		}
		NanoInput.label(Txt.s("wheel.repeat_not_now", "Can't do that here (hold %s for the power wheel)", NanoInput.WHEEL_KEY.getTranslatedKeyMessage().getString()));
		return true;
	}

	/** The icon for the last power picked, for the energy bar's side (looked up once if it was picked in an earlier game). */
	public static @Nullable ItemStack lastIcon(final LocalPlayer player) {
		if (!NanoSettings.tapRepeats || NanoSettings.lastPower.isEmpty()) {
			return null;
		}
		if (lastIcon == null) {
			for (Slot slot : slotsFor(player, NanoAttachments.get(player))) {
				if (NanoSettings.lastPower.equals(slot.id())) {
					lastIcon = slot.icon().copy();
				}
			}
			if (lastIcon == null) {
				lastIcon = ItemStack.EMPTY;
			}
		}
		return lastIcon.isEmpty() ? null : lastIcon;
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
		if (index >= 0 && index < this.slots.size() && (this.slots.get(index).lit() != null || this.tabs.get(this.tab).inside())) {
			// an enchantment (or the Inside you page): do it and stay open, to do another
			final Slot slot = this.slots.get(index);
			if (slot.whyNot() != null) {
				NanoInput.label(slot.whyNot());
			} else {
				slot.use().run();
			}
			return true;
		}
		this.choose(index);
		return true;
	}

	@Override
	public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
		// (a page for each notch's worth: a trackpad's small nudges add up, the way the hotbar's do)
		final int steps = this.scroll.onMouseScroll(0.0, scrollY).y;
		for (int i = 0; i < Math.abs(steps); i++) {
			this.turn(steps < 0 ? 1 : -1);
		}
		return true;
	}

	/** Scrolling so far that hasn't made a whole page yet. */
	private final net.minecraft.client.ScrollWheelHandler scroll = new net.minecraft.client.ScrollWheelHandler();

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

	/** The slots on this page that can't be picked right now, each as "name (why)" (for tests). */
	public List<String> greyed() {
		return this.slots.stream().filter(slot -> slot.whyNot() != null).map(slot -> slot.name() + " (" + slot.whyNot() + ")").toList();
	}

	/** The pages' names (for tests). */
	public List<String> tabNames() {
		return this.tabs.stream().map(Tab::title).toList();
	}

	/** The pages the wheel would have for this player right now (for tests). */
	public static List<String> tabNames(final LocalPlayer player) {
		return tabsFor(player).stream().map(Tab::title).toList();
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

	/**
	 * The slot the pointer is on (its box, or just around it), or -1 if it's on none: in the middle, between them or out
	 * past them, letting go uses nothing. (Before 1.9.0 it was whichever slot lay in the pointer's direction, however far
	 * off.)
	 */
	private int pointedAt(final double mouseX, final double mouseY) {
		final int count = this.slots.size();
		if (count == 0) {
			return -1;
		}
		final int cx = this.width / 2;
		final int cy = this.height / 2;
		final int radius = this.radius();
		final double reach = SLOT / 2.0 + HOVER_MARGIN;
		int best = -1;
		double bestDistance = Double.MAX_VALUE;
		for (int i = 0; i < count; i++) {
			final double angle = -Math.PI / 2.0 + Math.PI * 2.0 * i / count;
			final double x = cx + Math.round(Math.cos(angle) * radius);
			final double y = cy + Math.round(Math.sin(angle) * radius);
			final double dx = Math.abs(mouseX - x);
			final double dy = Math.abs(mouseY - y);
			if (dx <= reach && dy <= reach && dx * dx + dy * dy < bestDistance) {
				best = i;
				bestDistance = dx * dx + dy * dy;
			}
		}
		return best;
	}

	/** (For the checks) the slot it takes you to be pointing at right now (-1 for none). */
	public int pointedNow() {
		return this.hovered;
	}

	/** (For the checks) the name of the slot a point is on, or null if it's on none. */
	public @Nullable String pointing(final double x, final double y) {
		final int index = this.pointedAt(x, y);
		return index >= 0 ? this.slots.get(index).name() : null;
	}

	/** (For the checks) where a slot's box is drawn: its middle, in GUI pixels. */
	public int[] slotAt(final int index) {
		final double angle = -Math.PI / 2.0 + Math.PI * 2.0 * index / this.slots.size();
		return new int[] {this.width / 2 + (int) Math.round(Math.cos(angle) * this.radius()), this.height / 2 + (int) Math.round(Math.sin(angle) * this.radius())};
	}

	/** (For the checks) the labels under the switches' boxes on this page. */
	public List<String> tags() {
		final List<String> tags = new ArrayList<>();
		for (Slot slot : this.slots) {
			if (slot.tag() != null) {
				tags.add(slot.tag());
			}
		}
		return tags;
	}

	private int radius() {
		return Math.max(48, Math.min(80, this.height / 2 - 52));
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics) {
		graphics.fill(0, 0, this.width, this.height, 0x28000000);
		this.minecraft.gui.hud.extractDeferredSubtitles();
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics) {
		final int mouseX = graphics.mouseX();
		final int mouseY = graphics.mouseY();
		final float a = graphics.partialTicks();
		final int under = this.pointedAt(mouseX, mouseY);
		if (under >= 0 || !NanoSettings.wheelKeepsPick) {
			this.hovered = under;
		} else if (Math.hypot(mouseX - this.width / 2.0, mouseY - this.height / 2.0) < this.radius() - SLOT) {
			// ("Wheel keeps your pick": off a power it stays picked, unless you go back to the middle)
			this.hovered = -1;
		}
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
			// (1.16.1: a power switched on kept a blue box, which read as still picked after the pointer left it; now only the one
			// you point at is blue and outlined, and one that's on keeps the light in its corner)
			graphics.fill(x, y, x + SLOT, y + SLOT, on ? (slot.whyNot() == null ? 0xF0205870 : 0xF0503030) : lit ? 0xE81A262C : 0xE8182024);
			graphics.outline(x, y, SLOT, SLOT, on ? (slot.whyNot() == null ? AQUA : 0xFFD08080) : 0xFF3A4A52);
		}
		for (int i = 0; i < count; i++) {
			graphics.item(this.slots.get(i).icon(), at[i][0] - 8, at[i][1] - 8);
			graphics.itemDecorations(this.font, this.slots.get(i).icon(), at[i][0] - 8, at[i][1] - 8);
		}
		// the switches' labels, under their boxes (1.9.0: a plain icon among the things inside was easy to miss)
		final int labelLimit = cx + radius + SLOT / 2 + 8;
		for (int i = 0; i < count; i++) {
			final String tag = this.slots.get(i).tag();
			if (tag != null) {
				final int w = this.font.width(tag);
				final int left = Math.min(at[i][0] - w / 2, labelLimit - w);
				graphics.text(this.font, tag, left, at[i][1] + SLOT / 2 + 2, i == this.hovered ? AQUA : 0xFFB8C4CC, true);
			}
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
				// on: a little light in the corner (lilac: lent by something inside)
				final int x = at[i][0] + SLOT / 2 - 5;
				final int y = at[i][1] - SLOT / 2 + 2;
				graphics.fill(x, y, x + 3, y + 3, slot.lent() ? LENT : AQUA);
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
		final boolean panel = (page.part() != null || page.inside()) && panelWide >= 90;
		final List<FormattedCharSequence> side = new ArrayList<>();
		if (this.hovered >= 0 && this.hovered < count) {
			final Slot slot = this.slots.get(this.hovered);
			title = slot.name();
			titleColor = slot.whyNot() == null && !Boolean.FALSE.equals(slot.lit()) ? AQUA : 0xFFD0D0D0;
			if (panel && page.inside() && slot.lit() == null) {
				if (slot.note() != null) {
					lines.addAll(this.font.split(Component.literal(slot.note()).withColor(0x7FE8FF), wide));
				}
				side.addAll(this.font.split(Component.literal(slot.does()), panelWide));
			} else if (panel) {
				lines.addAll(this.font.split((slot.lent() ? Txt.t("wheel.lent", "Lent") : Boolean.TRUE.equals(slot.lit()) ? Txt.t("wheel.on", "On")
					: Txt.t("wheel.off", "Off")).withColor(slot.lent() ? LENT : Boolean.TRUE.equals(slot.lit()) ? 0x7FE8FF : 0xA0A0A0), wide));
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
				lines.addAll(this.font.split(Txt.t("wheel.quick_way", "Quick way: %s", slot.shortcut()).withColor(0x9AA8B0), wide));
			}
		} else if (page.inside()) {
			title = page.title();
			titleColor = AQUA;
			lines.addAll(this.font.split(Component.literal(insideSummary(this.minecraft.player)), wide));
			final List<FormattedCharSequence> how = panel ? side : lines;
			final int howWide = panel ? panelWide : wide;
			how.addAll(this.font.split(Component.literal(this.held ? Txt.s("wheel.inside.how_held", "Point at one and let go of %s to take it out", key)
				: Txt.s("wheel.inside.how_click", "Click one to take it out")).withColor(0x9AA8B0), howWide));
			if (panel) {
				how.add(FormattedCharSequence.EMPTY);
			}
			how.addAll(this.font.split(Component.literal(howToTakeIn()).withColor(0x9AA8B0), howWide));
		} else if (page.part() != null) {
			title = page.title();
			titleColor = 0xFFC8A0FF;
			final String how = this.held ? Txt.s("wheel.how_switch_held", "Point at one and let go of %s to switch it on or off", key)
				: Txt.s("wheel.how_switch_click", "Click one to switch it on or off");
			if (panel) {
				lines.addAll(this.font.split(Txt.t("wheel.suit_enchantments", "Suit enchantments"), wide));
				side.addAll(this.font.split(Component.literal(partWhere(page.part())), panelWide));
				side.add(FormattedCharSequence.EMPTY);
				side.addAll(this.font.split(Component.literal(how).withColor(0x9AA8B0), panelWide));
				side.addAll(this.font.split(Component.literal(nextPage()).withColor(0x9AA8B0), panelWide));
			} else {
				lines.addAll(this.font.split(Component.literal(partWhere(page.part())), wide));
				lines.addAll(this.font.split(Component.literal(how).withColor(0x9AA8B0), wide));
				lines.addAll(this.font.split(Component.literal(nextPage()).withColor(0x9AA8B0), wide));
			}
		} else {
			title = Txt.s("wheel.title", "Power wheel");
			titleColor = AQUA;
			lines.addAll(this.font.split((this.held ? Txt.t("wheel.how_use_held", "Point at one and let go of %s to use it", key)
				: Txt.t("wheel.how_use_click", "Click one, or press %s again to close", key)), wide));
			if (this.tabs.size() > 1) {
				lines.addAll(this.font.split(Txt.t("wheel.scroll_for_enchantments", "Scroll for your suit's enchantments").withColor(0xC8A0FF), wide));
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

	private static String nextPage() {
		return Txt.s("wheel.next_page", "Scroll (or press Tab) for the next page.");
	}

	/** Where a page's enchantments work, in a line. */
	private static String partWhere(final SuitEnchants.Part part) {
		return switch (part) {
			case ARMOR -> Txt.s("wheel.part_where.armor", "On the suit's armor pieces, while the suit is on.");
			case HANDS -> Txt.s("wheel.part_where.hands", "On your empty hand: its tools when you dig, its blade when you hit.");
			case LANDING -> Txt.s("wheel.part_where.landing", "On the superhero landing (hold crouch as you land a big fall).");
			case BLAST -> Txt.s("wheel.part_where.blast", "On the kinetic blast (and the charge it builds up).");
		};
	}

	/** The wheel's pages: your powers, then the suit's enchantments, a page for each part of you that has some. */
	static List<Tab> tabsFor(final LocalPlayer player) {
		final List<Tab> tabs = new ArrayList<>();
		final List<Slot> powers = slotsFor(player);
		if (!powers.isEmpty()) {
			tabs.add(new Tab(Txt.s("wheel.tab.powers", "Powers"), powers, null));
		}
		if (NanoAttachments.get(player).absorbed()) {
			tabs.add(new Tab(Txt.s("wheel.tab.inside", "Inside you"), insideSlots(player), null, true));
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
		final ItemEnchantments lent = SuitEnchants.lent(player, part);
		for (Holder<Enchantment> enchantment : mine) {
			final boolean on = SuitEnchants.isOn(player, enchantment);
			final String name = Enchantment.getFullname(enchantment, all.getLevel(enchantment)).getString();
			String note;
			if (on) {
				note = Txt.s("wheel.enchant_on", "On: pick it to switch it off.");
				if (lent.getLevel(enchantment) > all.getLevel(enchantment)) {
					note += Txt.s("wheel.enchant_lent_over", " Your %s's %s counts instead while it's inside you.",
						SuitEnchants.lender(player, enchantment).getHoverName().getString(),
						Enchantment.getFullname(enchantment, lent.getLevel(enchantment)).getString());
				}
			} else {
				final List<String> clashing = new ArrayList<>();
				for (Holder<Enchantment> other : mine) {
					if (SuitEnchants.clash(other, enchantment) && SuitEnchants.isOn(player, other)) {
						clashing.add(other.value().description().getString());
					}
				}
				note = clashing.isEmpty() ? Txt.s("wheel.enchant_off", "Off: pick it to switch it on.")
					: Txt.s("wheel.enchant_off_clash", "Off: pick it to switch it on, and %s goes off (they can't both be on).",
						String.join(Txt.s("list.and", " and "), clashing));
			}
			if (part == SuitEnchants.Part.ARMOR && !NanoAttachments.get(player).suited()) {
				note += Txt.s("wheel.enchant_suit_or_armor", " It works while the suit is on, and on armor you wear.");
			}
			slots.add(new Slot(name, SuitEnchants.does(enchantment), null, enchantIcon(enchantment, on),
				() -> NanoInput.send(new NanoPayloads.SuitEnchant(enchantment, !on)), null, on, note));
		}
		// what the things inside your nanites lend (a bow's Power for the blast): at work, but not the suit's to switch
		final List<Holder<Enchantment>> lentOnes = new ArrayList<>(lent.keySet());
		lentOnes.sort(java.util.Comparator.comparingInt(SuitEnchants::order));
		for (Holder<Enchantment> enchantment : lentOnes) {
			final int level = lent.getLevel(enchantment);
			if (SuitEnchants.isOn(player, enchantment) && all.getLevel(enchantment) >= level) {
				continue; // (the suit's own is as good: nothing lent shows)
			}
			final String from = SuitEnchants.lender(player, enchantment).getHoverName().getString();
			slots.add(new Slot(Enchantment.getFullname(enchantment, level).getString(), SuitEnchants.does(enchantment), null, enchantIcon(enchantment, true),
				() -> NanoInput.label(Txt.s("wheel.enchant_lent.stop", "It's your %s's: take it out of your nanites to stop it", from)), null, true,
				Txt.s("wheel.enchant_lent", "Lent by your %s while it's inside you.", from), true));
		}
		return slots;
	}

	/**
	 * The Inside you page: each thing inside (pick it to take it out), what you wear (it counts as taken in; it comes out
	 * when you take it off), and the "Keep items with nanites" switch.
	 */
	static List<Slot> insideSlots(final LocalPlayer player) {
		final List<Slot> slots = new ArrayList<>();
		final Inside inside = Inside.of(player);
		for (InsideKind kind : InsideKind.values()) {
			final ItemStack stack = inside.get(kind);
			if (stack.isEmpty()) {
				continue;
			}
			slots.add(new Slot(stack.getHoverName().getString(), Txt.s("wheel.inside.take_out", "Pick it to take it out (into your hand if it's empty)."),
				null, stack.copy(), () -> NanoInput.send(new NanoPayloads.InsideAct(NanoPayloads.InsideAct.TAKE_OUT, kind.ordinal())), null, null,
				wearLine(stack)));
		}
		for (ItemStack worn : Inside.worn(player)) {
			slots.add(new Slot(worn.getHoverName().getString(), Txt.s("wheel.inside.worn", "Worn: it counts as taken in."),
				Txt.s("wheel.inside.worn_how", "Take it off in your inventory to take it out"), worn.copy(), () -> { }, null, null, wearLine(worn)));
		}
		if (slots.isEmpty()) {
			slots.add(new Slot(Txt.s("wheel.inside.nothing", "Nothing inside yet"), howToTakeIn(), null, icon(Items.SHULKER_SHELL), () -> { }));
		}
		// a shulker box inside: a pocket you carry
		if (!inside.get(InsideKind.SHULKER_BOX).isEmpty()) {
			slots.add(new Slot(Txt.s("wheel.inside.pocket", "Open the pocket"), Txt.s("wheel.inside.pocket.does",
				"The shulker box inside you is a pocket: its 27 slots open above your inventory, shift-click both ways. (Your inventory has a button for it too.)"),
				null, inside.get(InsideKind.SHULKER_BOX).copy(), () -> NanoInput.send(new NanoPayloads.InsideAct(NanoPayloads.InsideAct.POCKET, 0))).tagged(Txt.s("wheel.inside.tag.pocket", "Pocket")));
		}
		// what an empty hand's right-click does: the grapple, or something inside (shown once there's a choice)
		final List<Integer> choices = new ArrayList<>();
		for (int choice : nanotechbody.form.NanoUse.CHOICES) {
			final InsideKind kind = nanotechbody.form.NanoUse.kind(choice);
			if (kind == null || !inside.get(kind).isEmpty()) {
				choices.add(choice);
			}
		}
		if (choices.size() > 1) {
			// one slot, showing what it does now: picking it goes on to the next
			final int now = nanotechbody.form.NanoUse.choice(player);
			final int next = choices.get((Math.max(0, choices.indexOf(now)) + 1) % choices.size());
			final InsideKind kind = nanotechbody.form.NanoUse.kind(now);
			slots.add(new Slot(rightClickName(now), rightClickDoes(now), null, kind == null ? icon(Items.LEAD) : inside.get(kind).copy(),
				() -> NanoInput.send(new NanoPayloads.InsideAct(NanoPayloads.InsideAct.RIGHT_CLICK, next)), null, null,
				Txt.s("wheel.inside.right_click.next", "Pick it to switch to %s.", rightClickShort(next))).tagged(Txt.s("wheel.inside.tag.right_click", "Right-click")));
		}
		// with a spear inside: what an empty hand's left-click does (a jab with it, or the blade)
		if (!inside.get(InsideKind.SPEAR).isEmpty()) {
			final boolean jab = inside.leftClick() != nanotechbody.form.NanoUse.LEFT_BLADE;
			slots.add(new Slot(jab ? Txt.s("wheel.inside.left_click.spear", "Left-click: spear jab") : Txt.s("wheel.inside.left_click.blade", "Left-click: blade"),
				jab ? Txt.s("wheel.inside.left_click.spear.does",
					"Your empty hand's left-click jabs with the spear inside you: it reaches farther (but not right up close), goes through everything in a line, and its Lunge pushes you forward. A click at a block still digs it.")
					: Txt.s("wheel.inside.left_click.blade.does", "Your empty hand's left-click swings the blade, as with no spear inside."),
				null, jab ? inside.get(InsideKind.SPEAR).copy() : icon(Items.IRON_SWORD),
				() -> NanoInput.send(new NanoPayloads.InsideAct(NanoPayloads.InsideAct.LEFT_CLICK,
					jab ? nanotechbody.form.NanoUse.LEFT_BLADE : nanotechbody.form.NanoUse.LEFT_SPEAR)), null, null,
				Txt.s("wheel.inside.right_click.next", "Pick it to switch to %s.", jab ? Txt.s("wheel.inside.left_click.short.blade", "the blade")
					: Txt.s("wheel.inside.left_click.short.spear", "the spear jab"))).tagged(Txt.s("wheel.inside.tag.left_click", "Left-click")));
		}
		// 1.12.0: eating junk, and what counts as junk
		final boolean eating = NanoAttachments.get(player).switchedOn(NanoFeatures.JUNK);
		slots.add(new Slot(Txt.s("wheel.inside.junk", "Eat junk"), Txt.s("wheel.inside.junk.does",
			"You keep one stack of each kind of junk; what you pick up past that, your nanites eat (cobblestone, dirt, gravel and such)."),
			null, icon(Items.COBBLESTONE), () -> NanoInput.send(new NanoPayloads.Toggle(NanoFeatures.JUNK, !eating)), null, eating,
			eating ? Txt.s("wheel.enchant_on", "On: pick it to switch it off.") : Txt.s("wheel.enchant_off", "Off: pick it to switch it on."))
			.tagged(Txt.s("wheel.inside.tag.junk", "Eat junk")));
		slots.add(new Slot(Txt.s("wheel.inside.junk_kinds", "What counts as junk"), Txt.s("wheel.inside.junk_kinds.does",
			"The nine kinds your nanites eat, and what they've eaten today."), null, icon(Items.GRAVEL),
			() -> Minecraft.getInstance().gui.setScreen(new JunkScreen(null))));
		// 1.14.0: a lightning rod inside: whether it draws a storm's lightning to you
		if (!inside.get(InsideKind.LIGHTNING_ROD).isEmpty()) {
			final boolean drawing = NanoAttachments.get(player).switchedOn(NanoFeatures.LIGHTNING);
			slots.add(new Slot(Txt.s("wheel.inside.lightning", "Draw lightning"), Txt.s("wheel.inside.lightning.does",
				"In a thunderstorm, out under the sky, lightning near you strikes you instead: the rod grounds it, and it overcharges you."
					+ " Off: the rod only grounds what happens to hit you."),
				null, inside.get(InsideKind.LIGHTNING_ROD).copy(), () -> NanoInput.send(new NanoPayloads.Toggle(NanoFeatures.LIGHTNING, !drawing)), null, drawing,
				drawing ? Txt.s("wheel.enchant_on", "On: pick it to switch it off.") : Txt.s("wheel.enchant_off", "Off: pick it to switch it on."))
				.tagged(Txt.s("wheel.inside.tag.lightning", "Lightning")));
		}
		// 1.14.0: the upgrades fed to your nanites, a slot for each track: its level, what it does now and next, and what the
		// next level eats (picking it feeds it from your inventory)
		final int packed = nanotechbody.form.Upgrades.of(player);
		final boolean free = !nanotechbody.form.EnergyRules.fair(player);
		for (nanotechbody.form.Upgrades.Track track : nanotechbody.form.Upgrades.Track.values()) {
			final int level = nanotechbody.form.Upgrades.level(packed, track);
			final boolean best = level >= nanotechbody.form.Upgrades.MOST;
			final int cost = best ? 0 : track.cost(level);
			final int have = player.getInventory().countItem(track.food);
			final String name = nanotechbody.server.UpgradeServer.name(track).getString();
			final String food = new ItemStack(track.food).getHoverName().getString();
			String does = level == 0 ? Txt.s("wheel.upgrade.none", "Not fed yet: %s.", nanotechbody.server.UpgradeServer.effect(track, 0).getString())
				: Txt.s("wheel.upgrade.now", "Now: %s.", nanotechbody.server.UpgradeServer.effect(track, level).getString());
			if (!best) {
				does += " " + Txt.s("wheel.upgrade.next", "Next: %s.", nanotechbody.server.UpgradeServer.effect(track, level + 1).getString());
			}
			final String whyNot = best ? Txt.s("wheel.upgrade.best", "As good as it gets")
				: !player.isCreative() && have < cost ? Txt.s("wheel.upgrade.needs", "Needs %s %s (you have %s)", cost, food, have) : null;
			final String note = free ? Txt.s("wheel.upgrade.free", "Upgrades count where powers cost energy (not here).")
				: best ? null : Txt.s("wheel.upgrade.feed", "Pick it to feed your nanites %s %s.", cost, food);
			slots.add(new Slot(level == 0 ? name : name + " " + nanotechbody.server.UpgradeServer.roman(level), does, whyNot, new ItemStack(track.food),
				() -> NanoInput.send(new NanoPayloads.InsideAct(NanoPayloads.InsideAct.FEED, track.ordinal())), null, null, note)
				.tagged(name)); // (its own name under it: five boxes all saying "Upgrade" told you nothing)
		}
		final boolean keep = inside.keep();
		slots.add(new Slot(Txt.s("wheel.inside.keep", "Keep items with nanites"), Txt.s("wheel.inside.keep.does",
			"Taking your nanites out, what's inside them stays with them (on the Nanites item, for when you take them in again)."
				+ " Off: it comes out into your inventory."), null, icon(nanotechbody.item.NanoItems.NANITES),
			() -> NanoInput.send(new NanoPayloads.InsideAct(NanoPayloads.InsideAct.KEEP, keep ? 0 : 1)), null, keep,
			keep ? Txt.s("wheel.enchant_on", "On: pick it to switch it off.") : Txt.s("wheel.enchant_off", "Off: pick it to switch it on.")).tagged(Txt.s("wheel.inside.tag.keep", "Keep items")));
		return slots;
	}

	private static String rightClickName(final int choice) {
		return switch (choice) {
			case nanotechbody.form.NanoUse.BOW -> Txt.s("wheel.inside.right_click.bow", "Right-click: bow");
			case nanotechbody.form.NanoUse.CROSSBOW -> Txt.s("wheel.inside.right_click.crossbow", "Right-click: crossbow");
			case nanotechbody.form.NanoUse.SHIELD -> Txt.s("wheel.inside.right_click.shield", "Right-click: shield");
			case nanotechbody.form.NanoUse.SPEAR -> Txt.s("wheel.inside.right_click.spear", "Right-click: spear charge");
			case nanotechbody.form.NanoUse.TRIDENT -> Txt.s("wheel.inside.right_click.trident", "Right-click: trident");
			default -> Txt.s("wheel.inside.right_click.grapple", "Right-click: grapple");
		};
	}

	private static String rightClickShort(final int choice) {
		return switch (choice) {
			case nanotechbody.form.NanoUse.BOW -> Txt.s("wheel.inside.right_click.short.bow", "the bow");
			case nanotechbody.form.NanoUse.CROSSBOW -> Txt.s("wheel.inside.right_click.short.crossbow", "the crossbow");
			case nanotechbody.form.NanoUse.SHIELD -> Txt.s("wheel.inside.right_click.short.shield", "the shield");
			case nanotechbody.form.NanoUse.SPEAR -> Txt.s("wheel.inside.right_click.short.spear", "the spear charge");
			case nanotechbody.form.NanoUse.TRIDENT -> Txt.s("wheel.inside.right_click.short.trident", "the trident");
			default -> Txt.s("wheel.inside.right_click.short.grapple", "the grapple arm");
		};
	}

	private static String rightClickDoes(final int choice) {
		return switch (choice) {
			case nanotechbody.form.NanoUse.BOW -> Txt.s("wheel.inside.right_click.bow.does",
				"Your empty hand's right-click draws the bow inside you: hold it, then let go to shoot. It needs arrows (with Infinity, one is enough).");
			case nanotechbody.form.NanoUse.CROSSBOW -> Txt.s("wheel.inside.right_click.crossbow.does",
				"Your empty hand's right-click loads the crossbow inside you (hold it until it's loaded), and the next one fires it.");
			case nanotechbody.form.NanoUse.SHIELD -> Txt.s("wheel.inside.right_click.shield.does",
				"Your empty hand's right-click raises the shield inside you, for as long as you hold it.");
			case nanotechbody.form.NanoUse.SPEAR -> Txt.s("wheel.inside.right_click.spear.does",
				"Your empty hand's right-click holds the spear inside you out for a charge, for as long as you hold it: run, ride or fly into mobs. The faster you go, the harder it hits.");
			case nanotechbody.form.NanoUse.TRIDENT -> Txt.s("wheel.inside.right_click.trident.does",
				"Your empty hand's right-click readies the trident inside you: hold it, then let go to throw it. It always comes back, straight into your nanites (right-click again to call it back sooner).");
			default -> Txt.s("wheel.inside.right_click.grapple.does", "Your empty hand's right-click shoots the grapple arm at what you're looking at.");
		};
	}

	/** "123 of 1561 uses left." (null for things that don't wear) */
	private static @Nullable String wearLine(final ItemStack stack) {
		if (!stack.isDamageableItem()) {
			return null;
		}
		return Txt.s("wheel.inside.uses_left", "%s of %s uses left.", stack.getMaxDamage() - stack.getDamageValue(), stack.getMaxDamage());
	}

	/** How many things are inside, and how worn they are between them. */
	private static String insideSummary(final @Nullable LocalPlayer player) {
		if (player == null) {
			return "";
		}
		final Inside inside = Inside.of(player);
		final List<ItemStack> all = new ArrayList<>(inside.nonEmpty());
		all.addAll(Inside.worn(player));
		if (all.isEmpty()) {
			return Txt.s("wheel.inside.empty", "Nothing inside you yet.");
		}
		final String things = Txt.s("wheel.inside.count", "%s inside, %s worn.", inside.count(), Inside.worn(player).size());
		return Inside.wears(all) ? things + " " + Txt.s("wheel.inside.wear_left", "Wear left, all together: %s%%.", Math.round(Inside.left(all) * 100.0F))
			: things;
	}

	/** Hold crouch and press the suit key with something in your hand. */
	private static String howToTakeIn() {
		final Minecraft minecraft = Minecraft.getInstance();
		return Txt.s("wheel.inside.how_take_in", "To take something in, hold %s and press %s with it in your hand: a tool, a weapon, a shield, a"
			+ " shulker box, an elytra or a lightning rod.", minecraft.options.keyShift.getTranslatedKeyMessage().getString(), key(NanoInput.SUIT_KEY));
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

	/**
	 * What's on the wheel in the form you're in: getting back to your own body first, then forms, then powers. Chilled
	 * (see ChillRules), the powers the cold stops still show, greyed out, so you can see what's waiting for you.
	 */
	static List<Slot> slotsFor(final LocalPlayer player) {
		final NanoState state = NanoAttachments.get(player);
		if (!state.chilled()) {
			return slotsFor(player, state);
		}
		final java.util.Map<String, Slot> working = new java.util.HashMap<>();
		for (Slot slot : slotsFor(player, state)) {
			working.putIfAbsent(slot.name(), slot);
		}
		final String cold = Txt.s("wheel.busy.chilled", "Too cold: your nanites are chilled");
		final List<Slot> all = new ArrayList<>();
		for (Slot slot : slotsFor(player, state.withChill(0L))) {
			final Slot still = working.remove(slot.name());
			all.add(still != null ? still : slot.blocked(cold));
		}
		all.addAll(working.values());
		return all;
	}

	private static List<Slot> slotsFor(final LocalPlayer player, final NanoState state) {
		final NanoForm form = state.form();
		final List<Slot> slots = new ArrayList<>();
		final boolean grounded = player.onGround();
		final boolean wet = player.isInWater();
		final boolean riding = player.isPassenger();
		final String busy = riding ? Txt.s("wheel.busy.riding", "Not while riding something") : wet ? Txt.s("wheel.busy.water", "Not in water") : null;
		final String crouch = key(Minecraft.getInstance().options.keyShift);
		final String jump = key(Minecraft.getInstance().options.keyJump);

		// back to your own body
		switch (form) {
			case BALL -> slots.add(new Slot(Txt.s("wheel.stand_up", "Stand up"), Txt.s("wheel.stand_up.does", "Back on your feet."), null, icon(Items.SLIME_BALL), () -> act(NanoPayloads.Action.UNBALL))
				.quick(Txt.s("wheel.tap", "tap %s", crouch)));
			case SWARM -> slots.add(new Slot(Txt.s("wheel.pull_together", "Pull together"), Txt.s("wheel.back_into_body", "Back into your body."), null, icon(Items.AMETHYST_SHARD),
				() -> act(NanoPayloads.Action.UNSWARM)).quick(NanoInput.SWARM_KEY.isUnbound() ? crouch + " + " + jump : press(NanoInput.SWARM_KEY)));
			case THRUST -> slots.add(new Slot(Txt.s("wheel.thrusters_off", "Thrusters off"), Txt.s("wheel.thrusters_off.does", "Cut the jets (the glider or a soft landing catches you)."), null,
				icon(Items.FIREWORK_ROCKET), () -> act(NanoPayloads.Action.UNTHRUST)).quick(Txt.s("wheel.twice", "%s twice", jump)));
			case CLIMB -> slots.add(new Slot(Txt.s("wheel.let_go", "Let go"), Txt.s("wheel.let_go_wall", "Let go of the wall."), null, icon(Items.LADDER), () -> act(NanoPayloads.Action.UNCLIMB))
				.quick(crouch));
			case MOB -> slots.add(new Slot(Txt.s("wheel.change_back", "Change back"), Txt.s("wheel.back_into_own_body", "Back into your own body."), null, icon(Items.PLAYER_HEAD),
				() -> act(NanoPayloads.Action.UNMOB)).quick(NanoInput.COPY_KEY.isUnbound() ? Txt.s("wheel.double_tap_away", "double-tap %s looking away", crouch)
					: Txt.s("wheel.key_looking_away", "press %s looking away", key(NanoInput.COPY_KEY))));
			case BLOCK -> slots.add(new Slot(Txt.s("wheel.change_back", "Change back"), Txt.s("wheel.back_into_own_body", "Back into your own body."), null, icon(Items.PLAYER_HEAD),
				() -> act(NanoPayloads.Action.UNDISGUISE)).quick(NanoInput.COPY_KEY.isUnbound() ? Txt.s("wheel.double_tap", "double-tap %s", crouch)
					: press(NanoInput.COPY_KEY)));
			case WALL -> slots.add(new Slot(Txt.s("wheel.pull_wall_in", "Pull the wall in"), Txt.s("wheel.back_into_body", "Back into your body."), null, icon(Items.SHIELD),
				() -> act(NanoPayloads.Action.UNWALL)).quick(Txt.s("wheel.let_go_of", "let go of %s", key(NanoInput.WALL_KEY))));
			case GRAPPLE -> slots.add(new Slot(Txt.s("wheel.let_go", "Let go"), Txt.s("wheel.let_go_grapple", "Let go of the grapple arm's hold."), null, icon(Items.LEAD),
				() -> act(NanoPayloads.Action.UNGRAPPLE)).quick(Txt.s("wheel.or", "%s or %s", jump, crouch)));
			case PLATFORM -> slots.add(new Slot(Txt.s("wheel.platform_in", "Take the platform in"), Txt.s("wheel.platform_in.does",
				"Back onto your own legs (in the air, a soft landing catches you)."), null, icon(Items.SCAFFOLDING),
				() -> act(NanoPayloads.Action.UNPLATFORM)).quick(Txt.s("wheel.twice", "%s twice", jump)));
			default -> {
			}
		}

		// (1.16.0) something your nanites can take in, or an upgrade's food, in hand: taking it in, one pick
		final ItemStack held = !player.getMainHandItem().isEmpty() ? player.getMainHandItem() : player.getOffhandItem();
		final boolean takes = !held.isEmpty() && nanotechbody.form.InsideKind.of(held) != null;
		final boolean feeds = !held.isEmpty() && !takes && nanotechbody.form.Upgrades.feeds(held) != null;
		if (state.absorbed() && (takes || feeds) && !nanotechbody.server.SuitEnchanting.isBook(held)) {
			final String suit = NanoInput.SUIT_KEY.isUnbound() ? null
				: NanoSettings.simpleControls ? press(NanoInput.SUIT_KEY) : crouch + " + " + key(NanoInput.SUIT_KEY);
			slots.add(new Slot(feeds ? Txt.s("wheel.feed_it", "Feed it to your nanites") : Txt.s("wheel.take_it_in", "Take it in"),
				feeds ? Txt.s("wheel.feed_it.does", "Your nanites eat the %s in your hand, for an upgrade (the Inside you page has them all).", held.getHoverName().getString())
					: Txt.s("wheel.take_it_in.does", "Your nanites take in the %s in your hand, and your empty hand uses it from inside you.", held.getHoverName().getString()),
				null, held.copyWithCount(1), () -> act(NanoPayloads.Action.TAKE_IN)).quick(suit));
		}

		// forms: straight from the one you're in (1.9.0, see FormSwitch); the ones you can't go to from here are greyed out,
		// saying why
		if (form != NanoForm.BALL && state.feature(NanoFeatures.BALL)) {
			slots.add(new Slot(Txt.s("wheel.ball", "Ball"), Txt.s("wheel.ball.does", "Roll up into a ball: fast, bouncy, and no fall damage."),
				first(switchWhyNot(form, NanoForm.BALL), busy), icon(Items.SLIME_BALL),
				() -> act(NanoPayloads.Action.BALL_KEY)).quick(quick(Gestures.BALL, Txt.s("wheel.ball.gesture", "sprint, then %s", crouch), NanoInput.BALL_KEY)));
		}
		if (form != NanoForm.SWARM && state.feature(NanoFeatures.SWARM)) {
			slots.add(priced(player, new Slot(Txt.s("wheel.swarm", "Scout swarm"), Txt.s("wheel.swarm.does", "Come apart into a cloud of cubes and fly through tiny gaps."),
				first(switchWhyNot(form, NanoForm.SWARM), riding ? busy : null),
				icon(Items.AMETHYST_SHARD), () -> act(NanoPayloads.Action.SWARM)).quick(quick(Gestures.SWARM, crouch + " + " + jump, NanoInput.SWARM_KEY)),
				nanotechbody.form.EnergyRules.SWARM_START, nanotechbody.form.EnergyRules.SWARM * 20.0F));
		}
		if (form != NanoForm.THRUST && state.feature(NanoFeatures.THRUST)) {
			slots.add(priced(player, new Slot(Txt.s("wheel.thrusters", "Thrusters"), Txt.s("wheel.thrusters.does", "Fly where you look (from the ground you hop up first)."),
				first(switchWhyNot(form, NanoForm.THRUST), busy, FormRules.hasRealGlider(player) ? Txt.s("wheel.busy.elytra", "Not while wearing an elytra") : null),
				icon(Items.FIREWORK_ROCKET), () -> NanoInput.thrustKey(player, NanoAttachments.get(player)))
				.quick(quick(Gestures.THRUST, Txt.s("wheel.thrusters.gesture", "%s twice quickly", jump), NanoInput.THRUST_KEY)),
				Txt.s("wheel.thrusters.cost", "Costs %s (%s on the boosters).",
					PowerGuide.energy(nanotechbody.form.EnergyRules.THRUST_START, nanotechbody.form.EnergyRules.THRUST * 20.0F),
					amount(PowerGuide.boost() * 20.0F)), nanotechbody.form.EnergyRules.THRUST_START));
		}
		if (form != NanoForm.GLIDER && state.feature(NanoFeatures.GLIDER)) {
			slots.add(new Slot(Txt.s("wheel.glider", "Glider"), Txt.s("wheel.glider.does", "Spread out into wings and glide where you look."),
				first(switchWhyNot(form, NanoForm.GLIDER), busy, grounded ? Txt.s("wheel.glider.why_not", "Jump first: it opens in the air") : null),
				icon(Items.FEATHER), () -> act(NanoPayloads.Action.GLIDE))
				.quick(quick(Gestures.GLIDE, Txt.s("wheel.glider.gesture", "%s in the air", jump), NanoInput.GLIDE_KEY)));
		}
		if (form != NanoForm.CLIMB && state.feature(NanoFeatures.CLIMB)) {
			slots.add(new Slot(Txt.s("wheel.climb", "Wall climber"), Txt.s("wheel.climb.does", "Grab the wall in front of you and climb it."),
				first(switchWhyNot(form, NanoForm.CLIMB), riding ? busy : null,
					wallAhead(player) ? null : Txt.s("wheel.climb.why_not", "Face a tall wall, right up close")),
				icon(Items.LADDER), () -> act(NanoPayloads.Action.CLIMB))
				.quick(quick(Gestures.CLIMB, Txt.s("wheel.climb.gesture", "run and %s at a wall", jump), NanoInput.CLIMB_KEY)));
		}
		if (form != NanoForm.BRIDGE && state.feature(NanoFeatures.BRIDGE)) {
			final float perBlock = nanotechbody.form.EnergyRules.BRIDGE_PER_BLOCK;
			slots.add(priced(player, new Slot(Txt.s("wheel.bridge", "Bridge"), Txt.s("wheel.bridge.does", "Stretch out a bridge the way you look, up to %s"
				+ " blocks: across a gap or water, or up or down to the spot you look at.", nanotechbody.server.NanoServer.BRIDGE_SPAN),
				first(switchWhyNot(form, NanoForm.BRIDGE), riding ? busy : null, grounded ? null : Txt.s("wheel.bridge.why_not", "Stand on something first")),
				icon(Items.SCAFFOLDING), () -> act(NanoPayloads.Action.BRIDGE))
				.quick(quick(Gestures.BRIDGE, Txt.s("wheel.bridge.gesture", "%s at an edge and keep pushing forward", crouch), NanoInput.BRIDGE_KEY)),
				perBlock >= 1.0F ? Txt.s("wheel.cost_a_block", "Costs %s energy a block.", amount(perBlock))
					: Txt.s("wheel.cost_every_blocks", "Costs 1 energy for every %s blocks.", amount(1.0F / perBlock)),
				perBlock));
		}
		if (form != NanoForm.PLATFORM && state.feature(NanoFeatures.PLATFORM)) {
			slots.add(priced(player, new Slot(Txt.s("wheel.platform", "Building platform"), Txt.s("wheel.platform.does",
				"Your legs spread into a 3 by 3 pad under your feet that stays put in the air: build from it. Hold jump to raise it, hold"
				+ " crouch to lower it, tap a direction twice to slide it a block."),
				first(switchWhyNot(form, NanoForm.PLATFORM), riding ? busy : null),
				icon(Items.SCAFFOLDING), () -> NanoInput.platformKey(NanoAttachments.get(player)))
				.quick(NanoInput.PLATFORM_KEY.isUnbound() ? null : key(NanoInput.PLATFORM_KEY)),
				nanotechbody.form.EnergyRules.PLATFORM_START, nanotechbody.form.EnergyRules.PLATFORM * 20.0F));
		}
		final Slot copy = copySlot(player, state);
		if (copy != null) {
			final Slot quickCopy = copy.quick(quick(Gestures.TAPS, Txt.s("wheel.double_tap", "double-tap %s", crouch), NanoInput.COPY_KEY)).id("copy");
			final String why = form == NanoForm.BLOCK || form == NanoForm.MOB || FormSwitch.copyKey(form) ? null : switchWhyNot(form, NanoForm.MOB);
			final Slot copyHere = why != null ? quickCopy.blocked(why) : quickCopy;
			// a mob copy costs energy (a skin copy and a block disguise are free)
			slots.add(NanoInput.copyTarget(player) instanceof Avatar || NanoInput.copyTarget(player) == null ? copyHere
				: priced(player, copyHere, nanotechbody.form.EnergyRules.MOB_START, nanotechbody.form.EnergyRules.MOB * 20.0F));
		}
		if (form != NanoForm.WALL && state.feature(NanoFeatures.WALL)) {
			slots.add(priced(player, new Slot(Txt.s("wheel.wall", "Shield wall"), Txt.s("wheel.wall.does", "Spread out into a wall and step into it. Pick it again (or press %s) to pull it in.",
				NanoInput.WALL_KEY.getTranslatedKeyMessage().getString()),
				first(switchWhyNot(form, NanoForm.WALL), busy, player.isFallFlying() || !grounded ? Txt.s("wheel.wall.why_not", "Stand on the ground") : null),
				icon(Items.SHIELD), () -> act(NanoPayloads.Action.WALL))
				.quick(Txt.s("wheel.hold", "hold %s", key(NanoInput.WALL_KEY))), nanotechbody.form.EnergyRules.WALL_START, nanotechbody.form.EnergyRules.WALL * 20.0F));
		}
		if (state.feature(NanoFeatures.GRAPPLE)) {
			final BlockHitResult aim = NanoInput.grappleAim(player);
			slots.add(priced(player, new Slot(Txt.s("wheel.grapple", "Grapple arm"), Txt.s("wheel.grapple.does", "Shoot an arm at the block you're looking at and reel yourself in."),
				first(form == NanoForm.GRAPPLE ? null : switchWhyNot(form, NanoForm.GRAPPLE), busy,
					aim == null ? Txt.s("wheel.grapple.why_not", "Look at a block up to %s blocks away", (int) nanotechbody.form.GrappleRules.range()) : null), icon(Items.LEAD), () -> {
					final BlockHitResult target = NanoInput.grappleAim(player);
					if (target != null) {
						NanoInput.send(new NanoPayloads.Grapple(target.getLocation()));
					}
				}).quick(nanotechbody.form.NanoUse.choice(player) == nanotechbody.form.NanoUse.GRAPPLE
					? Txt.s("wheel.grapple.gesture", "right-click far away with an empty hand") : null), nanotechbody.form.EnergyRules.GRAPPLE, 0.0F));
		}

		// powers on top of the form
		final boolean decoyOut = DecoyRules.out(player);
		if (decoyOut || state.feature(NanoFeatures.DECOY) && DecoyRules.sendsFrom(form)) {
			final Slot decoy = new Slot(decoyOut ? Txt.s("wheel.decoy_back", "Call the decoy back") : Txt.s("wheel.decoy", "Decoy"),
				decoyOut ? Txt.s("wheel.decoy_back.does", "Your decoy comes back to you.")
					: Txt.s("wheel.decoy.does", "Send out a copy of you that runs off and draws mobs away. You go see-through."), null, icon(Items.ARMOR_STAND),
				() -> act(NanoPayloads.Action.DECOY)).quick(press(NanoInput.DECOY_KEY));
			slots.add(decoyOut ? decoy : priced(player, decoy, nanotechbody.form.EnergyRules.DECOY, 0.0F));
		}
		final int size = SizeRules.size(player);
		if (size != SizeRules.NORMAL) {
			slots.add(new Slot(Txt.s("wheel.own_size", "Your own size"), Txt.s("wheel.own_size.does", "Back to your own size."), null, icon(Items.IRON_INGOT), () -> act(NanoPayloads.Action.SIZE))
				.quick(press(NanoInput.SIZE_KEY)));
		} else if (state.feature(NanoFeatures.SIZE) && SizeRules.keepsSize(form)) {
			final String noRoom = form == NanoForm.CLIMB ? Txt.s("wheel.size.why_not", "No room on a wall: grow first, then climb") : null;
			slots.add(priced(player, new Slot(Txt.s("wheel.giant", "Giant"), Txt.s("wheel.giant.does", "Grow two and a half times as big: longer reach, harder hits."), noRoom, icon(Items.IRON_BLOCK),
				() -> act(NanoPayloads.Action.SIZE_GIANT)).quick(press(NanoInput.SIZE_KEY)), nanotechbody.form.EnergyRules.GIANT_START, nanotechbody.form.EnergyRules.GIANT * 20.0F));
			slots.add(priced(player, new Slot(Txt.s("wheel.tiny", "Tiny"), Txt.s("wheel.tiny.does", "Shrink small enough to walk through a hole a block high."), noRoom, icon(Items.IRON_NUGGET),
				() -> act(NanoPayloads.Action.SIZE_TINY)).quick(NanoInput.SIZE_KEY.isUnbound() ? null : crouch + " + " + key(NanoInput.SIZE_KEY)),
				nanotechbody.form.EnergyRules.TINY_START, 0.0F));
		}
		if (state.feature(NanoFeatures.KINETIC) && KineticRules.releasesFrom(form)) {
			final boolean charged = NanoAttachments.charge(player) >= KineticRules.MIN_RELEASE;
			slots.add(new Slot(Txt.s("wheel.blast", "Kinetic blast"), Txt.s("wheel.blast.does", "Let out the hits you've soaked up in a blast in front of you."),
				charged ? null : Txt.s("wheel.blast.why_not", "Take some hits first to charge up"), icon(Items.WIND_CHARGE), () -> act(NanoPayloads.Action.KINETIC_KEY))
				.quick(quick(Gestures.BLAST, Txt.s("wheel.blast.gesture", "%s + punch", crouch), NanoInput.BLAST_KEY)));
		}
		if (state.feature(NanoFeatures.SWARM_SHOT) && nanotechbody.form.SwarmShotRules.throwsFrom(form)) {
			final int most = nanotechbody.form.SwarmShotRules.MAX_OUT;
			slots.add(priced(player, new Slot(Txt.s("wheel.swarm_shot", "Swarm shot"),
				Txt.s("wheel.swarm_shot.does", "Throw a ball of nanites at what you're looking at: a tiny swarm stings it for a second, then flies"
					+ " back to you, bringing anything lying there."),
				nanotechbody.client.look.SwarmShotLook.out(player.getId()) >= most ? Txt.s("swarm_shot.all_out", "All %s swarms are out", most) : null,
				icon(Items.SNOWBALL), () -> NanoInput.swarmShot(player, NanoAttachments.get(player), false))
				.quick(quick(Gestures.SWARM_SHOT, Txt.s("wheel.swarm_shot.gesture", "punch a far mob with an empty hand"), NanoInput.SWARM_SHOT_KEY)),
				nanotechbody.form.EnergyRules.SWARM_SHOT, 0.0F));
		}
		if (state.feature(NanoFeatures.SAY) && NanoInput.EMOTE_KEY.isUnbound() && (form == NanoForm.SAY || FormSwitch.byKey(form, NanoForm.SAY))) {
			// (1.16.0: the emote's key gave B to the ball, so it's here)
			slots.add(new Slot(Txt.s("wheel.say_again", "Say it again"), Txt.s("wheel.say_again.does",
				"Your body spells out the last thing you said with /nano say again (a heart if you haven't said anything yet)."), null, icon(Items.PAPER),
				() -> NanoInput.sayAgain(NanoAttachments.get(player))).quick("/nano say"));
		}
		if (state.feature(NanoFeatures.SCAN)) {
			slots.add(priced(player, new Slot(Txt.s("wheel.scan", "Scan pulse"), Txt.s("wheel.scan.does", "Light up ores and creatures nearby, through walls."),
				ScanPulse.ready() ? null : Txt.s("wheel.scan.why_not", "Still recharging"),
				icon(Items.SPYGLASS), () -> {
					if (ScanPulse.ready()) {
						ScanPulse.start(Minecraft.getInstance());
					}
				}).quick(press(NanoInput.SCAN_KEY)), nanotechbody.form.EnergyRules.SCAN, 0.0F));
		}
		if (state.feature(NanoFeatures.MARKER)) {
			// 1.12.0: a marker in the block you're looking at (or the one there taken back)
			final net.minecraft.core.BlockPos aim = nanotechbody.client.look.MarkerLook.aim(player);
			final boolean back = aim != null && nanotechbody.client.look.MarkerLook.marked(player, aim);
			slots.add(new Slot(back ? Txt.s("wheel.marker_back", "Take the marker back") : Txt.s("wheel.marker", "Marker"),
				back ? Txt.s("wheel.marker_back.does", "Its nanites come home, and the energy it held is yours again.")
					: Txt.s("wheel.marker.does", "Leave a marker in the block you're looking at: it shows where it is, with how far, while a scan's lights"
						+ " last and while this wheel is open. Each holds %s of your energy.", (int) nanotechbody.form.Markers.HOLDS),
				nanotechbody.client.look.MarkerLook.whyNot(player), icon(nanotechbody.item.NanoItems.SEED_NANITES),
				() -> nanotechbody.client.look.MarkerLook.use(Minecraft.getInstance())).quick(press(NanoInput.MARKER_KEY)));
		}
		if (state.feature(NanoFeatures.LISTEN)) {
			// 1.12.0: an echo from the nearest villages
			slots.add(priced(player, new Slot(Txt.s("wheel.listen", "Listen for villages"),
				Txt.s("wheel.listen.does", "Stand still a moment: an echo comes back from the nearest villages, and shows where they are."),
				nanotechbody.client.look.ListenLook.whyNot(player), icon(Items.BELL), () -> nanotechbody.client.look.ListenLook.start(Minecraft.getInstance()))
				.quick(press(NanoInput.LISTEN_KEY)), nanotechbody.form.EnergyRules.LISTEN, 0.0F));
		}
		// with Riptide: water to gather (or, holding some, what to do with it)
		if (nanotechbody.form.RiptideRules.on(player)) {
			final nanotechbody.water.HeldWater water = nanotechbody.client.water.WaterClient.holding(Minecraft.getInstance());
			final String use = Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage().getString();
			final String attack = Minecraft.getInstance().options.keyAttack.getTranslatedKeyMessage().getString();
			if (water != null) {
				final nanotechbody.water.WaterShape next = water.shape().next();
				slots.add(new Slot(Txt.s("wheel.water.shape", "Shape: %s", water.shape().title()),
					Txt.s("wheel.water.shape.does", "The shape the water is held in, and set in. Crouch and turn the mouse wheel to stretch it or squash it."),
					null, icon(Items.WATER_BUCKET), () -> act(NanoPayloads.Action.WATER_SHAPE_FIRST + next.ordinal()), press(NanoInput.WATER_KEY), null,
					Txt.s("wheel.inside.right_click.next", "Pick it to switch to %s.", next.title())));
				slots.add(priced(player, new Slot(Txt.s("wheel.water.set", "Set the water"),
					Txt.s("wheel.water.set.does", "Set it where it floats: solid water you can stand on, for as long as the rain lasts (sea water: about a minute). Out of the rain it has to rest on something."),
					null, icon(Items.ICE), () -> act(NanoPayloads.Action.WATER_SET)).quick(use),
					Txt.s("wheel.cost", "Costs %s energy.", amount(nanotechbody.water.WaterRules.SET_COST_EACH * water.blocks().size())),
					nanotechbody.water.WaterRules.SET_COST_EACH * water.blocks().size()));
				slots.add(priced(player, new Slot(Txt.s("wheel.water.throw", "Throw the water"),
					Txt.s("wheel.water.throw.does", "It bursts where it hits: it knocks back what's near, puts out fire, and hurts what water hurts (blazes, endermen)."),
					null, icon(Items.SNOWBALL), () -> act(NanoPayloads.Action.WATER_THROW)).quick(attack), nanotechbody.water.WaterRules.THROW_COST, 0.0F));
				slots.add(new Slot(Txt.s("wheel.water.let_go", "Let the water go"), Txt.s("wheel.water.let_go.does", "It splashes down and is gone."),
					null, icon(Items.BUCKET), () -> act(NanoPayloads.Action.WATER_LET_GO)).quick(crouch + " + " + attack));
			} else {
				final boolean rain = nanotechbody.water.WaterRules.rainHere(player);
				final boolean sea = !rain && nanotechbody.water.WaterRules.seaHere(player);
				slots.add(priced(player, new Slot(rain ? Txt.s("wheel.water.gather_rain", "Gather rain") : sea ? Txt.s("wheel.water.gather_sea", "Gather the sea")
						: Txt.s("wheel.water.gather", "Gather water"),
					Txt.s("wheel.water.gather.does", "Riptide: your nanites gather the rain falling on you (or the sea you're in, or look at) into water you hold. Shape it, set it to stand on, or throw it."),
					rain || sea ? null : Txt.s("wheel.water.gather.why_not", "Go out in the rain, or look at water close by"), icon(Items.WATER_BUCKET),
					() -> act(NanoPayloads.Action.WATER_GATHER)).quick(press(NanoInput.WATER_KEY)), nanotechbody.water.WaterRules.GATHER_COST, 0.0F));
			}
		}
		if (state.suited() || state.feature(NanoFeatures.SUIT)) {
			slots.add(new Slot(state.suited() ? Txt.s("wheel.suit_off", "Suit off") : Txt.s("wheel.suit_up", "Suit up"),
				state.suited() ? Txt.s("wheel.suit_off.does", "Take the nanite armor off.")
				: Txt.s("wheel.suit_up.does", "Nanite armor, a helmet display, night vision and more."), null, icon(Items.IRON_CHESTPLATE), () -> act(NanoPayloads.Action.SUIT))
				.quick(press(NanoInput.SUIT_KEY)));
		}
		if (state.mimic().isPresent()) {
			slots.add(new Slot(Txt.s("wheel.own_skin", "Your own skin"), Txt.s("wheel.own_skin.does", "Stop copying their skin."), null, icon(Items.NAME_TAG), () -> act(NanoPayloads.Action.UNMIMIC)));
		}
		if (nanotechbody.client.base.ClientDomes.ownsOne()) {
			// 1.10.0: your Nanite Base Protection's settings (the dome you're in, or your nearest)
			slots.add(new Slot(Txt.s("wheel.base", "Base"), Txt.s("wheel.base.does",
				"Your dome's settings: switch it on or off, how it looks inside, and who you let in."),
				null, icon(nanotechbody.base.BaseItems.ITEM), nanotechbody.client.base.BaseScreen::ask));
		}
		if (form == NanoForm.HUMAN && state.absorbed()) {
			// last: your nanites out of you, back to the item (NanitesItem.takenOut)
			slots.add(new Slot(Txt.s("wheel.take_out", "Take nanites out"), Txt.s("wheel.take_out.does",
				"Out of your body and into your inventory as the Nanites item, with your suit's enchantments. Right-click it to take them in again."),
				null, icon(nanotechbody.item.NanoItems.NANITES), () -> TakeOutWarning.takeOut(Minecraft.getInstance())));
		}
		return ided(slots);
	}

	/** The powers' slots by name, and what each one is (1.9.0: what a quick tap of the wheel's key can repeat). */
	private static final String[][] IDS = {
		{"wheel.ball", "Ball", "ball"}, {"wheel.swarm", "Scout swarm", "swarm"}, {"wheel.thrusters", "Thrusters", "thrust"},
		{"wheel.glider", "Glider", "glider"}, {"wheel.climb", "Wall climber", "climb"}, {"wheel.bridge", "Bridge", "bridge"},
		{"wheel.wall", "Shield wall", "wall"}, {"wheel.grapple", "Grapple arm", "grapple"}, {"wheel.decoy", "Decoy", "decoy"},
		{"wheel.decoy_back", "Call the decoy back", "decoy"}, {"wheel.giant", "Giant", "giant"}, {"wheel.tiny", "Tiny", "tiny"},
		{"wheel.blast", "Kinetic blast", "blast"}, {"wheel.swarm_shot", "Swarm shot", "swarmshot"}, {"wheel.scan", "Scan pulse", "scan"},
		{"wheel.suit_up", "Suit up", "suit"}, {"wheel.suit_off", "Suit off", "suit"}, {"wheel.water.gather", "Gather water", "water"},
		{"wheel.water.gather_rain", "Gather rain", "water"}, {"wheel.water.gather_sea", "Gather the sea", "water"},
		{"wheel.platform", "Building platform", "platform"}, {"wheel.listen", "Listen for villages", "listen"}, {"wheel.marker", "Marker", "marker"}};

	private static List<Slot> ided(final List<Slot> slots) {
		final java.util.Map<String, String> ids = new java.util.HashMap<>();
		for (String[] entry : IDS) {
			ids.put(Txt.s(entry[0], entry[1]), entry[2]);
		}
		final List<Slot> out = new ArrayList<>(slots.size());
		for (Slot slot : slots) {
			final String id = slot.id() == null ? ids.get(slot.name()) : null;
			out.add(id != null ? slot.id(id) : slot);
		}
		return out;
	}

	/**
	 * Where powers cost energy: what a power costs, added after what it does, and "Not enough energy" as the reason it
	 * can't be picked when there isn't enough to start it (a reason it already had wins).
	 */
	private static Slot priced(final LocalPlayer player, final Slot slot, final float start, final float perSecond) {
		if (!nanotechbody.form.EnergyRules.fair(player)) {
			return slot;
		}
		final String cost = perSecond <= 0.0F ? Txt.s("wheel.cost", "Costs %s energy.", amount(start))
			: perSecond >= 1.0F ? Txt.s("wheel.cost_per_second", "Costs %s energy, then %s a second.", amount(start), amount(perSecond))
			: Txt.s("wheel.cost_every", "Costs %s energy, then 1 every %s seconds.", amount(start), amount(1.0F / perSecond));
		return priced(player, slot, cost, start);
	}

	private static Slot priced(final LocalPlayer player, final Slot slot, final String cost, final float start) {
		if (!nanotechbody.form.EnergyRules.fair(player)) {
			return slot;
		}
		final String why = slot.whyNot() != null ? slot.whyNot() : nanotechbody.form.EnergyRules.affords(player, start) ? null
			: Txt.s("energy.not_enough", "Not enough energy (needs %s, you have %s)", amount(start), (int) nanotechbody.form.NanoAttachments.energy(player));
		return new Slot(slot.name(), slot.does() + " " + cost, why, slot.icon(), slot.use(), slot.shortcut(), slot.lit(), slot.note(), slot.lent(), slot.tag(), slot.id());
	}

	/** The first reason given (null if none). */
	private static @Nullable String first(final @Nullable String... reasons) {
		for (String reason : reasons) {
			if (reason != null) {
				return reason;
			}
		}
		return null;
	}

	/** Why the wheel can't take you straight into that form from the one you're in (null if it can: see FormSwitch). */
	static @Nullable String switchWhyNot(final NanoForm from, final NanoForm to) {
		if (from == to || FormSwitch.byKey(from, to)) {
			return null;
		}
		return switch (from) {
			case WALL -> Txt.s("wheel.why_not.wall_first", "Pull the wall in first");
			case BRIDGE -> Txt.s("wheel.why_not.bridge_first", "Pull the bridge in first");
			case BOAT -> Txt.s("wheel.why_not.boat", "Not as a boat: climb out of the water first");
			case PLATFORM -> Txt.s("wheel.why_not.platform_first", "Take the platform in first: it's holding you up");
			default -> Txt.s("wheel.why_not.land", "Land first: it needs the ground");
		};
	}

	private static String amount(final float value) {
		// (to a tenth first: 1 over 0.05 a second comes out a hair over 20 in floats, and "20.0" reads oddly)
		final float tenths = Math.round(value * 10.0F) / 10.0F;
		return tenths == Math.rint(tenths) ? Integer.toString((int) tenths) : String.format(java.util.Locale.ROOT, "%.1f", tenths);
	}

	/** Copy or disguise as what you're looking at (null if that power is off for whatever it is, or there's nothing to copy as a mob copy). */
	private static @Nullable Slot copySlot(final LocalPlayer player, final NanoState state) {
		final Entity target = NanoInput.copyTarget(player);
		final Runnable use = () -> NanoInput.doubleTap(player, NanoAttachments.get(player));
		if (target instanceof Avatar) {
			return state.feature(NanoFeatures.MIMIC) && state.form() == NanoForm.HUMAN
				? new Slot(Txt.s("wheel.copy_player", "Copy %s", target.getName().getString()), Txt.s("wheel.copy_player.does", "Take on their skin."), null, icon(Items.PLAYER_HEAD), use) : null;
		}
		if (target != null) {
			if (!state.feature(NanoFeatures.MOB_COPY)) {
				return null;
			}
			final ItemStack egg = SpawnEggItem.byId(target.getType()).map(holder -> new ItemStack(holder.value())).orElse(icon(Items.ARMOR_STAND));
			// (straight to it, from whatever form you're in: see FormSwitch)
			final int id = target.getId();
			return new Slot(Txt.s("wheel.copy_mob", "Copy the %s", target.getName().getString().toLowerCase(java.util.Locale.ROOT)),
				Txt.s("wheel.copy_mob.does", "Become a nanite copy of it."), null, egg, () -> NanoInput.send(new NanoPayloads.CopyMob(id)));
		}
		if (!state.feature(NanoFeatures.BLOCK)) {
			return null;
		}
		final HitResult hit = player.pick(NanoServer.DISGUISE_RANGE, 1.0F, false);
		if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult blockHit) {
			final BlockState block = player.level().getBlockState(blockHit.getBlockPos());
			final Item item = block.getBlock().asItem();
			final net.minecraft.core.BlockPos pos = blockHit.getBlockPos();
			return new Slot(Txt.s("wheel.disguise", "Disguise as %s", block.getBlock().getName().getString().toLowerCase(java.util.Locale.ROOT)),
				Txt.s("wheel.disguise.does", "Turn into that block. Tap crouch to lock onto the grid."), null, item == Items.AIR ? icon(Items.GRASS_BLOCK) : new ItemStack(item),
				() -> NanoInput.send(new NanoPayloads.Disguise(pos)));
		}
		return new Slot(Txt.s("wheel.copy", "Copy"), Txt.s("wheel.copy.does", "Look at a mob, a player or a block to copy it."),
			Txt.s("wheel.copy.why_not", "Look at a mob, a player or a block"),
			icon(Items.PLAYER_HEAD), use);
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
	/** How to do it without the wheel: (1.16.0) its own key first (one press), else its gesture if that's on. */
	private static @Nullable String quick(final int gesture, final String gestureText, final KeyMapping own) {
		if (!own.isUnbound()) {
			return press(own);
		}
		return NanoSettings.gesture(gesture) ? gestureText : null;
	}

	/** "press H", or null if the key isn't set. */
	private static @Nullable String press(final KeyMapping own) {
		return own.isUnbound() ? null : Txt.s("guide.press", "press %s", key(own));
	}

	private static ItemStack icon(final Item item) {
		return new ItemStack(item);
	}

	private static void act(final int action) {
		NanoInput.send(new NanoPayloads.Action(action));
	}
}
