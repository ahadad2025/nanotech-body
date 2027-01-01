package nanotechbody.client;

import java.util.List;
import java.util.function.IntFunction;
import nanotechbody.Txt;
import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.client.look.SuitLook;
import nanotechbody.form.Looks;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The Look page (1.8.0): how you look to everyone, with a preview of you turning slowly beside the choices (drag it to
 * turn it yourself): where what's inside you shows, the suit's style and mask and night vision, the colors of armor
 * you've taken in, the nanites' shape, and the digital firework's picture. Each change goes to the world straight away
 * (everyone sees it, the preview included, a moment later).
 */
public final class LookScreen extends Screen {
	private static final int BUTTON_WIDE = 200;
	private static final int ROW = 24;
	/** The preview turns this many degrees a second when left alone. */
	private static final float TURN_RATE = 36.0F;

	private final @Nullable Screen lastScreen;
	/** Show the preview suited up, whatever you are right now. */
	private boolean suitedPreview = true;
	/** (1.20.0) Which page of choices shows: the suit's (0), its lights and wings (1), or (1.22.0) its extras (2). */
	private int page;
	private float turn = 200.0F;
	private boolean dragging;
	private double dragFrom;
	private long lastNanos = System.nanoTime();
	private int previewLeft;
	private int previewTop;
	private int previewRight;
	private int previewBottom;
	private int noteTop;
	/** The choices' column (1.19.0: as wide as fits, beside the preview, the two of them in the middle of the screen). */
	private int columnX;
	private int wide = BUTTON_WIDE;

	public LookScreen(final @Nullable Screen lastScreen) {
		super(Txt.t("look_screen.title", "Your look"));
		this.lastScreen = lastScreen;
	}

	/** Shows a page of choices: the suit's (0), its lights and wings (1), its extras (2). */
	public void showPage(final int page) {
		this.page = Math.clamp(page, 0, 2);
		this.rebuildWidgets();
	}

	private static void pick(final int packed) {
		NanoSettings.looks = Looks.clean(packed);
		NanoSettings.save();
		NanoInput.sendLooks();
	}

	/** (1.23.0) The same for the rest of your look (see LooksMore). */
	private static void pickMore(final int packed) {
		NanoSettings.looksMore = nanotechbody.form.LooksMore.clean(packed);
		NanoSettings.save();
		NanoInput.sendLooks();
	}

	private static <T> CycleButton<Integer> choice(final Component name, final int value, final int count, final IntFunction<Component> label,
		final IntFunction<Component> about, final java.util.function.IntConsumer setter) {
		final List<Integer> values = new java.util.ArrayList<>();
		for (int i = 0; i < count; i++) {
			values.add(i);
		}
		return CycleButton.<Integer>builder(label::apply, value)
			.withValues(values)
			.withTooltip(v -> Tooltip.create(about.apply(v)))
			.create(name, (button, v) -> setter.accept(v));
	}

