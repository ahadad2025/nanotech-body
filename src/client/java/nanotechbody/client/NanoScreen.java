package nanotechbody.client;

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

	/** A power switch, and when you last clicked it (it's left alone a moment, until the world has answered). */
	private static final class Switch {
		final int bit;
		@Nullable CycleButton<Boolean> button;
		int clickedAt = -100;

		Switch(final int bit) {
			this.bit = bit;
		}
	}

	private CycleButton<Boolean> switchFor(final int bit, final Component name, final Component tip, final boolean live) {
		final Switch entry = new Switch(bit);
		// switched off for everyone in this world by whoever runs it: shown, but not yours to switch
		final boolean worldOff = !nanotechbody.form.WorldPowers.allows(bit);
		final CycleButton<Boolean> button = CycleButton.onOffBuilder(on(bit))
			.withTooltip(value -> Tooltip.create(worldOff
				? Component.literal("Switched off for everyone in this world by whoever runs it (/nanoworld).") : tip))
			.create(worldOff ? name.copy().append(" (world)") : name, (b, value) -> {
				entry.clickedAt = this.ticks;
				NanoInput.send(new NanoPayloads.Toggle(bit, value));
			});
		button.active = live && !worldOff;
		entry.button = button;
		this.switches.add(entry);
		return button;
	}

	public NanoScreen(final @Nullable Screen lastScreen) {
		super(lastScreen, Minecraft.getInstance().options, Component.literal("Nanotech Body"));
	}

	private static boolean on(final int bit) {
		final var player = Minecraft.getInstance().player;
		return player != null && NanoAttachments.get(player).feature(bit);
	}

	/** Can powers be switched here (a world with the mod, and you in it)? */
	private static boolean live() {
		return Minecraft.getInstance().player != null && NanoInput.worldHasMod();
	}

	@Override
	protected void addOptions() {
		final boolean live = live();
		this.list.addHeader(Component.literal("Powers").withStyle(ChatFormatting.AQUA));
		if (!live) {
			this.list.addHeader(Component.literal("This world doesn't have Nanotech Body, so powers are off here").withStyle(ChatFormatting.GRAY));
		} else if (!NanoAttachments.get(this.minecraft.player).absorbed()) {
			this.list.addHeader(Component.literal("You haven't absorbed any nanites yet (right-click the item)").withStyle(ChatFormatting.GRAY));
		}
		final var me = this.minecraft.player;
		if (me == null || nanotechbody.form.EnergyRules.fair(me)) {
			this.list.addHeader(Component.literal("In survival, powers run on energy: the bar over your hunger.").withStyle(ChatFormatting.GRAY));
			this.list.addHeader(Component.literal("It refills while you rest. Point at a power to see its cost.").withStyle(ChatFormatting.GRAY));
		}
		this.list.addBig(switchFor(NanoFeatures.MASTER, Component.literal("All powers"),
			Component.literal("Every power at once. Off: you keep the cube look, but no forms or powers."), live));

		final List<PowerGuide.Power> powers = PowerGuide.powers();
		for (int i = 0; i < powers.size(); i += 2) {
			final AbstractWidget left = powerSwitch(powers.get(i), live);
			final AbstractWidget right = i + 1 < powers.size() ? powerSwitch(powers.get(i + 1), live) : null;
			this.list.addSmall(left, right);
		}

		this.list.addHeader(Component.literal("Gestures").withStyle(ChatFormatting.AQUA));
		this.list.addHeader(Component.literal("Off: its power only starts from its own key").withStyle(ChatFormatting.GRAY));
		this.list.addSmall(
			gestureSwitch("Double-tap crouch", "Copy or disguise as what you're looking at.", "Changing back still takes a double tap.",
				nanotechbody.form.Gestures.TAPS, NanoInput.COPY_KEY),
			gestureSwitch("Sprint + crouch", "Roll up into the ball.", "Tapping crouch as a ball still stands you up.",
				nanotechbody.form.Gestures.BALL, NanoInput.BALL_KEY));
		this.list.addSmall(
			gestureSwitch("Crouch + jump", "Come apart into the scout swarm.", "Crouch + jump still pulls you back together.",
				nanotechbody.form.Gestures.SWARM, NanoInput.SWARM_KEY),
			gestureSwitch("Jump twice in the air", "Thrusters on (just above the ground, hold the second jump a moment).", "Jumping twice still turns them off.",
				nanotechbody.form.Gestures.THRUST, NanoInput.THRUST_KEY));
		this.list.addSmall(
			gestureSwitch("Jump while falling", "Open the glider.", "", nanotechbody.form.Gestures.GLIDE, NanoInput.GLIDE_KEY),
			gestureSwitch("Crouch + punch", "Let the kinetic charge out.", "", nanotechbody.form.Gestures.BLAST, NanoInput.BLAST_KEY));
		this.list.addSmall(
			gestureSwitch("Crouch at an edge", "Keep pushing forward: a bridge out the way you look.", "",
				nanotechbody.form.Gestures.BRIDGE, NanoInput.BRIDGE_KEY),
			gestureSwitch("Jump at a wall", "Grab the wall and climb.", "", nanotechbody.form.Gestures.CLIMB, NanoInput.CLIMB_KEY));
		this.list.addBig(net.minecraft.client.gui.components.Button.builder(Component.literal("Keys for every power..."),
				button -> this.minecraft.gui.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(this, this.options)))
			.tooltip(Tooltip.create(Component.literal("Every power has a key in Controls, under Nanotech Body. The ones for gestures are"
				+ " empty until you set them: handy with a gesture switched off, or with a controller. Or hold "
				+ NanoInput.WHEEL_KEY.getTranslatedKeyMessage().getString() + " for the power wheel: everything you can do right now,"
				+ " around your crosshair.")))
			.build());

		this.list.addHeader(Component.literal("Look (only on your screen)").withStyle(ChatFormatting.AQUA));
		this.list.addSmall(
			lookSwitch("Cube body", "Your body and other players' drawn as cubes. Off: the normal look (powers still work).",
				NanoSettings.enabled, value -> NanoSettings.enabled = value),
			lookSwitch("Form names", "Show a form's name for a moment when you change into it.", NanoSettings.labels,
				value -> NanoSettings.labels = value));
		this.list.addSmall(
			lookSwitch("Shimmer", "Cubes catch the light as you move.", NanoSettings.shimmer, value -> NanoSettings.shimmer = value),
			lookSwitch("Glow", "The nanites' light: between the cubes, sweeps, sparks, shockwaves and trails.", NanoSettings.glow,
				value -> NanoSettings.glow = value));
		this.list.addSmall(
			lookSwitch("Close-up detail", "The machined look of each cube up close.", NanoSettings.detail, value -> {
				NanoSettings.detail = value;
				TileTextures.clear();
			}),
			lookSwitch("Climbing view", "While climbing in first person, the view eases back off the wall so you can see yourself.",
				NanoSettings.climbView, value -> NanoSettings.climbView = value));
		this.list.addSmall(
			lookSwitch("Cube hands", "Your first-person hands made of cubes too.", NanoSettings.cubeHands, value -> NanoSettings.cubeHands = value),
			lookSwitch("Cube armor", "Armor drawn as cubes over the body.", NanoSettings.cubeArmor, value -> NanoSettings.cubeArmor = value));
		final CycleButton<Integer> quality = CycleButton.<Integer>builder(level -> Component.literal(switch (level) {
				case VoxelLevels.HIGH -> "High";
				case VoxelLevels.LOW -> "Low";
				default -> "Normal";
			}), NanoSettings.quality)
			.withValues(List.of(VoxelLevels.LOW, VoxelLevels.NORMAL, VoxelLevels.HIGH))
			.withTooltip(value -> Tooltip.create(Component.literal("How many cubes far-away players are drawn with. Low is easiest on"
				+ " slower computers.")))
			.create(Component.literal("Quality"), (button, value) -> NanoSettings.quality = value);
		this.list.addSmall(new FillSlider(), quality);
		this.list.addSmall(
			lookSwitch("Cube mannequins", "Mannequins drawn as cubes too.", NanoSettings.cubeMannequins,
				value -> NanoSettings.cubeMannequins = value),
			lookSwitch("Control hints", "While you're in a form, a short list in the top-left corner of what your keys do in it,"
				+ " powers that work on top of it included.", NanoSettings.hints, value -> NanoSettings.hints = value));
	}

	private AbstractWidget powerSwitch(final PowerGuide.Power power, final boolean live) {
		final net.minecraft.network.chat.MutableComponent tip = Component.literal(cap(power.how()) + ".").withStyle(ChatFormatting.YELLOW)
			.append(Component.literal("\n" + power.more()).withStyle(ChatFormatting.WHITE));
		final net.minecraft.client.player.LocalPlayer self = net.minecraft.client.Minecraft.getInstance().player;
		if (power.bit() == NanoFeatures.SUIT && self != null && !nanotechbody.form.SuitEnchants.of(self).isEmpty()) {
			// what's soaked into your suit, by the pieces it works on
			tip.append(Component.literal("\nYour suit's enchantments (switch them in the power wheel):").withStyle(ChatFormatting.LIGHT_PURPLE));
			for (Component line : nanotechbody.form.SuitEnchants.describe(nanotechbody.form.SuitEnchants.of(self), nanotechbody.form.SuitEnchants.off(self))) {
				tip.append(Component.literal("\n")).append(line);
			}
		}
		return switchFor(power.bit(), Component.literal(power.name()), tip, live);
	}

	private static AbstractWidget gestureSwitch(final String name, final String does, final String still, final int bit,
		final net.minecraft.client.KeyMapping key) {
		final String keyName = key.isUnbound() ? "not set yet (Keys for every power...)" : key.getTranslatedKeyMessage().getString();
		final Component tip = Component.literal(does).withStyle(ChatFormatting.YELLOW)
			.append(Component.literal("\nOff: it only starts from its own key" + (still.isEmpty() ? "." : ". " + still)
				+ "\nIts key: " + keyName).withStyle(ChatFormatting.WHITE));
		return CycleButton.onOffBuilder(NanoSettings.gesture(bit))
			.withTooltip(value -> Tooltip.create(tip))
			.create(Component.literal(name), (button, value) -> NanoSettings.setGesture(bit, value));
	}

	private static String cap(final String text) {
		return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}

	private static AbstractWidget lookSwitch(final String name, final String about, final boolean value,
		final java.util.function.Consumer<Boolean> setter) {
		return CycleButton.onOffBuilder(value)
			.withTooltip(v -> Tooltip.create(Component.literal(about)))
			.create(Component.literal(name), (button, v) -> setter.accept(v));
	}

	@Override
	public void tick() {
		super.tick();
		this.ticks++;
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
			this.setTooltip(Tooltip.create(Component.literal("How much of its space each cube fills: smaller cubes leave gaps between them.")));
			this.updateMessage();
		}

		private float fill() {
			return (float) (0.5 + this.value * 0.5);
		}

		@Override
		protected void updateMessage() {
			this.setMessage(Component.literal("Cube size: " + Math.round(this.fill() * 100.0F) + "%"));
		}

		@Override
		protected void applyValue() {
			NanoSettings.cubeFill = this.fill();
		}
	}
}
