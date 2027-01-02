package nanotechbody.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import nanotechbody.Txt;
import nanotechbody.client.MenuTab.Inside;
import nanotechbody.client.look.HorizonMarks;
import nanotechbody.client.look.TileTextures;
import nanotechbody.client.pickup.PickupScreen;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.Markers;
import nanotechbody.form.Markers.Marker;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoState;
import nanotechbody.form.SuitColors;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.Upgrades;
import nanotechbody.form.Upgrades.Track;
import nanotechbody.form.WorldPowers;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.UpgradeServer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Nanotech Body screen: every power with an on/off switch (point at one to see how to use it), and the
 * look settings that only change what you see. Opened with its key (I unless you change it), from the pause
 * menu, or with {@code /nano menu}. Everything here can also be done with the {@code /nano} chat command.
 * <p>
 * 1.19.0: in tabs, the way the game's own Create World screen is (Powers, Nanites, Controls, Look), with the powers in
 * the power wheel's groups. It used to be one long list: on a small screen, five rows at a time.
 */
public final class NanoScreen extends OptionsSubScreen {
	/** The screen's tabs, in order. */
	public enum Page {
		POWERS("screen.tab.powers", "Powers"),
		NANITES("screen.tab.nanites", "Nanites"),
		CONTROLS("screen.tab.controls", "Controls"),
		LOOK("screen.tab.look", "Look");

		final String key;
		final String english;

		Page(final String key, final String english) {
			this.key = key;
			this.english = english;
		}

		Component title() {
			return Txt.t(this.key, this.english);
		}
	}

	/** The tab showing (a new screen starts on Powers; Your look... and the other screens it opens come back to it). */
	private Page page = Page.POWERS;
	/** The tabs on screen (the line under them leaves a gap at the picked one: it opens into the list, as the game's do). */
	private final List<MenuTab> tabs = new ArrayList<>();
	/** The upgrades shown on the Nanites tab (it's drawn again when they change: a feed's answer from the world). */
	private int shownUpgrades = -1;

	/** The power switches on screen, to keep them showing what the world says (it has the last word). */
	private final List<Switch> switches = new ArrayList<>();
	/** Ticks since the screen opened. */
	private int ticks;
	/** The button that takes your nanites out, and when it was first clicked: a second click soon after does it. */
	private net.minecraft.client.gui.components.@Nullable Button takeOut;
	private int takeOutAskedAt = NOT_ASKED;
	private static final int NOT_ASKED = -1000;
	private static final int TAKE_OUT_WAIT = 60;

	/** A power switch, and when you last clicked it (it's left alone a moment, until the world has answered). */
	private static final class Switch {
		final long bit;
		@Nullable CycleButton<Boolean> button;
		int clickedAt = -100;

		Switch(final long bit) {
			this.bit = bit;
		}
	}

	/** A switch button's width (the list's default). */
	private static final int SWITCH_WIDE = 150;

	/**
	 * (1.19.5) A switch's name, cut short with "…" when "name: value" wouldn't fit its button in this language (rather than
	 * the text scrolling); null when it fits as it is. Its tooltip then starts with the whole name.
	 */
	static @Nullable Component cut(final Component name, final Component... values) {
		final net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
		int widest = 0;
		for (Component value : values) {
			widest = Math.max(widest, font.width(net.minecraft.network.chat.CommonComponents.optionNameValue(Component.empty(), value)));
		}
		final int room = SWITCH_WIDE - 8 - widest;
		if (font.width(name) <= room) {
			return null;
		}
		String text = name.getString();
		while (!text.isEmpty() && font.width(text.strip() + "…") > room) {
			text = text.substring(0, text.length() - 1);
		}
		return Component.literal(text.strip() + "…").withStyle(name.getStyle());
	}

	/** The tooltip, with the whole name over it when the button shows it cut short. */
	static Tooltip tip(final @Nullable Component cut, final Component name, final Component tip) {
		return Tooltip.create(cut == null ? tip : Component.empty().append(name.copy().withStyle(ChatFormatting.WHITE)).append("\n").append(tip));
	}

	private CycleButton<Boolean> switchFor(final long bit, final Component name, final Component tip, final boolean live) {
		final Switch entry = new Switch(bit);
		// switched off for everyone in this world by whoever runs it: shown, but not yours to switch
		final boolean worldOff = !nanotechbody.form.WorldPowers.allows(bit);
		// (1.9.0: with no nanites in you, a switch says it needs them, instead of an Off that looks like something to click)
		final var me = Minecraft.getInstance().player;
		final boolean none = live && me != null && !NanoAttachments.get(me).absorbed();
		final Component needs = Txt.t("screen.needs_nanites", "needs nanites").withStyle(ChatFormatting.GRAY);
		final Component shown = worldOff ? Txt.t("screen.world_off_name", "%s (world)", name) : name;
		final Component cut = none ? cut(shown, net.minecraft.network.chat.CommonComponents.OPTION_ON, needs)
			: cut(shown, net.minecraft.network.chat.CommonComponents.OPTION_ON, net.minecraft.network.chat.CommonComponents.OPTION_OFF);
		final CycleButton<Boolean> button = (none ? CycleButton.booleanBuilder(net.minecraft.network.chat.CommonComponents.OPTION_ON, needs, on(bit))
			: CycleButton.onOffBuilder(on(bit)))
			.withTooltip(value -> tip(cut, shown, worldOff
				? Txt.t("screen.world_off", "Switched off for everyone in this world by whoever runs it (/nanoworld).") : tip))
			.create(cut != null ? cut : shown, (b, value) -> {
				entry.clickedAt = this.ticks;
				NanoInput.send(new NanoPayloads.Toggle(bit, value));
			});
		button.active = live && !worldOff && !none;
		entry.button = button;
		this.switches.add(entry);
		return button;
	}

