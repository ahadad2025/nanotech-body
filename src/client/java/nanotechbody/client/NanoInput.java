package nanotechbody.client;

import nanotechbody.Txt;
import nanotechbody.client.look.ScanPulse;
import nanotechbody.client.mixin.HudAccessor;
import org.jspecify.annotations.Nullable;
import net.minecraft.network.chat.Component;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import nanotechbody.NanotechBody;
import nanotechbody.form.FormRules;
import nanotechbody.form.FormSwitch;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.GrappleHold;
import nanotechbody.form.GrappleRules;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Turns key presses into form requests (the world double-checks every request). From 1.16.0 the main powers have their
 * own keys (one press: B the ball, Y the scout swarm, M copying what you look at), and the two-key moves below that start
 * them are switched off to begin with (the powers screen switches them back on):
 *  - double-tap crouch while looking at a block: disguise as that block
 *  - double-tap crouch while disguised: change back
 *  - double-tap crouch while looking at a player (or a mannequin): copy their skin; again (looking away): your own skin back
 *  - double-tap crouch while looking at a mob: become a nanite copy of it; again (looking away): change back
 *  - crouch and hold still (no keys) for a moment: blend in, the chameleon (the world decides; this only says so)
 *  - tap crouch once while disguised: lock onto the block grid
 *  - crouch-walk into a gap too low to crouch through: squeeze
 *  - crouch while sprinting: roll up into a ball; crouch again to stand back up
 *  - hold crouch and press jump: come apart into the scout swarm; the same again to pull back together
 *  - hold the shield wall key (Z unless you change it): spread out into a wall in front of you; let go to pull back
 *  - the emote key (not set unless you set it; the power wheel has it too): spell out your last /nano say or /nano emote again
 *  - the scan key (V unless you change it): a pulse that lights up ores and creatures nearby, through walls
 *  - the suit key (N unless you change it): suit up (armor plating, a helmet and its display), or take it off
 *  - jump twice quickly (or jump while gliding): light the thrusters; jump twice again to cut them
 *  - right-click a far block with an empty hand: the grapple arm grabs it and reels you in; jump or crouch to let go
 *    (a far mob: the arm grabs the mob and reels it in to you)
 * Boats, gliders and cushions start on their own (water, jumping in the air, landing).
 */
public final class NanoInput {
	private NanoInput() {
	}

	/** Two taps closer together than this (ticks, 20 per second) count as a double tap. */
	private static final int DOUBLE_TAP = 7;

	private static int tick;
	/** The last crouch tap, how many quick taps in a row so far, and when that burst of taps counts as over (ticks). */
	private static int lastTap = -100;
	private static int taps;
	private static int tapsEnd = -1;
	private static int lastSqueezeAsk = -100;
	/** The last tick you were sprinting (crouching stops a sprint just before the press gets here). */
	private static int lastSprint = -100;
	/** Rolling up only counts this soon after sprinting (ticks). */
	private static final int BALL_AFTER_SPRINT = 3;
	/** Was jump held last tick? (The swarm starts when jump is pressed, not while it's held.) */
	private static boolean jumpWasDown = true;
	/** The kinetic charge last time (to say when it goes up, fills or is let out). */
	private static int lastCharge;
	/** The last time a charged ball bowled into something (ticks), so one roll sends one request. */
	private static int lastBowl = -100;
	/** The last jump press (ticks): two close together light the thrusters, or cut them. */
	private static int lastJumpTap = -100;
	/**
	 * The second of two quick jump presses in the air (ticks), waiting to see it held: the thrusters light once it has been
	 * held a moment ({@link #THRUST_HOLD}), so two quick hops up a hill or through a forest never light them by accident.
	 */
	private static int thrustPending = -1;
	private static final int THRUST_HOLD = 3;
	/**
	 * For the thrusters, the second jump may come this long after the first (ticks): anywhere in the jump, the top of it
	 * included, and on the way down.
	 */
	private static final int THRUST_TAP = 11;
	/**
	 * A second jump on the way up or at the top of the jump, or with this much air under your feet (blocks), lights the
	 * thrusters at once: it can't be the next hop of someone bounding along, pressed just before landing. Falling, nearer
	 * the ground than this, it has to be held a moment.
	 */
	private static final double THRUST_CLEAR = 1.0;
	/** Where the mod's keys are listed in Controls. */
	private static final KeyMapping.Category KEYS = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanotech"));
	/**
	 * The shield wall key, and whether it was held last tick. (Z, not G: in 26.x G is the game's own Quick Actions key,
	 * so G would raise a wall and open a server's quick actions at once. Not R either: the Iris shader mod reloads
	 * shaders on R. Z is free, and easy to hold while you steer.)
	 */
	public static final KeyMapping WALL_KEY = new KeyMapping("key.nanotechbody.wall", InputConstants.KEY_Z, KEYS);
	private static boolean wallWasDown;
	/** The emote key: says your last body text again (1.16.0: not set to begin with, B is the ball's; the power wheel has it). */
	public static final KeyMapping EMOTE_KEY = new KeyMapping("key.nanotechbody.emote", InputConstants.UNKNOWN.getValue(), KEYS);
	/** The scan pulse key: ores and creatures nearby light up through walls for a few seconds. */
	public static final KeyMapping SCAN_KEY = new KeyMapping("key.nanotechbody.scan", InputConstants.KEY_V, KEYS);
	/** The suit key: suit up, or take the suit off. */
	public static final KeyMapping SUIT_KEY = new KeyMapping("key.nanotechbody.suit", InputConstants.KEY_N, KEYS);
	/** The decoy key: send a decoy out, or call it back. */
	public static final KeyMapping DECOY_KEY = new KeyMapping("key.nanotechbody.decoy", InputConstants.KEY_H, KEYS);
	/** The menu key: the Nanotech Body screen (every power with an on/off switch, and the look settings). */
	public static final KeyMapping MENU_KEY = new KeyMapping("key.nanotechbody.menu", InputConstants.KEY_I, KEYS);
	/** Hold for the power wheel (Left Alt: easy to hold with a thumb while your fingers stay on the movement keys). */
	public static final KeyMapping WHEEL_KEY = new KeyMapping("key.nanotechbody.wheel", InputConstants.KEY_LALT, KEYS);
	/** The size key: giant (crouching: tiny), or back to your own size. */
	public static final KeyMapping SIZE_KEY = new KeyMapping("key.nanotechbody.size", InputConstants.KEY_J, KEYS);
	// Keys for the powers that start with a gesture (Controls, under Nanotech Body). 1.16.0: the main ones have a key to
	// begin with, one press each (M copy, B the ball, Y the swarm), and their two-key moves start switched off; the rest
	// are on the power wheel and get a key if you set one (for a gesture you switch off, a controller mod, or just a key).
	/** Copy or disguise as what you're looking at; again to change back (M: "mimic"; a clean double tap of crouch does the same). */
	public static final KeyMapping COPY_KEY = new KeyMapping("key.nanotechbody.copy", InputConstants.KEY_M, KEYS);
	/** Roll up into the ball (from standing too), or stand up again (B: "ball"). */
	public static final KeyMapping BALL_KEY = new KeyMapping("key.nanotechbody.ball", InputConstants.KEY_B, KEYS);
	/** Come apart into the scout swarm, or pull back together (Y: free in the game and next to the hand on the keys). */
	public static final KeyMapping SWARM_KEY = new KeyMapping("key.nanotechbody.swarm", InputConstants.KEY_Y, KEYS);
	/** Thrusters on (from the ground you hop up first), or off. */
	public static final KeyMapping THRUST_KEY = new KeyMapping("key.nanotechbody.thrust", InputConstants.UNKNOWN.getValue(), KEYS);
	/** Open the glider in mid-air (no fall needed first). */
	public static final KeyMapping GLIDE_KEY = new KeyMapping("key.nanotechbody.glide", InputConstants.UNKNOWN.getValue(), KEYS);
	/** Let the kinetic charge out (no crouch needed). */
	public static final KeyMapping BLAST_KEY = new KeyMapping("key.nanotechbody.blast", InputConstants.UNKNOWN.getValue(), KEYS);
	/** Stretch a bridge across the gap in front of you. */
	public static final KeyMapping BRIDGE_KEY = new KeyMapping("key.nanotechbody.bridge", InputConstants.UNKNOWN.getValue(), KEYS);
	/** Grab the wall in front of you. */
	public static final KeyMapping CLIMB_KEY = new KeyMapping("key.nanotechbody.climb", InputConstants.UNKNOWN.getValue(), KEYS);
	/** With Riptide: gather rain or the sea into water you hold (holding some: its next shape). */
	// (1.9.0: U, not G, which the game itself uses for its quick actions)
	public static final KeyMapping WATER_KEY = new KeyMapping("key.nanotechbody.water", InputConstants.KEY_U, KEYS);
	/** A swarm shot at what you're looking at (a mob, things lying on the ground, or just the spot). Punching a far mob does it too. */
	public static final KeyMapping SWARM_SHOT_KEY = new KeyMapping("key.nanotechbody.swarm_shot", InputConstants.UNKNOWN.getValue(), KEYS);
	/** The building platform (1.10.0): a pad of you under your feet that stays put in the air; again to take it in. */
	public static final KeyMapping PLATFORM_KEY = new KeyMapping("key.nanotechbody.platform", InputConstants.UNKNOWN.getValue(), KEYS);
	/** Listen for villages (1.12.0): stand still a moment. */
	public static final KeyMapping LISTEN_KEY = new KeyMapping("key.nanotechbody.listen", InputConstants.UNKNOWN.getValue(), KEYS);
	/** Put a marker on the block you're looking at (1.12.0), or take one back. */
	public static final KeyMapping MARKER_KEY = new KeyMapping("key.nanotechbody.marker", InputConstants.UNKNOWN.getValue(), KEYS);
	/** (1.21.0) Hold to zoom the visor in (suited, first person); the mouse wheel picks how far while you hold it. See VisorZoom. */
	public static final KeyMapping ZOOM_KEY = new KeyMapping("key.nanotechbody.zoom", InputConstants.KEY_K, KEYS);
	/** All the keys above, for registering. */
	public static final KeyMapping[] GESTURE_KEYS = {COPY_KEY, BALL_KEY, SWARM_KEY, THRUST_KEY, GLIDE_KEY, BLAST_KEY, BRIDGE_KEY, CLIMB_KEY, SWARM_SHOT_KEY,
		PLATFORM_KEY, LISTEN_KEY, MARKER_KEY};
	/** Every Nanotech Body key (for spotting keys shared with other mods: see KeyClash). */
	public static final KeyMapping[] ALL_KEYS = {WALL_KEY, EMOTE_KEY, SCAN_KEY, SUIT_KEY, DECOY_KEY, MENU_KEY, WHEEL_KEY, SIZE_KEY,
		COPY_KEY, BALL_KEY, SWARM_KEY, THRUST_KEY, GLIDE_KEY, BLAST_KEY, BRIDGE_KEY, CLIMB_KEY, SWARM_SHOT_KEY, WATER_KEY, PLATFORM_KEY, LISTEN_KEY,
		MARKER_KEY, ZOOM_KEY};
	/** Thrusters asked for from the ground: sent once the hop has you in the air (a tick number, or -1). */
	private static int thrustAfterHop = -1;
	/** Your size last tick (a change shows a label). */
	private static int lastSize;
	/** Was your decoy out last tick? (A change shows a label.) */
	private static boolean lastDecoy;
	/** Whose skin you'd copied last tick (a change shows a label for a moment). */
	private static java.util.Optional<net.minecraft.world.item.component.ResolvableProfile> lastMimic = java.util.Optional.empty();
	/** Suited last tick (a change shows "Suited up" or "Suit off" for a moment). */
	private static boolean lastSuited;
	/** What the emote key says (your last /nano say or /nano emote; a heart until then). */
	private static String lastSaid = "*heart";
	/** Your form last tick (a change shows the new form's name for a moment). */
	private static NanoForm lastForm = NanoForm.HUMAN;
	/** The form you were in at the first of the crouch taps being counted. */
	private static NanoForm tapsFrom = NanoForm.HUMAN;
	/** The label we last put up, so changing back only clears ours. */
	private static @Nullable Component shownLabel;