	@Override
	protected void init() {
		// (1.19.0: the column used to sit 200 wide at the right edge whatever the screen: on a small one it ran off it)
		this.wide = Math.min(BUTTON_WIDE, this.width / 2 - 14);
		final int previewWide = Math.min(240, this.width - this.wide - 36);
		final int left = (this.width - previewWide - 16 - this.wide) / 2;
		final int columnX = left + previewWide + 16;
		this.columnX = columnX;
		final int rows = 9;
		// (rows a little closer on a short screen, so Done stays clear of the last choice)
		final int row = 28 + 8 * ROW + 30 <= this.height ? ROW : 22;
		int y = Math.max(row == ROW ? 28 : 24, (this.height - rows * row - 40) / 2);
		this.previewLeft = left;
		this.previewTop = y - 4;
		this.previewRight = left + previewWide;
		// (the bottom row holds the preview's switch, under it, and Done, under the choices)
		this.previewBottom = Math.min(this.height - 34, y + rows * row);
		final int looks = Looks.clean(NanoSettings.looks);

		// (1.20.0) pages of choices: the suit, its lights and wings, and (1.22.0) its extras; each button as wide as its name needs,
		// the rest shared out
		final Component[] names = {Txt.t("look_screen.page.suit", "Suit"), Txt.t("look_screen.page.lights", "Lights & wings"),
			Txt.t("look_screen.page.extras", "Extras")};
		final int[] widths = new int[names.length];
		final int room = this.wide - 2 * (names.length - 1);
		// (roomy: 12 round each name; tight: 5, still clear of the edges; else each cut down by the same share)
		int texts = 0;
		for (int i = 0; i < names.length; i++) {
			texts += this.font.width(names[i]);
		}
		final int pad = texts + 12 * names.length <= room ? 12 : texts + 5 * names.length <= room ? 5 : 0;
		final int needed = texts + pad * names.length;
		for (int i = 0; i < names.length; i++) {
			final int own = this.font.width(names[i]) + pad;
			widths[i] = pad > 0 ? own + (room - needed) / names.length : Math.max(1, own * room / Math.max(1, needed));
		}
		widths[names.length - 1] = room - java.util.Arrays.stream(widths, 0, names.length - 1).sum();
		int x = columnX;
		for (int i = 0; i < names.length; i++) {
			final int number = i;
			final Button button = this.addRenderableWidget(Button.builder(names[i], b -> {
				this.page = number;
				this.rebuildWidgets();
			}).bounds(x, y, widths[i], 20).build());
			button.active = this.page != i;
			x += widths[i] + 2;
		}
		y += row;
		y = switch (this.page) {
			case 1 -> this.lightsPage(looks, columnX, y, row);
			case 2 -> this.extrasPage(looks, columnX, y, row);
			default -> this.suitPage(looks, columnX, y, row);
		};
		this.noteTop = y + 4;

		// under the preview: suited up or as you are
		final int previewMiddle = (this.previewLeft + this.previewRight) / 2;
		this.addRenderableWidget(CycleButton.<Boolean>builder(v -> v ? Txt.t("look_screen.preview.suited", "Suited up")
					: Txt.t("look_screen.preview.as_you_are", "As you are"), this.suitedPreview)
				.withValues(List.of(true, false))
				.create(Txt.t("look_screen.preview", "Preview"), (button, v) -> this.suitedPreview = v))
			.setRectangle(Math.min(150, this.previewRight - this.previewLeft), 20,
				previewMiddle - Math.min(150, this.previewRight - this.previewLeft) / 2, this.height - 26);
		this.addRenderableWidget(Button.builder(Txt.t("look_screen.done", "Done"), button -> this.onClose())
			.bounds(columnX, this.height - 26, this.wide, 20).build());
	}