	/** Your markers (1.12.0): each with where it is and how far, and a button to take it back. */
	private void markers(final boolean live) {
		final var player = Minecraft.getInstance().player;
		if (!live || player == null || !NanoAttachments.get(player).feature(NanoFeatures.MARKER)) {
			return;
		}
		final List<nanotechbody.form.Markers.Marker> markers = nanotechbody.form.Markers.of(player);
		this.list.addHeader(Txt.t("screen.markers", "Your markers (%s of %s, holding %s energy)", markers.size(), nanotechbody.form.Markers.MOST,
			(int) (markers.size() * nanotechbody.form.Markers.HOLDS)).withStyle(ChatFormatting.AQUA));
		this.list.addBig(switchFor(NanoFeatures.SHARE_MARKERS, Txt.t("screen.share_markers", "Share markers with my team"),
			Txt.t("screen.share_markers.tip", "Teammates (the same team, set with /team) see your markers with theirs, and you see theirs if they share too."),
			live));
		for (nanotechbody.form.Markers.Marker marker : markers) {
			final String where = marker.dimension() == player.level().dimension()
				? nanotechbody.client.look.HorizonMarks.distance(Math.sqrt(net.minecraft.world.phys.Vec3.atCenterOf(marker.pos()).distanceToSqr(player.position())))
				: Txt.s("screen.marker_elsewhere", "in another world");
			final net.minecraft.client.gui.components.Button label = net.minecraft.client.gui.components.Button.builder(
				Component.literal(marker.name() + "  " + where), button -> { }).build();
			label.active = false;
			final net.minecraft.client.gui.components.Button back = net.minecraft.client.gui.components.Button.builder(
				Txt.t("screen.marker_take_back", "Take it back"), button -> {
					NanoInput.send(new NanoPayloads.MarkerEdit(nanotechbody.server.MarkerServer.REMOVE, marker.pos(), marker.name()));
					button.active = false;
				}).tooltip(Tooltip.create(Txt.t("screen.marker_take_back.tip", "Its nanites come home, and the energy it held is yours again."))).build();
			this.list.addSmall(label, back);
		}
	}

	public NanoScreen(final @Nullable Screen lastScreen) {
		super(lastScreen, Minecraft.getInstance().options, Txt.t("screen.title", "Nanotech Body"));
	}

	private static boolean on(final long bit) {
		final var player = Minecraft.getInstance().player;
		return player != null && NanoAttachments.get(player).feature(bit);
	}

	/** Can powers be switched here (a world with the mod, and you in it)? */
	private static boolean live() {
		return Minecraft.getInstance().player != null && NanoInput.worldHasMod();
	}

	/** A step of the Getting started ladder: ticked once you've done it (see the Nanotech Body advancements). */
	private static Component step(final boolean done, final Component text) {
		return Component.literal(done ? "\u2714 " : "\u25A1 ").append(text);
	}

	/** A gray note, on as many lines as it needs (a long one, or a long translation, would otherwise run off the screen). */
	private void note(final Component text) {
		// (1.18.0: one row as tall as its lines, under the buttons; each line used to be a header of its own, with a header's
		// gap above it, so a two-line note read as two with a line missing between them)
		((NoteList) this.list).note(text);
	}

	@Override
	protected void addContents() {
		// (the game's own, with a list that can hold notes; this screen has no narrator button to look for)
		this.list = this.layout.addToContents(new NoteList(this.minecraft, this.width, this));
		this.addOptions();
	}

	/** In the title's place, the tabs, along the header's bottom edge (as wide as the game makes its own). */
	@Override
	protected void addTitle() {
		final Page[] pages = Page.values();
		final int each = Math.max(56, (Math.min(400, this.width) - 28) / pages.length / 2 * 2);
		final net.minecraft.client.gui.layouts.LinearLayout row = net.minecraft.client.gui.layouts.LinearLayout.horizontal();
		this.tabs.clear();
		for (Page one : pages) {
			this.tabs.add(row.addChild(new MenuTab(one.title(), each, () -> this.page == one, () -> this.show(one), MenuTab.Inside.LIST)));
		}
		this.layout.addToHeader(row, settings -> settings.alignVerticallyBottom());
	}

	/** Shows a tab (its list from the top). */
	public void show(final Page page) {
		if (page != this.page) {
			this.page = page;
			this.rebuildWidgets();
		}
	}

	/** The tab showing (for the tests). */
	public Page page() {
		return this.page;
	}

	/** The rows on the tab showing, and how far it scrolls (for the tests). */
	public int listRows() {
		return this.list.children().size();
	}

	public int listMaxScroll() {
		return this.list.maxScrollAmount();
	}

	/** The notes on the tab showing (for the tests). */
	public List<String> notes() {
		return this.list instanceof NoteList notes ? List.copyOf(notes.texts) : List.of();
	}

	/** Scrolled to the tab's end (for the tests). */
	public void scrollToEnd() {
		this.list.setScrollAmount(this.list.maxScrollAmount());
	}

	/**
	 * The game's rebuild, with the layout emptied first: OptionsSubScreen puts its list and buttons into the layout each
	 * time (the game's own screens never rebuild), so they piled up, every old list drawn under the new one.
	 */
	@Override
	protected void rebuildWidgets() {
		this.layout.removeChildren();
		super.rebuildWidgets();
	}