	/**
	 * Are your hands busy with something the clicks belong to (gathered water held, Seed Nanites' blocks carried)? Then a
	 * click is theirs alone: no kinetic blast, no swarm shot, no grapple with it.
	 */
	public static boolean handsBusy(final Minecraft minecraft) {
		return nanotechbody.client.water.WaterClient.holding(minecraft) != null || nanotechbody.client.seed.SeedClient.carrying(minecraft) != null;
	}

	/** Kinetic charge: a punch while crouching (at a mob or the air, not a block) lets the stored charge out. */
	public static void kineticPunch(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || !worldHasMod() || !player.isShiftKeyDown() || !NanoSettings.gesture(nanotechbody.form.Gestures.BLAST)) {
			return;
		}
		final NanoState state = NanoAttachments.get(player);
		if (nanotechbody.form.KineticRules.releasesFrom(state.form()) && state.feature(NanoFeatures.KINETIC)
			&& NanoAttachments.charge(player) >= nanotechbody.form.KineticRules.MIN_RELEASE
			&& !(minecraft.hitResult != null && minecraft.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK)) {
			send(new NanoPayloads.Action(NanoPayloads.Action.KINETIC));
		} else if (nanotechbody.form.KineticRules.releasesFrom(state.form()) && state.feature(NanoFeatures.KINETIC) && NanoAttachments.charge(player) > 0
			&& !(minecraft.hitResult != null && minecraft.hitResult.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) && tick - shotToldAt > 40) {
			// (1.9.0) charged a little, but not enough to let out yet: say so
			shotToldAt = tick;
			label(Txt.s("why_not.blast_charge", "Not charged enough yet: take a few more hits"));
		}
	}

	/** Show a power's name for a moment (like a form change does), if labels are on. */
	public static void label(final String text) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (NanoSettings.labels) {
			shownLabel = Component.literal(text).withColor(0x7FE8FF);
			minecraft.gui.hud.setOverlayMessage(shownLabel, false);
		}
	}

	/** When you were last told it's too cold (so a held or repeated key doesn't flood the screen). */
	private static long coldToldAt = Long.MIN_VALUE;

	/**
	 * Chilled (see ChillRules), a power the cold stops says so instead of doing nothing: true if it did (this power is
	 * switched on, and only the cold is stopping it).
	 */
	static boolean cold(final NanoState state, final long bit) {
		if (!state.chilled() || !state.switchedOn(bit) || (bit & NanoFeatures.CHILL_STOPS) == 0) {
			return false;
		}
		final long now = System.currentTimeMillis();
		if (now - coldToldAt > 700L) {
			coldToldAt = now;
			final Minecraft minecraft = Minecraft.getInstance();
			// (1.30.1) shaken loose by The Unbound's spear, not the cold
			final boolean loose = minecraft.player != null && nanotechbody.form.NanoAttachments.loose(minecraft.player);
			shownLabel = loose ? Txt.t("chill.still_loose", "Still shaken loose!").withColor(0x7FE8FF)
				: Txt.t("chill.too_cold", "Too cold to reshape!").withColor(0xBFEFFF);
			minecraft.gui.hud.setOverlayMessage(shownLabel, false);
			if (loose) {
				return true;
			}
			if (minecraft.player != null && minecraft.level != null) {
				minecraft.level.playLocalSound(minecraft.player.getX(), minecraft.player.getY() + 1.0, minecraft.player.getZ(),
					net.minecraft.sounds.SoundEvents.BUCKET_FILL_POWDER_SNOW, net.minecraft.sounds.SoundSource.PLAYERS, 0.5F, 1.5F, false);
			}
		}
		return true;
	}
	/** When "too far to grab" or "too far" for a swarm shot was last said (a tick number): at most every 2 seconds. */
	private static int grappleToldAt = -100;
	private static int shotToldAt = -100;
	/** Has the use button (right-click) been let go since the grapple arm last fired? Holding it down doesn't keep firing. */
	private static boolean useFresh = true;
	/** (1.32.0) The grapple arm's last shot, and the last click with it (tick numbers): two clicks close together are a double-click. */
	private static int firedAt = -100;
	private static int clickedAt = -100;
	/** (1.32.0) Which press of the button this is (counted up at each), and the one the last click with the arm was: holding it down isn't clicking again. */
	private static int press;
	private static int clickedPress = -1;
	/**
	 * (1.32.0) The arm has hold of a mob, and it isn't known yet whether that's one click, held (you go onto its strand) or
	 * the first of two; or it is two ({@code yankPull}: the mob's being pulled to you). Has the world said the arm's out? Has
	 * the button been let go of since?
	 */
	private static boolean yankFired;
	private static int yankMob = -1;
	private static boolean yankPull;
	private static boolean yankSeen;
	private static boolean yankLet;
	/** (1.32.0) You'll be on a strand (a block's or a mob's) as soon as the world says so. */
	private static boolean holdFired;
	/** (1.32.0) A click at a block that waits a moment, in case it's the first of two at the hostile mob beside it (see grappleClick). */
	private static @Nullable BlockHitResult waiting;
	/**
	 * (1.32.0) It holds on with no button held down: fired from the power wheel, or a screen (your inventory, the chat) opened
	 * while it held, which lets go of every key. A right-click lets go. And was the button down a tick ago?
	 */
	private static boolean latched;
	private static boolean latchTold = true;
	private static boolean useWas;
	/** Let go again this soon after it fired (ticks): a quick tap. The first few say how to hold on. */
	private static final int TAP = 5;
	private static final int TAP_NOTES = 3;
	private static int tapNotes;
	private static int latchNotes;
	/** The hold the wall climber was asked to take over from (by its start), so it's asked once. */
	private static long climbAsked = Long.MIN_VALUE;
	/** (1.32.0) In the air, aimed at the sky: where the arm would grab (a few glints show it), and when that was worked out. */
	private static @Nullable BlockHitResult skyGrab;
	private static int skyGrabAt = -100;

	/** When the nanites last went back in (a tick number; NOT_BACK while they're out), and how long that stays quiet. */
	private static int backAt;
	private static final int NOT_BACK = Integer.MIN_VALUE;
	private static final int BACK_QUIET = 20;

	/**
	 * A tick with no nanites in you: it's as if the mod weren't there. None of its keys or gestures do anything, and
	 * nothing pressed meanwhile is saved up for when they're back. What went with the nanites (the suit, a giant's
	 * size, a charge, a shape, a copied skin) goes without a word, so what shows is the world's own message, that
	 * they're back in your inventory. This only keeps up with how things are.
	 */
	private static void withoutNanites(final Minecraft minecraft, final LocalPlayer player, final NanoState state) {
		backAt = NOT_BACK;
		lastForm = state.form();
		lastBlending = state.blending();
		lastMimic = state.mimic();
		lastSuited = state.suited();
		lastDecoy = nanotechbody.form.DecoyRules.out(player);
		lastSize = nanotechbody.form.SizeRules.size(player);
		lastCharge = NanoAttachments.charge(player);
		for (KeyMapping key : ALL_KEYS) {
			if (key != MENU_KEY) {
				while (key.consumeClick()) {
					// (nothing)
				}
			}
		}
		while (minecraft.options.keyJump.consumeClick()) {
			// (the game's own jump doesn't go by these clicks)
		}
		while (minecraft.options.keySprint.consumeClick()) {
			// (nor its sprint: these are cruise's double taps)
		}
		jumpWasDown = minecraft.options.keyJump.isDown();
		wallWasDown = WALL_KEY.isDown();
		taps = 0;
		tapsEnd = -1;
		thrustPending = -1;
		thrustAfterHop = -1;
		lastJumpTap = -100;
		if (!minecraft.options.keyUse.isDown()) {
			useFresh = true;
		}
	}

	public static void tick(final Minecraft minecraft) {
		tick++;
		nanotechbody.client.water.WaterClient.tick(minecraft);
		final LocalPlayer player = minecraft.player;
		final boolean powers = player != null && minecraft.level != null && worldHasMod();
		while (MENU_KEY.consumeClick()) {
			if (minecraft.gui.screen() == null && player != null) {
				minecraft.gui.setScreen(new NanoScreen(null));
			}
		}

		while (minecraft.options.keyShift.consumeClick()) {
			if (powers && grappleHolding(player)) {
				continue; // (1.32.0) holding on with the grapple arm, crouch lets out more strand (and does nothing else)
			}
			if (powers) {
				ballTap(NanoAttachments.get(player));
			}
			// Taps are counted until they stop coming: exactly two is a double tap. Three or more is crouch spam (the
			// Minecraft hello), which shouldn't turn you into the friend you're waving at, or the block behind them.
			taps = tick - lastTap <= DOUBLE_TAP ? taps + 1 : 1;
			if (taps == 1) {
				// (the form the taps started in: a ball's tap stands it up, so its double tap isn't a copy)
				tapsFrom = powers ? NanoAttachments.get(player).form() : NanoForm.HUMAN;
			}
			lastTap = tick;
			tapsEnd = tick + DOUBLE_TAP + 1;
		}
		if (!powers) {
			return;
		}
		if (player.isSprinting()) {
			lastSprint = tick;
		}

		final NanoState state = NanoAttachments.get(player);
		if (!state.absorbed()) {
			withoutNanites(minecraft, player, state);
			return;
		}
		if (backAt == NOT_BACK) {
			backAt = tick; // (just taken in: see the charge, below)
		}
		if (state.form() != lastForm) {
			final NanoForm previous = lastForm;
			lastForm = state.form();
			// (coming back from the grapple arm or the cushion doesn't say "Cube form" either: they're over in a moment; and
			// the everyday ones, gliding, climbing, the ball, thrusters and back, only say their name the first couple of
			// times, so they blend into play instead of announcing themselves every jump)
			final boolean everyday = lastForm == NanoForm.HUMAN || lastForm == NanoForm.GLIDER || lastForm == NanoForm.CLIMB
				|| lastForm == NanoForm.BALL || lastForm == NanoForm.THRUST;
			final boolean quiet = everyday && LABELS_SHOWN.merge(lastForm, 1, Integer::sum) > EVERYDAY_LABELS;
			final String label = quiet || (previous == NanoForm.GRAPPLE || previous == NanoForm.CUSHION) && lastForm == NanoForm.HUMAN ? null
				: label(lastForm);
			final HudAccessor hud = (HudAccessor) minecraft.gui.hud;
			// a power that ended because the energy ran out says so (instead of the new form's name), so it's clear why
			// (running out leaves you as yourself, or gliding: a switch straight into another form isn't running out)
			final boolean ranOut = nanotechbody.form.EnergyRules.fair(player) && NanoAttachments.energy(player) < 1.0F
				&& (previous == NanoForm.THRUST || previous == NanoForm.SWARM || previous == NanoForm.WALL || previous == NanoForm.MOB)
				&& (lastForm == NanoForm.HUMAN || lastForm == NanoForm.GLIDER);
			// jumped out of the boat, still in the water: the first few times, how to get back in (instead of "Cube form")
			final boolean jumpedOut = previous == NanoForm.BOAT && lastForm == NanoForm.HUMAN && player.isInWater() && tick - lastJumpTap <= 10;
			if (ranOut) {
				shownLabel = (lastForm == NanoForm.GLIDER ? Txt.t("energy.out_gliding_short", "Out of energy: gliding") : Txt.t("energy.out", "Out of energy")).withColor(0xFFB030);
				minecraft.gui.hud.setOverlayMessage(shownLabel, false);
			} else if (NanoSettings.labels && jumpedOut && boatHints < BOAT_HINTS) {
				boatHints++;
				shownLabel = Txt.t("label.out_of_boat", "Out of the boat: tap jump to get back in").withColor(0x7FE8FF);
				minecraft.gui.hud.setOverlayMessage(shownLabel, false);
			} else if (NanoSettings.labels && label != null) {
				shownLabel = Component.literal(label).withColor(0x7FE8FF);
				minecraft.gui.hud.setOverlayMessage(shownLabel, false);
			} else if (shownLabel != null && hud.nanotech$getOverlayMessage() == shownLabel) {
				// back to normal: our label fades out quickly (anyone else's message is left alone)
				hud.nanotech$setOverlayMessageTime(Math.min(hud.nanotech$getOverlayMessageTime(), 10));
			}
		}
		if (state.blending() != lastBlending) {
			lastBlending = state.blending();
			if (lastBlending && NanoSettings.labels) {
				// blending in says so, the way a form change does (blending out just fades it)
				shownLabel = Txt.t("label.chameleon", "Chameleon").withColor(0x7FE8FF);
				minecraft.gui.hud.setOverlayMessage(shownLabel, false);
			} else if (!lastBlending && shownLabel != null && ((HudAccessor) minecraft.gui.hud).nanotech$getOverlayMessage() == shownLabel) {
				((HudAccessor) minecraft.gui.hud).nanotech$setOverlayMessageTime(Math.min(((HudAccessor) minecraft.gui.hud).nanotech$getOverlayMessageTime(), 10));
			}
		}
		if (!minecraft.options.keyUse.isDown()) {
			if (!useFresh || press == clickedPress) {
				press++;
			}
			useFresh = true;
		}
		final boolean jumpDown = minecraft.options.keyJump.isDown();
		// (creative: was the game's own flying already on before this tick's presses? Its double jump switched it on this tick
		// otherwise, and that second jump isn't the thrusters' third)
		flewBefore = lastFlying;
		lastFlying = player.getAbilities().flying;
		// (a tap so quick it's let go again by the next tick still counts; a key held down repeating doesn't)
		boolean jumpClicked = false;
		while (minecraft.options.keyJump.consumeClick()) {
			jumpClicked = true;
		}
		if (!jumpWasDown && (jumpDown || jumpClicked)) {
			if (grappleHolding(player)) {
				// (1.32.0) holding on with the grapple arm, jump reels you in (and does nothing else)
				lastJumpTap = -100;
			} else if (rainStart(player)) {
				// Control + Space in the rain (1.16.1): the rain holds you (not the first of two jumps for the thrusters)
				lastJumpTap = -100;
			} else if (minecraft.options.keyShift.isDown() && state.form() != NanoForm.THRUST) {
				if (state.form() == NanoForm.SWARM) {
					send(new NanoPayloads.Action(NanoPayloads.Action.UNSWARM));
				} else if (FormSwitch.swarmGesture(state.form()) && NanoSettings.gesture(nanotechbody.form.Gestures.SWARM)) {
					// (straight from most forms: a disguise, the ball, a wall, the glider... see FormSwitch)
					if (state.feature(NanoFeatures.SWARM)) {
						send(new NanoPayloads.Action(NanoPayloads.Action.SWARM));
					} else {
						cold(state, NanoFeatures.SWARM);
					}
				}
			} else {
				thrustTap(player, state);
			}
		}
		jumpWasDown = jumpDown;
		creativeWings(player);
		if (thrustPending >= 0) {
			if (!jumpDown || player.onGround() || !FormSwitch.thrustGesture(state.form())) {
				thrustPending = -1; // let go (or landed) too soon: that was just two hops
			} else if (tick - thrustPending >= THRUST_HOLD) {
				thrustPending = -1;
				lightThrusters(player);
			}
		}
		gestureKeys(player, state);
		ControlsMove.tell(minecraft);
		cruiseTick(minecraft, player, state);
		platformTaps(minecraft, player, state);
		while (WHEEL_KEY.consumeClick()) {
			if (minecraft.gui.screen() == null && state.absorbed() && !player.isSpectator()) {
				PowerWheel.open(minecraft, player);
			}
		}
		final int charge = NanoAttachments.charge(player);
		if (charge != lastCharge) {
			if (tick - backAt <= BACK_QUIET) {
				// just taken in, with a charge the Nanites item was holding: back without a word (the world's welcome
				// back is what shows)
			} else if (charge > lastCharge && state.feature(NanoFeatures.KINETIC)) {
				label(charge >= nanotechbody.form.KineticRules.MAX ? Txt.s("label.fully_charged", "Fully charged: crouch and punch")
					: Txt.s("label.charge", "Charge %s%%", Math.round(100.0F * nanotechbody.form.KineticRules.power(charge))));
			} else if (charge == 0 && lastCharge >= nanotechbody.form.KineticRules.MIN_RELEASE && player.isAlive()) {
				label(Txt.s("label.blast", "Kinetic blast"));
			}
			lastCharge = charge;
		}
		// a charged ball rolling hard into something: bowling (the charge goes off into it)
		if (state.form() == NanoForm.BALL && state.feature(NanoFeatures.KINETIC) && charge >= nanotechbody.form.KineticRules.MIN_RELEASE
			&& tick - lastBowl > 10) {
			final net.minecraft.world.phys.Vec3 motion = player.getDeltaMovement();
			if (motion.horizontalDistance() > nanotechbody.form.KineticRules.BOWL_SPEED) {
				final net.minecraft.world.phys.AABB ahead = player.getBoundingBox().expandTowards(motion.x * 2.0, 0.0, motion.z * 2.0);
				if (!player.level().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, ahead,
					e -> e != player && e.isAlive() && !e.isSpectator() && nanotechbody.form.KineticRules.bowlsAt(e)).isEmpty()) {
					lastBowl = tick;
					send(new NanoPayloads.Action(NanoPayloads.Action.BOWL));
				}
			}
		}
		final boolean wallDown = WALL_KEY.isDown();
		if (wallDown && !wallWasDown && FormSwitch.byKey(state.form(), NanoForm.WALL) && state.feature(NanoFeatures.WALL)) {
			send(new NanoPayloads.Action(NanoPayloads.Action.WALL));
		} else if (wallDown && !wallWasDown && FormSwitch.byKey(state.form(), NanoForm.WALL)) {
			cold(state, NanoFeatures.WALL);
		} else if (!wallDown && wallWasDown) {
			send(new NanoPayloads.Action(NanoPayloads.Action.UNWALL));
		}
		wallWasDown = wallDown;
		if (!nanotechbody.form.Inside.of(minecraft.player).isEmpty()) {
			// (something's been taken in: the hint for that kind of thing has done its job)
			final nanotechbody.form.Inside inside = nanotechbody.form.Inside.of(minecraft.player);
			int hinted = NanoSettings.takeInHinted;
			for (nanotechbody.form.InsideKind kind : nanotechbody.form.InsideKind.values()) {
				if (inside.has(kind)) {
					hinted |= 1 << kind.ordinal();
				}
			}
			if (!NanoSettings.tookIn || hinted != NanoSettings.takeInHinted) {
				NanoSettings.tookIn = true;
				NanoSettings.takeInHinted = hinted;
				NanoSettings.save();
			}
		}
		while (SUIT_KEY.consumeClick()) {
			// (the crouch key itself, not the crouching pose: it works with toggled crouching, swimming, flying, in the ball;
			// with Simple controls, taking in needs no crouch: the suit is on the power wheel instead)
			final boolean crouchKey = minecraft.options.keyShift.isDown() || NanoSettings.simpleControls && state.absorbed();
			if (state.absorbed() && (nanotechbody.server.SuitEnchanting.isBook(minecraft.player.getMainHandItem())
				|| nanotechbody.server.SuitEnchanting.isBook(minecraft.player.getOffhandItem()))) {
				// an enchanted book in hand: the suit soaks it up instead (see SuitEnchanting.soak)
				send(new NanoPayloads.Action(NanoPayloads.Action.SOAK));
			} else if (crouchKey && (!minecraft.player.getMainHandItem().isEmpty() || !minecraft.player.getOffhandItem().isEmpty())) {
				// crouch + the suit key with something in hand: the nanites take it in (the world says if they can't)
				send(new NanoPayloads.Action(NanoPayloads.Action.TAKE_IN));
			} else if (crouchKey && state.absorbed() && nanotechbody.client.look.ShareStream.aimed(minecraft.player) != null) {
				// (1.30.0) ...looking at a friend with nanites in them (or giving already): share your energy with them, or stop
				send(new NanoPayloads.Action(NanoPayloads.Action.SHARE));
				if ((NanoSettings.takeInHinted & nanotechbody.client.look.ControlHints.SHARE_HINTED) == 0) {
					NanoSettings.takeInHinted |= nanotechbody.client.look.ControlHints.SHARE_HINTED; // (the hint's done its job)
					NanoSettings.save();
				}
			} else if (crouchKey && state.absorbed()) {
				// ...with empty hands: what's inside you, on the power wheel
				PowerWheel.openInside(minecraft, minecraft.player);
			} else if (crouchKey) {
				label(Txt.s("inside.absorb_first", "Absorb nanites first: it's your nanites that take things in"));
			} else if (state.suited() || state.feature(NanoFeatures.SUIT)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.SUIT));
			}
		}
		if (!state.mimic().equals(lastMimic)) {
			lastMimic = state.mimic();
			if (NanoSettings.labels) {
				final String text = lastMimic.map(profile -> profile.name().map(name -> Txt.s("label.copied_skin_of", "Copied %s's skin", name))
					.orElse(Txt.s("label.copied_a_skin", "Copied a skin"))).orElse(Txt.s("label.own_skin_again", "Your own skin again"));
				shownLabel = Component.literal(text).withColor(0x7FE8FF);
				minecraft.gui.hud.setOverlayMessage(shownLabel, false);
			}
		}
		if (state.suited() != lastSuited) {
			lastSuited = state.suited();
			if (NanoSettings.labels) {
				shownLabel = (lastSuited ? Txt.t("label.suited_up", "Suited up") : Txt.t("label.suit_off", "Suit off")).withColor(0x7FE8FF);
				minecraft.gui.hud.setOverlayMessage(shownLabel, false);
			}
		}
		grappleTick(minecraft, player, state);
		final boolean decoyOut = nanotechbody.form.DecoyRules.out(player);
		while (DECOY_KEY.consumeClick()) {
			if (decoyOut || state.feature(NanoFeatures.DECOY) && nanotechbody.form.DecoyRules.sendsFrom(state.form())) {
				send(new NanoPayloads.Action(NanoPayloads.Action.DECOY));
			} else {
				cold(state, NanoFeatures.DECOY);
			}
		}
		if (decoyOut != lastDecoy) {
			lastDecoy = decoyOut;
			label(decoyOut ? Txt.s("label.decoy_out", "Decoy out: you're see-through") : Txt.s("label.decoy_back", "Decoy back"));
		}
		final int size = nanotechbody.form.SizeRules.size(player);
		while (SIZE_KEY.consumeClick()) {
			if (size != nanotechbody.form.SizeRules.NORMAL || state.feature(NanoFeatures.SIZE) && nanotechbody.form.SizeRules.keepsSize(state.form())) {
				send(new NanoPayloads.Action(NanoPayloads.Action.SIZE));
			} else {
				cold(state, NanoFeatures.SIZE);
			}
		}
		if (size != lastSize) {
			final boolean ranOut = lastSize == nanotechbody.form.SizeRules.GIANT && size == nanotechbody.form.SizeRules.NORMAL
				&& nanotechbody.form.EnergyRules.fair(player) && NanoAttachments.energy(player) < 1.0F;
			lastSize = size;
			if (ranOut) {
				shownLabel = Txt.t("energy.out_own_size", "Out of energy: back to your own size").withColor(0xFFB030);
				minecraft.gui.hud.setOverlayMessage(shownLabel, false);
			} else {
				label(nanotechbody.form.SizeRules.label(size));
			}
		}
		while (SCAN_KEY.consumeClick()) {
			if (state.feature(NanoFeatures.SCAN) && ScanPulse.ready()) {
				ScanPulse.start(minecraft);
				nanotechbody.client.look.FirstSteps.done(nanotechbody.client.look.FirstSteps.SCAN);
			}
		}
		while (EMOTE_KEY.consumeClick()) {
			sayAgain(state);
		}
		if (tapsEnd >= 0 && tick >= tapsEnd) {
			tapsEnd = -1;
			final int count = taps;
			taps = 0;
			if (count == 2 && FormSwitch.copyGesture(tapsFrom) && (NanoSettings.gesture(nanotechbody.form.Gestures.TAPS)
				|| state.form() == NanoForm.BLOCK || state.form() == NanoForm.MOB || state.mimic().isPresent())) {
				doubleTap(player, state);
			} else if (count == 1 && state.form() == NanoForm.BLOCK && !state.snapped() && !minecraft.options.keyShift.isDown()) {
				// A quick tap (not held down to sneak around) locks a block disguise onto the grid.
				send(new NanoPayloads.Action(NanoPayloads.Action.SNAP));
			}
		}

		if (state.form() == NanoForm.HUMAN
			&& state.feature(NanoFeatures.SQUEEZE)
			&& player.isShiftKeyDown()
			&& player.input.keyPresses.forward()
			&& player.horizontalCollision
			&& tick - lastSqueezeAsk > 10) {
			lastSqueezeAsk = tick;
			send(new NanoPayloads.Action(NanoPayloads.Action.SQUEEZE));
		}
	}

	/**
	 * A right-click that did nothing else (see GrappleUseMixin): with an empty hand, aimed at a block too far
	 * away to touch but within the grapple arm's reach, the arm shoots out for it. Fires once per press.
	 */
	/** The number of the hand's latest use of something inside, and of the one going on (see NanoUse). */
	private static int handSeq;
	private static int handUsing = -1;
	/** This player's trident thrown from inside them, on its way back (its entity's number; -1: back in them). */
	private static int tridentOut = -1;

	/** The world says where this player's thrown trident is (-1: back in them), see HandUseServer.tridentOut. */
	public static void tridentOut(final int entityId) {
		tridentOut = entityId;
	}

	/** Is this player's trident from inside them out (thrown, not back yet)? */
	public static boolean tridentIsOut(final Minecraft minecraft) {
		return tridentOut >= 0 && minecraft.level != null && minecraft.level.getEntity(tridentOut) != null;
	}

	/**
	 * A right-click that did nothing else, with an empty hand and something inside picked for it on the Inside you page
	 * (the bow, the crossbow, the shield): the hand uses it (this game at once, the world's told). True if it did (then
	 * the grapple stays put).
	 */
	public static boolean handUseClick(final Minecraft minecraft) {
		if (nanotechbody.client.water.WaterClient.holding(minecraft) != null) {
			return true; // (holding gathered water: the right-click set it)
		}
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null || !useFresh || !worldHasMod() || player.isUsingItem()
			|| !ClientPlayNetworking.canSend(NanoPayloads.InsideAct.TYPE)) {
			return false;
		}
		final int choice = nanotechbody.form.NanoUse.choice(player);
		// gliding on an elytra inside: a boost, whatever the right-click is picked for (a bow you want to shoot as you fly
		// goes in your hand)
		if (nanotechbody.form.FormRules.elytraBoostable(player) && player.getMainHandItem().isEmpty()) {
			useFresh = false;
			elytraBoost(player);
			return true;
		}
		final nanotechbody.form.InsideKind kind = nanotechbody.form.NanoUse.kind(choice);
		if (kind == null || !nanotechbody.form.NanoUse.can(player)) {
			return false;
		}
		useFresh = false;
		if (kind == nanotechbody.form.InsideKind.TRIDENT && tridentIsOut(minecraft)) {
			// the trident's out: the right-click calls it straight back (the world does it; nothing to use here)
			handSeq = handSeq + 1 & 0xFFFF;
			send(new NanoPayloads.InsideAct(NanoPayloads.InsideAct.USE, choice | handSeq << 4));
			return true;
		}
		final net.minecraft.world.item.ItemStack real = nanotechbody.form.Inside.of(player).get(kind);
		if (player.getCooldowns().isOnCooldown(real)) {
			return true; // (a shield knocked down a moment ago: not yet)
		}
		if (!nanotechbody.form.NanoUse.usable(real)) {
			label(Txt.s("inside.last_use_short", "Your %s is at its last use: mend it to use it again", real.getHoverName().getString()));
			return true;
		}
		final net.minecraft.world.item.ItemStack copy = nanotechbody.form.NanoUse.copyFor(player, kind, real);
		handSeq = handSeq + 1 & 0xFFFF;
		nanotechbody.form.NanoUse.with(player, copy, () -> copy.use(minecraft.level, player, net.minecraft.world.InteractionHand.MAIN_HAND));
		handUsing = player.isUsingItem() && player.getUseItem() == copy ? handSeq : -1;
		send(new NanoPayloads.InsideAct(NanoPayloads.InsideAct.USE, choice | handSeq << 4));
		return true;
	}

	/** The world says this use of the hand's is over (or never began): stop it here too, if it's still going. */
	public static void handUseStopped(final Minecraft minecraft, final int seq) {
		final LocalPlayer player = minecraft.player;
		if (player != null && seq == handUsing) {
			handUsing = -1;
			if (player.isUsingItem() && nanotechbody.form.NanoUse.isHands(player.getUseItem())) {
				player.stopUsingItem();
			}
		}
	}

	/**
	 * (1.32.0) The use button's just been pressed (called for every press, before the game does anything with it): a press so
	 * soon after the last that no tick saw the button up between them still counts as a new one (a mouse button's does: a key
	 * held down on a keyboard repeats). And the arm holding on by itself lets go.
	 */
	public static void usePressed(final Minecraft minecraft) {
		if (minecraft.options.keyUse.saveString().startsWith("key.mouse")) {
			useFresh = true;
			press++;
		}
		if (latched && minecraft.player != null) {
			grappleLetGo(minecraft.player);
			useFresh = false; // (this press let go: it doesn't fire the arm again)
		}
	}

	/**
	 * The grapple arm, on a right-click that does nothing else. (1.32.0) One click moves you: the arm goes for what's right
	 * under your crosshair, a block or a mob, and holds on for as long as the button's held (see GrappleRules). A double-click
	 * moves a mob: the one you aim at, or a hostile one near your aim, is pulled to you (see YankRules).
	 */
	public static void grappleClick(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null || !useFresh || !worldHasMod() || !player.getMainHandItem().isEmpty()) {
			return;
		}
		if (minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS) {
			return; // something in reach: that's what a right-click is for
		}
		final NanoState state = NanoAttachments.get(player);
		final NanoForm form = state.form();
		if (!state.feature(NanoFeatures.GRAPPLE) || player.isSpectator() || player.isPassenger() || player.getAbilities().flying
			|| form != NanoForm.GRAPPLE && !FormSwitch.byKey(form, NanoForm.GRAPPLE)) {
			return;
		}
		final boolean fresh = press != clickedPress;
		final boolean second = fresh && tick - clickedAt <= GrappleRules.DOUBLE;
		if (fresh) {
			clickedAt = tick;
			clickedPress = press;
		}
		waiting = null;
		// (1.30.1: in water the arm grabs a mob too; 1.32.0: and a block)
		BlockHitResult far = grappleAim(player);
		final net.minecraft.world.phys.Vec3 blocked = far != null ? far.getLocation() : null;
		final boolean mobs = ClientPlayNetworking.canSend(NanoPayloads.Yank.TYPE) && (nanotechbody.form.YankRules.from(form) || form == NanoForm.GRAPPLE);
		if (second && mobs) {
			// two clicks: a mob's pulled to you, the hostile one nearest your aim, or the one the first click has already
			final net.minecraft.world.entity.Entity mob = mobAim(player, blocked, true, true);
			if (mob != null || yankFired) {
				if (mob != null && !(yankFired && mob.getId() == yankMob)) {
					fireAt(player, mob);
				}
				useFresh = false;
				clickedAt = -100;
				yankPull = true;
				yankLet = false;
				send(new NanoPayloads.Action(NanoPayloads.Action.YANK_PULL));
				return;
			}
		}
		// one click: what's right under the crosshair (or a hostile mob near it, when there's nothing else there to grab)
		final net.minecraft.world.entity.Entity mob = mobs ? mobAim(player, blocked, false, far == null) : null;
		if (mob != null) {
			useFresh = false;
			fireAt(player, mob);
			return;
		}
		// in the air, aimed at open sky (or low and a way off, flying on from a swing): the best spot to swing from, if there's one
		final BlockHitResult swing = swingSpot(player, far);
		if (swing != null) {
			far = swing;
		}
		if (far == null) {
			if (nanotechbody.form.NanoUse.choice(player) == nanotechbody.form.NanoUse.GRAPPLE && tick - grappleToldAt > 40
				&& (player.onGround() || tick - clickedAt > 15)) {
				// (1.9.0: say why nothing happened, now and then: nothing to grab within reach; 1.32.0: in the air, it keeps
				// trying for as long as the button's held)
				grappleToldAt = tick;
				label(Txt.s("why_not.grapple_far", "Too far to grab: %s blocks at most", (int) GrappleRules.range()));
			}
			return;
		}
		useFresh = false;
		firedAt = tick;
		if (mobs && form != NanoForm.HUMAN && form != NanoForm.GRAPPLE && mobAim(player, blocked, true, true) != null) {
			// flying (or on a wall) with a hostile mob near your aim: if this is the first of two clicks at it, it shouldn't
			// take you out of that, so it waits until it's clear it isn't
			waiting = far;
			return;
		}
		fired(false);
		send(new NanoPayloads.Grapple(far.getLocation()));
	}

	/** (1.32.0) The mob the arm would go for where you look: to pull it to you, or to hold you; locking on to hostile ones near your aim, or not. */
	private static net.minecraft.world.entity.@Nullable Entity mobAim(final LocalPlayer player, final net.minecraft.world.phys.@Nullable Vec3 blocked,
		final boolean pull, final boolean lock) {
		return nanotechbody.form.YankRules.aim(player, player.getEyePosition(), player.getViewVector(1.0F), blocked, pull, lock);
	}

	/** (1.32.0) The mob the power wheel's grapple would go for (right under your crosshair, nearer than any block), or null. */
	static net.minecraft.world.entity.@Nullable Entity grappleMobAim(final LocalPlayer player) {
		final BlockHitResult far = grappleAim(player);
		return ClientPlayNetworking.canSend(NanoPayloads.Yank.TYPE) && nanotechbody.form.YankRules.from(NanoAttachments.get(player).form())
			? mobAim(player, far != null ? far.getLocation() : null, false, false) : null;
	}

	/** (1.32.0) The power wheel fires the arm at a mob or a block: no button's held down, so it holds on by itself until you right-click. */
	public static void grappleFromWheel(final net.minecraft.world.entity.@Nullable Entity mob, final @Nullable BlockHitResult block) {
		if (mob == null && block == null) {
			return;
		}
		waiting = null;
		if (mob != null) {
			fireAt(Minecraft.getInstance().player, mob);
		} else {
			fired(false);
			send(new NanoPayloads.Grapple(block.getLocation()));
		}
		latched = true;
		latchTold = false;
	}

	/** (1.32.0) Has the arm got hold of anything (a block, a mob)? The power wheel lets go of it. */
	public static boolean grappleHeld(final LocalPlayer player) {
		return activeHold(player) != null || yankFired;
	}

	/** (1.32.0) Holding on with no button held down: a right-click lets go. */
	public static boolean grappleLatched() {
		return latched;
	}

	/** (1.32.0) Pulling a mob to you, or keeping it in your grip, with the button held (or latched): letting go frees it. */
	public static boolean grappleGrip() {
		return yankFired && yankPull && !yankLet;
	}

	/** (1.32.0) The arm goes out to this mob (a hold you're still on, the first click's on the block behind it, say, lets go first). */
	private static void fireAt(final LocalPlayer player, final net.minecraft.world.entity.Entity mob) {
		if (activeHold(player) != null || holdFired) {
			grappleLetGo(player);
		}
		fired(true);
		yankMob = mob.getId();
		send(new NanoPayloads.Yank(yankMob));
	}

	/** (1.32.0) The arm's just fired, at a mob or at a block. */
	private static void fired(final boolean atMob) {
		firedAt = tick;
		yankFired = atMob;
		yankPull = false;
		yankSeen = false;
		yankLet = false;
		holdFired = !atMob;
		latched = false;
		latchTold = true;
	}

	/** (1.32.0) What your arm has hold of, and you haven't let go of (null: nothing, or a mob that isn't holding you). */
	private static @Nullable GrappleHold activeHold(final LocalPlayer player) {
		final GrappleHold hold = GrappleRules.hold(player);
		return hold == null || GrappleRules.releasedStart == hold.start() ? null : hold;
	}

	/**
	 * (1.32.0) In the air: the spot the arm picks by itself to swing from, the way Spider-Man does (a treetop, a roof's edge, the
	 * side of a cliff), or null to take what's under your crosshair ({@code far}, null: nothing). What you aim at is what you get
	 * when it's well up above you, something to swing from. Open sky, or something level with you or below (you're looking where
	 * you're going), and it picks the best one ahead, if there is one. With jump held you mean to pull yourself right to what you
	 * aim at, so it never does.
	 */
	private static @Nullable BlockHitResult swingSpot(final LocalPlayer player, final @Nullable BlockHitResult far) {
		if (player.onGround() || player.isInWater() || Minecraft.getInstance().options.keyJump.isDown()) {
			return null;
		}
		if (far == null) {
			return pickSpot(player, false);
		}
		final double rise = far.getLocation().y - player.getEyeY();
		return rise < far.getLocation().distanceTo(player.getEyePosition()) * GrappleRules.SWING_SLANT ? pickSpot(player, true) : null;
	}

	/** How far to each side of where you look it searches for a spot, and how far above the horizon, in steps of this (degrees). */
	private static final int SPOT_SIDES = 6;
	private static final int SPOT_UPS = 8;
	private static final float SPOT_STEP = 5.0F;
	/** How many of the likeliest spots it tries the swing out on. */
	private static final int SPOT_TRIES = 10;
	/** A swing worth having gets you along this fast (blocks a tick: ten a second; see GrappleRules.swingFrom). */
	private static final double SPOT_GOOD = 0.5;
	/** The spots it looks for are no further off than this, and at least this far up from the ground under you (blocks). */
	private static final double SPOT_REACH = 35.0;
	private static final double SPOT_ROOM = 4.5;

	/**
	 * Rays out ahead, above the horizon and to either side of where you look: the likeliest spots (above you, out ahead, not
	 * too far off) are tried out, a swing on each (see GrappleRules.swingFrom), and the one that gets you along quickest without
	 * running you into anything wins. {@code good}: only one worth having; else the best there is.
	 */
	private static @Nullable BlockHitResult pickSpot(final LocalPlayer player, final boolean good) {
		final long start = System.nanoTime();
		final BlockHitResult spot = likeliestSpot(player, good);
		spotNanos += System.nanoTime() - start;
		spotPicks++;
		return spot;
	}

	/** For the tests: how long picking spots has taken in all, and how many times. */
	public static long spotNanos;
	public static int spotPicks;

	private static @Nullable BlockHitResult likeliestSpot(final LocalPlayer player, final boolean good) {
		final net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
		final double reach = Math.min(SPOT_REACH, GrappleRules.range());
		final float lowest = Math.clamp(-player.getXRot() - 10.0F, 3.0F, 45.0F);
		// (with room to hang from it: well up off the ground under you)
		final BlockHitResult ground = player.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(0.0, -60.0, 0.0),
			net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.ANY, player));
		final double least = ground.getType() == HitResult.Type.BLOCK ? ground.getLocation().y + SPOT_ROOM : Double.NEGATIVE_INFINITY;
		final java.util.List<BlockHitResult> found = new java.util.ArrayList<>();
		final java.util.Map<BlockHitResult, Double> likely = new java.util.IdentityHashMap<>();
		for (int up = 0; up <= SPOT_UPS; up++) {
			for (int side = -SPOT_SIDES; side <= SPOT_SIDES; side++) {
				final net.minecraft.world.phys.Vec3 way = net.minecraft.world.phys.Vec3.directionFromRotation(-Math.min(80.0F, lowest + up * SPOT_STEP),
					player.getYRot() + side * SPOT_STEP);
				final BlockHitResult hit = player.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(way.scale(reach)),
					net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
					net.minecraft.world.phys.shapes.CollisionContext.empty()));
				if (hit.getType() != HitResult.Type.BLOCK) {
					continue;
				}
				final net.minecraft.world.phys.Vec3 at = hit.getLocation();
				final double rise = at.y - eye.y;
				final double ahead = Math.hypot(at.x - eye.x, at.z - eye.z);
				if (rise < 0.3 || ahead < 3.0 || rise < at.distanceTo(eye) * 0.05 || at.y < least) {
					continue; // above you (you'll come down a bit by the time it holds) and out ahead, or it's no good to swing from
				}
				final double slant = rise / Math.max(0.1, at.distanceTo(eye));
				likely.put(hit, Math.min(rise, 16.0) * 0.4 + Math.min(slant, 0.6) * 12.0 - Math.abs(slant - 0.6) * 4.0 - Math.max(0.0, ahead - 20.0) * 0.2
					- Math.abs(side) * 0.5);
				found.add(hit);
			}
		}
		found.sort(java.util.Comparator.comparingDouble((BlockHitResult hit) -> -likely.get(hit)));
		final java.util.List<BlockHitResult> tries = new java.util.ArrayList<>();
		for (BlockHitResult hit : found) {
			if (tries.size() < SPOT_TRIES && tries.stream().noneMatch(other -> other.getLocation().distanceToSqr(hit.getLocation()) < 6.0)) {
				tries.add(hit);
			}
		}
		BlockHitResult best = null;
		double fastest = good ? SPOT_GOOD : Double.NEGATIVE_INFINITY;
		final it.unimi.dsi.fastutil.longs.Long2DoubleMap seen = new it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap();
		for (BlockHitResult hit : tries) {
			final double takes = GrappleRules.swingFrom(player, hit.getLocation(), seen);
			if (takes > fastest) {
				fastest = takes;
				best = hit;
			}
		}
		return best;
	}

	/** Where the grapple arm would grab, aiming where you look (within its reach), or null if there's nothing there. */
	static @Nullable BlockHitResult grappleAim(final LocalPlayer player) {
		final net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
		final net.minecraft.world.phys.Vec3 end = eye.add(player.getViewVector(1.0F).scale(GrappleRules.range()));
		// (the blocks' own shapes, not the ones you get while you can slip through them: you still grab leaves and bars)
		final BlockHitResult far = player.level().clip(new net.minecraft.world.level.ClipContext(eye, end,
			net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
			net.minecraft.world.phys.shapes.CollisionContext.empty()));
		return far.getType() == HitResult.Type.BLOCK ? far : null;
	}

	/**
	 * Let go of whatever the arm has: a hold you're on (you keep your speed, and your own game stops holding you at once), a mob
	 * (one still on its way to you is let go of once it's here), or a hold the world hasn't answered about yet.
	 */
	public static void grappleLetGo(final LocalPlayer player) {
		latched = false;
		final GrappleHold hold = activeHold(player);
		if (hold != null) {
			GrappleRules.releasedStart = hold.start();
		}
		GrappleRules.reelIn = false;
		GrappleRules.letOut = false;
		if (hold != null || holdFired) {
			holdFired = false;
			send(new NanoPayloads.Action(NanoPayloads.Action.UNGRAPPLE));
		}
		if (yankFired && !yankLet) {
			yankLet = true;
			send(new NanoPayloads.Action(NanoPayloads.Action.UNYANK));
		}
	}

	/** (1.32.0) On a strand of the grapple arm (or about to be): jump and crouch reel you in and out, and do nothing else. */
	private static boolean grappleHolding(final LocalPlayer player) {
		return activeHold(player) != null || holdFired;
	}

	/** (1.32.0) A quick tap, let go again: the first few times, what the arm does (it used to pull you there by itself). */
	private static void tapNote(final boolean mob) {
		if (tapNotes < TAP_NOTES) {
			tapNotes++;
			label(mob ? Txt.s("label.grapple_mob", "Hold right-click to hang on to it, double-click to pull it to you")
				: Txt.s("label.grapple_hold", "Hold right-click to hang on"));
		}
	}

	/**
	 * Every tick (1.32.0): the arm holds on for as long as the button's held, then lets go. A click at a mob is one click, held,
	 * once the button's been down a moment (you go onto its strand), or a quick tap once there's been no second one. On a
	 * strand, jump reels you in and crouch lets out; reeled all the way up to a wall, the wall climber takes over (if it's on).
	 * In the air, the glints that show where the arm would grab if you aimed at the sky.
	 */
	private static void grappleTick(final Minecraft minecraft, final LocalPlayer player, final NanoState state) {
		nanotechbody.client.look.SwingCamera.tick(player);
		final boolean useDown = minecraft.options.keyUse.isDown();
		final boolean screen = minecraft.gui.screen() != null;
		if (activeHold(player) == null && !yankFired && !holdFired) {
			latched = false;
		} else if (screen && useWas && !useDown) {
			latched = true; // (the screen let go of the button, not you)
			latchTold = false;
		}
		useWas = useDown;
		if (latched && !latchTold && !screen) {
			latchTold = true;
			if (latchNotes < TAP_NOTES) {
				latchNotes++;
				label(Txt.s("label.grapple_latched", "Holding on: right-click to let go"));
			}
		}
		// in the air with the button held and nothing in reach yet: it keeps trying, and takes hold as soon as there's something
		// (falling back in among the trees, say; the game itself would only try again four times a second or so)
		if (useDown && useFresh && !screen && press == clickedPress && tick > clickedAt && (tick & 1) == 0 && waiting == null && !yankFired && !holdFired
			&& activeHold(player) == null && !player.onGround() && !player.isUsingItem()
			&& nanotechbody.form.NanoUse.choice(player) == nanotechbody.form.NanoUse.GRAPPLE) {
			grappleClick(minecraft);
		}
		final boolean held = useDown || latched;
		final int since = tick - firedAt;
		if (waiting != null) {
			// a click at a block, a hostile mob near your aim: held, it's for the block after all
			if (held && since >= GrappleRules.HELD) {
				final BlockHitResult block = waiting;
				waiting = null;
				fired(false);
				send(new NanoPayloads.Grapple(block.getLocation()));
			} else if (!held && since > GrappleRules.DOUBLE) {
				waiting = null;
				tapNote(false);
			}
		}
		if (yankFired) {
			final boolean out = nanotechbody.client.look.GrappleLook.yankOf(player.getId()) >= 0;
			yankSeen |= out;
			if (yankSeen ? !out : since > 40) {
				yankFired = false; // (the world's let go of it, or never took it)
			} else if (yankPull) {
				if (!held && !yankLet) {
					grappleLetGo(player);
				}
			} else if (held && since >= GrappleRules.HELD) {
				// one click, held: the mob holds you
				yankFired = false;
				holdFired = true;
				send(new NanoPayloads.Action(NanoPayloads.Action.YANK_HOLD));
			} else if (!held && since > GrappleRules.DOUBLE && !yankLet) {
				// a quick tap, and no second one
				grappleLetGo(player);
				tapNote(true);
			}
		}
		final GrappleHold hold = activeHold(player);
		skyGlints(player, state, hold);
		if (hold == null) {
			GrappleRules.reelIn = false;
			GrappleRules.letOut = false;
			if (holdFired && !held) {
				grappleLetGo(player); // (before the world's even said the arm's out)
				tapNote(false);
			} else if (holdFired && since > 40) {
				holdFired = false; // (the world never took it)
			}
			return;
		}
		holdFired = false;
		if (!held) {
			grappleLetGo(player);
			if (since <= TAP) {
				tapNote(false);
			}
			return;
		}
		final boolean energy = !nanotechbody.form.EnergyRules.fair(player) || NanoAttachments.energy(player) >= 1.0F;
		GrappleRules.strong = energy;
		GrappleRules.reelIn = minecraft.options.keyJump.isDown() && energy;
		GrappleRules.letOut = minecraft.options.keyShift.isDown() && !GrappleRules.reelIn;
		// reeled all the way up to a wall: the wall climber takes over, if it's on and there's a wall to hold
		if (GrappleRules.reelIn && climbAsked != hold.start() && GrappleRules.elapsed(player, hold) >= GrappleRules.shoot(player) && !hold.onMob()
			&& GrappleRules.wall(player.level(), hold) && GrappleRules.arrived(player, hold) && state.feature(NanoFeatures.CLIMB)
			&& nanotechbody.form.ClimbRules.canHold(player) && nanotechbody.form.ClimbRules.wall(player) != null) {
			climbAsked = hold.start();
			send(new NanoPayloads.Action(NanoPayloads.Action.GRAPPLE_ARRIVED));
		}
	}

	/**
	 * (1.32.0) In the air with an empty hand: a few glints of nanites where the arm would grab if you right-clicked now, when it
	 * picks the spot itself (see swingSpot), so you can see what you'd swing from. Worked out every few ticks.
	 */
	private static void skyGlints(final LocalPlayer player, final NanoState state, final @Nullable GrappleHold hold) {
		if (hold != null && GrappleRules.releasedStart != hold.start() || player.onGround() || player.isInWater() || !player.getMainHandItem().isEmpty()
			|| !state.feature(NanoFeatures.GRAPPLE) || player.isSpectator() || player.isPassenger() || player.getAbilities().flying
			|| !FormSwitch.byKey(state.form(), NanoForm.GRAPPLE) || nanotechbody.form.NanoUse.choice(player) != nanotechbody.form.NanoUse.GRAPPLE) {
			skyGrab = null;
			return;
		}
		if (tick - skyGrabAt >= 4) {
			skyGrabAt = tick;
			skyGrab = swingSpot(player, grappleAim(player));
		}
		if (skyGrab != null) {
			final net.minecraft.world.phys.Vec3 at = skyGrab.getLocation();
			final java.util.SplittableRandom random = new java.util.SplittableRandom(tick * 31L);
			for (int k = 0; k < 2; k++) {
				nanotechbody.client.look.Dust.nanite(at.x + (random.nextDouble() - 0.5) * 0.4, at.y + (random.nextDouble() - 0.5) * 0.4,
					at.z + (random.nextDouble() - 0.5) * 0.4, 0.0F, 0.02F, 0.0F, 0.3F, 0xFF56E6F0, 0.6F / 16.0F, 0.0F, 3.0F, nanotechbody.client.look.Dust.NO_FLOOR,
					-1, 0.0F, true);
			}
		}
	}

	/**
	 * The name shown when you change into a form. Back to your normal body says "Cube form", like the TikTok;
	 * a block disguise has none, since it already says "Disguised: Grass Block" (also like the TikTok).
	 */
	/** Last seen blending in (the chameleon), to say so when it starts. */
	private static boolean lastBlending;
	/** How many times each everyday form's name has shown this time playing, and how many times it shows at most. */
	private static final java.util.Map<NanoForm, Integer> LABELS_SHOWN = new java.util.EnumMap<>(NanoForm.class);
	private static final int EVERYDAY_LABELS = 2;
	/** How many times jumping out of the boat says how to get back in (each time the game starts). */
	private static final int BOAT_HINTS = 3;
	private static int boatHints;

	/** The platform's key (and the power wheel): raise it under you, or take it in. */
	public static void platformKey(final NanoState state) {
		if (state.form() == NanoForm.PLATFORM || FormSwitch.byKey(state.form(), NanoForm.PLATFORM) && state.feature(NanoFeatures.PLATFORM)) {
			send(new NanoPayloads.Action(NanoPayloads.Action.PLATFORM));
		} else {
			cold(state, NanoFeatures.PLATFORM);
		}
	}

	/** When each movement key (forward, left, back, right) was last tapped, for sliding the platform with a double tap. */
	private static final int[] DIRECTION_TAPS = {-100, -100, -100, -100};

	/** On the platform: a movement key tapped twice slides it a block that way (forward is the way you face, to the nearest side). */
	private static void platformTaps(final Minecraft minecraft, final LocalPlayer player, final NanoState state) {
		final KeyMapping[] keys = {minecraft.options.keyUp, minecraft.options.keyLeft, minecraft.options.keyDown, minecraft.options.keyRight};
		for (int k = 0; k < keys.length; k++) {
			while (keys[k].consumeClick()) {
				if (state.form() == NanoForm.PLATFORM && tick - DIRECTION_TAPS[k] <= DOUBLE_TAP) {
					final net.minecraft.core.Direction facing = net.minecraft.core.Direction.fromYRot(player.getYRot());
					final net.minecraft.core.Direction way = switch (k) {
						case 1 -> facing.getCounterClockWise();
						case 2 -> facing.getOpposite();
						case 3 -> facing.getClockWise();
						default -> facing;
					};
					send(new NanoPayloads.Action(NanoPayloads.Action.PLATFORM_SLIDE + way.get2DDataValue()));
					DIRECTION_TAPS[k] = -100;
				} else {
					DIRECTION_TAPS[k] = tick;
				}
			}
		}
	}

	private static @Nullable String label(final NanoForm form) {
		return switch (form) {
			case HUMAN -> Txt.s("form.cube", "Cube form");
			case BOAT -> Txt.s("form.boat", "Boat form");
			case GLIDER -> Txt.s("form.glider", "Glider");
			case CUSHION -> null; // every fall of more than 3 blocks: no name popping up each time
			case SQUEEZE -> Txt.s("form.squeeze", "Squeeze");
			case CLIMB -> Txt.s("form.climb", "Wall climber");
			case BALL -> Txt.s("form.ball", "Ball form");
			case SWARM -> Txt.s("form.swarm", "Scout swarm");
			case WALL -> Txt.s("form.wall", "Shield wall");
			case BRIDGE -> Txt.s("form.bridge", "Bridge");
			case THRUST -> Txt.s("form.thrust", "Thrusters");
			case GRAPPLE -> null; // a quick move, like a jump: no name popping up every time
			case PLATFORM -> Txt.s("form.platform", "Building platform");
			case BLOCK, SAY, MOB -> null; // (the world says what you've become)
		};
	}

	/**
	 * Creative (1.16.1): switching the game's own flying off in the air, with an elytra on or inside you and room below to
	 * glide, opens the wings straight away (before, you just dropped until you jumped again).
	 */
	private static void creativeWings(final LocalPlayer player) {
		if (!flewBefore || player.getAbilities().flying || !player.getAbilities().mayfly || player.onGround() || player.isFallFlying()
			|| player.isInWater() || player.isPassenger() || player.isSpectator()) {
			return;
		}
		if (!FormRules.hasRealGlider(player) && FormRules.elytraInside(player).isEmpty() || !FormRules.airBelow(player)) {
			return;
		}
		if (player.tryToStartFallFlying()) {
			player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(player,
				net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
		}
	}

	/**
	 * Is this jump press Control + Space where the rain could hold you up (Riptide in your nanites, out in the rain)? Asked
	 * by the game's glider first (see FormRules.clientRainPress), so the same press doesn't open the glider too.
	 */
	public static boolean rainPressNow() {
		final LocalPlayer player = Minecraft.getInstance().player;
		return player != null && Minecraft.getInstance().options.keySprint.isDown() && nanotechbody.form.RiptideRules.mayRainSwim(player)
			&& !nanotechbody.form.RiptideRules.airSwimming(player);
	}

	/** Control + Space in the rain (1.16.1): the rain takes hold of you, here and in the world. */
	private static boolean rainStart(final LocalPlayer player) {
		if (!rainPressNow()) {
			return false;
		}
		nanotechbody.form.RiptideRules.hold(player);
		send(new NanoPayloads.Action(NanoPayloads.Action.RAIN_SWIM));
		return true;
	}

	/**
	 * A jump press, for the thrusters: two quick presses in the air light them (creative players' two quick presses
	 * already switch on the game's own flying, so they light them from a glide instead), one press while gliding
	 * lights them too, and two quick presses while flying on them cut them.
	 */
	private static void thrustTap(final LocalPlayer player, final NanoState state) {
		final boolean quick = tick - lastJumpTap <= DOUBLE_TAP;
		final boolean quickAir = tick - lastJumpTap <= THRUST_TAP;
		lastJumpTap = tick;
		if (state.form() == NanoForm.PLATFORM) {
			// on the building platform, jump held lifts it; jumping twice takes it in
			if (quick) {
				lastJumpTap = -100;
				send(new NanoPayloads.Action(NanoPayloads.Action.UNPLATFORM));
			}
			return;
		}
		if (quickAir && nanotechbody.form.RiptideRules.airSwimming(player) && state.form() == NanoForm.HUMAN) {
			// (1.30.0) held by the rain, two quick jumps take off from it (they did nothing with an elytra, worn or inside:
			// one can't open while the rain holds you, and it stood in for the thrusters)
			lastJumpTap = -100;
			rainTakeOff(player, state);
			return;
		}
		if (!state.feature(NanoFeatures.THRUST)) {
			if (quickAir && !player.onGround() && FormSwitch.thrustGesture(state.form()) && NanoSettings.gesture(nanotechbody.form.Gestures.THRUST)) {
				cold(state, NanoFeatures.THRUST);
			}
			return;
		}
		if (state.form() == NanoForm.THRUST) {
			if (quick) {
				lastJumpTap = -100;
				send(new NanoPayloads.Action(NanoPayloads.Action.UNTHRUST));
			}
		} else if (NanoSettings.gesture(nanotechbody.form.Gestures.THRUST) && state.form() == NanoForm.GLIDER) {
			// gliding: one press lights them
			lastJumpTap = -100;
			send(new NanoPayloads.Action(NanoPayloads.Action.THRUST));
		} else if (NanoSettings.gesture(nanotechbody.form.Gestures.THRUST) && FormSwitch.thrustGesture(state.form()) && quickAir
			&& player.getAbilities().mayfly && player.getAbilities().flying && flewBefore && !player.isSpectator() && !player.isInWater() && !player.isPassenger()
			&& !FormRules.hasRealGlider(player)) {
			// creative (1.9.0): two quick jumps are the game's own flying, so a third, quickly, lights the thrusters instead
			lastJumpTap = -100;
			player.getAbilities().flying = false;
			player.onUpdateAbilities();
			lightThrusters(player);
		} else if (quickAir && doubleJumpLights(player, state)) {
			// two quick presses, the second one in the air: well clear of the ground they light at once; just above it, the
			// second one has to be held a moment (see the tick), so the next hop of someone bounding along never lights them
			// (switched off, they light from their own key instead; jumping twice still turns them off). From most forms
			// too (1.9.0): a block or a mob copy jumps twice and takes off, the disguise dropping as the jets light
			lastJumpTap = -100;
			if (player.getDeltaMovement().y > -0.16 || player.level().noCollision(player, player.getBoundingBox().move(0.0, -THRUST_CLEAR, 0.0))) {
				lightThrusters(player);
			} else {
				thrustPending = tick;
			}
		}
	}

	/**
	 * (1.30.0) Two quick jumps while the rain holds you: it lets go (until you land), and the thrusters light, if they can
	 * (on, and no elytra worn: one worn always opens instead); otherwise the glider opens (an elytra, worn or inside, or the
	 * nanites' own wings).
	 */
	private static void rainTakeOff(final LocalPlayer player, final NanoState state) {
		nanotechbody.form.RiptideRules.letGo(player);
		send(new NanoPayloads.Action(NanoPayloads.Action.RAIN_LET_GO));
		if (state.feature(NanoFeatures.THRUST) && NanoSettings.gesture(nanotechbody.form.Gestures.THRUST) && !FormRules.hasRealGlider(player)) {
			lightThrusters(player);
			return;
		}
		if (player.tryToStartFallFlying()) {
			player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(player,
				net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
		}
	}

	/**
	 * Can two quick jumps light the thrusters here? The gesture's on, it works from this form, you're in the air on your own
	 * (not the game's creative flying, not swimming or riding), and there's no elytra to open instead: worn or (1.16.0)
	 * inside, jumping twice opens the elytra, the way it does in the game itself.
	 */
	private static boolean doubleJumpLights(final LocalPlayer player, final NanoState state) {
		return NanoSettings.gesture(nanotechbody.form.Gestures.THRUST) && FormSwitch.thrustGesture(state.form()) && !player.onGround()
			&& !player.getAbilities().mayfly && !player.isInWater() && !player.isPassenger() && !FormRules.hasRealGlider(player)
			&& (FormRules.elytraInside(player).isEmpty() || !FormRules.glidesFrom(state.form()));
	}

	/**
	 * Would a press of jump this tick light the thrusters, as the second of two quick jumps (1.16.0)? The game asks before
	 * this tick's presses are counted (see tick), whether the same press opens the glider: then it doesn't.
	 */
	public static boolean thrustPressNow() {
		final Minecraft minecraft = Minecraft.getInstance();
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null || !worldHasMod()) {
			return false;
		}
		final NanoState state = NanoAttachments.get(player);
		return state.absorbed() && state.feature(NanoFeatures.THRUST) && tick + 1 - lastJumpTap <= THRUST_TAP && doubleJumpLights(player, state);
	}

	/** The game's own (creative) flying at the end of the last tick, and as it was before this one's presses. */
	private static boolean lastFlying;
	private static boolean flewBefore;
	/** When the sprint key was last tapped on thrusters or the glider (a tick number), for cruise's double tap. */
	private static int sprintTapAt = -100;
	/** Cruise's own steady glide: the angle it holds (degrees, looking a little down). */
	private static final float CRUISE_GLIDE_PITCH = 6.0F;

	/**
	 * Cruise (1.9.0): on thrusters, tap the sprint key twice and you keep flying forward on your own, at most of the
	 * boosters' speed, for less (see ThrustRules); steer by looking, jump and crouch still go up and down. On the glider
	 * the same double tap holds a steady, shallow glide. It ends with another tap of sprint, the back key, landing, or (on
	 * thrusters) a low bar, so it's never the cruise that drops you out of the sky.
	 */
	private static void cruiseTick(final Minecraft minecraft, final LocalPlayer player, final NanoState state) {
		final boolean flying = (state.form() == NanoForm.THRUST || state.form() == NanoForm.GLIDER && player.isFallFlying()) && !player.onGround();
		// (taps are counted only while flying; any from before are thrown away, so they can't add up to a double tap)
		boolean tapped = false;
		final boolean elytra = FormRules.elytraBoostable(player);
		int clicks = 0;
		while (minecraft.options.keySprint.consumeClick()) {
			clicks++;
		}
		// (1.30.0) a tap is a fresh press of the key, not the key held: a held key repeats, and the game hears each repeat as
		// another press, so holding sprint to boost used to flick cruise on and off (and could leave it on when you let go)
		if (clicks > 0 && !sprintWasDown) {
			tapped = state.form() == NanoForm.THRUST || state.form() == NanoForm.GLIDER || elytra;
		}
		sprintWasDown = sprintHeld(minecraft);
		if (tapped && elytra) {
			// (1.16.0) flying on an elytra inside: sprint is the boost, whatever's in your hand (as it boosts on thrusters and
			// as the swarm); the steady glide is the nanite wings' own. (1.16.1) An elytra you wear too, on nanite energy.
			if (nanotechbody.form.ThrustRules.cruising(player)) {
				cruise(player, false);
			}
			elytraBoost(player);
			return;
		}
		if (nanotechbody.form.ThrustRules.cruising(player)) {
			String why = null;
			if (!flying) {
				why = "";
			} else if (tapped || player.input.keyPresses.backward()) {
				why = Txt.s("label.cruise_off", "Cruise off");
			} else if (state.form() == NanoForm.THRUST && nanotechbody.form.EnergyRules.fair(player)
				&& NanoAttachments.energy(player) <= nanotechbody.form.EnergyRules.CRUISE_LOW) {
				why = Txt.s("label.cruise_low", "Cruise off: low energy");
			}
			if (why != null) {
				cruise(player, false);
				if (!why.isEmpty()) {
					label(why);
				}
			} else if (state.form() == NanoForm.GLIDER) {
				// the steady glide: eased toward a shallow angle (turning left and right is still yours)
				player.setXRot(player.getXRot() + (CRUISE_GLIDE_PITCH - player.getXRot()) * 0.2F);
			}
			return;
		}
		if (tapped && flying) {
			if (tick - sprintTapAt <= DOUBLE_TAP) {
				sprintTapAt = -100;
				if (state.form() == NanoForm.THRUST && nanotechbody.form.EnergyRules.fair(player)
					&& NanoAttachments.energy(player) <= nanotechbody.form.EnergyRules.CRUISE_LOW) {
					label(Txt.s("label.cruise_low_start", "Too little energy to cruise"));
					return;
				}
				cruise(player, true);
				label(state.form() == NanoForm.THRUST ? Txt.s("label.cruise_on", "Cruise: steer by looking, tap %s to stop",
					minecraft.options.keySprint.getTranslatedKeyMessage().getString())
					: Txt.s("label.cruise_glide", "Steady glide: tap %s to stop", minecraft.options.keySprint.getTranslatedKeyMessage().getString()));
			} else {
				sprintTapAt = tick;
			}
		}
	}

	/** Your last /nano say or /nano emote again (a heart at first): the emote key, or the power wheel's Say it again. */
	public static void sayAgain(final NanoState state) {
		if (state.feature(NanoFeatures.SAY) && (state.form() == NanoForm.SAY || FormSwitch.byKey(state.form(), NanoForm.SAY))) {
			send(new NanoPayloads.Say(lastSaid));
		}
	}

	/**
	 * A power's own key pressed while the power can't be used (1.16.0): it says why, instead of nothing happening. Too cold
	 * says so itself (see cold). True if it can't be used.
	 */
	static boolean unavailable(final NanoState state, final long bit, final String name) {
		if (state.feature(bit)) {
			return false;
		}
		if (!cold(state, bit) && state.absorbed()) {
			label(!nanotechbody.form.WorldPowers.allows(bit) ? Txt.s("label.power_not_here", "%s isn't allowed in this world", name)
				: Txt.s("label.power_off", "%s is switched off (switch it on with %s)", name, MENU_KEY.getTranslatedKeyMessage().getString()));
		}
		return true;
	}

	/** Can't go from the form you're in straight to this one by its key? Then it says why (as the power wheel does). True if so. */
	static boolean cantSwitch(final NanoState state, final NanoForm to) {
		final String why = PowerWheel.switchWhyNot(state.form(), to);
		if (why != null) {
			label(why);
		}
		return why != null;
	}

	/** A boost on the elytra inside (sprint, or the empty hand's right-click): a rocket's push, if there's the energy for it. */
	static void elytraBoost(final LocalPlayer player) {
		if (!nanotechbody.form.EnergyRules.affords(player, nanotechbody.form.EnergyRules.ELYTRA_BOOST)) {
			label(Txt.s("label.boost_no_energy", "Not enough energy to boost"));
			return;
		}
		send(new NanoPayloads.Action(NanoPayloads.Action.ELYTRA_BOOST));
	}

	/** (1.30.0) Was the sprint key held down at the end of the last tick (a click while it's held is its key repeating)? */
	private static boolean sprintWasDown;

	/**
	 * Is the sprint key held down right now, the key itself (with Toggle Sprint on, the game's own idea of it is whether
	 * you're sprinting, not the key)?
	 */
	private static boolean sprintHeld(final Minecraft minecraft) {
		final boolean toggled = minecraft.options.toggleSprint().get();
		final com.mojang.blaze3d.platform.InputConstants.Key key = com.mojang.blaze3d.platform.InputConstants.getKey(minecraft.options.keySprint.saveString());
		final boolean raw = key.getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD && key.getValue() >= 0
			&& com.mojang.blaze3d.platform.InputConstants.isKeyDown(key.getValue());
		return raw || !toggled && minecraft.options.keySprint.isDown();
	}

	/** Cruise on or off, here and (on thrusters, for what it costs) in the world. */
	private static void cruise(final LocalPlayer player, final boolean on) {
		if (on) {
			nanotechbody.form.ThrustRules.CRUISING.add(player.getUUID());
		} else {
			nanotechbody.form.ThrustRules.CRUISING.remove(player.getUUID());
		}
		send(new NanoPayloads.Action(on ? NanoPayloads.Action.CRUISE : NanoPayloads.Action.UNCRUISE));
	}

	/** Lights the thrusters (if the world agrees: the server checks it all again). */
	static void lightThrusters(final LocalPlayer player) {
		send(new NanoPayloads.Action(NanoPayloads.Action.THRUST));
		// the jets catch you as they light (your own game moves you): no dropping back to the ground first
		if (nanotechbody.form.EnergyRules.affords(player, nanotechbody.form.EnergyRules.THRUST_START)) {
			final net.minecraft.world.phys.Vec3 motion = player.getDeltaMovement();
			player.setDeltaMovement(motion.x, Math.max(motion.y, 0.2), motion.z);
		}
	}

	/** Crouch while sprinting rolls you up into a ball; crouch as a ball to stand back up. */
	private static void ballTap(final NanoState state) {
		if (state.form() == NanoForm.BALL) {
			send(new NanoPayloads.Action(NanoPayloads.Action.UNBALL));
		} else if (FormSwitch.ballGesture(state.form()) && state.feature(NanoFeatures.BALL) && tick - lastSprint <= BALL_AFTER_SPRINT
			&& NanoSettings.gesture(nanotechbody.form.Gestures.BALL)) {
			send(new NanoPayloads.Action(NanoPayloads.Action.BALL));
		}
	}

	static void doubleTap(final LocalPlayer player, final NanoState state) {
		if (state.form() != NanoForm.BLOCK && state.form() != NanoForm.MOB
			&& (cold(state, NanoFeatures.MIMIC) || cold(state, NanoFeatures.MOB_COPY) || cold(state, NanoFeatures.BLOCK))) {
			return; // chilled: no copying anything (changing back out of a copy still works)
		}
		if (state.form() == NanoForm.BLOCK || state.form() == NanoForm.MOB) {
			// a block disguise or a mob copy: a mob in sight becomes the new copy, straight away (1.9.0: from a block too);
			// anywhere else, you change back
			final net.minecraft.world.entity.Entity target = copyTarget(player);
			if (target != null && !(target instanceof net.minecraft.world.entity.Avatar) && state.feature(NanoFeatures.MOB_COPY)) {
				send(new NanoPayloads.CopyMob(target.getId()));
			} else {
				send(new NanoPayloads.Action(state.form() == NanoForm.BLOCK ? NanoPayloads.Action.UNDISGUISE : NanoPayloads.Action.UNMOB));
			}
			return;
		}
		if (state.form() != NanoForm.HUMAN && state.form() != NanoForm.SQUEEZE) {
			// another form (the copy key or the wheel, see FormSwitch): straight into a copy of the mob or the block you look at
			if (!FormSwitch.copyKey(state.form())) {
				return;
			}
			final net.minecraft.world.entity.Entity target = copyTarget(player);
			if (target != null) {
				if (!(target instanceof net.minecraft.world.entity.Avatar) && state.feature(NanoFeatures.MOB_COPY)) {
					send(new NanoPayloads.CopyMob(target.getId()));
				}
				return; // (a player's skin goes on your own body: change back first)
			}
		}
		if (state.form() == NanoForm.HUMAN) {
			final net.minecraft.world.entity.Entity target = copyTarget(player);
			if (target instanceof net.minecraft.world.entity.Avatar && state.feature(NanoFeatures.MIMIC)) {
				// a player (or a mannequin) in sight: copy their skin
				send(new NanoPayloads.Mimic(target.getId()));
				return;
			}
			if (target != null && !(target instanceof net.minecraft.world.entity.Avatar) && state.feature(NanoFeatures.MOB_COPY)) {
				// a mob in sight: become a nanite copy of it
				send(new NanoPayloads.CopyMob(target.getId()));
				return;
			}
			if (target == null && state.mimic().isPresent() && state.feature(NanoFeatures.MIMIC)) {
				// already copying someone's skin and looking elsewhere: your own back
				send(new NanoPayloads.Action(NanoPayloads.Action.UNMIMIC));
				return;
			}
		}
		if (!state.feature(NanoFeatures.BLOCK) || !FormSwitch.byKey(state.form(), NanoForm.BLOCK)) {
			return;
		}
		final HitResult hit = player.pick(NanoServer.DISGUISE_RANGE, 1.0F, false);
		if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult blockHit) {
			send(new NanoPayloads.Disguise(blockHit.getBlockPos()));
		}
	}

	/**
	 * What you're looking at that the body could copy, up to as far as a block disguise reaches and not behind a wall:
	 * a player or mannequin (their skin), or a mob small enough to copy. Null if nothing.
	 */
	static net.minecraft.world.entity.@Nullable Entity copyTarget(final LocalPlayer player) {
		final net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
		final net.minecraft.world.phys.Vec3 look = player.getViewVector(1.0F);
		final net.minecraft.world.phys.Vec3 end = eye.add(look.scale(NanoServer.DISGUISE_RANGE));
		final HitResult wall = player.pick(NanoServer.DISGUISE_RANGE, 1.0F, false);
		final double reach = wall.getType() == HitResult.Type.MISS ? NanoServer.DISGUISE_RANGE * NanoServer.DISGUISE_RANGE
			: eye.distanceToSqr(wall.getLocation());
		final net.minecraft.world.phys.EntityHitResult hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
			player, eye, end, player.getBoundingBox().expandTowards(look.scale(NanoServer.DISGUISE_RANGE)).inflate(1.0),
			entity -> entity != player && entity.isAlive() && !entity.isSpectator()
				&& (entity instanceof net.minecraft.world.entity.Avatar || nanotechbody.form.MobCopy.copyable(entity)), reach);
		return hit != null ? hit.getEntity() : null;
	}

	/** Spell something out with your body (already cleaned); the emote key repeats it. */
	public static void say(final String text) {
		lastSaid = text;
		send(new NanoPayloads.Say(text));
	}

	/** Does the world you're playing in have this mod? (If not, powers stay off and only the look changes.) */
	/** The keys for the powers that start with a gesture (unbound until set). */
	private static void gestureKeys(final LocalPlayer player, final NanoState state) {
		while (COPY_KEY.consumeClick()) {
			doubleTap(player, state);
		}
		while (PLATFORM_KEY.consumeClick()) {
			platformKey(state);
		}
		while (LISTEN_KEY.consumeClick()) {
			nanotechbody.client.look.ListenLook.start(net.minecraft.client.Minecraft.getInstance());
		}
		while (MARKER_KEY.consumeClick()) {
			nanotechbody.client.look.MarkerLook.use(net.minecraft.client.Minecraft.getInstance());
		}
		while (BALL_KEY.consumeClick()) {
			if (state.form() == NanoForm.BALL) {
				send(new NanoPayloads.Action(NanoPayloads.Action.UNBALL));
			} else if (!unavailable(state, NanoFeatures.BALL, Txt.s("wheel.ball", "Ball")) && !cantSwitch(state, NanoForm.BALL)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.BALL_KEY));
			}
		}
		while (SWARM_KEY.consumeClick()) {
			if (state.form() == NanoForm.SWARM) {
				send(new NanoPayloads.Action(NanoPayloads.Action.UNSWARM));
			} else if (!unavailable(state, NanoFeatures.SWARM, Txt.s("wheel.swarm", "Scout swarm")) && !cantSwitch(state, NanoForm.SWARM)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.SWARM));
			}
		}
		while (THRUST_KEY.consumeClick()) {
			thrustKey(player, state);
		}
		if (thrustAfterHop >= 0 && tick >= thrustAfterHop) {
			thrustAfterHop = -1;
			if (!player.onGround() && FormSwitch.byKey(state.form(), NanoForm.THRUST)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.THRUST));
			}
		}
		while (GLIDE_KEY.consumeClick()) {
			send(new NanoPayloads.Action(NanoPayloads.Action.GLIDE));
		}
		while (BLAST_KEY.consumeClick()) {
			if (nanotechbody.form.KineticRules.releasesFrom(state.form()) && state.feature(NanoFeatures.KINETIC)
				&& NanoAttachments.charge(player) >= nanotechbody.form.KineticRules.MIN_RELEASE) {
				send(new NanoPayloads.Action(NanoPayloads.Action.KINETIC_KEY));
			} else if (state.feature(NanoFeatures.KINETIC)) {
				label(Txt.s("label.not_charged", "Not charged up yet: take some hits first"));
			}
		}
		while (BRIDGE_KEY.consumeClick()) {
			if (!cold(state, NanoFeatures.BRIDGE)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.BRIDGE));
			}
		}
		while (CLIMB_KEY.consumeClick()) {
			if (!cold(state, NanoFeatures.CLIMB)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.CLIMB));
			}
		}
		while (SWARM_SHOT_KEY.consumeClick()) {
			swarmShot(player, state, false);
		}
	}

	/**
	 * A punch at a mob out of reach, with an empty hand (not crouching: that's the kinetic blast): a swarm shot at it. Only
	 * at a mob (punching the air at nothing does nothing, as always); the punch itself still happens.
	 */
	public static void swarmPunch(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || !worldHasMod() || player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()
			|| !NanoSettings.gesture(nanotechbody.form.Gestures.SWARM_SHOT)
			|| minecraft.hitResult != null && minecraft.hitResult.getType() != net.minecraft.world.phys.HitResult.Type.MISS
			|| nanotechbody.client.seed.SeedClient.carrying(minecraft) != null) {
			return; // (carrying a lifted mass, a click throws that)
		}
		// (jabbing with the spear inside: a mob within its reach is the jab's, not a shot's)
		final net.minecraft.world.item.ItemStack spear = nanotechbody.form.NanoUse.jabSpear(player);
		swarmShot(player, NanoAttachments.get(player), true, spear.isEmpty() ? 0.0 : player.getAttackRangeWith(spear).effectiveMaxRange(player));
	}

	/** Can you throw a swarm shot right now (as far as your own game can tell: the world checks again)? */
	public static boolean swarmShotFree(final LocalPlayer player, final NanoState state) {
		return state.feature(NanoFeatures.SWARM_SHOT) && nanotechbody.form.SwarmShotRules.throwsFrom(state.form()) && !player.isSpectator()
			&& ClientPlayNetworking.canSend(NanoPayloads.SwarmShot.TYPE);
	}

	/**
	 * A swarm shot at what you're looking at: the thing under (or right by) the crosshair, else the spot you're looking at.
	 * From the punch, only at a mob.
	 */
	public static void swarmShot(final LocalPlayer player, final NanoState state, final boolean mobsOnly) {
		swarmShot(player, state, mobsOnly, 0.0);
	}

	/** (Not at a mob within this reach: that's for something else, a jab.) */
	public static void swarmShot(final LocalPlayer player, final NanoState state, final boolean mobsOnly, final double notWithin) {
		if (!swarmShotFree(player, state)) {
			if (!mobsOnly) {
				cold(state, NanoFeatures.SWARM_SHOT);
			}
			return;
		}
		final net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
		final net.minecraft.world.phys.Vec3 look = player.getViewVector(1.0F);
		final BlockHitResult wall = player.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(look.scale(nanotechbody.form.SwarmShotRules.RANGE)),
			net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
		final net.minecraft.world.entity.Entity target = nanotechbody.form.SwarmShotRules.aim(player, eye, look,
			wall.getType() == HitResult.Type.BLOCK ? wall.getLocation() : null, mobsOnly);
		if (target == null && mobsOnly && "far".equals(nanotechbody.client.look.AimMark.describe()) && tick - shotToldAt > 40) {
			// (1.9.0: a mob under the crosshair, but past the shot's reach: say so)
			shotToldAt = tick;
			label(Txt.s("why_not.shot_far", "Too far: %s blocks at most", (int) nanotechbody.form.SwarmShotRules.RANGE));
		}
		if (target == null && mobsOnly || target != null && notWithin > 0.0 && target.getBoundingBox().distanceToSqr(eye) <= notWithin * notWithin) {
			return;
		}
		// (the world checks the rest: energy, how many are out; it says so if it can't)
		send(new NanoPayloads.SwarmShot(target != null ? target.getId() : -1));
	}

	/** The thrusters' key (or the wheel): on (from the ground, a hop first), or off. */
	static void thrustKey(final LocalPlayer player, final NanoState state) {
		if (state.form() == NanoForm.THRUST) {
			send(new NanoPayloads.Action(NanoPayloads.Action.UNTHRUST));
		} else if (FormSwitch.byKey(state.form(), NanoForm.THRUST) && state.feature(NanoFeatures.THRUST)) {
			if (player.onGround() && state.form() != NanoForm.WALL) {
				player.jumpFromGround(); // a hop first: thrusters light in the air
				thrustAfterHop = tick + 2;
			} else {
				// (in the air; or in a shield wall, which you pull back out of first: the world lifts you off)
				send(new NanoPayloads.Action(NanoPayloads.Action.THRUST));
			}
		} else {
			cold(state, NanoFeatures.THRUST);
		}
	}

	/** Tells the world which gestures are switched on (it checks the bridge's and the wall climber's itself). */
	public static void sendGestures() {
		send(new NanoPayloads.GestureBits(NanoSettings.gestures | (NanoSettings.simpleControls ? nanotechbody.form.Gestures.SIMPLE : 0)));
	}

	/** Tells the world the suit's colors (it passes them on to everyone). */
	public static void sendSuitColors() {
		// (a world with an older version of the mod doesn't know suit colors: nothing to tell it)
		if (ClientPlayNetworking.canSend(NanoPayloads.SuitColorPick.TYPE)) {
			ClientPlayNetworking.send(new NanoPayloads.SuitColorPick(nanotechbody.form.SuitColors.pack(NanoSettings.suitPlates, NanoSettings.suitLights)));
		}
	}

	/** Tells the world how you look to everyone (the Look page's picks: see Looks). */
	public static void sendLooks() {
		if (ClientPlayNetworking.canSend(NanoPayloads.LookPick.TYPE)) {
			ClientPlayNetworking.send(new NanoPayloads.LookPick(nanotechbody.form.Looks.clean(NanoSettings.looks)));
		}
		// (1.23.0) and the rest of it
		if (ClientPlayNetworking.canSend(NanoPayloads.LookMorePick.TYPE)) {
			ClientPlayNetworking.send(new NanoPayloads.LookMorePick(nanotechbody.form.LooksMore.clean(NanoSettings.looksMore)));
		}
	}

	public static boolean worldHasMod() {
		return ClientPlayNetworking.canSend(NanoPayloads.Action.TYPE);
	}

	public static void send(final CustomPacketPayload payload) {
		if (worldHasMod()) {
			ClientPlayNetworking.send(payload);
		}
	}
}
