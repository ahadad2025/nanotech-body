package nanotechbody.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import nanotechbody.Txt;
import nanotechbody.base.BaseItems;
import nanotechbody.bloom.Bloom;
import nanotechbody.client.base.BaseScreen;
import nanotechbody.client.base.ClientDomes;
import nanotechbody.client.look.FirstSteps;
import nanotechbody.client.look.ListenLook;
import nanotechbody.client.look.MarkerLook;
import nanotechbody.client.look.ScanPulse;
import nanotechbody.client.look.SentryView;
import nanotechbody.client.look.SwarmShotLook;
import nanotechbody.client.pickup.PickupScreen;
import nanotechbody.client.water.WaterClient;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.DecoyRules;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.FormRules;
import nanotechbody.form.FormSwitch;
import nanotechbody.form.GrappleRules;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.KineticRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.NanoUse;
import nanotechbody.form.RiptideRules;
import nanotechbody.form.SizeRules;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.SuitEnchants.Part;
import nanotechbody.form.SwarmShotRules;
import nanotechbody.form.Upgrades;
import nanotechbody.form.Upgrades.Track;
import nanotechbody.item.NanoItems;
import nanotechbody.lost.StepBack;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import nanotechbody.server.SuitEnchanting;
import nanotechbody.server.UpgradeServer;
import nanotechbody.water.HeldWater;
import nanotechbody.water.WaterRules;
import nanotechbody.water.WaterShape;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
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
import org.joml.Vector2i;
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
		@Nullable Boolean lit, @Nullable String note, boolean lent, @Nullable String tag, @Nullable String id, int spot) {
		Slot(final String name, final String does, final @Nullable String whyNot, final ItemStack icon, final Runnable use,
			final @Nullable String shortcut, final @Nullable Boolean lit, final @Nullable String note, final boolean lent, final @Nullable String tag,
			final @Nullable String id) {
			this(name, does, whyNot, icon, use, shortcut, lit, note, lent, tag, id, 0);
		}

		Slot(final String name, final String does, final @Nullable String whyNot, final ItemStack icon, final Runnable use,
			final @Nullable String shortcut, final @Nullable Boolean lit, final @Nullable String note, final boolean lent, final @Nullable String tag) {
			this(name, does, whyNot, icon, use, shortcut, lit, note, lent, tag, null);
		}

		/** (1.18.0) The same, on this page and at this place on it: a Page's group plus its order there (see PAGES). */
		Slot at(final int place) {
			return new Slot(this.name, this.does, this.whyNot, this.icon, this.use, this.shortcut, this.lit, this.note, this.lent, this.tag, this.id, place);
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
			return new Slot(this.name, this.does, this.whyNot, this.icon, this.use, this.shortcut, this.lit, this.note, this.lent, this.tag, value, this.spot);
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
			return new Slot(this.name, this.does, this.whyNot, this.icon, this.use, how, this.lit, this.note, this.lent, this.tag, this.id, this.spot);
		}

		/** The same, but not usable right now, for this reason. */
		Slot blocked(final String why) {
			return new Slot(this.name, this.does, why, this.icon, this.use, this.shortcut, this.lit, this.note, false, this.tag, this.id, this.spot);
		}

		/** The same, with a short label under its box (1.9.0: the switches on the Inside you page, which are easy to miss). */
		Slot tagged(final String label) {
			return new Slot(this.name, this.does, this.whyNot, this.icon, this.use, this.shortcut, this.lit, this.note, this.lent, label, this.id, this.spot);
		}
	}

	/** One page of the wheel: your powers, what's inside you, or the suit enchantments on one part of you. */
	record Tab(String title, List<Slot> slots, SuitEnchants.@Nullable Part part, boolean inside, ItemStack icon) {
		Tab(final String title, final List<Slot> slots, final SuitEnchants.@Nullable Part part) {
			this(title, slots, part, false, ItemStack.EMPTY);
		}
	}

	/**
	 * (1.18.0) The pages, in the order a scroll goes round them: each a group of things that go together, never more
	 * than MOST on one (more go on a second page). A slot's place (Slot.at) is its group plus where in the group it sits,
	 * so each one keeps its spot, and a power's "back" slot (Stand up, Thrusters off) takes the place of the power.
	 */
	private record Page(int group, String key, String title, Item icon, boolean inside) {
	}

	static final int MOVE = 100;
	static final int BODY = 200;
	static final int FIGHT = 300;
	static final int EXPLORE = 400;
	static final int WATER = 500;
	static final int TOOLS = 600;
	static final int WEAPONS = 700;
	static final int GEAR = 800;
	static final int INSIDE = 900;
	static final int NANITES = 1000;
	static final int UPGRADES = 1100;
	private static final List<Page> PAGES = List.of(
		new Page(MOVE, "wheel.page.move", "Move", Items.FEATHER, false),
		new Page(BODY, "wheel.page.body", "Body", Items.PLAYER_HEAD, false),
		new Page(FIGHT, "wheel.page.fight", "Fight", Items.IRON_SWORD, false),
		new Page(EXPLORE, "wheel.page.world", "World", Items.COMPASS, false),
		new Page(WATER, "wheel.page.water", "Water", Items.WATER_BUCKET, false),
		new Page(INSIDE, "wheel.tab.inside", "Inside you", Items.BUNDLE, true),
		new Page(TOOLS, "wheel.page.tools", "Tools", Items.IRON_PICKAXE, true),
		new Page(WEAPONS, "wheel.page.weapons", "Weapons", Items.TRIDENT, true),
		new Page(GEAR, "wheel.page.gear", "Gear", Items.ELYTRA, true),
		new Page(NANITES, "wheel.page.nanites", "Nanites", nanotechbody.item.NanoItems.NANITES, true),
		new Page(UPGRADES, "wheel.page.upgrades", "Upgrades", Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, true));
	/** The most slots on one page (eight: one for each way you can point, easy to hit without looking). */
	static final int MOST = 8;

	/** How far past a slot's box the pointer still counts as on it (GUI pixels). */
	private static final int HOVER_MARGIN = 3;
	/** A tap shorter than this (ticks) leaves the wheel open; held longer and let go pointing at nothing, it closes. */
	private static final int TAP = 8;
	/** A tap this short (a quarter of a second) pointing at nothing repeats the last power picked (1.9.0). */
	private static final int REPEAT_TAP = 5;
	private static final int SLOT = 26;
	/** (1.18.0) The game's own slot and its pick frame (the game mode switcher's), so the wheel looks like the game's. */
	private static final net.minecraft.resources.Identifier SLOT_SPRITE = net.minecraft.resources.Identifier.withDefaultNamespace("gamemode_switcher/slot");
	private static final net.minecraft.resources.Identifier PICKED_SPRITE = net.minecraft.resources.Identifier.withDefaultNamespace("gamemode_switcher/selection");
	/** The pages' icons along the top: each box's size, and where the row starts. */
	private static final int TAB = 20;
	private static final int TAB_HIGH = 22;
	private static final int TABS_TOP = 4;
	/** The room between the runs of pages along the top (your powers, what's inside you, the suit's enchantments). */
	private static final int GROUP_GAP = 6;
	/** The hotbar's picture, for the pages along the top, and its frame for the page showing. */
	private static final net.minecraft.resources.Identifier HOTBAR = net.minecraft.resources.Identifier.withDefaultNamespace("hud/hotbar");
	private static final net.minecraft.resources.Identifier PAGE_SPRITE = net.minecraft.resources.Identifier.withDefaultNamespace("hud/hotbar_selection");
	/** Room kept clear at the bottom for the hotbar, the hearts and the armor (GUI pixels). */
	private static final int HUD_ROOM = 50;
	private static final int AQUA = 0xFF7FE8FF;
	/** The light on something lent by a thing inside you (not the suit's own to switch). */
	private static final int LENT = 0xFFC8B0FF;

	private List<Tab> tabs;
	private int tab;
	private List<Slot> slots;
	private int hovered = -1;
	/** The page whose box along the top the pointer is on (-1: none). */
	private int hoveredTab = -1;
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
			NanoInput.label(Txt.s("wheel.all_off", "Every power is switched off (press %s)", NanoInput.keyName(NanoInput.MENU_KEY)));
			return;
		}
		minecraft.gui.setScreen(new PowerWheel(tabs));
		if (!NanoSettings.wheelUsed) {
			NanoSettings.wheelUsed = true;
			NanoSettings.save();
		}
	}

	/** Opens the wheel on what's inside you (crouch + the suit key with empty hands): the first of those pages. */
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
		// what you can do changes as you go (you land, you're charged up, the decoy comes back, an enchantment goes on): the
		// same page stays up (or, if it's gone, the one that's now in its place)
		final String showing = this.tabs.get(this.tab).title();
		final int was = this.tab;
		this.tabs = tabsFor(player);
		if (this.tabs.isEmpty()) {
			this.onClose();
			return;
		}
		this.tab = Math.min(was, this.tabs.size() - 1);
		for (int i = 0; i < this.tabs.size(); i++) {
			if (this.tabs.get(i).title().equals(showing)) {
				this.tab = i;
			}
		}
		this.slots = this.tabs.get(this.tab).slots();
		if (this.hovered >= this.slots.size()) {
			this.hovered = -1;
		}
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
		NanoInput.label(Txt.s("wheel.repeat_not_now", "Can't do that here (hold %s for the power wheel)", NanoInput.keyName(NanoInput.WHEEL_KEY)));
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
		if (index >= 0 && stays(this.slots.get(index))) {
			// a switch, or something inside you: do it and stay open, to do another
			this.useHere(this.slots.get(index));
			return true;
		}
		this.choose(index);
		return true;
	}

	/** Uses a slot and keeps the wheel open (or says why it can't be used right now). */
	private void useHere(final Slot slot) {
		if (slot.whyNot() != null) {
			NanoInput.label(slot.whyNot());
		} else {
			slot.use().run();
		}
	}

	/**
	 * Whether a click on it leaves the wheel open: a switch (to flip another), something inside you (to take out another), a
	 * choice that goes round (the right- and left-click ones), an upgrade (to feed it again). A power closes it.
	 */
	private static boolean stays(final Slot slot) {
		final int group = slot.spot() / 100 * 100;
		return slot.lit() != null || group == INSIDE || group == TOOLS || group == WEAPONS || group == UPGRADES
			|| group == GEAR && slot.spot() % 2 == 0 || slot.spot() == NANITES + 1 || slot.spot() == NANITES + 2;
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
			if (!NanoSettings.wheelTurned) {
				NanoSettings.wheelTurned = true;
				NanoSettings.save();
			}
			if (this.minecraft != null && this.minecraft.player != null) {
				this.minecraft.player.playSound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 0.25F, 1.6F);
			}
		}
	}

	/** Which run of boxes along the top a page sits in: your powers (0), what's inside you (1), the suit's enchantments (2). */
	private int group(final int page) {
		final Tab one = this.tabs.get(page);
		return one.part() != null ? 2 : one.inside() ? 1 : 0;
	}

	/**
	 * The pages along the top, a row of boxes like the hotbar (one run for each group, a little apart): where each page's
	 * box is (its left edge and top), for drawing and clicking. None when there's only the one page.
	 */
	private int[][] tabBoxes() {
		final int count = this.tabs.size();
		final int[][] boxes = new int[count][];
		if (count < 2) {
			return boxes;
		}
		int total = count * TAB + 2;
		for (int i = 1; i < count; i++) {
			if (this.group(i) != this.group(i - 1)) {
				total += GROUP_GAP + 2;
			}
		}
		int x = this.width / 2 - total / 2 + 1;
		for (int i = 0; i < count; i++) {
			if (i > 0 && this.group(i) != this.group(i - 1)) {
				x += GROUP_GAP + 2;
			}
			boxes[i] = new int[] {x, TABS_TOP};
			x += TAB;
		}
		return boxes;
	}

	private int tabAt(final double mouseX, final double mouseY) {
		final int[][] boxes = this.tabBoxes();
		for (int i = 0; i < boxes.length; i++) {
			if (boxes[i] != null && mouseX >= boxes[i][0] && mouseX < boxes[i][0] + TAB && mouseY >= boxes[i][1] && mouseY < boxes[i][1] + TAB_HIGH) {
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

	/** The names on the wheel's page right now, clockwise from the top (for tests). */
	public List<String> names() {
		return this.slots.stream().map(Slot::name).toList();
	}

	/** The names on every page (for tests). */
	public List<String> allNames() {
		return this.tabs.stream().flatMap(one -> one.slots().stream()).map(Slot::name).toList();
	}

	/** The powers' names, from every page that has them: Move, Body, Fight, World and Water (for tests). */
	public List<String> powerNames() {
		return this.tabs.stream().flatMap(one -> one.slots().stream()).filter(slot -> slot.spot() >= MOVE && slot.spot() < WATER + 100)
			.map(Slot::name).toList();
	}

	/** The slots on every page that can't be picked right now, each as "name (why)" (for tests). */
	public List<String> greyed() {
		return this.tabs.stream().flatMap(one -> one.slots().stream()).filter(slot -> slot.whyNot() != null)
			.map(slot -> slot.name() + " (" + slot.whyNot() + ")").toList();
	}

	/** The pages' names (for tests). */
	public List<String> tabNames() {
		return this.tabs.stream().map(Tab::title).toList();
	}

	/** The page showing now (for tests). */
	public String tabName() {
		return this.tabs.get(this.tab).title();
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

	/** Shows the page the slot with this name is on (this one if it's here), and says where on it it is (-1: on none). */
	private int find(final String name) {
		for (int pass = 0; pass < 2; pass++) {
			for (int page = 0; page < this.tabs.size(); page++) {
				if ((pass == 0) != (page == this.tab)) {
					continue;
				}
				final List<Slot> on = this.tabs.get(page).slots();
				for (int i = 0; i < on.size(); i++) {
					if (on.get(i).name().equals(name)) {
						this.showTab(page);
						return i;
					}
				}
			}
		}
		return -1;
	}

	/** Picks the slot with this name the way a click does, turning to its page first (for tests). */
	public boolean click(final String name) {
		final int index = this.find(name);
		if (index < 0) {
			return false;
		}
		if (stays(this.slots.get(index))) {
			this.useHere(this.slots.get(index));
		} else {
			this.choose(index);
		}
		return true;
	}

	/** What the slot with this name says it does, and why it can't be picked if it can't, on whatever page it is (for tests). */
	public @Nullable String describe(final String name) {
		for (int pass = 0; pass < 2; pass++) {
			for (int page = 0; page < this.tabs.size(); page++) {
				if ((pass == 0) != (page == this.tab)) {
					continue;
				}
				for (Slot slot : this.tabs.get(page).slots()) {
					if (slot.name().equals(name)) {
						return slot.does() + (slot.note() != null ? " " + slot.note() : "") + (slot.whyNot() != null ? " [" + slot.whyNot() + "]" : "");
					}
				}
			}
		}
		return null;
	}

	/** Where the slot with this name sits on screen (GUI pixels), turning to its page first; null if it's on none (for tests). */
	public int @Nullable [] slotCenter(final String name) {
		final int index = this.find(name);
		return index < 0 ? null : this.place(index, this.slots.size(), this.radius());
	}

	/**
	 * The slot the pointer is on (its box, or just around it), or -1 if it's on none: in the middle, between them or out
	 * past them, letting go uses nothing. (Before 1.9.0 it was whichever slot lay in the pointer's direction, however far
	 * off.)
	 */
	private int pointedAt(final double mouseX, final double mouseY) {
		final int count = this.slots.size();
		final double reach = SLOT / 2.0 + HOVER_MARGIN;
		int best = -1;
		double bestDistance = Double.MAX_VALUE;
		for (int i = 0; i < count; i++) {
			final int[] at = this.place(i, count, this.radius());
			final double dx = Math.abs(mouseX - at[0]);
			final double dy = Math.abs(mouseY - at[1]);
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
		return this.place(index, this.slots.size(), this.radius());
	}

	/** (For the checks) the short labels the switches on this page had under them (now only said when you point at one). */
	public List<String> tags() {
		final List<String> tags = new ArrayList<>();
		for (Slot slot : this.slots) {
			if (slot.tag() != null) {
				tags.add(slot.tag());
			}
		}
		return tags;
	}

	/** The ring's room: under the pages along the top and their name, and above the hotbar, hearts and armor. */
	private int top() {
		return TABS_TOP + TAB_HIGH + 16;
	}

	private int bottom() {
		return this.height - (this.height >= 200 ? HUD_ROOM : 30);
	}

	private int centerY() {
		return (this.top() + this.bottom()) / 2;
	}

	/** The ring's radius: as big as its room allows, up to a comfortable size (the slots' middles, GUI pixels). */
	private int radius() {
		final int room = Math.min((this.bottom() - this.top()) / 2, this.width / 2 - 8) - SLOT / 2 - 2;
		return Math.max(40, Math.min(72, room));
	}

	/** Where slot i of count sits on a ring of this radius: its middle, clockwise from the top. */
	private int[] place(final int index, final int count, final double radius) {
		final double angle = -Math.PI / 2.0 + Math.PI * 2.0 * index / Math.max(1, count);
		return new int[] {this.width / 2 + (int) Math.round(Math.cos(angle) * radius), this.centerY() + (int) Math.round(Math.sin(angle) * radius)};
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float a) {
		graphics.fill(0, 0, this.width, this.height, 0x28000000);
		this.minecraft.gui.hud.extractDeferredSubtitles();
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float a) {
		this.hoveredTab = this.tabAt(mouseX, mouseY);
		final int under = this.hoveredTab >= 0 ? -1 : this.pointedAt(mouseX, mouseY);
		if (under >= 0 || !NanoSettings.wheelKeepsPick) {
			this.hovered = under;
		} else if (Math.hypot(mouseX - this.width / 2.0, mouseY - this.centerY()) < this.radius() - SLOT) {
			// ("Wheel keeps your pick": off a power it stays picked, unless you go back to the middle)
			this.hovered = -1;
		}
		this.extractPages(graphics);
		// the ring: the game's own slots (the ones its game mode switcher uses), opening out from the middle in a tenth of a
		// second
		final int count = this.slots.size();
		final float open = Math.min(1.0F, (this.ticks + a) / 2.0F);
		final double radius = this.radius() * (0.72 + 0.28 * (1.0 - (1.0 - open) * (1.0 - open)));
		final int[][] at = new int[count][];
		for (int i = 0; i < count; i++) {
			at[i] = this.place(i, count, radius);
			sprite(graphics, SLOT_SPRITE, at[i][0] - SLOT / 2, at[i][1] - SLOT / 2, SLOT, SLOT);
		}
		for (int i = 0; i < count; i++) {
			graphics.item(this.slots.get(i).icon(), at[i][0] - 8, at[i][1] - 8);
			graphics.itemDecorations(this.font, this.slots.get(i).icon(), at[i][0] - 8, at[i][1] - 8);
		}
		graphics.nextStratum();
		for (int i = 0; i < count; i++) {
			final Slot slot = this.slots.get(i);
			final int x = at[i][0] - SLOT / 2;
			final int y = at[i][1] - SLOT / 2;
			// dimmed: it won't work right now (darker), or it's a switch that's off
			if (slot.whyNot() != null || Boolean.FALSE.equals(slot.lit())) {
				graphics.fill(x + 3, y + 3, x + SLOT - 3, y + SLOT - 3, slot.whyNot() != null ? 0xB0141414 : 0x88141414);
			}
			// on: a little light in the corner (lilac: lent by something inside)
			if (Boolean.TRUE.equals(slot.lit())) {
				graphics.fill(x + SLOT - 7, y + 4, x + SLOT - 4, y + 7, slot.lent() ? LENT : AQUA);
			}
			if (i == this.hovered) {
				sprite(graphics, PICKED_SPRITE, x, y, SLOT, SLOT);
			}
		}
		this.extractMiddle(graphics, at);
	}

	/** The pages along the top, like a second hotbar: each page's picture, the one showing framed, and its name under them. */
	private void extractPages(final GuiGraphicsExtractor graphics) {
		final int[][] boxes = this.tabBoxes();
		final int nameY = TABS_TOP + TAB_HIGH + 4;
		if (this.tabs.size() > 1) {
			int first = 0;
			while (first < boxes.length) {
				int last = first;
				while (last + 1 < boxes.length && this.group(last + 1) == this.group(first)) {
					last++;
				}
				spritePart(graphics, HOTBAR, 0, boxes[first][0] - 1, 1);
				for (int i = first; i <= last; i++) {
					spritePart(graphics, HOTBAR, 1, boxes[i][0], TAB);
				}
				spritePart(graphics, HOTBAR, 181, boxes[last][0] + TAB, 1);
				first = last + 1;
			}
			for (int i = 0; i < boxes.length; i++) {
				graphics.item(this.tabs.get(i).icon(), boxes[i][0] + 2, boxes[i][1] + 3);
			}
			graphics.nextStratum();
			if (this.hoveredTab >= 0 && this.hoveredTab != this.tab) {
				graphics.fill(boxes[this.hoveredTab][0] + 2, boxes[this.hoveredTab][1] + 3, boxes[this.hoveredTab][0] + 18, boxes[this.hoveredTab][1] + 19, 0x50FFFFFF);
			}
			sprite(graphics, PAGE_SPRITE, boxes[this.tab][0] - 2, boxes[this.tab][1] - 1, 24, 23);
		}
		// the page's name (or, pointing at another page's box, that one's)
		final boolean other = this.hoveredTab >= 0 && this.hoveredTab != this.tab;
		final String name = this.tabs.get(other ? this.hoveredTab : this.tab).title();
		graphics.centeredText(this.font, name, this.width / 2, this.tabs.size() > 1 ? nameY : TABS_TOP + 4, other ? 0xFFB8C4CC : 0xFFFFFFFF);
	}

	/**
	 * The middle of the ring: what you point at (its name, and whether it's on, or why it can't be used right now), else how
	 * the page works. What a slot does shows beside it, in the game's own tooltip, on the outside of the ring.
	 */
	private void extractMiddle(final GuiGraphicsExtractor graphics, final int[][] at) {
		final int cx = this.width / 2;
		final int cy = this.centerY();
		final int wide = Math.max(60, Math.min(128, 2 * (this.radius() - SLOT / 2) - 12));
		final List<String> lines = new ArrayList<>();
		final List<Integer> colors = new ArrayList<>();
		final Tab page = this.tabs.get(this.tab);
		if (this.hovered >= 0 && this.hovered < this.slots.size()) {
			final Slot slot = this.slots.get(this.hovered);
			this.say(lines, colors, slot.name(), slot.whyNot() == null && !Boolean.FALSE.equals(slot.lit()) ? AQUA : 0xFFD0D0D0, wide, 2);
			if (slot.whyNot() != null) {
				this.say(lines, colors, slot.whyNot(), 0xFFFFB0B0, wide, 3);
			} else if (slot.lit() != null) {
				this.say(lines, colors, slot.lent() ? Txt.s("wheel.lent", "Lent") : Boolean.TRUE.equals(slot.lit()) ? Txt.s("wheel.on", "On") : Txt.s("wheel.off", "Off"),
					slot.lent() ? LENT : Boolean.TRUE.equals(slot.lit()) ? AQUA : 0xFFA0A0A0, wide, 1);
			}
			this.tooltip(graphics, slot, at[this.hovered]);
		} else {
			final String key = NanoInput.keyName(NanoInput.WHEEL_KEY);
			final int group = page.slots().isEmpty() ? 0 : page.slots().get(0).spot() / 100 * 100;
			final String how;
			if (page.part() != null) {
				how = this.held ? Txt.s("wheel.how_switch_held", "Point at one and let go of %s to switch it on or off", key)
					: Txt.s("wheel.how_switch_click", "Click one to switch it on or off");
			} else if (group == INSIDE || group == TOOLS || group == WEAPONS || group == GEAR) {
				how = this.held ? Txt.s("wheel.inside.how_held", "Point at one and let go of %s to take it out", key)
					: Txt.s("wheel.inside.how_click", "Click one to take it out");
			} else if (group == UPGRADES) {
				how = this.held ? Txt.s("wheel.upgrade.how_held", "Point at one and let go of %s to feed it", key)
					: Txt.s("wheel.upgrade.how_click", "Click one to feed it");
			} else {
				how = this.held ? Txt.s("wheel.how_use_held", "Point at one and let go of %s to use it", key)
					: Txt.s("wheel.how_use_click", "Click one, or press %s again to close", key);
			}
			this.say(lines, colors, how, 0xFFFFFFFF, wide, 4);
			final String about = page.part() != null ? partWhere(page.part())
				: group == INSIDE || group == TOOLS || group == WEAPONS || group == GEAR ? insideSummary(this.minecraft.player) : null;
			if (about != null && !about.isEmpty()) {
				this.say(lines, colors, about, 0xFFB8C4CC, wide, 3);
			}
			if (this.tabs.size() > 1 && !NanoSettings.wheelTurned) {
				// (until you've turned a page once)
				this.say(lines, colors, Txt.s("wheel.more_pages", "Scroll for more pages"), 0xFF8A98A0, wide, 2);
			}
		}
		final int lineHeight = this.font.lineHeight + 1;
		int textWide = 0;
		for (String line : lines) {
			textWide = Math.max(textWide, this.font.width(line));
		}
		int y = cy - lineHeight * lines.size() / 2;
		graphics.fill(cx - textWide / 2 - 4, y - 3, cx + textWide / 2 + 4, y + lineHeight * lines.size() + 1, 0x88000000);
		for (int i = 0; i < lines.size(); i++) {
			graphics.centeredText(this.font, lines.get(i), cx, y, colors.get(i));
			y += lineHeight;
		}
	}

	/** Adds text to the middle, wrapped to fit, cut short (with "...") past a few lines. */
	private void say(final List<String> lines, final List<Integer> colors, final String text, final int color, final int wide, final int most) {
		final List<String> wrapped = new ArrayList<>();
		for (FormattedCharSequence line : this.font.split(Component.literal(text), wide)) {
			final StringBuilder plain = new StringBuilder();
			line.accept((index, style, codePoint) -> {
				plain.appendCodePoint(codePoint);
				return true;
			});
			wrapped.add(plain.toString().strip());
		}
		if (wrapped.size() > most) {
			String last = wrapped.get(most - 1);
			while (!last.isEmpty() && this.font.width(last + "...") > wide) {
				last = last.substring(0, last.length() - 1);
			}
			wrapped.subList(most - 1, wrapped.size()).clear();
			wrapped.add(last.strip() + "...");
		}
		for (String line : wrapped) {
			lines.add(line);
			colors.add(color);
		}
	}

	/**
	 * What the slot you point at does, in the game's own tooltip beside it: on the outside of the ring (to its right, or its
	 * left for the slots on the left), so it never covers the others.
	 */
	private void tooltip(final GuiGraphicsExtractor graphics, final Slot slot, final int[] where) {
		final int beside = this.width / 2 - this.radius() - SLOT / 2 - 16;
		final int wide = Math.max(110, Math.min(190, beside));
		final List<FormattedCharSequence> lines = new ArrayList<>(this.font.split(Component.literal(slot.does()).withColor(0xE0E0E0), wide));
		if (slot.note() != null) {
			lines.addAll(this.font.split(Component.literal(slot.note()).withColor(slot.lent() ? 0xC8B0FF : Boolean.TRUE.equals(slot.lit()) ? 0x7FE8FF
				: slot.lit() != null ? 0xA8B4BC : 0x7FE8FF), wide));
		}
		if (slot.shortcut() != null) {
			lines.addAll(this.font.split(Txt.t("wheel.quick_way", "Quick way: %s", slot.shortcut()).withColor(0x9AA8B0), wide));
		}
		if (lines.isEmpty()) {
			return;
		}
		final boolean right = where[0] >= this.width / 2;
		final int edge = right ? where[0] + SLOT / 2 + 9 : where[0] - SLOT / 2 - 9;
		graphics.setTooltipForNextFrame(this.font, lines, (screenWide, screenHigh, x, y, w, h) -> {
			int left = right ? edge : edge - w;
			left = Math.max(4, Math.min(screenWide - w - 4, left));
			final int top = Math.max(4, Math.min(screenHigh - h - 4, where[1] - h / 2));
			return new org.joml.Vector2i(left, top);
		}, where[0], where[1], false);
	}

	/** Draws one of the game's own GUI pictures. */
	private static void sprite(final GuiGraphicsExtractor graphics, final net.minecraft.resources.Identifier sprite, final int x, final int y,
		final int w, final int h) {
		graphics.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h);
	}

	/** Draws a strip of the hotbar's picture (from u, w wide, all 22 high) at x along the top. */
	private static void spritePart(final GuiGraphicsExtractor graphics, final net.minecraft.resources.Identifier sprite, final int u, final int x, final int w) {
		graphics.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, sprite, 182, 22, u, 0, x, TABS_TOP, w, TAB_HIGH);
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

	/**
	 * The wheel's pages: your powers, a page for each kind (moving, your body, fighting, the world around you, water you
	 * hold), then what's inside you, then the suit's enchantments, a page for each part of you that has some. Never more than
	 * MOST on a page: more make a second page.
	 */
	static List<Tab> tabsFor(final LocalPlayer player) {
		final boolean absorbed = NanoAttachments.get(player).absorbed();
		final List<Slot> all = new ArrayList<>(slotsFor(player));
		if (absorbed) {
			all.addAll(insideSlots(player));
		}
		final List<Tab> tabs = new ArrayList<>();
		for (Page page : PAGES) {
			final List<Slot> mine = new ArrayList<>();
			for (Slot slot : all) {
				final int group = slot.spot() < MOVE ? EXPLORE : slot.spot() / 100 * 100;
				if (group == page.group()) {
					mine.add(slot);
				}
			}
			mine.sort(java.util.Comparator.comparingInt(slot -> slot.spot() % 100));
			addPages(tabs, Txt.s(page.key(), page.title()), mine, null, page.inside(), new ItemStack(page.icon()));
		}
		if (absorbed) {
			for (SuitEnchants.Part part : SuitEnchants.Part.values()) {
				final ItemStack icon = new ItemStack(switch (part) {
					case ARMOR -> Items.DIAMOND_CHESTPLATE;
					case HANDS -> Items.DIAMOND_AXE;
					case LANDING -> Items.DIAMOND_BOOTS;
					case BLAST -> Items.WIND_CHARGE;
				});
				icon.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
				addPages(tabs, part.title(), enchantSlots(player, part), part, false, icon);
			}
		}
		return tabs;
	}

	/** A group's pages: one, or (past MOST) as many as it takes, shared out evenly ("Hands", "Hands 2"). */
	private static void addPages(final List<Tab> tabs, final String title, final List<Slot> slots, final SuitEnchants.@Nullable Part part,
		final boolean inside, final ItemStack icon) {
		final int pages = (slots.size() + MOST - 1) / MOST;
		for (int i = 0; i < pages; i++) {
			final List<Slot> some = List.copyOf(slots.subList(slots.size() * i / pages, slots.size() * (i + 1) / pages));
			tabs.add(new Tab(i == 0 ? title : title + " " + (i + 1), some, part, inside, icon));
		}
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
			final boolean switched = part == SuitEnchants.Part.HANDS && all.getLevel(enchantment) <= 0; // (1.33.4: a switch of its own)
			slots.add(new Slot(Enchantment.getFullname(enchantment, level).getString(), SuitEnchants.does(enchantment), null, enchantIcon(enchantment, true),
				switched ? () -> NanoInput.send(new NanoPayloads.SuitEnchant(enchantment, false)) : () -> NanoInput.label(Txt.s("wheel.enchant_lent.stop", "It's your %s's: take it out of your nanites to stop it", from)), null, true,
				Txt.s("wheel.enchant_lent", "Lent by your %s while it's inside you.", from) + (switched ? " " + Txt.s("wheel.enchant_on", "On: pick it to switch it off.") : ""), true));
		}
		// (1.33.4) what else your tools bring to your hand: what's switched off, and Silk Touch and Fortune of a tool you carry, which the hand copies
		if (part == SuitEnchants.Part.HANDS) {
			for (Holder<Enchantment> enchantment : SuitEnchants.alsoOnHand(player)) {
				final ItemStack tool = SuitEnchants.from(player, enchantment);
				final boolean on = !SuitEnchants.isToolOff(player, enchantment);
				final boolean inside = !SuitEnchants.lender(player, enchantment).isEmpty();
				final String whose = tool.getHoverName().getString();
				slots.add(new Slot(Enchantment.getFullname(enchantment, Math.max(1, SuitEnchants.of(tool).getLevel(enchantment))).getString(), SuitEnchants.does(enchantment), null,
					enchantIcon(enchantment, on), () -> NanoInput.send(new NanoPayloads.SuitEnchant(enchantment, !on)), null, on,
					(inside ? Txt.s("wheel.enchant_lent", "Lent by your %s while it's inside you.", whose) : Txt.s("wheel.enchant_copied", "Copied from the %s you carry.", whose)) + " "
						+ (on ? Txt.s("wheel.enchant_on", "On: pick it to switch it off.") : Txt.s("wheel.enchant_off", "Off: pick it to switch it on.")), on && inside));
			}
		}
		return slots;
	}

	/**
	 * What's inside you: each thing inside (pick it to take it out; 1.18.0: on a page of its kind when they don't all fit on
	 * one), the pocket and the lightning rod's switch beside the things they go with, your nanites' switches (what an empty
	 * hand's clicks do, junk, keeping items), and the upgrades.
	 */
	static List<PowerWheel.Slot> insideSlots(final LocalPlayer player) {
		List<PowerWheel.Slot> slots = new ArrayList<>();
		Inside inside = Inside.of(player);
		int things = 0;

		for (InsideKind kind : InsideKind.values()) {
			things += inside.get(kind).isEmpty() ? 0 : 1;
		}

		boolean split = things
				+ (inside.get(InsideKind.SHULKER_BOX).isEmpty() ? 0 : 1)
				+ (inside.get(InsideKind.LIGHTNING_ROD).isEmpty() ? 0 : 1)
				+ (inside.get(InsideKind.HEAT).isEmpty() ? 0 : 1)
			> 8;

		for (InsideKind kind : InsideKind.values()) {
			ItemStack stack = inside.get(kind);
			if (!stack.isEmpty()) {
				put(
					slots,
					insidePlace(kind, split, 0),
					new PowerWheel.Slot(
						stack.getHoverName().getString(),
						Txt.s("wheel.inside.take_out", "Pick it to take it out (into your hand if it's empty).", new Object[0]),
						null,
						stack.copy(),
						() -> NanoInput.send(new NanoPayloads.InsideAct(0, kind.ordinal())),
						null,
						null,
						wearLine(stack)
					)
				);
			}
		}

		if (slots.isEmpty()) {
			put(
				slots,
				900,
				new PowerWheel.Slot(Txt.s("wheel.inside.nothing", "Nothing inside yet", new Object[0]), howToTakeIn(), null, icon(Items.SHULKER_SHELL), () -> {})
			);
		}

		if (!inside.get(InsideKind.SHULKER_BOX).isEmpty()) {
			put(
				slots,
				insidePlace(InsideKind.SHULKER_BOX, split, 1),
				new PowerWheel.Slot(
						Txt.s("wheel.inside.pocket", "Open the pocket", new Object[0]),
						Txt.s(
							"wheel.inside.pocket.does",
							"The shulker box inside you is a pocket: its 27 slots open above your inventory, shift-click both ways. (Your inventory has a button for it too.)",
							new Object[0]
						),
						null,
						inside.get(InsideKind.SHULKER_BOX).copy(),
						() -> NanoInput.send(new NanoPayloads.InsideAct(5, 0))
					)
					.tagged(Txt.s("wheel.inside.tag.pocket", "Pocket", new Object[0]))
			);
		}

		List<Integer> choices = new ArrayList<>();

		for (int choice : NanoUse.CHOICES) {
			InsideKind kind = NanoUse.kind(choice);
			if (kind == null || !inside.get(kind).isEmpty()) {
				choices.add(choice);
			}
		}

		if (choices.size() > 1) {
			int now = NanoUse.choice(player);
			int next = choices.get((Math.max(0, choices.indexOf(now)) + 1) % choices.size());
			InsideKind kind = NanoUse.kind(now);
			put(
				slots,
				1001,
				new PowerWheel.Slot(
						rightClickName(now),
						rightClickDoes(now),
						null,
						kind == null ? icon(Items.LEAD) : inside.get(kind).copy(),
						() -> NanoInput.send(new NanoPayloads.InsideAct(2, next)),
						null,
						null,
						Txt.s("wheel.inside.right_click.next", "Pick it to switch to %s.", new Object[]{rightClickShort(next)})
					)
					.tagged(Txt.s("wheel.inside.tag.right_click", "Right-click", new Object[0]))
			);
		}

		if (!inside.get(InsideKind.SPEAR).isEmpty()) {
			boolean jab = inside.leftClick() != 1;
			put(
				slots,
				1002,
				new PowerWheel.Slot(
						jab
							? Txt.s("wheel.inside.left_click.spear", "Left-click: spear jab", new Object[0])
							: Txt.s("wheel.inside.left_click.blade", "Left-click: blade", new Object[0]),
						jab
							? Txt.s(
								"wheel.inside.left_click.spear.does",
								"Your empty hand's left-click jabs with the spear inside you: it reaches farther (but not right up close), goes through everything in a line, and its Lunge pushes you forward. A click at a block still digs it.",
								new Object[0]
							)
							: Txt.s("wheel.inside.left_click.blade.does", "Your empty hand's left-click swings the blade, as with no spear inside.", new Object[0]),
						null,
						jab ? inside.get(InsideKind.SPEAR).copy() : icon(Items.IRON_SWORD),
						() -> NanoInput.send(new NanoPayloads.InsideAct(4, jab ? 1 : 0)),
						null,
						null,
						Txt.s(
							"wheel.inside.right_click.next",
							"Pick it to switch to %s.",
							new Object[]{
								jab
									? Txt.s("wheel.inside.left_click.short.blade", "the blade", new Object[0])
									: Txt.s("wheel.inside.left_click.short.spear", "the spear jab", new Object[0])
							}
						)
					)
					.tagged(Txt.s("wheel.inside.tag.left_click", "Left-click", new Object[0]))
			);
		}

		boolean eating = NanoAttachments.get(player).switchedOn(68719476736L);
		put(
			slots,
			1003,
			new PowerWheel.Slot(
					Txt.s("wheel.inside.junk", "Eat junk", new Object[0]),
					Txt.s(
						"wheel.inside.junk.does",
						"You keep one stack of each kind of junk; what you pick up past that, your nanites eat (cobblestone, dirt, gravel and such).",
						new Object[0]
					),
					null,
					icon(Items.COBBLESTONE),
					() -> NanoInput.send(new NanoPayloads.Toggle(68719476736L, !eating)),
					null,
					eating,
					eating
						? Txt.s("wheel.enchant_on", "On: pick it to switch it off.", new Object[0])
						: Txt.s("wheel.enchant_off", "Off: pick it to switch it on.", new Object[0])
				)
				.tagged(Txt.s("wheel.inside.tag.junk", "Eat junk", new Object[0]))
		);
		put(
			slots,
			1004,
			new PowerWheel.Slot(
				Txt.s("wheel.inside.pickup", "What they pick up", new Object[0]),
				Txt.s(
					"wheel.inside.pickup.does",
					"Every kind of thing in the game: what your nanites draw in to you, what they leave alone, and what they eat.",
					new Object[0]
				),
				null,
				icon(Items.HOPPER),
				() -> Minecraft.getInstance().gui.setScreen(new PickupScreen(null))
			)
		);
		if (!inside.get(InsideKind.LIGHTNING_ROD).isEmpty()) {
			boolean drawing = NanoAttachments.get(player).switchedOn(1099511627776L);
			put(
				slots,
				insidePlace(InsideKind.LIGHTNING_ROD, split, 1),
				new PowerWheel.Slot(
						Txt.s("wheel.inside.lightning", "Draw lightning", new Object[0]),
						Txt.s(
							"wheel.inside.lightning.does",
							"In a thunderstorm, out under the sky, lightning near you strikes you instead: the rod grounds it, and it overcharges you. Off: the rod only grounds what happens to hit you.",
							new Object[0]
						),
						null,
						inside.get(InsideKind.LIGHTNING_ROD).copy(),
						() -> NanoInput.send(new NanoPayloads.Toggle(1099511627776L, !drawing)),
						null,
						drawing,
						drawing
							? Txt.s("wheel.enchant_on", "On: pick it to switch it off.", new Object[0])
							: Txt.s("wheel.enchant_off", "Off: pick it to switch it on.", new Object[0])
					)
					.tagged(Txt.s("wheel.inside.tag.lightning", "Lightning", new Object[0]))
			);
		}

		if (!inside.get(InsideKind.HEAT).isEmpty()) {
			boolean hot = NanoAttachments.get(player).switchedOn(4398046511104L);
			put(
				slots,
				insidePlace(InsideKind.HEAT, split, 1),
				new PowerWheel.Slot(
						Txt.s("wheel.inside.heat", "Smelt what I dig", new Object[0]),
						Txt.s(
							"wheel.inside.heat.does",
							"What your bare nanite hand digs comes out smelted, as a furnace would make it: iron from iron ore, stone from cobblestone, glass from sand. Each costs a little energy; without any it comes out raw.",
							new Object[0]
						),
						null,
						inside.get(InsideKind.HEAT).copy(),
						() -> NanoInput.send(new NanoPayloads.Toggle(4398046511104L, !hot)),
						null,
						hot,
						hot
							? Txt.s("wheel.enchant_on", "On: pick it to switch it off.", new Object[0])
							: Txt.s("wheel.enchant_off", "Off: pick it to switch it on.", new Object[0])
					)
					.tagged(Txt.s("wheel.inside.tag.heat", "Heat", new Object[0]))
			);
		}

		int packed = Upgrades.of(player);
		boolean free = !EnergyRules.fair(player);

		for (Track track : Track.values()) {
			int level = Upgrades.level(packed, track);
			boolean best = level >= 4;
			int cost = track.nextCost(level);
			Item eats = best ? track.food : track.nextFood(level);
			int have = player.getInventory().countItem(eats);
			String name = UpgradeServer.name(track).getString();
			String food = new ItemStack(eats).getHoverName().getString();
			String does = level == 0
				? Txt.s("wheel.upgrade.none", "Not fed yet: %s.", new Object[]{UpgradeServer.effect(track, 0).getString()})
				: Txt.s("wheel.upgrade.now", "Now: %s.", new Object[]{UpgradeServer.effect(track, level).getString()});
			if (!best) {
				does = does + " " + Txt.s("wheel.upgrade.next", "Next: %s.", new Object[]{UpgradeServer.effect(track, level + 1).getString()});
			}

			String whyNot = best
				? Txt.s("wheel.upgrade.best", "As good as it gets", new Object[0])
				: (!player.isCreative() && have < cost ? Txt.s("wheel.upgrade.needs", "Needs %s %s (you have %s)", new Object[]{cost + "\u00d7", food, have}) : null);
			String note = free
				? Txt.s("wheel.upgrade.free", "Upgrades count where powers cost energy (not here).", new Object[0])
				: (best ? null : Txt.s("wheel.upgrade.feed", "Pick it to feed your nanites %s %s.", new Object[]{cost + "\u00d7", food}));
			put(
				slots,
				1100 + track.ordinal(),
				new PowerWheel.Slot(
						level == 0 ? name : name + " " + UpgradeServer.roman(level),
						does,
						whyNot,
						new ItemStack(eats),
						() -> NanoInput.send(new NanoPayloads.InsideAct(6, track.ordinal())),
						null,
						null,
						note
					)
					.tagged(name)
			);
		}

		boolean keep = inside.keep();
		put(
			slots,
			1005,
			new PowerWheel.Slot(
					Txt.s("wheel.inside.keep", "Keep items with nanites", new Object[0]),
					Txt.s(
						"wheel.inside.keep.does",
						"Taking your nanites out, what's inside them stays with them (on the Nanites item, for when you take them in again). Off: it comes out into your inventory.",
						new Object[0]
					),
					null,
					icon(Items.ENDER_CHEST),
					() -> NanoInput.send(new NanoPayloads.InsideAct(1, keep ? 0 : 1)),
					null,
					keep,
					keep
						? Txt.s("wheel.enchant_on", "On: pick it to switch it off.", new Object[0])
						: Txt.s("wheel.enchant_off", "Off: pick it to switch it on.", new Object[0])
				)
				.tagged(Txt.s("wheel.inside.tag.keep", "Keep items", new Object[0]))
		);
		return slots;
	}

	/** Where a thing inside you sits: on the Inside you page, or (split) the tools', the weapons' or the gear's, in the kinds' order. */
	private static int insidePlace(final InsideKind kind, final boolean split, final int after) {
		final int group = !split ? INSIDE : kind.ordinal() <= InsideKind.SHEARS.ordinal() ? TOOLS : kind.ordinal() <= InsideKind.SHIELD.ordinal() ? WEAPONS : GEAR;
		return group + kind.ordinal() * 2 + after;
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
		final String cold = NanoAttachments.loose(player) ? Txt.s("wheel.busy.loose", "Shaken loose: your nanites can't hold a big shape yet")
			: Txt.s("wheel.busy.chilled", "Too cold: your nanites are chilled");
		final List<Slot> all = new ArrayList<>();
		for (Slot slot : slotsFor(player, state.withChill(0L))) {
			final Slot still = working.remove(slot.name());
			all.add(still != null ? still : slot.blocked(cold));
		}
		all.addAll(working.values());
		return all;
	}

	private static List<PowerWheel.Slot> slotsFor(final LocalPlayer player, final NanoState state) {
		NanoForm form = state.form();
		List<PowerWheel.Slot> slots = new ArrayList<>();
		boolean grounded = player.onGround();
		boolean wet = player.isInWater();
		boolean riding = player.isPassenger();
		String busy = riding
			? Txt.s("wheel.busy.riding", "Not while riding something", new Object[0])
			: (wet ? Txt.s("wheel.busy.water", "Not in water", new Object[0]) : null);
		String crouch = key(Minecraft.getInstance().options.keyShift);
		String jump = key(Minecraft.getInstance().options.keyJump);
		switch (form) {
			case BALL:
				put(
					slots,
					106,
					new PowerWheel.Slot(
							Txt.s("wheel.stand_up", "Stand up", new Object[0]),
							Txt.s("wheel.stand_up.does", "Back on your feet.", new Object[0]),
							null,
							icon(Items.SLIME_BALL),
							() -> act(5)
						)
						.quick(Txt.s("wheel.tap", "tap %s", new Object[]{crouch}))
				);
				break;
			case SWARM:
				put(
					slots,
					200,
					new PowerWheel.Slot(
							Txt.s("wheel.pull_together", "Pull together", new Object[0]),
							Txt.s("wheel.back_into_body", "Back into your body.", new Object[0]),
							null,
							icon(Items.AMETHYST_SHARD),
							() -> act(7)
						)
						.quick(NanoInput.SWARM_KEY.isUnbound() ? crouch + " + " + jump : press(NanoInput.SWARM_KEY))
				);
				break;
			case THRUST:
				put(
					slots,
					100,
					new PowerWheel.Slot(
							Txt.s("wheel.thrusters_off", "Thrusters off", new Object[0]),
							Txt.s("wheel.thrusters_off.does", "Cut the jets (the glider or a soft landing catches you).", new Object[0]),
							null,
							icon(Items.FIREWORK_ROCKET),
							() -> act(12)
						)
						.quick(Txt.s("wheel.twice", "%s twice", new Object[]{jump}))
				);
				break;
			case CLIMB:
				put(
					slots,
					102,
					new PowerWheel.Slot(
							Txt.s("wheel.let_go", "Let go", new Object[0]),
							Txt.s("wheel.let_go_wall", "Let go of the wall.", new Object[0]),
							null,
							icon(Items.LADDER),
							() -> act(27)
						)
						.quick(crouch)
				);
				break;
			case MOB:
				put(
					slots,
					201,
					new PowerWheel.Slot(
							Txt.s("wheel.change_back", "Change back", new Object[0]),
							Txt.s("wheel.back_into_own_body", "Back into your own body.", new Object[0]),
							null,
							icon(Items.PLAYER_HEAD),
							() -> act(16)
						)
						.quick(
							NanoInput.COPY_KEY.isUnbound()
								? Txt.s("wheel.double_tap_away", "double-tap %s looking away", new Object[]{crouch})
								: Txt.s("wheel.key_looking_away", "press %s looking away", new Object[]{key(NanoInput.COPY_KEY)})
						)
				);
				break;
			case BLOCK:
				put(
					slots,
					201,
					new PowerWheel.Slot(
							Txt.s("wheel.change_back", "Change back", new Object[0]),
							Txt.s("wheel.back_into_own_body", "Back into your own body.", new Object[0]),
							null,
							icon(Items.PLAYER_HEAD),
							() -> act(1)
						)
						.quick(NanoInput.COPY_KEY.isUnbound() ? Txt.s("wheel.double_tap", "double-tap %s", new Object[]{crouch}) : press(NanoInput.COPY_KEY))
				);
				break;
			case WALL:
				put(
					slots,
					300,
					new PowerWheel.Slot(
							Txt.s("wheel.pull_wall_in", "Pull the wall in", new Object[0]),
							Txt.s("wheel.back_into_body", "Back into your body.", new Object[0]),
							null,
							icon(Items.SHIELD),
							() -> act(9)
						)
						.quick(NanoInput.WALL_KEY.isUnbound() ? null : Txt.s("wheel.let_go_of", "let go of %s", new Object[]{key(NanoInput.WALL_KEY)}))
				);
				break;
			case GRAPPLE:
				put(
					slots,
					103,
					new PowerWheel.Slot(
							Txt.s("wheel.let_go", "Let go", new Object[0]),
							Txt.s("wheel.let_go_grapple", "Let go of the grapple arm's hold.", new Object[0]),
							null,
							icon(Items.LEAD),
							() -> act(14)
						)
						.quick(Txt.s("wheel.let_go_of", "let go of %s", new Object[]{key(Minecraft.getInstance().options.keyUse)}))
				);
				break;
			case PLATFORM:
				put(
					slots,
					105,
					new PowerWheel.Slot(
							Txt.s("wheel.platform_in", "Take the platform in", new Object[0]),
							Txt.s("wheel.platform_in.does", "Back onto your own legs (in the air, a soft landing catches you).", new Object[0]),
							null,
							icon(Items.SCAFFOLDING),
							() -> act(52)
						)
						.quick(Txt.s("wheel.twice", "%s twice", new Object[]{jump}))
				);
		}

		ItemStack held = !player.getMainHandItem().isEmpty() ? player.getMainHandItem() : player.getOffhandItem();
		boolean takes = !held.isEmpty() && InsideKind.of(held) != null;
		boolean feeds = !held.isEmpty() && !takes && (Upgrades.feeds(held) != null || held.is(Bloom.SWARM_HEART));
		if (state.absorbed() && (takes || feeds) && !SuitEnchanting.isBook(held)) {
			String suit = NanoInput.SUIT_KEY.isUnbound()
				? null
				: (NanoSettings.simpleControls ? press(NanoInput.SUIT_KEY) : crouch + " + " + key(NanoInput.SUIT_KEY));
			put(
				slots,
				1000,
				new PowerWheel.Slot(
						feeds ? Txt.s("wheel.feed_it", "Feed it to your nanites", new Object[0]) : Txt.s("wheel.take_it_in", "Take it in", new Object[0]),
						feeds
							? Txt.s(
								"wheel.feed_it.does",
								"Your nanites eat the %s in your hand, for an upgrade (the wheel's Upgrades page has them all).",
								new Object[]{held.getHoverName().getString()}
							)
							: Txt.s(
								"wheel.take_it_in.does",
								"Your nanites take in the %s in your hand, and your empty hand uses it from inside you.",
								new Object[]{held.getHoverName().getString()}
							),
						null,
						held.copyWithCount(1),
						() -> act(31)
					)
					.quick(suit)
			);
		}

		if (form != NanoForm.BALL && state.feature(128L)) {
			put(
				slots,
				106,
				new PowerWheel.Slot(
						Txt.s("wheel.ball", "Ball", new Object[0]),
						Txt.s("wheel.ball.does", "Roll up into a ball: fast, bouncy, and no fall damage.", new Object[0]),
						first(switchWhyNot(form, NanoForm.BALL), busy),
						icon(Items.SLIME_BALL),
						() -> act(20)
					)
					.quick(quick(2, Txt.s("wheel.ball.gesture", "sprint, then %s", new Object[]{crouch}), NanoInput.BALL_KEY))
			);
		}

		if (form != NanoForm.SWARM && state.feature(256L)) {
			put(
				slots,
				200,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.swarm", "Scout swarm", new Object[0]),
							Txt.s("wheel.swarm.does", "Come apart into a cloud of cubes and fly through tiny gaps.", new Object[0]),
							first(switchWhyNot(form, NanoForm.SWARM), riding ? busy : null),
							icon(Items.AMETHYST_SHARD),
							() -> act(6)
						)
						.quick(quick(4, crouch + " + " + jump, NanoInput.SWARM_KEY)),
					1.0F,
					0.5F
				)
			);
		}

		if (form != NanoForm.THRUST && state.feature(32768L)) {
			put(
				slots,
				100,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.thrusters", "Thrusters", new Object[0]),
							Txt.s("wheel.thrusters.does", "Fly where you look (from the ground you hop up first).", new Object[0]),
							first(
								switchWhyNot(form, NanoForm.THRUST),
								busy,
								FormRules.hasRealGlider(player) ? Txt.s("wheel.busy.elytra", "Not while wearing an elytra", new Object[0]) : null
							),
							icon(Items.FIREWORK_ROCKET),
							() -> NanoInput.thrustKey(player, NanoAttachments.get(player))
						)
						.quick(quick(8, FormRules.elytraInside(player).isEmpty() ? Txt.s("wheel.thrusters.gesture", "%s twice quickly", new Object[]{jump})
							: Txt.s("wheel.thrusters.gesture3", "%s three times quickly", new Object[]{jump}), NanoInput.THRUST_KEY)),
					Txt.s("wheel.thrusters.cost", "Costs %s (%s on the boosters).", new Object[]{PowerGuide.energy(1.0F, 1.0F), amount(PowerGuide.boost() * 20.0F)}),
					1.0F
				)
			);
		}

		if (form != NanoForm.GLIDER && state.feature(8L)) {
			put(
				slots,
				101,
				new PowerWheel.Slot(
						Txt.s("wheel.glider", "Glider", new Object[0]),
						Txt.s("wheel.glider.does", "Spread out into wings and glide where you look.", new Object[0]),
						first(
							switchWhyNot(form, NanoForm.GLIDER),
							busy,
							grounded ? Txt.s("wheel.glider.why_not", "Jump first: it opens in the air", new Object[0]) : null
						),
						icon(Items.FEATHER),
						() -> act(21)
					)
					.quick(quick(16, Txt.s("wheel.glider.gesture", "%s in the air", new Object[]{jump}), NanoInput.GLIDE_KEY))
			);
		}

		if (form != NanoForm.CLIMB && state.feature(64L)) {
			put(
				slots,
				102,
				new PowerWheel.Slot(
						Txt.s("wheel.climb", "Wall climber", new Object[0]),
						Txt.s("wheel.climb.does", "Grab the wall in front of you and climb it.", new Object[0]),
						first(
							switchWhyNot(form, NanoForm.CLIMB),
							riding ? busy : null,
							wallAhead(player) ? null : Txt.s("wheel.climb.why_not", "Face a tall wall, right up close", new Object[0])
						),
						icon(Items.LADDER),
						() -> act(24)
					)
					.quick(quick(128, Txt.s("wheel.climb.gesture", "run and %s at a wall", new Object[]{jump}), NanoInput.CLIMB_KEY))
			);
		}

		if (form != NanoForm.BRIDGE && state.feature(1024L)) {
			float perBlock = 0.25F;
			put(
				slots,
				104,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.bridge", "Bridge", new Object[0]),
							Txt.s(
								"wheel.bridge.does",
								"Stretch out a bridge the way you look, up to %s blocks: across a gap or water, or up or down to the spot you look at.",
								new Object[]{28}
							),
							first(
								switchWhyNot(form, NanoForm.BRIDGE),
								riding ? busy : null,
								grounded ? null : Txt.s("wheel.bridge.why_not", "Stand on something first", new Object[0])
							),
							icon(Items.OAK_SLAB),
							() -> act(23)
						)
						.quick(quick(64, Txt.s("wheel.bridge.gesture", "%s at an edge and keep pushing forward", new Object[]{crouch}), NanoInput.BRIDGE_KEY)),
					Txt.s("wheel.cost_every_blocks", "Costs 1 energy for every %s blocks.", new Object[]{amount(4.0F)}),
					0.25F
				)
			);
		}

		if (form != NanoForm.PLATFORM && state.feature(2147483648L)) {
			put(
				slots,
				105,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.platform", "Building platform", new Object[0]),
							Txt.s(
								"wheel.platform.does",
								"Your legs spread into a 3 by 3 pad under your feet that stays put in the air: build from it. Hold jump to raise it, hold crouch to lower it, tap a direction twice to slide it a block.",
								new Object[0]
							),
							first(switchWhyNot(form, NanoForm.PLATFORM), riding ? busy : null),
							icon(Items.SCAFFOLDING),
							() -> NanoInput.platformKey(NanoAttachments.get(player))
						)
						.quick(NanoInput.PLATFORM_KEY.isUnbound() ? null : key(NanoInput.PLATFORM_KEY)),
					1.0F,
					0.3F
				)
			);
		}

		PowerWheel.Slot copy = copySlot(player, state);
		if (copy != null) {
			PowerWheel.Slot quickCopy = copy.quick(quick(1, Txt.s("wheel.double_tap", "double-tap %s", new Object[]{crouch}), NanoInput.COPY_KEY)).id("copy");
			String why = form != NanoForm.BLOCK && form != NanoForm.MOB && !FormSwitch.copyKey(form) ? switchWhyNot(form, NanoForm.MOB) : null;
			PowerWheel.Slot copyHere = why != null ? quickCopy.blocked(why) : quickCopy;
			put(
				slots,
				201,
				!(NanoInput.copyTarget(player) instanceof Avatar) && NanoInput.copyTarget(player) != null ? priced(player, copyHere, 2.0F, 0.049999997F) : copyHere
			);
		}

		if (form != NanoForm.WALL && state.feature(512L)) {
			put(
				slots,
				300,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.wall", "Shield wall", new Object[0]),
							NanoInput.WALL_KEY.isUnbound() ? Txt.s("wheel.wall.does_no_key", "Spread out into a wall and step into it. Pick it again to pull it in.")
							: Txt.s(
								"wheel.wall.does",
								"Spread out into a wall and step into it. Pick it again (or press %s) to pull it in.",
								new Object[]{NanoInput.keyName(NanoInput.WALL_KEY)}
							),
							first(
								switchWhyNot(form, NanoForm.WALL),
								busy,
								!player.isFallFlying() && grounded ? null : Txt.s("wheel.wall.why_not", "Stand on the ground", new Object[0])
							),
							icon(Items.SHIELD),
							() -> act(8)
						)
						.quick(NanoInput.WALL_KEY.isUnbound() ? null : Txt.s("wheel.hold", "hold %s", new Object[]{key(NanoInput.WALL_KEY)})),
					1.0F,
					0.25F
				)
			);
		}

		if (state.feature(131072L) && NanoInput.grappleHeld(player)) {
			put(
				slots,
				103,
				new PowerWheel.Slot(
						Txt.s("wheel.grapple.let_go", "Let go", new Object[0]),
						Txt.s("wheel.grapple.let_go.does", "The grapple arm lets go of what it's holding on to.", new Object[0]),
						null,
						icon(Items.LEAD),
						() -> NanoInput.grappleLetGo(player)
					)
					.id("grapple")
			);
		} else if (state.feature(131072L)) {
			NanoInput.Grab grab = NanoInput.grappleGrab(player);
			boolean aimed = grab != null;
			put(
				slots,
				103,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.grapple", "Grapple arm", new Object[0]),
							Txt.s(
								"wheel.grapple.does2",
								"Shoot an arm at the block or mob you're looking at. It holds on until you right-click: swing from it, or hold jump to pull yourself to it.",
								new Object[0]
							),
							first(
								form == NanoForm.GRAPPLE ? null : switchWhyNot(form, NanoForm.GRAPPLE),
								busy,
								aimed
									? null
									: Txt.s("wheel.grapple.why_not2", "Look at a block or a mob up to %s blocks away", new Object[]{(int)GrappleRules.range()})
							),
							icon(Items.LEAD),
							() -> NanoInput.grappleFromWheel(grab)
						)
						.quick(NanoUse.choice(player) == 0 ? Txt.s("wheel.grapple.gesture2", "hold right-click far away with an empty hand", new Object[0]) : null)
						.id("grapple"),
					1.0F,
					0.0F
				)
			);
		}

		if (StepBack.has(player) && state.feature(8796093022208L)) {
			put(
				slots,
				107,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.step_back", "Step back", new Object[0]),
							Txt.s(
								"wheel.step_back.does",
								"Back to where you were four seconds ago: the place, and the fall you were in; not your health, nor what you've done since.",
								new Object[0]
							),
							null,
							Inside.of(player).get(InsideKind.ECHO).copy(),
							() -> act(70)
						)
						.quick(press(NanoInput.STEP_BACK_KEY)),
					30.0F,
					0.0F
				)
			);
		}

		boolean decoyOut = DecoyRules.out(player);
		if (decoyOut || state.feature(8388608L) && DecoyRules.sendsFrom(form)) {
			PowerWheel.Slot decoy = new PowerWheel.Slot(
					decoyOut ? Txt.s("wheel.decoy_back", "Call the decoy back", new Object[0]) : Txt.s("wheel.decoy", "Decoy", new Object[0]),
					decoyOut
						? Txt.s("wheel.decoy_back.does", "Your decoy comes back to you.", new Object[0])
						: Txt.s("wheel.decoy.does", "Send out a copy of you that runs off and draws mobs away. You go see-through.", new Object[0]),
					null,
					icon(Items.ARMOR_STAND),
					() -> act(18)
				)
				.quick(press(NanoInput.DECOY_KEY));
			put(slots, 303, decoyOut ? decoy : priced(player, decoy, 8.0F, 0.0F));
		}

		int size = SizeRules.size(player);
		if (size != 0) {
			put(
				slots,
				203,
				new PowerWheel.Slot(
						Txt.s("wheel.own_size", "Your own size", new Object[0]),
						Txt.s("wheel.own_size.does", "Back to your own size.", new Object[0]),
						null,
						icon(Items.IRON_INGOT),
						() -> act(19)
					)
					.quick(press(NanoInput.SIZE_KEY))
			);
		} else if (state.feature(16777216L) && SizeRules.keepsSize(form)) {
			String noRoom = form == NanoForm.CLIMB ? Txt.s("wheel.size.why_not", "No room on a wall: grow first, then climb", new Object[0]) : null;
			put(
				slots,
				203,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.giant", "Giant", new Object[0]),
							Txt.s("wheel.giant.does", "Grow two and a half times as big: longer reach, harder hits.", new Object[0]),
							noRoom,
							icon(Items.IRON_BLOCK),
							() -> act(25)
						)
						.quick(press(NanoInput.SIZE_KEY)),
					4.0F,
					0.19999999F
				)
			);
			put(
				slots,
				204,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.tiny", "Tiny", new Object[0]),
							Txt.s("wheel.tiny.does", "Shrink small enough to walk through a hole a block high.", new Object[0]),
							noRoom,
							icon(Items.IRON_NUGGET),
							() -> act(26)
						)
						.quick(NanoInput.SIZE_KEY.isUnbound() ? null : crouch + " + " + key(NanoInput.SIZE_KEY)),
					1.0F,
					0.0F
				)
			);
		}

		if (state.feature(4194304L) && KineticRules.releasesFrom(form)) {
			boolean charged = NanoAttachments.charge(player) >= 2;
			put(
				slots,
				301,
				new PowerWheel.Slot(
						Txt.s("wheel.blast", "Kinetic blast", new Object[0]),
						Txt.s("wheel.blast.does", "Let out the hits you've soaked up in a blast in front of you.", new Object[0]),
						charged ? null : Txt.s("wheel.blast.why_not", "Take some hits first to charge up", new Object[0]),
						icon(Items.WIND_CHARGE),
						() -> act(22)
					)
					.quick(quick(32, Txt.s("wheel.blast.gesture", "%s + punch", new Object[]{crouch}), NanoInput.BLAST_KEY))
			);
		}

		if (state.feature(268435456L) && SwarmShotRules.throwsFrom(form)) {
			int most = 5;
			put(
				slots,
				302,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.swarm_shot", "Swarm shot", new Object[0]),
							Txt.s(
								"wheel.swarm_shot.does",
								"Throw a ball of nanites at what you're looking at: a tiny swarm stings it for a second, then flies back to you, bringing anything lying there.",
								new Object[0]
							),
							SwarmShotLook.out(player.getId()) >= 5 ? Txt.s("swarm_shot.all_out", "All %s swarms are out", new Object[]{5}) : null,
							icon(Items.SNOWBALL),
							() -> NanoInput.swarmShot(player, NanoAttachments.get(player), false)
						)
						.quick(quick(256, Txt.s("wheel.swarm_shot.gesture", "punch a far mob with an empty hand", new Object[0]), NanoInput.SWARM_SHOT_KEY)),
					4.0F,
					0.0F
				)
			);
		}

		if (state.feature(4096L) && NanoInput.EMOTE_KEY.isUnbound() && (form == NanoForm.SAY || FormSwitch.byKey(form, NanoForm.SAY))) {
			put(
				slots,
				206,
				new PowerWheel.Slot(
						Txt.s("wheel.say_again", "Say it again", new Object[0]),
						Txt.s(
							"wheel.say_again.does",
							"Your body spells out the last thing you said with /nano say again (a heart if you haven't said anything yet).",
							new Object[0]
						),
						null,
						icon(Items.PAPER),
						() -> NanoInput.sayAgain(NanoAttachments.get(player))
					)
					.quick("/nano say")
			);
		}

		if (state.feature(8192L)) {
			put(
				slots,
				400,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.scan", "Scan pulse", new Object[0]),
							Txt.s("wheel.scan.does", "Light up ores and creatures nearby, through walls.", new Object[0]),
							ScanPulse.ready() ? null : Txt.s("wheel.scan.why_not", "Still recharging", new Object[0]),
							icon(Items.SPYGLASS),
							() -> {
								if (ScanPulse.ready()) {
									ScanPulse.start(Minecraft.getInstance());
								}
							}
						)
						.quick(press(NanoInput.SCAN_KEY)),
					8.0F,
					0.0F
				)
			);
		}

		if (state.feature(17179869184L)) {
			BlockPos aim = MarkerLook.aim(player);
			boolean back = aim != null && MarkerLook.marked(player, aim);
			put(
				slots,
				401,
				new PowerWheel.Slot(
						back ? Txt.s("wheel.marker_back", "Take the marker back", new Object[0]) : Txt.s("wheel.marker", "Marker", new Object[0]),
						back
							? Txt.s("wheel.marker_back.does", "Its nanites come home, and the energy it held is yours again.", new Object[0])
							: Txt.s(
								"wheel.marker.does",
								"Leave a marker in the block you're looking at: it shows where it is, with how far, while a scan's lights last and while this wheel is open. Each holds %s of your energy.",
								new Object[]{2}
							),
						MarkerLook.whyNot(player),
						icon(NanoItems.SEED_NANITES),
						() -> MarkerLook.use(Minecraft.getInstance())
					)
					.quick(press(NanoInput.MARKER_KEY))
			);
		}

		if (state.feature(34359738368L)) {
			put(
				slots,
				402,
				priced(
					player,
					new PowerWheel.Slot(
							Txt.s("wheel.listen", "Listen for villages", new Object[0]),
							Txt.s("wheel.listen.does", "Stand still a moment: an echo comes back from the nearest villages, and shows where they are.", new Object[0]),
							ListenLook.whyNot(player),
							icon(Items.BELL),
							() -> ListenLook.start(Minecraft.getInstance())
						)
						.quick(press(NanoInput.LISTEN_KEY)),
					30.0F,
					0.0F
				)
			);
		}

		if (!SentryView.mine(Minecraft.getInstance()).isEmpty()) {
			put(
				slots,
				404,
				new PowerWheel.Slot(
					Txt.s("wheel.sentry", "Through your Sentry", new Object[0]),
					Txt.s(
						"wheel.sentry.does",
						"Look through its lens, and turn it with the mouse. Your body stays where it is; crouch, or a hit, brings you back.",
						new Object[0]
					),
					SentryView.whyNot(player),
					icon(Bloom.SENTRY_LENS),
					() -> SentryView.start(Minecraft.getInstance())
				)
			);
		}

		if (RiptideRules.on(player)) {
			HeldWater water = WaterClient.holding(Minecraft.getInstance());
			String use = Minecraft.getInstance().options.keyUse.getTranslatedKeyMessage().getString();
			String attack = Minecraft.getInstance().options.keyAttack.getTranslatedKeyMessage().getString();
			if (water != null) {
				WaterShape next = water.shape().next();
				put(
					slots,
					500,
					new PowerWheel.Slot(
						Txt.s("wheel.water.shape", "Shape: %s", new Object[]{water.shape().title()}),
						Txt.s(
							"wheel.water.shape.does2",
							"The shape the water is held in, and set in. Or pull it into any other: crouch, and the walking keys pull it longer or wider, jump pulls it up, and the mouse wheel stretches or squashes it all round.",
							new Object[0]
						),
						null,
						icon(Items.WATER_BUCKET),
						() -> act(45 + next.ordinal()),
						press(NanoInput.WATER_KEY),
						null,
						Txt.s("wheel.inside.right_click.next", "Pick it to switch to %s.", new Object[]{next.title()})
					)
				);
				put(
					slots,
					501,
					priced(
						player,
						new PowerWheel.Slot(
								Txt.s("wheel.water.set", "Set the water", new Object[0]),
								Txt.s(
									"wheel.water.set.does",
									"Set it where it floats: solid water you can stand on, for as long as the rain lasts (sea water: about a minute). Out of the rain it has to rest on something.",
									new Object[0]
								),
								null,
								icon(Items.ICE),
								() -> act(38)
							)
							.quick(use),
						Txt.s("wheel.cost", "Costs %s energy.", new Object[]{amount(0.2F * water.blocks().size())}),
						0.2F * water.blocks().size()
					)
				);
				put(
					slots,
					502,
					priced(
						player,
						new PowerWheel.Slot(
								Txt.s("wheel.water.throw", "Throw the water", new Object[0]),
								Txt.s(
									"wheel.water.throw.does",
									"It bursts where it hits: it knocks back what's near, puts out fire, and hurts what water hurts (blazes, endermen).",
									new Object[0]
								),
								null,
								icon(Items.SNOWBALL),
								() -> act(39)
							)
							.quick(attack),
						2.0F,
						0.0F
					)
				);
				put(
					slots,
					503,
					new PowerWheel.Slot(
							Txt.s("wheel.water.let_go", "Let the water go", new Object[0]),
							Txt.s("wheel.water.let_go.does", "It splashes down and is gone.", new Object[0]),
							null,
							icon(Items.BUCKET),
							() -> act(40)
						)
						.quick(crouch + " + " + attack)
				);
			} else {
				boolean rain = WaterRules.rainHere(player);
				boolean sea = !rain && WaterRules.seaHere(player);
				put(
					slots,
					403,
					priced(
						player,
						new PowerWheel.Slot(
								rain
									? Txt.s("wheel.water.gather_rain", "Gather rain", new Object[0])
									: (
										sea
											? Txt.s("wheel.water.gather_sea", "Gather the sea", new Object[0])
											: Txt.s("wheel.water.gather", "Gather water", new Object[0])
									),
								Txt.s(
									"wheel.water.gather.does",
									"Riptide: your nanites gather the rain falling on you (or the sea you're in, or look at) into water you hold. Shape it, set it to stand on, or throw it.",
									new Object[0]
								),
								!rain && !sea ? Txt.s("wheel.water.gather.why_not", "Go out in the rain, or look at water close by", new Object[0]) : null,
								icon(Items.WATER_BUCKET),
								() -> act(37)
							)
							.quick(press(NanoInput.WATER_KEY)),
						2.0F,
						0.0F
					)
				);
			}
		}

		if (state.suited() || state.feature(16384L)) {
			put(
				slots,
				205,
				new PowerWheel.Slot(
						state.suited() ? Txt.s("wheel.suit_off", "Suit off", new Object[0]) : Txt.s("wheel.suit_up", "Suit up", new Object[0]),
						state.suited()
							? Txt.s("wheel.suit_off.does", "Take the nanite armor off.", new Object[0])
							: Txt.s("wheel.suit_up.does", "Nanite armor, a helmet display, night vision and more.", new Object[0]),
						null,
						icon(Items.IRON_CHESTPLATE),
						() -> act(10)
					)
					.quick(press(NanoInput.SUIT_KEY))
			);
		}

		if (state.mimic().isPresent()) {
			put(
				slots,
				202,
				new PowerWheel.Slot(
					Txt.s("wheel.own_skin", "Your own skin", new Object[0]),
					Txt.s("wheel.own_skin.does", "Stop copying their skin.", new Object[0]),
					null,
					icon(Items.NAME_TAG),
					() -> act(13)
				)
			);
		}

		if (ClientDomes.ownsOne()) {
			put(
				slots,
				405,
				new PowerWheel.Slot(
					Txt.s("wheel.base", "Base", new Object[0]),
					Txt.s("wheel.base.does", "Your dome's settings: switch it on or off, how it looks inside, and who you let in.", new Object[0]),
					null,
					icon(BaseItems.ITEM),
					BaseScreen::ask
				)
			);
		}

		if (form == NanoForm.HUMAN && state.absorbed()) {
			put(
				slots,
				1009,
				new PowerWheel.Slot(
					Txt.s("wheel.take_out", "Take nanites out", new Object[0]),
					Txt.s(
						"wheel.take_out.does",
						"Out of your body and into your inventory as the Nanites item, with your suit's enchantments. Right-click it to take them in again.",
						new Object[0]
					),
					null,
					icon(NanoItems.NANITES),
					() -> TakeOutWarning.takeOut(Minecraft.getInstance())
				)
			);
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
		{"wheel.platform", "Building platform", "platform"}, {"wheel.listen", "Listen for villages", "listen"}, {"wheel.marker", "Marker", "marker"},
		{"wheel.step_back", "Step back", "stepback"}};

	/** Adds a slot at its place: its page and where it sits on it (1.18.0, see Slot.at). */
	private static void put(final List<Slot> slots, final int place, final Slot slot) {
		slots.add(slot.at(place));
	}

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
		return NanoInput.keyName(mapping);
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