	/**
	 * (1.20.0) The second page: the chest light, the eyes, the glider's wings, what a glide leaves behind, the firework's picture,
	 * (1.22.0) the pattern, and (1.30.0) team colors.
	 */
	private int lightsPage(final int looks, final int columnX, int y, final int row) {
		this.addRenderableWidget(choice(Txt.t("look_screen.chest", "Chest light"), Looks.chest(looks), Looks.CHESTS, v -> switch (v) {
				case Looks.CHEST_RING -> Txt.t("look_screen.chest.ring", "Ring");
				case Looks.CHEST_TRIANGLE -> Txt.t("look_screen.chest.triangle", "Triangle");
				case Looks.CHEST_STAR -> Txt.t("look_screen.chest.star", "Star");
				case Looks.CHEST_BAR -> Txt.t("look_screen.chest.bar", "Bar");
				case Looks.CHEST_NONE -> Txt.t("look_screen.chest.none", "None");
				default -> Txt.t("look_screen.chest.core", "Core");
			}, v -> switch (v) {
				case Looks.CHEST_RING -> Txt.t("look_screen.chest.ring.about", "A ring of light round a dark middle.");
				case Looks.CHEST_TRIANGLE -> Txt.t("look_screen.chest.triangle.about", "A triangle of light, point up.");
				case Looks.CHEST_STAR -> Txt.t("look_screen.chest.star.about", "A four-pointed star.");
				case Looks.CHEST_BAR -> Txt.t("look_screen.chest.bar.about", "A short bar of light across the chest.");
				case Looks.CHEST_NONE -> Txt.t("look_screen.chest.none.about", "No light on the chest.");
				default -> Txt.t("look_screen.chest.core.about", "A small round core of light: the usual.");
			}, v -> pick(Looks.withChest(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(choice(Txt.t("look_screen.eyes", "Eyes"), Looks.eyes(looks), Looks.EYESES, v -> switch (v) {
				case Looks.EYES_ROUND -> Txt.t("look_screen.eyes.round", "Big");
				case Looks.EYES_BAND -> Txt.t("look_screen.eyes.band", "Band");
				case Looks.EYES_ANGRY -> Txt.t("look_screen.eyes.angry", "Angry");
				case Looks.EYES_T -> Txt.t("look_screen.eyes.t", "T-visor");
				default -> Txt.t("look_screen.eyes.slits", "Slits");
			}, v -> switch (v) {
				case Looks.EYES_ROUND -> Txt.t("look_screen.eyes.round.about", "Two big glowing eyes.");
				case Looks.EYES_BAND -> Txt.t("look_screen.eyes.band.about", "One band of light across the mask.");
				case Looks.EYES_ANGRY -> Txt.t("look_screen.eyes.angry.about", "Slanted slits, the inner corners low.");
				case Looks.EYES_T -> Txt.t("look_screen.eyes.t.about", "A band across with a line down the middle.");
				default -> Txt.t("look_screen.eyes.slits.about", "Two narrow slits (a Symbiote's big white eyes): the usual.");
			}, v -> pick(Looks.withEyes(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(choice(Txt.t("look_screen.wings", "Glider wings"), Looks.wings(looks), Looks.WINGSES, v -> switch (v) {
				case Looks.WINGS_BAT -> Txt.t("look_screen.wings.bat", "Bat");
				case Looks.WINGS_BIRD -> Txt.t("look_screen.wings.bird", "Bird");
				case Looks.WINGS_JET -> Txt.t("look_screen.wings.jet", "Jet");
				default -> Txt.t("look_screen.wings.swept", "Swept");
			}, v -> Txt.t("look_screen.wings.about2", "The shape your cubes take as the glider (in the preview, from above). With an elytra inside"
				+ " you, Swept gives the elytra's own wings, and the others win over them."), v -> pick(Looks.withWings(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(choice(Txt.t("look_screen.trail", "Glide trail"), Looks.trail(looks), Looks.TRAILS, v -> switch (v) {
				case Looks.TRAIL_RIBBONS -> Txt.t("look_screen.trail.ribbons", "Ribbons");
				case Looks.TRAIL_SPARKS -> Txt.t("look_screen.trail.sparks", "Sparks");
				case Looks.TRAIL_NONE -> Txt.t("look_screen.trail.none", "None");
				default -> Txt.t("look_screen.trail.wisps", "Wisps");
			}, v -> switch (v) {
				case Looks.TRAIL_RIBBONS -> Txt.t("look_screen.trail.ribbons.about", "Two lines of light from the wing tips, in your suit's light"
					+ " color when you're suited.");
				case Looks.TRAIL_SPARKS -> Txt.t("look_screen.trail.sparks.about", "Sparks off the wing tips.");
				case Looks.TRAIL_NONE -> Txt.t("look_screen.trail.none.about", "Nothing behind you.");
				default -> Txt.t("look_screen.trail.wisps.about", "Nanites peeling off the wing tips and drifting away: the usual.");
			}, v -> pick(Looks.withTrail(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(choice(Txt.t("look_screen.firework", "Firework picture"), Looks.picture(looks), Looks.PICTURES, v -> switch (v) {
				case Looks.RING -> Txt.t("look_screen.firework.ring", "Ring");
				case Looks.HEART -> Txt.t("look_screen.firework.heart", "Heart");
				case Looks.BANNER -> Txt.t("look_screen.firework.banner", "Your shield's banner");
				case Looks.FACE -> Txt.t("look_screen.firework.face", "Your face");
				default -> Txt.t("look_screen.firework.star", "Star");
			}, v -> Txt.t("look_screen.firework.about", "With an elytra inside you: the picture your boost's digital firework bursts into."),
			v -> pick(Looks.withPicture(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(choice(Txt.t("look_screen.pattern", "Pattern"), Looks.pattern(looks), Looks.PATTERNS, v -> switch (v) {
				case Looks.PATTERN_CIRCUITS -> Txt.t("look_screen.pattern.circuits", "Circuits");
				case Looks.PATTERN_STRIPES -> Txt.t("look_screen.pattern.stripes", "Stripes");
				case Looks.PATTERN_CHEVRONS -> Txt.t("look_screen.pattern.chevrons", "Chevrons");
				default -> Txt.t("look_screen.pattern.none", "None");
			}, v -> switch (v) {
				case Looks.PATTERN_CIRCUITS -> Txt.t("look_screen.pattern.circuits.about", "Faint lines of the suit's light across its plates, like a circuit board's.");
				case Looks.PATTERN_STRIPES -> Txt.t("look_screen.pattern.stripes.about", "Faint bands of the suit's light round its plates.");
				case Looks.PATTERN_CHEVRONS -> Txt.t("look_screen.pattern.chevrons.about", "Faint chevrons of the suit's light down its plates.");
				default -> Txt.t("look_screen.pattern.none.about", "No pattern: the usual.");
			}, v -> pick(Looks.withPattern(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		// (1.30.0) team colors: the lights in your scoreboard team's color while you're on one
		final boolean teamLights = nanotechbody.form.LooksMore.teamLights(nanotechbody.form.LooksMore.clean(NanoSettings.looksMore));
		this.addRenderableWidget(choice(Txt.t("look_screen.team_lights", "Team colors"), teamLights ? 1 : 0, 2,
			v -> v == 1 ? Txt.t("look_screen.team_lights.on", "On") : Txt.t("look_screen.team_lights.off", "Off"),
			v -> v == 1 ? Txt.t("look_screen.team_lights.on.about",
					"On a team (/team) with a color, the suit's lights shine in it, so friends know each other at a glance. Off a team: your own lights.")
				: Txt.t("look_screen.team_lights.off.about", "Your own lights, on a team or not: the usual."),
			v -> pickMore(nanotechbody.form.LooksMore.withTeamLights(NanoSettings.looksMore, v == 1))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		return y;
	}

	/** (1.22.0) The third page: the extras, the cape (from 1.21.0), the companion and (1.23.0) the footsteps. */
	private int extrasPage(final int looks, final int columnX, int y, final int row) {
		this.addRenderableWidget(choice(Txt.t("look_screen.cape", "Cape"), Looks.cape(looks), Looks.CAPES, v -> switch (v) {
				case Looks.CAPE_SHORT -> Txt.t("look_screen.cape.short", "Short");
				case Looks.CAPE_LONG -> Txt.t("look_screen.cape.long", "Long");
				case Looks.CAPE_SPLIT -> Txt.t("look_screen.cape.split", "Split");
				default -> Txt.t("look_screen.cape.none", "None");
			}, v -> switch (v) {
				case Looks.CAPE_SHORT -> Txt.t("look_screen.cape.short.about", "A cape of the suit's cubes to your hips, edged with its lights.");
				case Looks.CAPE_LONG -> Txt.t("look_screen.cape.long.about", "A cape of the suit's cubes to your calves, edged with its lights.");
				case Looks.CAPE_SPLIT -> Txt.t("look_screen.cape.split.about", "A long cape split up the middle into two tails.");
				default -> Txt.t("look_screen.cape.none.about", "No cape: the usual.");
			}, v -> pick(Looks.withCape(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(choice(Txt.t("look_screen.companion", "Companion"), Looks.companion(looks), Looks.COMPANIONS, v -> switch (v) {
				case Looks.COMPANION_ORB -> Txt.t("look_screen.companion.orb", "Orb");
				case Looks.COMPANION_RING -> Txt.t("look_screen.companion.ring", "Ring");
				case Looks.COMPANION_CUBE -> Txt.t("look_screen.companion.cube", "Cube");
				default -> Txt.t("look_screen.companion.none", "None");
			}, v -> switch (v) {
				case Looks.COMPANION_ORB -> Txt.t("look_screen.companion.orb.about", "A little orb of the suit's cubes hovering by your shoulder, a light on each side.");
				case Looks.COMPANION_RING -> Txt.t("look_screen.companion.ring.about", "A ring of the suit's cubes circling a light by your shoulder.");
				case Looks.COMPANION_CUBE -> Txt.t("look_screen.companion.cube.about", "Eight of the suit's cubes spinning on a corner by your shoulder.");
				default -> Txt.t("look_screen.companion.none.about", "No companion: the usual.");
			}, v -> pick(Looks.withCompanion(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		final int more = nanotechbody.form.LooksMore.clean(NanoSettings.looksMore);
		this.addRenderableWidget(choice(Txt.t("look_screen.steps", "Footsteps"), nanotechbody.form.LooksMore.steps(more), nanotechbody.form.LooksMore.STEPSES,
			v -> switch (v) {
				case nanotechbody.form.LooksMore.STEPS_PRINTS -> Txt.t("look_screen.steps.prints", "Glowing prints");
				case nanotechbody.form.LooksMore.STEPS_SPARKS -> Txt.t("look_screen.steps.sparks", "Sparks");
				case nanotechbody.form.LooksMore.STEPS_RIPPLES -> Txt.t("look_screen.steps.ripples", "Ripples");
				default -> Txt.t("look_screen.steps.none", "None");
			}, v -> switch (v) {
				case nanotechbody.form.LooksMore.STEPS_PRINTS -> Txt.t("look_screen.steps.prints.about",
					"Suited, walking: prints of the suit's light where you step, fading after a few seconds. Not while you crouch.");
				case nanotechbody.form.LooksMore.STEPS_SPARKS -> Txt.t("look_screen.steps.sparks.about",
					"Suited, walking: a few sparks of the suit's light kick up from each step. Not while you crouch.");
				case nanotechbody.form.LooksMore.STEPS_RIPPLES -> Txt.t("look_screen.steps.ripples.about",
					"Suited, walking: a ring of the suit's light spreads from each step, like walking on water. Not while you crouch.");
				default -> Txt.t("look_screen.steps.none.about", "Nothing where you step: the usual.");
			}, v -> pickMore(nanotechbody.form.LooksMore.withSteps(NanoSettings.looksMore, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		return y;
	}

	/** The first page: the suit itself. */
	private int suitPage(final int looks, final int columnX, int y, final int row) {
		this.addRenderableWidget(choice(Txt.t("look_screen.showing", "Things inside"), Looks.showing(looks), Looks.SHOWINGS, v -> switch (v) {
				case Looks.HIDDEN -> Txt.t("look_screen.showing.hidden", "Hidden");
				case Looks.SHOULDERS -> Txt.t("look_screen.showing.shoulders", "On the shoulders");
				case Looks.SPIKES -> Txt.t("look_screen.showing.spikes", "Spikes");
				case Looks.ETCHED -> Txt.t("look_screen.showing.etched", "Etched");
				case Looks.ORBIT -> Txt.t("look_screen.showing.orbit", "Orbiting");
				default -> Txt.t("look_screen.showing.sheathed", "Sheathed");
			}, v -> switch (v) {
				case Looks.HIDDEN -> Txt.t("look_screen.showing.hidden.about", "What's inside you doesn't show.");
				case Looks.SHOULDERS -> Txt.t("look_screen.showing.shoulders.about", "Weapons on your right shoulder, tools on your left.");
				case Looks.SPIKES -> Txt.t("look_screen.showing.spikes.about", "Fanned out on your back like spikes.");
				case Looks.ETCHED -> Txt.t("look_screen.showing.etched.about", "Their outlines etched into your back, glowing like circuit tattoos.");
				case Looks.ORBIT -> Txt.t("look_screen.showing.orbit.about", "Little copies circling your waist.");
				default -> Txt.t("look_screen.showing.sheathed.about", "Weapons crossed on your back behind the shield, tools on your forearms,"
					+ " the shulker box at your waist.");
			}, v -> pick(Looks.withShowing(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(choice(Txt.t("look_screen.style", "Suit style"), Looks.style(looks), Looks.STYLES, v -> switch (v) {
				case Looks.HEAVY -> Txt.t("look_screen.style.heavy", "Heavy");
				case Looks.SCALES -> Txt.t("look_screen.style.scales", "Scales");
				case Looks.SYMBIOTE -> Txt.t("look_screen.style.symbiote", "Symbiote");
				default -> Txt.t("look_screen.style.sleek", "Sleek");
			}, v -> switch (v) {
				case Looks.HEAVY -> Txt.t("look_screen.style.heavy.about", "Thick armored plates with deep edges and broad pauldrons.");
				case Looks.SCALES -> Txt.t("look_screen.style.scales.about", "Overlapping scales, each catching the light.");
				case Looks.SYMBIOTE -> Txt.t("look_screen.style.symbiote.about", "Glossy black all over, smooth and rounded, with big white eyes.");
				default -> Txt.t("look_screen.style.sleek.about", "Smooth plates that fit close, with fine light lines: the usual.");
			}, v -> pick(Looks.withStyle(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		// (1.19.0) once it's formed: its cubes (the usual), or 1.17.0's smooth plates
		this.addRenderableWidget(CycleButton.<Boolean>builder(v -> v ? Txt.t("look_screen.rest.plates", "Smooth plates")
					: Txt.t("look_screen.rest.cubes", "Cubes"), Looks.plates(looks))
				.withValues(List.of(false, true))
				.withTooltip(v -> Tooltip.create(v ? Txt.t("look_screen.rest.plates.about", "Once it's formed, the suit's cubes close up into smooth"
						+ " plates, with the lines of light on top (Sleek and Symbiote become one smooth surface).")
					: Txt.t("look_screen.rest.cubes.about", "Once it's formed, the suit stays a grid of nanite cubes, catching the light as you move:"
						+ " the usual.")))
				.create(Txt.t("look_screen.rest", "Suit at rest"), (button, v) -> pick(Looks.withPlates(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(choice(Txt.t("look_screen.mask", "Mask"), Looks.mask(looks), Looks.MASKS, v -> switch (v) {
				case Looks.MASK_HIDDEN -> Txt.t("look_screen.mask.hidden", "Hidden");
				case Looks.MASK_EYES -> Txt.t("look_screen.mask.eyes", "Eye slits only");
				default -> Txt.t("look_screen.mask.shown", "Shown");
			}, v -> switch (v) {
				case Looks.MASK_HIDDEN -> Txt.t("look_screen.mask.hidden.about", "Your own face shows. The mask still works: air under water,"
					+ " the heads-up display.");
				case Looks.MASK_EYES -> Txt.t("look_screen.mask.eyes.about", "Your own face, with the mask's glowing eye slits over it.");
				default -> Txt.t("look_screen.mask.shown.about", "A faceplate over your face, with glowing eye slits.");
			}, v -> pick(Looks.withMask(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(CycleButton.onOffBuilder(Looks.nightVision(looks))
				.withTooltip(v -> Tooltip.create(Txt.t("look_screen.night_vision.about", "The suit lets you see in the dark. Off: it doesn't"
					+ " (a potion's night vision still works).")))
				.create(Txt.t("look_screen.night_vision", "Night vision"), (button, v) -> pick(Looks.withNightVision(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(CycleButton.<Boolean>builder(v -> v ? Txt.t("look_screen.armor_colors.suit", "The suit's")
					: Txt.t("look_screen.armor_colors.own", "Its own"), Looks.suitColoredArmor(looks))
				.withValues(List.of(false, true))
				.withTooltip(v -> Tooltip.create(Txt.t("look_screen.armor_colors.about", "Armor you wear while your nanites are in you: in its own"
					+ " colors, or in your suit's plate color.")))
				.create(Txt.t("look_screen.armor_colors", "Armor colors"), (button, v) -> pick(Looks.withSuitColoredArmor(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		this.addRenderableWidget(choice(Txt.t("look_screen.shape", "Nanite shape"), Looks.shape(looks), Looks.SHAPES, v -> switch (v) {
				case Looks.ROUNDED -> Txt.t("look_screen.shape.rounded", "Rounded cubes");
				case Looks.TILES -> Txt.t("look_screen.shape.tiles", "Tiles");
				case Looks.BEADS -> Txt.t("look_screen.shape.beads", "Beads");
				default -> Txt.t("look_screen.shape.cubes", "Cubes");
			}, v -> switch (v) {
				case Looks.ROUNDED -> Txt.t("look_screen.shape.rounded.about", "Cubes with their corners rounded off.");
				case Looks.TILES -> Txt.t("look_screen.shape.tiles.about", "Flat tiles with a hair of a gap between them, like a mosaic.");
				case Looks.BEADS -> Txt.t("look_screen.shape.beads.about", "Little round beads.");
				default -> Txt.t("look_screen.shape.cubes.about", "Machined cubes: the usual.");
			}, v -> pick(Looks.withShape(NanoSettings.looks, v))))
			.setRectangle(this.wide, 20, columnX, y);
		y += row;
		return y;
	}

	@Override
	public void onClose() {
		NanoSettings.save();
		this.minecraft.gui.setScreen(this.lastScreen);
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		graphics.centeredText(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
		// the notes under the choices
		final int columnX = this.columnX;
		int y = this.noteTop;
		for (MutableComponent note : new MutableComponent[] {
			Txt.t("look_screen.note.everyone", "Everyone sees your look."),
			Txt.t("look_screen.note.accessibility", "The nanites' light follows your Accessibility settings: Glint Speed, Glint Strength and"
				+ " Hide Lightning Flashes.")}) {
			final List<FormattedCharSequence> lines = this.font.split(note.withStyle(ChatFormatting.GRAY), this.wide);
			if (y + lines.size() * (this.font.lineHeight + 1) > this.height - 30) {
				break; // (a note that doesn't all fit is left out, not cut off in the middle of a sentence)
			}
			for (FormattedCharSequence line : lines) {
				graphics.text(this.font, line, columnX, y, 0xFFA0A8B0);
				y += this.font.lineHeight + 1;
			}
			y += 3;
		}
		this.preview(graphics);
		if (this.page == 1) {
			this.wingsFromAbove(graphics);
		}
	}

	/**
	 * (1.23.0) What the preview can't show (you aren't gliding or boosting in it): the glider's wings picked, seen from above, and
	 * the firework's picture, small, in the preview's bottom corners.
	 */
	private nanotechbody.client.cloud.@Nullable FormShape wingsShape;
	private int wingsShown = -1;
	private nanotechbody.client.cloud.BodyFont.@Nullable Picture fireworkShape;
	private int fireworkShown = -1;

	private void wingsFromAbove(final GuiGraphicsExtractor graphics) {
		final int picked = Looks.clean(NanoSettings.looks);
		final int wings = Looks.wings(picked);
		if (this.wingsShape == null || this.wingsShown != wings) {
			this.wingsShape = nanotechbody.client.cloud.FormShapes.glider(wings);
			this.wingsShown = wings;
		}
		final nanotechbody.client.cloud.FormShape shape = this.wingsShape;
		float minX = Float.MAX_VALUE;
		float maxX = -Float.MAX_VALUE;
		float minZ = Float.MAX_VALUE;
		float maxZ = -Float.MAX_VALUE;
		for (int i = 0; i < shape.count; i++) {
			minX = Math.min(minX, shape.spots[i * 3]);
			maxX = Math.max(maxX, shape.spots[i * 3]);
			minZ = Math.min(minZ, shape.spots[i * 3 + 2]);
			maxZ = Math.max(maxZ, shape.spots[i * 3 + 2]);
		}
		final int boxW = 64;
		final int boxH = 34;
		final int x0 = this.previewLeft + 4;
		final int y0 = this.previewBottom - boxH - 16;
		graphics.fill(x0 - 3, y0 - 3, x0 + boxW + 3, y0 + boxH + 13, 0x90000000);
		final float scale = Math.min(boxW / Math.max(1.0E-3F, maxX - minX), boxH / Math.max(1.0E-3F, maxZ - minZ));
		final int light = 0xFF000000 | nanotechbody.form.SuitColors.lightPaint(nanotechbody.form.SuitColors.of(this.minecraft.player), Looks.style(picked));
		final float cx = x0 + boxW / 2.0F;
		final float cy = y0 + boxH / 2.0F;
		final float midX = (minX + maxX) / 2.0F;
		final float midZ = (minZ + maxZ) / 2.0F;
		for (int i = 0; i < shape.count; i++) {
			// (nose up the screen)
			final int px = Math.round(cx + (shape.spots[i * 3] - midX) * scale);
			final int py = Math.round(cy - (shape.spots[i * 3 + 2] - midZ) * scale);
			graphics.fill(px, py, px + 1, py + 1, light);
		}
		graphics.text(this.font, Txt.t("look_screen.wings.preview", "Wings"), x0, y0 + boxH + 3, 0xFFA0A8B0, false);
		// the firework's picture, in the other corner
		final int which = Looks.picture(picked);
		if (this.fireworkShape == null || this.fireworkShown != which) {
			final var player = this.minecraft.player;
			this.fireworkShape = nanotechbody.client.cloud.BodyFont.firework(which, player.getSkin().body().texturePath(),
				nanotechbody.form.Inside.looksOf(player, nanotechbody.form.InsideKind.SHIELD));
			this.fireworkShown = which;
		}
		final nanotechbody.client.cloud.BodyFont.Picture fw = this.fireworkShape;
		final int fx0 = this.previewRight - 4 - boxH;
		final int pixel = Math.max(1, Math.min(boxH / Math.max(1, fw.width()), boxH / Math.max(1, fw.height())));
		final int fx = fx0 + (boxH - fw.width() * pixel) / 2;
		final int fy = y0 + (boxH - fw.height() * pixel) / 2;
		graphics.fill(fx0 - 3, y0 - 3, fx0 + boxH + 3, y0 + boxH + 13, 0x90000000);
		for (int i = 0; i < fw.count(); i++) {
			final int x = fx + fw.xs()[i] * pixel;
			final int y = fy + fw.ys()[i] * pixel;
			graphics.fill(x, y, x + pixel, y + pixel, 0xFF000000 | fw.colors()[i]);
		}
		final net.minecraft.network.chat.Component label = Txt.t("look_screen.firework.preview", "Firework");
		graphics.text(this.font, label, fx0 + boxH - this.font.width(label), y0 + boxH + 3, 0xFFA0A8B0, false);
	}

	/** You, turning slowly (or as you drag), suited up if the preview says so. */
	private void preview(final GuiGraphicsExtractor graphics) {
		final var player = this.minecraft.player;
		if (player == null) {
			return;
		}
		final long now = System.nanoTime();
		final float seconds = Math.min(0.1F, (now - this.lastNanos) / 1.0E9F);
		this.lastNanos = now;
		if (!this.dragging) {
			this.turn = (this.turn + seconds * TURN_RATE) % 360.0F;
		}
		final EntityRenderState state = this.minecraft.getEntityRenderDispatcher().getRenderer(player).createRenderState(player, 1.0F);
		state.shadowPieces.clear();
		state.outlineColor = 0;
		if (state instanceof LivingEntityRenderState living) {
			living.boundingBoxWidth /= living.scale;
			living.boundingBoxHeight /= living.scale;
			living.scale = 1.0F; // (you as big as usual, giant or tiny)
			living.bodyRot = 180.0F + this.turn;
			living.yRot = 0.0F;
			living.xRot = 0.0F;
		}
		if (this.suitedPreview) {
			// suited up: the suit's change long done, and a nanite piece in every armor slot you've left empty
			((FabricRenderState) state).setData(CloudRegistry.SUIT, new SuitLook.Pose(true, 100.0F));
			((FabricRenderState) state).setData(CloudRegistry.NANITE_ARMOR, nanotechbody.form.SuitRules.seen(player));
			// (1.22.0) and the picked cape and companion with it (they used to show only if you really were suited up)
			final int picked = Looks.clean(NanoSettings.looks);
			final nanotechbody.client.look.NaniteCape.Drawn cape = nanotechbody.client.look.NaniteCape.preview(player, picked);
			((FabricRenderState) state).setData(CloudRegistry.CAPE, cape);
			((FabricRenderState) state).setData(CloudRegistry.COMPANION, nanotechbody.client.look.NaniteCompanion.preview(player, picked));
			if (cape != null && state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar) {
				avatar.showCape = false;
			}
		}
		// (1.23.0) what's inside you, shown the way picked (with nothing inside: a sword, a pickaxe, a bow and a shield to show it with)
		((FabricRenderState) state).setData(CloudRegistry.INSIDE, nanotechbody.client.look.InsideOnBody.preview(player, Looks.clean(NanoSettings.looks),
			this.suitedPreview || nanotechbody.form.NanoAttachments.get(player).suited()));
		// what you just picked, straight away (the world hears it a moment later)
		((FabricRenderState) state).setData(CloudRegistry.LOOKS, nanotechbody.form.SuitRules.seen(player, Looks.clean(NanoSettings.looks)));
		final int high = this.previewBottom - this.previewTop;
		final float scale = high / 2.4F;
		final Vector3f at = new Vector3f(0.0F, state.boundingBoxHeight / 2.0F + 0.0625F, 0.0F);
		final Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(new Quaternionf().rotateX(-8.0F * ((float) Math.PI / 180.0F)));
		graphics.entity(state, scale, at, rotation, null, this.previewLeft, this.previewTop, this.previewRight, this.previewBottom);
	}

	private boolean overPreview(final double x, final double y) {
		return x >= this.previewLeft && x <= this.previewRight && y >= this.previewTop && y <= this.previewBottom;
	}

	@Override
	public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		if (this.overPreview(event.x(), event.y())) {
			this.dragging = true;
			this.dragFrom = event.x();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.dragging) {
			this.turn = (float) ((this.turn + (event.x() - this.dragFrom) * 1.2) % 360.0);
			this.dragFrom = event.x();
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(final MouseButtonEvent event) {
		this.dragging = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