	/** Ctrl + Tab (Shift for back) and Ctrl + 1 to 4 go through the tabs, as in the game's own. */
	@Override
	public boolean keyPressed(final net.minecraft.client.input.KeyEvent event) {
		if (event.hasControlDownWithQuirk()) {
			final Page[] pages = Page.values();
			int to = -1;
			if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_TAB) {
				to = Math.floorMod(this.page.ordinal() + (event.hasShiftDown() ? -1 : 1), pages.length);
			} else if (event.key() >= com.mojang.blaze3d.platform.InputConstants.KEY_1
				&& event.key() < com.mojang.blaze3d.platform.InputConstants.KEY_1 + pages.length) {
				to = event.key() - com.mojang.blaze3d.platform.InputConstants.KEY_1;
			}
			if (to >= 0) {
				this.show(pages[to]);
				return true;
			}
		}
		return super.keyPressed(event);
	}

	/** The game's list of options, and notes as tall as their lines. */
	private static final class NoteList extends net.minecraft.client.gui.components.OptionsList {
		private final OptionsSubScreen screen;

		NoteList(final Minecraft minecraft, final int width, final OptionsSubScreen screen) {
			super(minecraft, width, screen);
			this.screen = screen;
		}

		/** The game's lines over and under the list, the top one with a gap where the picked tab opens into it. */
		@Override
		protected void extractListSeparators(final net.minecraft.client.gui.GuiGraphicsExtractor graphics) {
			MenuTab picked = null;
			if (this.screen instanceof NanoScreen nano) {
				for (MenuTab tab : nano.tabs) {
					if (tab.picked()) {
						picked = tab;
					}
				}
			}
			MenuTab.headerLine(graphics, this.getX(), this.getY() - 2, this.getWidth(), picked);
			MenuTab.tile(graphics, this.minecraft.level != null ? MenuTab.FOOTER_LINE_IN_WORLD : MenuTab.FOOTER_LINE, this.getX(), this.getBottom(),
				0.0F, 0.0F, this.getWidth(), 2, 32, 2);
		}

		/** The notes' words, as they read (for the tests). */
		final List<String> texts = new ArrayList<>();

		void note(final Component text) {
			this.texts.add(text.getString());
			final Note note = new Note(this.screen.getFont().split(text, this.getRowWidth()));
			this.addEntry(note, note.lines.size() * (this.screen.getFont().lineHeight + 1) + 6);
		}

		/** A note's gray lines, wrapped to the buttons' width and centered (nothing to click). */
		private final class Note extends AbstractEntry {
			final List<net.minecraft.util.FormattedCharSequence> lines;

			Note(final List<net.minecraft.util.FormattedCharSequence> lines) {
				this.lines = lines;
			}

			@Override
			public List<? extends net.minecraft.client.gui.narration.NarratableEntry> narratables() {
				return List.of();
			}

			@Override
			public List<? extends net.minecraft.client.gui.components.events.GuiEventListener> children() {
				return List.of();
			}

			@Override
			public void extractContent(final net.minecraft.client.gui.GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final boolean hovered,
				final float a) {
				int y = this.getContentY() + 3;
				for (net.minecraft.util.FormattedCharSequence line : this.lines) {
					graphics.centeredText(NoteList.this.screen.getFont(), line, NoteList.this.screen.width / 2, y, 0xFFAAAAAA);
					y += NoteList.this.screen.getFont().lineHeight + 1;
				}
			}
		}
	}

	@Override
	protected void addOptions() {
		this.switches.clear();
		this.takeOut = null;
		final boolean live = live();
		switch (this.page) {
			case POWERS -> this.powersPage(live);
			case NANITES -> this.nanitesPage(live);
			case CONTROLS -> this.controlsPage();
			case LOOK -> this.lookPage();
		}
	}

	/**
	 * The powers' groups on the Powers tab: the power wheel's pages (Move, Body, Fight, World, Water), then the ones that
	 * work by themselves. A power not named here goes in a last group of its own.
	 */
	private static final long[][] GROUPS = new long[][]{
		{8L, 32768L, 64L, 131072L, 1024L, 2147483648L, 128L, 4L, 32L, 8796093022208L},
		{256L, 524288L, 2L, 65536L, 262144L, 16777216L, 16384L, 4096L, 1048576L},
		{512L, 4194304L, 268435456L, 8388608L, 2097152L},
		{8192L, 17179869184L, 34359738368L, 2048L, 8589934592L, 4398046511104L, 2199023255552L, 4294967296L, 134217728L},
		{1073741824L, 1099511627776L},
		{16L, 33554432L, 67108864L, 536870912L, 68719476736L, 549755813888L, 274877906944L}
	};

	private static Component groupName(final int group) {
		return switch (group) {
			case 0 -> Txt.t("wheel.page.move", "Move");
			case 1 -> Txt.t("wheel.page.body", "Body");
			case 2 -> Txt.t("wheel.page.fight", "Fight");
			case 3 -> Txt.t("wheel.page.world", "World");
			case 4 -> Txt.t("screen.group.water", "Water and weather");
			case 5 -> Txt.t("screen.group.by_themselves", "By themselves");
			default -> Txt.t("screen.group.more", "More");
		};
	}

	/** Powers: how to get them (if you haven't yet), all of them at once, then each one, in the wheel's groups. */
	private void powersPage(final boolean live) {
		if (!live) {
			this.note(Txt.t("screen.this_world_doesnt_have_nanotech", "This world doesn't have Nanotech Body, so powers are off here"));
		} else if (!NanoAttachments.get(this.minecraft.player).absorbed()) {
			// how to get them (1.9.0), as a ladder ticked as you climb it (1.11.0, the Getting started panel)
			this.note(Txt.t("screen.you_havent_absorbed_any_nanites", "No nanites in you right now (right-click the Nanites item to take them in)"));
			this.list.addHeader(Txt.t("screen.getting_started", "Getting started").withStyle(ChatFormatting.YELLOW));
			this.note(step(NanoAdvancements.done("seeded"), Txt.t("screen.step.seeds", "Seed Nanites: a copper ingot, 4 iron nuggets and 4 redstone make 8."
				+ " Some villagers and wandering traders sell them.")));
			this.note(step(NanoAdvancements.done("lights_on") || NanoAdvancements.done("hold_back_the_lava") || NanoAdvancements.done("home_in_one_sip")
				|| NanoAdvancements.done("let_it_dig") || NanoAdvancements.done("tagged"), Txt.t("screen.step.gadgets",
				"Gadgets: Seed Nanites make lights, lava plugs, a drink that takes you home and more (see your recipe book).")));
			this.note(step(NanoAdvancements.done("the_real_thing"), Txt.t("screen.step.nanites", "Nanites: 2 iron blocks, a diamond, a repeater, redstone,"
				+ " 2 gold nuggets and 2 iron nuggets (in your recipe book once you've held a diamond).")));
		}
		// (1.19.0: one paragraph, not three)
		final var me = this.minecraft.player;
		final boolean costs = me == null || nanotechbody.form.EnergyRules.fair(me);
		final boolean chills = !nanotechbody.form.WorldPowers.noChill;
		if (costs || chills) {
			this.note(costs && chills ? Txt.t("screen.powers.about", "In survival, powers run on energy, the bar over your hunger, and it refills as you"
					+ " rest. Cold (a snowball, powder snow...) chills your nanites: the big reshaping powers stop a moment. Point at a power for more.")
				: costs ? Txt.t("screen.powers.about_energy", "In survival, powers run on energy, the bar over your hunger, and it refills as you rest."
					+ " Point at a power for more.")
				: Txt.t("screen.cold", "Cold (a snowball, powder snow...) chills your nanites: the big reshaping powers stop a moment."));
		}
		this.list.addBig(switchFor(NanoFeatures.MASTER, Txt.t("screen.all_powers", "All powers"),
			Txt.t("screen.every_power_at_once_off", "Every power at once. Off: you keep the cube look, but no forms or powers."), live));

		final List<PowerGuide.Power> powers = new ArrayList<>(PowerGuide.powers());
		for (int group = 0; group <= GROUPS.length; group++) {
			final List<PowerGuide.Power> here = new ArrayList<>();
			if (group < GROUPS.length) {
				for (long bit : GROUPS[group]) {
					for (PowerGuide.Power power : powers) {
						if (power.bit() == bit) {
							here.add(power);
						}
					}
				}
				powers.removeAll(here);
			} else {
				here.addAll(powers); // (any left over)
			}
			if (here.isEmpty()) {
				continue;
			}
			this.list.addHeader(groupName(group).copy().withStyle(ChatFormatting.AQUA));
			for (int i = 0; i < here.size(); i += 2) {
				this.list.addSmall(powerSwitch(here.get(i), live), i + 1 < here.size() ? powerSwitch(here.get(i + 1), live) : null);
			}
		}
	}

	/** Nanites: taking them out, keeping what's inside them, the junk they eat, what they've been fed, your markers. */
	private void nanitesPage(final boolean live) {
		this.list.addBig(this.takeOutButton(live));
		this.list.addBig(this.keepButton(live));
		// 1.19.5: what your nanites pick up, leave and eat (it was "what counts as junk")
		this.list.addBig(net.minecraft.client.gui.components.Button.builder(Txt.t("screen.pickup", "What your nanites pick up..."),
			button -> this.minecraft.gui.setScreen(new nanotechbody.client.pickup.PickupScreen(this))).build());
		this.upgrades(live);
		this.markers(live);
	}

	/**
	 * What your nanites have been fed (1.14.0), a row for each kind: how good it is now, and a button that feeds it the
	 * next level from your inventory (the power wheel's Upgrades page does the same).
	 */
	private void upgrades(final boolean live) {
		final var me = this.minecraft.player;
		if (!live || me == null) {
			return;
		}
		final int packed = nanotechbody.form.Upgrades.of(me);
		this.shownUpgrades = packed;
		this.list.addHeader(Txt.t("wheel.page.upgrades", "Upgrades").withStyle(ChatFormatting.AQUA));
		final boolean have = NanoAttachments.get(me).absorbed();
		final boolean free = !nanotechbody.form.EnergyRules.fair(me);
		this.note(free ? Txt.t("wheel.upgrade.free", "Upgrades count where powers cost energy (not here).")
			: Txt.t("screen.upgrades.how", "Feed your nanites to make them stronger: here, on the power wheel's Upgrades page, or hold %s and press %s with"
				+ " the food in your hand.", this.minecraft.options.keyShift.getTranslatedKeyMessage(), NanoInput.keyName(NanoInput.SUIT_KEY)));
		for (nanotechbody.form.Upgrades.Track track : nanotechbody.form.Upgrades.Track.values()) {
			final int level = nanotechbody.form.Upgrades.level(packed, track);
			final boolean best = level >= nanotechbody.form.Upgrades.TOP;
			final int cost = track.nextCost(level);
			// (1.29.0: from III the next level eats a Swarm Heart)
			final net.minecraft.world.item.Item eats = best ? track.food : track.nextFood(level);
			final int carried = me.getInventory().countItem(eats);
			final Component name = level == 0 ? nanotechbody.server.UpgradeServer.name(track)
				: Component.empty().append(nanotechbody.server.UpgradeServer.name(track)).append(" " + nanotechbody.server.UpgradeServer.roman(level));
			final Component food = new net.minecraft.world.item.ItemStack(eats).getHoverName();
			// (one wide button a track, its level and what the next one eats: two half ones ran out of room in most languages)
			final Component does = Component.literal(level == 0
					? Txt.s("wheel.upgrade.none", "Not fed yet: %s.", nanotechbody.server.UpgradeServer.effect(track, 0).getString())
					: Txt.s("wheel.upgrade.now", "Now: %s.", nanotechbody.server.UpgradeServer.effect(track, level).getString()))
				.append(best ? Component.empty() : Component.literal(" " + Txt.s("wheel.upgrade.next", "Next: %s.",
					nanotechbody.server.UpgradeServer.effect(track, level + 1).getString())));
			final net.minecraft.client.gui.components.Button feed = net.minecraft.client.gui.components.Button.builder(
					Txt.t("screen.upgrade.row", "%s: %s", name, best ? Txt.t("wheel.upgrade.best", "As good as it gets")
						: Txt.t("screen.upgrade.feed", "feed it %s %s", cost + "\u00d7", food)), button -> {
					NanoInput.send(new NanoPayloads.InsideAct(NanoPayloads.InsideAct.FEED, track.ordinal()));
					button.active = false;
				})
				.tooltip(Tooltip.create(best || free ? does : does.copy().append("\n").append(Txt.t("wheel.upgrade.needs",
					"Needs %s %s (you have %s)", cost + "\u00d7", food, carried).withStyle(carried >= cost ? ChatFormatting.GRAY : ChatFormatting.RED))))
				.build();
			feed.active = have && !best && !free && (me.isCreative() || carried >= cost);
			this.list.addBig(feed);
		}
	}

	/** Controls: Classic or Simple, the gestures, the power wheel's switches, and every power's key. */
	private void controlsPage() {
		this.list.addBig(this.controlsButton());
		this.list.addHeader(Txt.t("screen.gestures", "Gestures").withStyle(ChatFormatting.AQUA));
		this.note(Txt.t("screen.off_its_power_only_starts", "Off: its power only starts from its own key"));
		this.list.addSmall(
			gestureSwitch("taps", "Double-tap crouch", "Copy or disguise as what you're looking at.", "Changing back still takes a double tap.",
				nanotechbody.form.Gestures.TAPS, NanoInput.COPY_KEY),
			gestureSwitch("ball", "Sprint + crouch", "Roll up into the ball.", "Tapping crouch as a ball still stands you up.",
				nanotechbody.form.Gestures.BALL, NanoInput.BALL_KEY));
		this.list.addSmall(
			gestureSwitch("swarm", "Crouch + jump", "Come apart into the scout swarm.", "Crouch + jump still pulls you back together.",
				nanotechbody.form.Gestures.SWARM, NanoInput.SWARM_KEY),
			gestureSwitch("thrust", "Jump twice in the air", "Thrusters on (just above the ground, hold the second jump a moment).", "Jumping twice still turns them off.",
				nanotechbody.form.Gestures.THRUST, NanoInput.THRUST_KEY));
		this.list.addSmall(
			gestureSwitch("glide", "Jump in the air", "Open the glider.", "", nanotechbody.form.Gestures.GLIDE, NanoInput.GLIDE_KEY),
			gestureSwitch("blast", "Crouch + punch", "Let the kinetic charge out.", "", nanotechbody.form.Gestures.BLAST, NanoInput.BLAST_KEY));
		this.list.addSmall(
			gestureSwitch("bridge", "Crouch at an edge", "Keep pushing forward: a bridge out the way you look.", "",
				nanotechbody.form.Gestures.BRIDGE, NanoInput.BRIDGE_KEY),
			gestureSwitch("climb", "Jump at a wall", "Grab the wall and climb.", "", nanotechbody.form.Gestures.CLIMB, NanoInput.CLIMB_KEY));
		this.list.addSmall(
			gestureSwitch("swarmshot", "Punch a far mob", "With an empty hand: throw a swarm shot at it.", "",
				nanotechbody.form.Gestures.SWARM_SHOT, NanoInput.SWARM_SHOT_KEY), null);
		this.list.addHeader(Txt.t("screen.wheel_section", "Power wheel").withStyle(ChatFormatting.AQUA));
		this.list.addSmall(
			lookSwitch("taprepeat", "Tap the wheel key", "A quick tap of the power wheel's key (not held) uses the last power you picked on the wheel again."
				+ " Off: a tap opens the wheel and leaves it open.", NanoSettings.tapRepeats, value -> NanoSettings.tapRepeats = value),
			lookSwitch("keeppick", "Wheel keeps your pick", "On the power wheel, the last power you pointed at stays picked when the pointer"
				+ " moves off it (back to the middle lets go of it), and letting go of the key uses it. Off: only the power under the pointer"
				+ " is picked.", NanoSettings.wheelKeepsPick, value -> NanoSettings.wheelKeepsPick = value));
		this.list.addBig(net.minecraft.client.gui.components.Button.builder(Txt.t("screen.keys_for_every_power", "Keys for every power..."),
				button -> this.minecraft.gui.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(this, this.options)))
			.tooltip(Tooltip.create(Txt.t("screen.keys_tip", "Every power has a key in Controls, under Nanotech Body. The ones for gestures are"
				+ " empty until you set them: handy with a gesture switched off, or with a controller. Or hold %s for the power wheel:"
				+ " everything you can do right now, around your crosshair.", NanoInput.keyName(NanoInput.WHEEL_KEY))))
			.build());
	}

	/** Look: your look and the suit's colors (everyone sees them), then what only changes your own screen. */
	private void lookPage() {
		this.list
			.addBig(
				Button.builder(Txt.t("screen.your_look", "Your look...", new Object[0]), button -> this.minecraft.gui.setScreen(new LookScreen(this)))
					.tooltip(
						Tooltip.create(
							Txt.t(
								"screen.your_look.tip",
								"How you look to everyone, with a turning preview of you: where what's inside you shows, the suit's style and mask, the nanites' shape, the firework's picture...",
								new Object[0]
							)
						)
					)
					.build()
			);
		this.list.addHeader(Txt.t("screen.suit_colors", "Suit colors (everyone sees them)", new Object[0]).withStyle(ChatFormatting.AQUA));
		this.list
			.addSmall(
				suitColor(
					true,
					NanoSettings.suitPlates,
					Txt.t("screen.suit_plates", "Plates", new Object[0]),
					Txt.t("screen.suit_plates.about", "The color of your suit's armor plates, mask and gauntlets.", new Object[0])
				),
				suitColor(
					false,
					NanoSettings.suitLights,
					Txt.t("screen.suit_lights", "Lights", new Object[0]),
					Txt.t("screen.suit_lights.about", "The color of your suit's light lines, eye slits and glow, and of its heads-up display.", new Object[0])
				)
			);
		Screen self = this;
		this.list
			.addSmall(
				Button.builder(
						Txt.t("screen.any_color.plates", "Any plate color...", new Object[0]),
						button -> this.minecraft.gui.setScreen(new ColorPickerScreen(self, true))
					)
					.tooltip(Tooltip.create(Txt.t("screen.any_color.about", "216 colors to pick from, beyond the dyes.", new Object[0])))
					.build(),
				Button.builder(
						Txt.t("screen.any_color.lights", "Any light color...", new Object[0]),
						button -> this.minecraft.gui.setScreen(new ColorPickerScreen(self, false))
					)
					.tooltip(Tooltip.create(Txt.t("screen.any_color.about", "216 colors to pick from, beyond the dyes.", new Object[0])))
					.build()
			);
		this.list.addHeader(Txt.t("screen.only_on_your_screen", "Only on your screen", new Object[0]).withStyle(ChatFormatting.AQUA));
		this.list
			.addSmall(
				lookSwitch(
					"body",
					"Cube body",
					"Your body and other players' drawn as cubes. Off: the normal look (powers still work).",
					NanoSettings.enabled,
					value -> NanoSettings.enabled = value
				),
				lookSwitch(
					"labels", "Form names", "Show a form's name for a moment when you change into it.", NanoSettings.labels, value -> NanoSettings.labels = value
				)
			);
		this.list
			.addSmall(
				lookSwitch("shimmer", "Shimmer", "Cubes catch the light as you move.", NanoSettings.shimmer, value -> NanoSettings.shimmer = value),
				lookSwitch(
					"glow",
					"Glow",
					"The nanites' light: between the cubes, sweeps, sparks, shockwaves and trails.",
					NanoSettings.glow,
					value -> NanoSettings.glow = value
				)
			);
		this.list
			.addSmall(
				lookSwitch("detail", "Close-up detail", "The machined look of each cube up close.", NanoSettings.detail, value -> {
					NanoSettings.detail = value;
					TileTextures.clear();
				}),
				lookSwitch(
					"climbview",
					"Climbing view",
					"While climbing in first person, the view eases back off the wall so you can see yourself.",
					NanoSettings.climbView,
					value -> NanoSettings.climbView = value
				)
			);
		this.list
			.addSmall(
				lookSwitch(
					"waveview",
					"Bridge wave view",
					"Riding your bridge's wave, the view sits just behind and above the wave. Off: plain first person.",
					NanoSettings.waveView,
					value -> NanoSettings.waveView = value
				),
				lookSwitch(
					"flighttime",
					"Flight time left",
					"Flying on thrusters or as the swarm, the number by the energy bar is how long you can keep flying at what you're spending now, and it beeps at 10 and 5 seconds left. Off: the plain number.",
					NanoSettings.flightTime,
					value -> NanoSettings.flightTime = value
				)
			);
		this.list
			.addSmall(
				lookSwitch(
					"aimmarks",
					"Aiming marks",
					"With an empty hand, four small corners show what your grapple arm would take hold of (four points: it pulls you straight there), and a mob a swarm shot would hit gets a thin cyan frame.",
					NanoSettings.aimMark,
					value -> NanoSettings.aimMark = value
				),
				lookSwitch(
					"trail",
					"Ball trail",
					"A fast ball leaves a short trail of its cubes behind it, yours and other players'.",
					NanoSettings.trail,
					value -> NanoSettings.trail = value
				)
			);
		this.list
			.addSmall(
				lookSwitch("hands", "Cube hands", "Your first-person hands made of cubes too.", NanoSettings.cubeHands, value -> NanoSettings.cubeHands = value),
				lookSwitch("armor", "Cube armor", "Armor drawn as cubes over the body.", NanoSettings.cubeArmor, value -> NanoSettings.cubeArmor = value)
			);
		this.list
			.addSmall(
				lookSwitch(
					"skyview",
					"Sky view",
					"Up in the air in the suit, the visor marks creatures out in the open below (red: they'd hurt you), villages, your markers and beacons, shows your height over the ground, and where a glide or a fall will come down.",
					NanoSettings.skyView,
					value -> NanoSettings.skyView = value
				),
				lookSwitch(
					"threats",
					"Threat arrows",
					"In the suit, a red arrow round your crosshair points to each creature within 24 blocks that's after you and out of view, with how far it is: at the top, in front of you; at the bottom, behind. It flashes when one is close or a creeper is about to blow.",
					NanoSettings.threats,
					value -> NanoSettings.threats = value
				)
			);
		this.list
			.addSmall(
				lookSwitch(
					"threatping",
					"Threat ping",
					"A soft ping when a threat arrow comes up (higher when it's within 8 blocks).",
					NanoSettings.threatPing,
					value -> NanoSettings.threatPing = value
				),
				lookSwitch(
					"visorclock",
					"Visor clock",
					"In the suit, the time of day under ARM (where there is one), and the name of a biome you come into under the compass for a few seconds.",
					NanoSettings.visorClock,
					value -> NanoSettings.visorClock = value
				)
			);
		CycleButton<Integer> quality = CycleButton.<Integer>builder(level -> {
				return switch (level) {
					case 0 -> Txt.t("screen.quality.high", "High", new Object[0]);
					default -> Txt.t("screen.quality.normal", "Normal", new Object[0]);
					case 2 -> Txt.t("screen.quality.low", "Low", new Object[0]);
					case 3 -> Txt.t("screen.quality.lowest", "Lowest", new Object[0]);
				};
			}, NanoSettings.quality)
			.withValues(List.of(3, 2, 1, 0))
			.withTooltip(
				value -> {
					return Tooltip.create(
						switch (value) {
							case 0 -> Txt.t(
								"screen.quality.about.high",
								"A cube for every skin pixel, near and far: the most detail, and the hardest on your computer.",
								new Object[0]
							);
							default -> Txt.t(
								"screen.quality.about.normal",
								"A cube for every skin pixel up close, and bigger cubes far away, where they look the same.",
								new Object[0]
							);
							case 2 -> Txt.t("screen.quality.about.low", "Bigger cubes sooner (past 12 and 32 blocks): easier on slower computers.", new Object[0]);
							case 3 -> Txt.t("screen.quality.about.lowest", "Bigger cubes even up close: the easiest on slow computers.", new Object[0]);
						}
					);
				}
			)
			.create(Txt.t("screen.quality", "Quality", new Object[0]), (button, value) -> NanoSettings.quality = value);
		this.list.addSmall(new NanoScreen.FillSlider(), quality);
		this.list
			.addSmall(
				lookSwitch(
					"mannequins", "Cube mannequins", "Mannequins drawn as cubes too.", NanoSettings.cubeMannequins, value -> NanoSettings.cubeMannequins = value
				),
				hintsButton()
			);
	}

	private AbstractWidget powerSwitch(final PowerGuide.Power power, final boolean live) {
		final net.minecraft.network.chat.MutableComponent tip = Txt.t("screen.power_how", "%s.", cap(power.how())).withStyle(ChatFormatting.YELLOW)
			.append(Component.literal("\n" + power.more()).withStyle(ChatFormatting.WHITE));
		final net.minecraft.client.player.LocalPlayer self = net.minecraft.client.Minecraft.getInstance().player;
		if (power.bit() == NanoFeatures.SUIT && self != null && !nanotechbody.form.SuitEnchants.of(self).isEmpty()) {
			// what's soaked into your suit, by the pieces it works on
			tip.append(Txt.t("screen.your_suits_enchantments_switch_them", "\nYour suit's enchantments (switch them in the power wheel):").withStyle(ChatFormatting.LIGHT_PURPLE));
			for (Component line : nanotechbody.form.SuitEnchants.describe(nanotechbody.form.SuitEnchants.of(self), nanotechbody.form.SuitEnchants.off(self))) {
				tip.append(Component.literal("\n")).append(line);
			}
		}
		return switchFor(power.bit(), Component.literal(power.name()), tip, live);
	}

	/**
	 * Controls: Classic or Simple (1.9.0, for trackpads). Simple switches the combos off (double-tap crouch, crouch + jump,
	 * sprint + crouch: they're on the power wheel, and a tap of its key repeats the last one), takes things in with the
	 * suit key alone (the suit itself is on the wheel), makes big landings superhero landings by themselves, and turns on
	 * the game's own toggle crouch and toggle sprint (back as they were when you switch back).
	 */
	private AbstractWidget controlsButton() {
		return CycleButton.<Boolean>builder(simple -> simple ? Txt.t("screen.controls.simple", "Simple") : Txt.t("screen.controls.classic", "Classic"),
				NanoSettings.simpleControls)
			.withValues(List.of(false, true))
			.withTooltip(value -> Tooltip.create(Txt.t("screen.controls.about", "Simple: for trackpads and one hand on the keys. %s takes things in"
				+ " with no crouch (the suit is on the power wheel), falls of 8 blocks or more land as superhero landings by themselves,"
				+ " crouch and sprint become taps, and the two-key moves stay off whatever their switches below say. Classic: your keys"
				+ " and the switches below, as they are.", NanoInput.keyName(NanoInput.SUIT_KEY))))
			.create(Txt.t("screen.controls", "Controls"), (button, value) -> {
				setSimple(this.minecraft, value);
				this.rebuildWidgets();
			});
	}

	/** Simple controls on or off, with the game's own toggles to match (put back as they were when it's switched off). */
	public static void setSimple(final Minecraft minecraft, final boolean simple) {
		if (simple == NanoSettings.simpleControls) {
			return;
		}
		NanoSettings.simpleControls = simple;
		final var options = minecraft.options;
		if (simple) {
			NanoSettings.simpleToggles = (options.toggleCrouch().get() ? 1 : 0) | (options.toggleSprint().get() ? 2 : 0);
			options.toggleCrouch().set(true);
			options.toggleSprint().set(true);
		} else {
			options.toggleCrouch().set((NanoSettings.simpleToggles & 1) != 0);
			options.toggleSprint().set((NanoSettings.simpleToggles & 2) != 0);
		}
		options.save();
		NanoSettings.save();
		NanoInput.sendGestures();
	}

	private static AbstractWidget gestureSwitch(final String id, final String name, final String does, final String still, final int bit,
		final net.minecraft.client.KeyMapping key) {
		final String keyName = key.isUnbound() ? Txt.s("screen.key_not_set", "not set yet (Keys for every power...)") : key.getTranslatedKeyMessage().getString();
		final String stillText = still.isEmpty() ? "" : Txt.s("screen.gesture." + id + ".still", still);
		final Component tip = Txt.t("screen.gesture." + id + ".does", does).withStyle(ChatFormatting.YELLOW)
			.append((stillText.isEmpty() ? Txt.t("screen.gesture.off", "\nOff: it only starts from its own key.")
				: Txt.t("screen.gesture.off_still", "\nOff: it only starts from its own key. %s", stillText))
				.append(Txt.t("screen.gesture.its_key", "\nIts key: %s", keyName)).withStyle(ChatFormatting.WHITE));
		// (Simple controls: the combos are off whatever their switches say, so they're shown greyed out)
		final boolean simpleOff = NanoSettings.simpleControls && (bit & nanotechbody.form.Gestures.COMBOS) != 0;
		final CycleButton<Boolean> button = CycleButton.onOffBuilder(NanoSettings.ownGesture(bit))
			.withTooltip(value -> Tooltip.create(simpleOff ? Txt.t("screen.gesture.simple_off", "Off with Simple controls: on the power wheel instead (Controls, above).")
				: tip))
			.create(Txt.t("screen.gesture." + id, name), (b, value) -> {
				NanoSettings.setGesture(bit, value);
			});
		button.active = !simpleOff;
		return button;
	}

	private static String cap(final String text) {
		return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}

	/**
	 * A suit color button: the suit's own color, then the sixteen dyes (named the way the game names them); the lights
	 * also copper, and silver, gold and the rainbow once their challenges are done (1.11.0).
	 */
	private static AbstractWidget suitColor(final boolean plates, final int value, final Component name, final Component about) {
		final List<Integer> values = new java.util.ArrayList<>();
		for (int i = 0; i < nanotechbody.form.SuitColors.COUNT; i++) {
			values.add(i);
		}
		// (1.23.0) a color picked on the Any color screen: in the list too, so the button can show it
		if (nanotechbody.form.SuitColors.palette(value)) {
			values.add(value);
		}
		if (!plates) {
			values.add(nanotechbody.form.SuitColors.COPPER);
			for (int i = nanotechbody.form.SuitColors.SILVER; i <= nanotechbody.form.SuitColors.ELECTRIC; i++) {
				if (NanoAdvancements.done(nanotechbody.form.SuitColors.earnedBy(i)) || i == value) {
					values.add(i);
				}
			}
		}
		final Component earned = plates ? about : about.copy().append(" ").append(Txt.t("screen.suit_color.earned",
			"Silver, gold, a slow rainbow shimmer and electric lights are earned with challenges in the Nanotech Body advancements (press L)."));
		return CycleButton.<Integer>builder(index -> {
				final net.minecraft.world.item.DyeColor dye = nanotechbody.form.SuitColors.dye(index);
				final int rgb = plates ? nanotechbody.form.SuitColors.plateTint(index) : nanotechbody.form.SuitColors.lightColor(index);
				final Component word = !plates && index == nanotechbody.form.SuitColors.COPPER ? Txt.t("screen.suit_color.copper", "Copper")
					: !plates && index == nanotechbody.form.SuitColors.SILVER ? Txt.t("screen.suit_color.silver", "Silver")
					: !plates && index == nanotechbody.form.SuitColors.GOLD ? Txt.t("screen.suit_color.gold", "Gold")
					: !plates && index == nanotechbody.form.SuitColors.RAINBOW ? Txt.t("screen.suit_color.rainbow", "Rainbow shimmer")
					: !plates && index == nanotechbody.form.SuitColors.ELECTRIC ? Txt.t("screen.suit_color.electric", "Electric")
					: nanotechbody.form.SuitColors.palette(index) ? Txt.t("screen.suit_color.custom", "Custom")
					: dye != null ? Component.translatable("color.minecraft." + dye.getName())
					: plates ? Txt.t("screen.suit_color.graphite", "Graphite") : Txt.t("screen.suit_color.nanite_cyan", "Nanite cyan");
				// a little square of the color, then its name in the button's own white
				return Component.empty().append(Component.literal("\u25A0").withStyle(style -> style.withColor(rgb))).append(" ").append(word);
			}, value)
			.withValues(values)
			.withTooltip(v -> Tooltip.create(earned))
			.create(name, (button, v) -> {
				if (plates) {
					NanoSettings.setSuitColors(v, NanoSettings.suitLights);
				} else {
					NanoSettings.setSuitColors(NanoSettings.suitPlates, v);
				}
			});
	}

	/** (1.33.3) The control hints: on (they find their corner), in the left one, in the right one, or off. */
	private static AbstractWidget hintsButton() {
		final Component shown = Txt.t("screen.look.hints", "Control hints");
		final Component left = Txt.t("screen.look.hints.left", "Left");
		final Component right = Txt.t("screen.look.hints.right", "Right");
		final Component on = net.minecraft.network.chat.CommonComponents.OPTION_ON;
		final Component off = net.minecraft.network.chat.CommonComponents.OPTION_OFF;
		final Component cut = cut(shown, on, off, left, right);
		final int now = NanoSettings.hints ? NanoSettings.hintSide : 3;
		return CycleButton.<Integer>builder(value -> value == 0 ? on : value == 1 ? left : value == 2 ? right : off, now)
			.withValues(List.of(0, 1, 2, 3))
			.withTooltip(value -> tip(cut, shown, Txt.t("screen.look.hints.about", "While you're in a form, a short list in a top corner of what your keys do in it, powers that work on top of it included. By itself it takes the left corner, or the right one while another mod's map is in the left.")))
			.create(cut != null ? cut : shown, (button, value) -> {
				NanoSettings.hints = value != 3;
				NanoSettings.hintSide = value == 3 ? 0 : value;
			});
	}

	private static AbstractWidget lookSwitch(final String id, final String name, final String about, final boolean value,
		final java.util.function.Consumer<Boolean> setter) {
		final Component shown = Txt.t("screen.look." + id, name);
		final Component cut = cut(shown, net.minecraft.network.chat.CommonComponents.OPTION_ON, net.minecraft.network.chat.CommonComponents.OPTION_OFF);
		return CycleButton.onOffBuilder(value)
			.withTooltip(v -> tip(cut, shown, Txt.t("screen.look." + id + ".about", about)))
			.create(cut != null ? cut : shown, (button, v) -> setter.accept(v));
	}

	/**
	 * "Keep items with nanites" (1.9.0 here too; first on the power wheel's Inside you page): taking your nanites out,
	 * what's inside them stays with them.
	 */
	private AbstractWidget keepButton(final boolean live) {
		final var me = this.minecraft.player;
		final boolean have = me != null && NanoAttachments.get(me).absorbed();
		final AbstractWidget button = CycleButton.onOffBuilder(me != null && nanotechbody.form.Inside.of(me).keep())
			.withTooltip(v -> Tooltip.create(Txt.t("wheel.inside.keep.does",
				"Taking your nanites out, what's inside them stays with them (on the Nanites item, for when you take them in again). Off: it comes out into your inventory.")))
			.create(Txt.t("wheel.inside.keep", "Keep items with nanites"), (b, v) -> NanoInput.send(new nanotechbody.net.NanoPayloads.InsideAct(
				nanotechbody.net.NanoPayloads.InsideAct.KEEP, v ? 1 : 0)));
		button.active = live && have;
		return button;
	}

	/** Taking your nanites out: click once, then again to be sure (it's no thing to do by a slip). */
	private net.minecraft.client.gui.components.Button takeOutButton(final boolean live) {
		final var me = this.minecraft.player;
		final boolean have = me != null && NanoAttachments.get(me).absorbed();
		final net.minecraft.client.gui.components.Button button = net.minecraft.client.gui.components.Button.builder(
				Txt.t("screen.take_out", "Take your nanites out"), b -> {
					if (this.ticks - this.takeOutAskedAt > TAKE_OUT_WAIT) {
						this.takeOutAskedAt = this.ticks;
						b.setMessage(Txt.t("screen.take_out.again", "Click again to take them out"));
						return;
					}
					this.onClose();
					TakeOutWarning.takeOut(this.minecraft); // (asks first if what's inside them won't all fit)
				})
			.tooltip(Tooltip.create(have ? Txt.t("screen.take_out.tip",
				"Out of your body and into your inventory as the Nanites item, with your suit's enchantments. Right-click it to take them in again.")
				: Txt.t("screen.take_out.none", "You don't have any nanites in you right now.")))
			.build();
		button.active = live && have;
		this.takeOut = button;
		return button;
	}

	@Override
	public void tick() {
		super.tick();
		this.ticks++;
		if (this.takeOut != null && this.takeOutAskedAt != NOT_ASKED && this.ticks - this.takeOutAskedAt > TAKE_OUT_WAIT) {
			// not clicked again: back to how it was
			this.takeOut.setMessage(Txt.t("screen.take_out", "Take your nanites out"));
			this.takeOutAskedAt = NOT_ASKED;
		}
		// the world has the last word: show what it says (a switch it didn't take flips back)
		if (this.minecraft.player == null || this.ticks % 5 != 0) {
			return;
		}
		if (this.page == Page.NANITES && this.shownUpgrades != -1 && nanotechbody.form.Upgrades.of(this.minecraft.player) != this.shownUpgrades) {
			// fed: the rows again, with the new levels (where the list was scrolled to)
			final double scrolled = this.list.scrollAmount();
			this.rebuildWidgets();
			this.list.setScrollAmount(scrolled);
			return;
		}
		final NanoState state = NanoAttachments.get(this.minecraft.player);
		for (Switch entry : this.switches) {
			if (entry.button != null && this.ticks - entry.clickedAt > 20 && entry.button.getValue() != state.feature(entry.bit)) {
				entry.button.setValue(state.feature(entry.bit));
			}
		}
	}

	@Override
	public void removed() {
		NanoSettings.save();
		super.removed();
	}

	/** How much of each slot a cube fills: 50% (gaps between the cubes) to 100% (none). */
	private static final class FillSlider extends AbstractSliderButton {
		FillSlider() {
			super(0, 0, 150, 20, Component.empty(), (NanoSettings.cubeFill - 0.5) / 0.5);
			this.setTooltip(Tooltip.create(Txt.t("screen.how_much_of_its_space", "How much of its space each cube fills: smaller cubes leave gaps between them.")));
			this.updateMessage();
		}

		private float fill() {
			return (float) (0.5 + this.value * 0.5);
		}

		@Override
		protected void updateMessage() {
			this.setMessage(Txt.t("screen.cube_size", "Cube size: %s%%", Math.round(this.fill() * 100.0F)));
		}

		@Override
		protected void applyValue() {
			NanoSettings.cubeFill = this.fill();
		}
	}
}
