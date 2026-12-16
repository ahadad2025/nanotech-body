package nanotechbody.client;

import nanotechbody.Txt;
import java.util.ArrayList;
import java.util.List;
import nanotechbody.client.look.TileTextures;
import nanotechbody.client.voxel.VoxelLevels;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoState;
import nanotechbody.net.NanoPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * The Nanotech Body screen: every power with an on/off switch (point at one to see how to use it), and the
 * look settings that only change what you see. Opened with its key (I unless you change it), from the pause
 * menu, or with {@code /nano menu}. Everything here can also be done with the {@code /nano} chat command.
 */
public final class NanoScreen extends OptionsSubScreen {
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

	private CycleButton<Boolean> switchFor(final long bit, final Component name, final Component tip, final boolean live) {
		final Switch entry = new Switch(bit);
		// switched off for everyone in this world by whoever runs it: shown, but not yours to switch
		final boolean worldOff = !nanotechbody.form.WorldPowers.allows(bit);
		// (1.9.0: with no nanites in you, a switch says it needs them, instead of an Off that looks like something to click)
		final var me = Minecraft.getInstance().player;
		final boolean none = live && me != null && !NanoAttachments.get(me).absorbed();
		final CycleButton<Boolean> button = (none ? CycleButton.booleanBuilder(net.minecraft.network.chat.CommonComponents.OPTION_ON,
				Txt.t("screen.needs_nanites", "needs nanites").withStyle(ChatFormatting.GRAY), on(bit))
			: CycleButton.onOffBuilder(on(bit)))
			.withTooltip(value -> Tooltip.create(worldOff
				? Txt.t("screen.world_off", "Switched off for everyone in this world by whoever runs it (/nanoworld).") : tip))
			.create(worldOff ? Txt.t("screen.world_off_name", "%s (world)", name) : name, (b, value) -> {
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

	/** The game's list of options, and notes as tall as their lines. */
	private static final class NoteList extends net.minecraft.client.gui.components.OptionsList {
		private final OptionsSubScreen screen;

		NoteList(final Minecraft minecraft, final int width, final OptionsSubScreen screen) {
			super(minecraft, width, screen);
			this.screen = screen;
		}

		void note(final Component text) {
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
		final boolean live = live();
		this.list.addHeader(Txt.t("screen.powers", "Powers").withStyle(ChatFormatting.AQUA));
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
		final var me = this.minecraft.player;
		if (me == null || nanotechbody.form.EnergyRules.fair(me)) {
			this.note(Txt.t("screen.in_survival_powers_run_on", "In survival, powers run on energy: the bar over your hunger."));
			this.note(Txt.t("screen.it_refills_while_you_rest", "It refills while you rest. Point at a power to see its cost."));
		}
		if (!nanotechbody.form.WorldPowers.noChill) {
			this.note(Txt.t("screen.cold", "Cold (a snowball, powder snow...) chills your nanites: the big reshaping powers stop a moment."));
		}
		this.list.addBig(switchFor(NanoFeatures.MASTER, Txt.t("screen.all_powers", "All powers"),
			Txt.t("screen.every_power_at_once_off", "Every power at once. Off: you keep the cube look, but no forms or powers."), live));

		final List<PowerGuide.Power> powers = PowerGuide.powers();
		for (int i = 0; i < powers.size(); i += 2) {
			final AbstractWidget left = powerSwitch(powers.get(i), live);
			final AbstractWidget right = i + 1 < powers.size() ? powerSwitch(powers.get(i + 1), live) : null;
			this.list.addSmall(left, right);
		}
		this.list.addBig(this.takeOutButton(live));
		this.list.addBig(this.keepButton(live));
		// 1.12.0: what counts as junk (for Eat junk)
		this.list.addBig(net.minecraft.client.gui.components.Button.builder(Txt.t("screen.junk", "What counts as junk..."),
			button -> this.minecraft.gui.setScreen(new JunkScreen(this))).build());
		this.markers(live);

		this.list.addHeader(Txt.t("screen.gestures", "Gestures").withStyle(ChatFormatting.AQUA));
		this.list.addBig(this.controlsButton());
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
				+ " everything you can do right now, around your crosshair.", NanoInput.WHEEL_KEY.getTranslatedKeyMessage().getString())))
			.build());

		this.list.addHeader(Txt.t("screen.suit_colors", "Suit colors (everyone sees them)").withStyle(ChatFormatting.AQUA));
		this.list.addBig(net.minecraft.client.gui.components.Button.builder(Txt.t("screen.your_look", "Your look..."),
				button -> this.minecraft.gui.setScreen(new LookScreen(this)))
			.tooltip(Tooltip.create(Txt.t("screen.your_look.tip", "How you look to everyone, with a turning preview of you: where what's inside"
				+ " you shows, the suit's style and mask, the nanites' shape, the firework's picture...")))
			.build());
		this.list.addSmall(
			suitColor(true, NanoSettings.suitPlates, Txt.t("screen.suit_plates", "Plates"),
				Txt.t("screen.suit_plates.about", "The color of your suit's armor plates, mask and gauntlets.")),
			suitColor(false, NanoSettings.suitLights, Txt.t("screen.suit_lights", "Lights"),
				Txt.t("screen.suit_lights.about", "The color of your suit's light lines, eye slits and glow, and of its heads-up display.")));

		this.list.addHeader(Txt.t("screen.look_only_on_your_screen", "Look (only on your screen)").withStyle(ChatFormatting.AQUA));
		this.list.addSmall(
			lookSwitch("body", "Cube body", "Your body and other players' drawn as cubes. Off: the normal look (powers still work).",
				NanoSettings.enabled, value -> NanoSettings.enabled = value),
			lookSwitch("labels", "Form names", "Show a form's name for a moment when you change into it.", NanoSettings.labels,
				value -> NanoSettings.labels = value));
		this.list.addSmall(
			lookSwitch("shimmer", "Shimmer", "Cubes catch the light as you move.", NanoSettings.shimmer, value -> NanoSettings.shimmer = value),
			lookSwitch("glow", "Glow", "The nanites' light: between the cubes, sweeps, sparks, shockwaves and trails.", NanoSettings.glow,
				value -> NanoSettings.glow = value));
		this.list.addSmall(
			lookSwitch("detail", "Close-up detail", "The machined look of each cube up close.", NanoSettings.detail, value -> {
				NanoSettings.detail = value;
				TileTextures.clear();
			}),
			lookSwitch("climbview", "Climbing view", "While climbing in first person, the view eases back off the wall so you can see yourself.",
				NanoSettings.climbView, value -> NanoSettings.climbView = value));
		this.list.addSmall(
			lookSwitch("waveview", "Bridge wave view", "Riding your bridge's wave, the view sits just behind and above the wave. Off: plain first person.",
				NanoSettings.waveView, value -> NanoSettings.waveView = value),
			lookSwitch("flighttime", "Flight time left", "Flying on thrusters or as the swarm, the number by the energy bar is how long you can keep"
				+ " flying at what you're spending now, and it beeps at 10 and 5 seconds left. Off: the plain number.",
				NanoSettings.flightTime, value -> NanoSettings.flightTime = value));
		this.list.addSmall(
			lookSwitch("aimmark", "Swarm shot aiming mark", "With an empty hand, a mob a swarm shot would hit (within 32 blocks, nothing in the way)"
				+ " gets a thin cyan frame; past 32 blocks it's grey, with the distance.", NanoSettings.aimMark, value -> NanoSettings.aimMark = value),
			lookSwitch("trail", "Ball trail", "A fast ball leaves a short trail of its cubes behind it, yours and other players'.", NanoSettings.trail,
				value -> NanoSettings.trail = value));
		this.list.addSmall(
			lookSwitch("hands", "Cube hands", "Your first-person hands made of cubes too.", NanoSettings.cubeHands, value -> NanoSettings.cubeHands = value),
			lookSwitch("armor", "Cube armor", "Armor drawn as cubes over the body.", NanoSettings.cubeArmor, value -> NanoSettings.cubeArmor = value));
		final CycleButton<Integer> quality = CycleButton.<Integer>builder(level -> switch (level) {
				case VoxelLevels.HIGH -> Txt.t("screen.quality.high", "High");
				case VoxelLevels.LOW -> Txt.t("screen.quality.low", "Low");
				case VoxelLevels.LOWEST -> Txt.t("screen.quality.lowest", "Lowest");
				default -> Txt.t("screen.quality.normal", "Normal");
			}, NanoSettings.quality)
			.withValues(List.of(VoxelLevels.LOWEST, VoxelLevels.LOW, VoxelLevels.NORMAL, VoxelLevels.HIGH))
			.withTooltip(value -> Tooltip.create(switch (value) {
				case VoxelLevels.HIGH -> Txt.t("screen.quality.about.high", "A cube for every skin pixel, near and far: the most detail, and the"
					+ " hardest on your computer.");
				case VoxelLevels.LOW -> Txt.t("screen.quality.about.low", "Bigger cubes sooner (past 12 and 32 blocks): easier on slower computers.");
				case VoxelLevels.LOWEST -> Txt.t("screen.quality.about.lowest", "Bigger cubes even up close: the easiest on slow computers.");
				default -> Txt.t("screen.quality.about.normal", "A cube for every skin pixel up close, and bigger cubes far away, where"
					+ " they look the same.");
			}))
			.create(Txt.t("screen.quality", "Quality"), (button, value) -> NanoSettings.quality = value);
		this.list.addSmall(new FillSlider(), quality);
		this.list.addSmall(
			lookSwitch("mannequins", "Cube mannequins", "Mannequins drawn as cubes too.", NanoSettings.cubeMannequins,
				value -> NanoSettings.cubeMannequins = value),
			lookSwitch("hints", "Control hints", "While you're in a form, a short list in the top-left corner of what your keys do in it,"
				+ " powers that work on top of it included.", NanoSettings.hints, value -> NanoSettings.hints = value));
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
				+ " and the switches below, as they are.", NanoInput.SUIT_KEY.getTranslatedKeyMessage().getString())))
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

	private static AbstractWidget lookSwitch(final String id, final String name, final String about, final boolean value,
		final java.util.function.Consumer<Boolean> setter) {
		return CycleButton.onOffBuilder(value)
			.withTooltip(v -> Tooltip.create(Txt.t("screen.look." + id + ".about", about)))
			.create(Txt.t("screen.look." + id, name), (button, v) -> setter.accept(v));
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
