package nanotechbody.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import it.unimi.dsi.fastutil.longs.Long2DoubleMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.regex.Pattern;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.bloom.LatticeBlock;
import nanotechbody.client.look.AimMark;
import nanotechbody.client.look.FirstSteps;
import nanotechbody.client.look.GrabMark;
import nanotechbody.client.look.GrappleLook;
import nanotechbody.client.look.ListenLook;
import nanotechbody.client.look.MarkerLook;
import nanotechbody.client.look.ScanPulse;
import nanotechbody.client.look.SentryView;
import nanotechbody.client.look.ShareStream;
import nanotechbody.client.look.SwingCamera;
import nanotechbody.client.look.VisorZoom;
import nanotechbody.client.mixin.HudAccessor;
import nanotechbody.client.seed.SeedClient;
import nanotechbody.client.water.WaterClient;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.DecoyRules;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.FormRules;
import nanotechbody.form.FormSwitch;
import nanotechbody.form.GapRules;
import nanotechbody.form.GrappleHold;
import nanotechbody.form.GrappleRules;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.KineticRules;
import nanotechbody.form.Looks;
import nanotechbody.form.LooksMore;
import nanotechbody.form.MobCopy;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.NanoUse;
import nanotechbody.form.RiptideRules;
import nanotechbody.form.SizeRules;
import nanotechbody.form.SuitColors;
import nanotechbody.form.SwarmShotRules;
import nanotechbody.form.SwingRules;
import nanotechbody.form.ThrustRules;
import nanotechbody.form.WorldPowers;
import nanotechbody.form.YankRules;
import nanotechbody.lost.StepBack;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import nanotechbody.server.SuitEnchanting;
import nanotechbody.water.WaterRules;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PlayerRideable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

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
	/**
	 * (1.33.3) Pressing jump over and over is one go at the button, not many double jumps: it lights the thrusters once at most,
	 * and its next presses don't cut them. Near the ground, a next short press says you're only hopping along: they go out again,
	 * and nothing more lights for as long as you go on like that. For a few seconds after hopping along, the second press has to
	 * be held a moment to light them.
	 */
	private static final int HOP = 8;
	private static final int HOP_TAP = 4;
	private static final int HOPPER = 100;
	private static final double HOP_NEAR = 3.0;
	private static int hopPress = -100;
	private static int presses;
	private static boolean litNow;
	private static int litAt = -100;
	private static int hoppedAt = -10000;

	private static boolean nearGround(final LocalPlayer player) {
		return !player.level().noCollision(player, player.getBoundingBox().expandTowards(0.0, -HOP_NEAR, 0.0));
	}

	/** Jump let go: if that was a short press in the same go that lit the thrusters, near the ground, they weren't what you meant. */
	private static void hopLetGo(final LocalPlayer player, final NanoState state) {
		if (state.form() == NanoForm.THRUST && litNow && hopPress > litAt && tick - hopPress <= HOP_TAP && nearGround(player)) {
			litNow = false;
			lastJumpTap = -100;
			send(new NanoPayloads.Action(12));
		}
	}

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
	public static final KeyMapping STEP_BACK_KEY = new KeyMapping("key.nanotechbody.step_back", 53, KEYS);
	/** All the keys above, for registering. */
	public static final KeyMapping[] GESTURE_KEYS = {COPY_KEY, BALL_KEY, SWARM_KEY, THRUST_KEY, GLIDE_KEY, BLAST_KEY, BRIDGE_KEY, CLIMB_KEY, SWARM_SHOT_KEY,
		PLATFORM_KEY, LISTEN_KEY, MARKER_KEY};
	/** (1.33.3) A key's name for our texts. With no key set for it: what it's called in the list of keys, and that it has none ("Not Bound" says neither). */
	public static String keyName(final KeyMapping key) {
		return key.isUnbound() ? Txt.s("key.not_set", "“%s” (no key set)", Component.translatable(key.getName()).getString()) : key.getTranslatedKeyMessage().getString();
	}

	/** Every Nanotech Body key (for spotting keys shared with other mods: see KeyClash). */
	public static final KeyMapping[] ALL_KEYS = {WALL_KEY,
		EMOTE_KEY,
		SCAN_KEY,
		SUIT_KEY,
		DECOY_KEY,
		MENU_KEY,
		WHEEL_KEY,
		SIZE_KEY,
		COPY_KEY,
		BALL_KEY,
		SWARM_KEY,
		THRUST_KEY,
		GLIDE_KEY,
		BLAST_KEY,
		BRIDGE_KEY,
		CLIMB_KEY,
		SWARM_SHOT_KEY,
		WATER_KEY,
		PLATFORM_KEY,
		LISTEN_KEY,
		MARKER_KEY,
		ZOOM_KEY,
		STEP_BACK_KEY
	};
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
	public static boolean kineticPunch(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player != null && worldHasMod() && player.isShiftKeyDown() && NanoSettings.gesture(32)) {
			NanoState state = NanoAttachments.get(player);
			if (FarPunch.shoots(minecraft, player, state)) {
				return false; // (1.33.3) nothing close enough to blast, but an enemy farther off in your aim: a swarm shot
			}
			if (!KineticRules.releasesFrom(state.form())
				|| !state.feature(4194304L)
				|| NanoAttachments.charge(player) < 2
				|| minecraft.hitResult instanceof BlockHitResult block
					&& block.getType() == Type.BLOCK
					&& !(player.level().getBlockState(block.getBlockPos()).getBlock() instanceof LatticeBlock)) {
				if (KineticRules.releasesFrom(state.form())
					&& state.feature(4194304L)
					&& NanoAttachments.charge(player) > 0
					&& (minecraft.hitResult == null || minecraft.hitResult.getType() != Type.BLOCK)
					&& tick - shotToldAt > 40) {
					shotToldAt = tick;
					label(Txt.s("why_not.blast_charge", "Not charged enough yet: take a few more hits", new Object[0]));
				}

				return false;
			} else {
				send(new NanoPayloads.Action(17));
				return minecraft.hitResult != null && minecraft.hitResult.getType() == Type.BLOCK;
			}
		} else {
			return false;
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
	private static int shotToldAt = -100;
	private static int grappleToldAt = -100;
	/** Has the use button (right-click) been let go since the grapple arm last fired? Holding it down doesn't keep firing. */
	private static boolean useFresh = true;
	/** (1.32.0) The grapple arm's last shot, and the last click with it (tick numbers): two clicks close together are a double-click. */
	private static int firedAt = -100;
	private static int clickedAt = -100;
	/** (1.32.0) Which press of the button this is (counted up at each), and the one the last click with the arm was: holding it down isn't clicking again. */
	private static int press;
	private static boolean using;
	private static int usingPress = -1;
	private static int usedPress = -1;
	private static final int ASKS = 8;
	private static int askedPress = -1;
	private static int askedAt;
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
	private static NanoInput.@Nullable Grab waiting;
	/**
	 * (1.34.0) Swinging along, the button still down: the strand's let go by itself at the top of the swing, and the next one goes out as
	 * soon as there's a hold for it. And when that was.
	 */
	private static boolean chains;
	/** (1.34.1) What you flew with when the arm went out (the thrusters, the wings): let go in the air, and you fly on with it. */
	private static @Nullable NanoForm flewWith;
	private static int chainAt;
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
	private static int climbLostAt = -100;
	private static NanoInput.@Nullable Grab spot;
	private static int spotAt = -100;
	private static int stood;
	private static Vec3 stoodAt = Vec3.ZERO;
	private static float stoodYaw;
	private static float stoodPitch;

	/** When the nanites last went back in (a tick number; NOT_BACK while they're out), and how long that stays quiet. */
	private static int backAt;
	/** The body you came back with (a new one after you die): what changed because of that isn't news. */
	private static @Nullable LocalPlayer backWith;
	private static final int NOT_BACK = Integer.MIN_VALUE;
	private static final int BACK_QUIET = 20;

	/**
	 * A tick with no nanites in you: it's as if the mod weren't there. None of its keys or gestures do anything, and
	 * nothing pressed meanwhile is saved up for when they're back. What went with the nanites (the suit, a giant's
	 * size, a charge, a shape, a copied skin) goes without a word, so what shows is the world's own message, that
	 * they're back in your inventory. This only keeps up with how things are.
	 */
	private static void withoutNanites(final Minecraft minecraft, final LocalPlayer player, final NanoState state) {
		KeyReasons.tick(player, state, tick); // (1.33.3)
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

	/** (1.33.3) The keys of the keyboard that were down a tick ago, those that are down now, and when each was last pressed. */
	private static final java.util.Set<KeyMapping> DOWN = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
	private static final java.util.Set<KeyMapping> DOWN_NOW = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
	private static final java.util.Map<KeyMapping, Integer> PRESSED = new java.util.IdentityHashMap<>();

	/**
	 * (1.33.3) Was this key pressed just now? Once a press, however long it's held: a key held down repeats, and the game counts
	 * every repeat as another press (the ball's key held for a second flicked the ball on and off again and again).
	 */
	public static boolean pressed(final KeyMapping key) {
		boolean any = false;
		while (key.consumeClick()) {
			any = true;
		}

		if (!any || DOWN.contains(key) && tick - PRESSED.getOrDefault(key, -100) >= 4) {
			return false;
		}

		PRESSED.put(key, tick);
		return true;
	}

	/** Which keys are down on the keyboard itself (also while a screen is up). */
	private static void keysDown(final Minecraft minecraft) {
		DOWN.clear();
		DOWN.addAll(DOWN_NOW);
		DOWN_NOW.clear();
		for (final KeyMapping key : ALL_KEYS) {
			keyDown(minecraft, key);
		}

		for (final KeyMapping key : new KeyMapping[] {minecraft.options.keyShift, minecraft.options.keyUp, minecraft.options.keyLeft, minecraft.options.keyDown, minecraft.options.keyRight,
			minecraft.options.keyInventory, minecraft.options.keyTogglePerspective}) {
			keyDown(minecraft, key);
		}
	}

	private static void keyDown(final Minecraft minecraft, final KeyMapping key) {
		final com.mojang.blaze3d.platform.InputConstants.Key bound = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(key);
		if (bound.getType() == com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD && bound.getValue() > 0 && com.mojang.blaze3d.platform.InputConstants.isKeyDown(bound.getValue())) {
			DOWN_NOW.add(key);
		}
	}

	public static void tick(final Minecraft minecraft) {
		tick++;
		keysDown(minecraft);
		if (minecraft.player != null && minecraft.level != null && worldHasMod()) {
			nanotechbody.form.Carry.feet(minecraft.player); // (1.33.3) down on your feet out of a fast shape, you run it out
		}
		WaterClient.tick(minecraft);
		if (!SentryView.tick(minecraft)) {
			LocalPlayer player = minecraft.player;
			boolean powers = player != null && minecraft.level != null && worldHasMod();

			if (pressed(MENU_KEY)) {
				if (minecraft.gui.screen() == null && player != null) {
					minecraft.gui.setScreen(new NanoScreen(null));
				}
			}

			if (pressed(minecraft.options.keyShift)) {
				if (!powers || !grappleHolding(player)) {
					if (powers) {
						ballTap(NanoAttachments.get(player));
					}

					taps = tick - lastTap <= 7 ? taps + 1 : 1;
					if (taps == 1) {
						tapsFrom = powers ? NanoAttachments.get(player).form() : NanoForm.HUMAN;
					}

					lastTap = tick;
					tapsEnd = tick + 7 + 1;
				}
			}

			if (powers) {
				if (player.isSprinting()) {
					lastSprint = tick;
				}

				NanoState state = NanoAttachments.get(player);
				if (!state.absorbed()) {
					withoutNanites(minecraft, player, state);
				} else {
					if (backAt == Integer.MIN_VALUE || player != backWith) {
						backWith = player;
						backAt = tick;
					}

					if (state.form() != lastForm) {
						NanoForm previous = lastForm;
						lastForm = state.form();
						boolean everyday = lastForm == NanoForm.HUMAN
							|| lastForm == NanoForm.GLIDER
							|| lastForm == NanoForm.CLIMB
							|| lastForm == NanoForm.BALL
							|| lastForm == NanoForm.THRUST;
						boolean quiet = everyday && LABELS_SHOWN.merge(lastForm, 1, Integer::sum) > 2;
						String label = !quiet && (previous != NanoForm.GRAPPLE && previous != NanoForm.CUSHION || lastForm != NanoForm.HUMAN)
							? label(lastForm)
							: null;
						HudAccessor hud = (HudAccessor)minecraft.gui.hud;
						boolean ranOut = EnergyRules.fair(player)
							&& NanoAttachments.energy(player) < 1.0F
							&& (previous == NanoForm.THRUST || previous == NanoForm.SWARM || previous == NanoForm.WALL || previous == NanoForm.MOB)
							&& (lastForm == NanoForm.HUMAN || lastForm == NanoForm.GLIDER);
						boolean jumpedOut = previous == NanoForm.BOAT && lastForm == NanoForm.HUMAN && player.isInWater() && tick - lastJumpTap <= 10;
						if (ranOut) {
							shownLabel = (lastForm == NanoForm.GLIDER
									? Txt.t("energy.out_gliding_short", "Out of energy: gliding", new Object[0])
									: Txt.t("energy.out", "Out of energy", new Object[0]))
								.withColor(16756784);
							minecraft.gui.hud.setOverlayMessage(shownLabel, false);
						} else if (NanoSettings.labels && jumpedOut && boatHints < 3) {
							boatHints++;
							shownLabel = Txt.t("label.out_of_boat", "Out of the boat: tap jump to get back in", new Object[0]).withColor(8382719);
							minecraft.gui.hud.setOverlayMessage(shownLabel, false);
						} else if (NanoSettings.labels && label != null) {
							shownLabel = Component.literal(label).withColor(8382719);
							minecraft.gui.hud.setOverlayMessage(shownLabel, false);
						} else if (shownLabel != null && hud.nanotech$getOverlayMessage() == shownLabel) {
							hud.nanotech$setOverlayMessageTime(Math.min(hud.nanotech$getOverlayMessageTime(), 10));
						}
					}

					if (state.blending() != lastBlending) {
						lastBlending = state.blending();
						if (lastBlending && NanoSettings.labels) {
							shownLabel = Txt.t("label.chameleon", "Chameleon", new Object[0]).withColor(8382719);
							minecraft.gui.hud.setOverlayMessage(shownLabel, false);
						} else if (!lastBlending && shownLabel != null && ((HudAccessor)minecraft.gui.hud).nanotech$getOverlayMessage() == shownLabel) {
							((HudAccessor)minecraft.gui.hud)
								.nanotech$setOverlayMessageTime(Math.min(((HudAccessor)minecraft.gui.hud).nanotech$getOverlayMessageTime(), 10));
						}
					}

					if (!minecraft.options.keyUse.isDown()) {
						if (!useFresh || press == clickedPress) {
							press++;
						}

						useFresh = true;
					}

					boolean jumpDown = minecraft.options.keyJump.isDown();
					flewBefore = lastFlying;
					lastFlying = player.getAbilities().flying;
					glidedBefore = lastGliding;
					lastGliding = player.isFallFlying();
					boolean jumpClicked = false;

					while (minecraft.options.keyJump.consumeClick()) {
						jumpClicked = true;
					}

					if (jumpClicked && !jumpDown && !jumpWasDown) {
						quickTapWings(player);
					}

					if (!jumpWasDown && (jumpDown || jumpClicked)) {
						if (WaterRules.pulling(player)) {
							lastJumpTap = -100;
						} else if (grappleHolding(player)) {
							if (latched && tick - lastJumpTap <= 7) {
								grappleLetGo(player);
								flyOn(player);
								lastJumpTap = -100;
							} else {
								lastJumpTap = tick;
							}
						} else if (rainStart(player)) {
							lastJumpTap = -100;
						} else if (!minecraft.options.keyShift.isDown() || state.form() == NanoForm.THRUST) {
							thrustTap(player, state);
						} else if (state.form() == NanoForm.SWARM) {
							send(new NanoPayloads.Action(7));
						} else if (FormSwitch.swarmGesture(state.form()) && NanoSettings.gesture(4)) {
							if (state.feature(256L)) {
								send(new NanoPayloads.Action(6));
							} else {
								cold(state, 256L);
							}
						}
					}

					if (jumpWasDown && !jumpDown) {
						hopLetGo(player, state);
					}

					jumpWasDown = jumpDown;
					creativeWings(player);
					if (thrustPending >= 0) {
						if (jumpDown && !player.onGround() && FormSwitch.thrustGesture(state.form())) {
							if (tick - thrustPending >= 3) {
								thrustPending = -1;
								lightThrusters(player);
							}
						} else {
							thrustPending = -1;
						}
					}

					gestureKeys(player, state);
					ControlsMove.tell(minecraft);
					cruiseTick(minecraft, player, state);
					platformTaps(minecraft, player, state);

					if (pressed(WHEEL_KEY)) {
						if (minecraft.gui.screen() == null && state.absorbed() && !player.isSpectator()) {
							PowerWheel.open(minecraft, player);
						}
					}

					int charge = NanoAttachments.charge(player);
					if (charge != lastCharge) {
						if (tick - backAt > 20) {
							if (charge > lastCharge && state.feature(4194304L)) {
								label(
									charge >= 20
										? Txt.s("label.fully_charged", "Fully charged: crouch and punch", new Object[0])
										: Txt.s("label.charge", "Charge %s%%", new Object[]{Math.round(100.0F * KineticRules.power(charge))})
								);
							} else if (charge == 0 && lastCharge >= 2 && player.isAlive()) {
								label(Txt.s("label.blast", "Kinetic blast", new Object[0]));
							}
						}

						lastCharge = charge;
					}

					if (state.form() == NanoForm.BALL && state.feature(4194304L) && charge >= 2 && tick - lastBowl > 10) {
						Vec3 motion = player.getDeltaMovement();
						if (motion.horizontalDistance() > 0.25) {
							AABB ahead = player.getBoundingBox().expandTowards(motion.x * 2.0, 0.0, motion.z * 2.0);
							if (!player.level()
								.getEntitiesOfClass(Entity.class, ahead, e -> e != player && e.isAlive() && !e.isSpectator() && KineticRules.bowlsAt(e))
								.isEmpty()) {
								lastBowl = tick;
								send(new NanoPayloads.Action(28));
							}
						}
					}

					boolean wallDown = WALL_KEY.isDown();
					if (wallDown && !wallWasDown && state.form() != NanoForm.WALL) {
						KeyReasons.ask(player, state, tick, "wall", 512L, Txt.s("wheel.wall", "Shield wall"));
					}

					if (wallDown && !wallWasDown && FormSwitch.byKey(state.form(), NanoForm.WALL) && state.feature(512L)) {
						send(new NanoPayloads.Action(8));
					} else if (wallDown && !wallWasDown && FormSwitch.byKey(state.form(), NanoForm.WALL)) {
						cold(state, 512L);
					} else if (!wallDown && wallWasDown) {
						send(new NanoPayloads.Action(9));
					}

					wallWasDown = wallDown;
					if (!Inside.of(minecraft.player).isEmpty()) {
						Inside inside = Inside.of(minecraft.player);
						int hinted = NanoSettings.takeInHinted;

						for (InsideKind kind : InsideKind.values()) {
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

					if (pressed(SUIT_KEY)) {
						boolean crouchKey = minecraft.options.keyShift.isDown() || NanoSettings.simpleControls && state.absorbed();
						if (state.absorbed()
							&& (SuitEnchanting.isBook(minecraft.player.getMainHandItem()) || SuitEnchanting.isBook(minecraft.player.getOffhandItem()))) {
							send(new NanoPayloads.Action(30));
						} else if (!crouchKey || minecraft.player.getMainHandItem().isEmpty() && minecraft.player.getOffhandItem().isEmpty()) {
							if (crouchKey && state.absorbed() && ShareStream.aimed(minecraft.player) != null) {
								send(new NanoPayloads.Action(63));
								if ((NanoSettings.takeInHinted & 268435456) == 0) {
									NanoSettings.takeInHinted |= 268435456;
									NanoSettings.save();
								}
							} else if (crouchKey && state.absorbed()) {
								PowerWheel.openInside(minecraft, minecraft.player);
							} else if (crouchKey) {
								label(Txt.s("inside.absorb_first", "Absorb nanites first: it's your nanites that take things in", new Object[0]));
							} else if (state.suited() || state.feature(16384L)) {
								send(new NanoPayloads.Action(10));
							} else {
								KeyReasons.ask(player, state, tick, "suit", 16384L, Txt.s("wheel.suit_up", "Suit up"));
							}
						} else {
							send(new NanoPayloads.Action(31));
						}
					}

					if (!state.mimic().equals(lastMimic)) {
						lastMimic = state.mimic();
						if (NanoSettings.labels) {
							String text = lastMimic.<String>map(
									profile -> profile.name()
										.map(name -> Txt.s("label.copied_skin_of", "Copied %s's skin", new Object[]{name}))
										.orElse(Txt.s("label.copied_a_skin", "Copied a skin", new Object[0]))
								)
								.orElse(Txt.s("label.own_skin_again", "Your own skin again", new Object[0]));
							shownLabel = Component.literal(text).withColor(8382719);
							minecraft.gui.hud.setOverlayMessage(shownLabel, false);
						}
					}

					if (state.suited() != lastSuited) {
						lastSuited = state.suited();
						if (NanoSettings.labels) {
							shownLabel = (lastSuited ? Txt.t("label.suited_up", "Suited up", new Object[0]) : Txt.t("label.suit_off", "Suit off", new Object[0]))
								.withColor(8382719);
							minecraft.gui.hud.setOverlayMessage(shownLabel, false);
						}
					}

					grappleTick(minecraft, player, state);
					boolean decoyOut = DecoyRules.out(player);

					if (pressed(DECOY_KEY)) {
						KeyReasons.ask(player, state, tick, "decoy", 8388608L, Txt.s("wheel.decoy", "Decoy"));
						if (!decoyOut && (!state.feature(8388608L) || !DecoyRules.sendsFrom(state.form()))) {
							cold(state, 8388608L);
						} else {
							send(new NanoPayloads.Action(18));
						}
					}

					if (pressed(STEP_BACK_KEY)) {
						if (!StepBack.has(player)) {
							KeyReasons.because(player, state, tick, Txt.s("step_back.needs", "Stepping back takes a %s in your nanites", new net.minecraft.world.item.ItemStack(nanotechbody.lost.Lost.STRAY_MEMORY).getHoverName().getString()));
						} else {
							KeyReasons.ask(player, state, tick, "stepback", 8796093022208L, Txt.s("wheel.step_back", "Step back"));
						}

						if (StepBack.has(player) && state.feature(8796093022208L)) {
							send(new NanoPayloads.Action(70));
						} else if (StepBack.has(player)) {
							cold(state, 8796093022208L);
						}
					}

					if (decoyOut != lastDecoy) {
						lastDecoy = decoyOut;
						label(
							decoyOut
								? Txt.s("label.decoy_out", "Decoy out: you're see-through", new Object[0])
								: Txt.s("label.decoy_back", "Decoy back", new Object[0])
						);
					}

					int size = SizeRules.size(player);

					if (pressed(SIZE_KEY)) {
						KeyReasons.ask(player, state, tick, minecraft.options.keyShift.isDown() ? "tiny" : "giant", 16777216L, Txt.s("wheel.giant", "Giant"));
						if (size == 0 && (!state.feature(16777216L) || !SizeRules.keepsSize(state.form()))) {
							cold(state, 16777216L);
						} else {
							send(new NanoPayloads.Action(19));
						}
					}

					if (size != lastSize) {
						boolean ranOut = lastSize == 1 && size == 0 && EnergyRules.fair(player) && NanoAttachments.energy(player) < 1.0F;
						lastSize = size;
						if (ranOut) {
							shownLabel = Txt.t("energy.out_own_size", "Out of energy: back to your own size", new Object[0]).withColor(16756784);
							minecraft.gui.hud.setOverlayMessage(shownLabel, false);
						} else {
							label(SizeRules.label(size));
						}
					}

					if (pressed(SCAN_KEY)) {
						if (state.feature(8192L) && ScanPulse.ready()) {
							ScanPulse.start(minecraft);
							FirstSteps.done(1);
						} else {
							KeyReasons.ask(player, state, tick, "scan", 8192L, Txt.s("wheel.scan", "Scan pulse"));
						}
					}

					if (pressed(EMOTE_KEY)) {
						sayAgain(state);
					}

					if (tapsEnd >= 0 && tick >= tapsEnd) {
						tapsEnd = -1;
						int count = taps;
						taps = 0;
						if (count != 2
							|| !FormSwitch.copyGesture(tapsFrom)
							|| !NanoSettings.gesture(1) && state.form() != NanoForm.BLOCK && state.form() != NanoForm.MOB && !state.mimic().isPresent()) {
							if (count == 1 && state.form() == NanoForm.BLOCK && !state.snapped() && !minecraft.options.keyShift.isDown()) {
								send(new NanoPayloads.Action(0));
							}
						} else {
							doubleTap(player, state);
						}
					}

					if (state.form() == NanoForm.HUMAN
						&& state.feature(32L)
						&& player.isShiftKeyDown()
						&& player.input.keyPresses.forward()
						&& player.horizontalCollision
						&& tick - lastSqueezeAsk > 10) {
						lastSqueezeAsk = tick;
						GapRules.asked(player);
						send(new NanoPayloads.Action(2));
					}
				}
			}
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
	private static final Pattern HANDY = Pattern.compile("villager|wandering_trader|boat$|raft$|minecart$|armor_stand$|item_frame$|leash_knot$");
	private static final Pattern USABLE = Pattern.compile(
		"trapdoor|button|lever|fence_gate|_table|loom|stonecutter|grindstone|anvil|note_block|cake|candle|composter|respawn_anchor|flower_pot|potted_|repeater|sweet_berry_bush|cave_vines|dragon_egg|redstone_ore|chest|barrel|shulker_box|furnace|smoker|hopper|dropper|dispenser|crafter|door|beacon|brewing_stand|bed$|bell$|jukebox|lectern|_sign$|comparator|daylight_detector|bookshelf|_shelf$|decorated_pot|vault|command_block|structure_block|copper_golem_statue"
	);
	private static final Pattern NOT_BARE = Pattern.compile("^(bookshelf|tnt|campfire|soul_campfire|bee_nest|beehive|lodestone|.*cauldron)$");
	private static final Pattern OURS = Pattern.compile(
		"^(nanite_beacon|nanite_rod|sentry_eye|glimmer_jar.*|cube_cache|nanite_cocoon|hive_vault|nanite_digger|glow_nanites)$"
	);
	private static final double A_STEP = 1.5;
	private static final double BESIDE = 0.08;
	private static final double OUT_OF_REACH = 16.0;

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
			if (useFresh && secondClick(minecraft.player) && minecraft.player.getMainHandItem().isEmpty() && pullable(minecraft.player) != null) {
				return;
			}
			grappleLetGo(minecraft.player);
			flyOn(minecraft.player);
			useFresh = false; // (this press let go: it doesn't fire the arm again)
		}
	}

	/**
	 * The grapple arm, on a right-click that does nothing else. (1.32.0) One click moves you: the arm goes for what's right
	 * under your crosshair, a block or a mob, and holds on for as long as the button's held (see GrappleRules). A double-click
	 * moves a mob: the one you aim at, or a hostile one near your aim, is pulled to you (see YankRules).
	 */
	public static void grappleClick(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player != null && minecraft.level != null && useFresh && worldHasMod() && player.getMainHandItem().isEmpty()) {
			if (minecraft.hitResult == null || minecraft.hitResult.getType() == Type.MISS) {
				if (press != usedPress) {
					int meant = meantFor(minecraft, player);
					if (meant != 1) {
						if (meant == 2) {
							if (askedPress != press) {
								askedPress = press;
								askedAt = tick;
							}

							if (tick - askedAt < 8) {
								return;
							}
						}

						NanoState state = NanoAttachments.get(player);
						NanoForm form = state.form();
						if (state.feature(131072L)
							&& !player.isSpectator()
							&& !player.isPassenger()
							&& !player.getAbilities().flying
							&& (form == NanoForm.GRAPPLE || FormSwitch.byKey(form, NanoForm.GRAPPLE))) {
							boolean fresh = press != clickedPress;
							boolean second = fresh && secondClick(player);
							if (fresh) {
								clickedAt = tick;
								clickedPress = press;
							}

							waiting = null;
							BlockHitResult far = grappleAim(player);
							Vec3 blocked = far != null ? far.getLocation() : null;
							boolean mobs = ClientPlayNetworking.canSend(NanoPayloads.Yank.TYPE) && (YankRules.from(form) || form == NanoForm.GRAPPLE);
							if (second && mobs) {
								Entity mob = mobAim(player, blocked, true, true);
								if (mob != null || yankFired) {
									if (mob != null && (!yankFired || mob.getId() != yankMob)) {
										final boolean hung = activeHold(player) != null || holdFired;
										fireAt(player, mob);
										if (hung) {
											flyOn(player); // (1.34.1: the first click had put you on its strand: back to what you flew with)
										}
									}

									useFresh = false;
									clickedAt = -100;
									yankPull = true;
									yankLet = false;
									send(new NanoPayloads.Action(65));
									return;
								}
							}

							NanoInput.Grab grab = choose(player, mobs, true);
							if (grab != null && grab.mob() != null) {
								useFresh = false;
								GrappleRules.pullsNext = grab.pulls();
								GrappleRules.ridesNext = false;
								fireAt(player, grab.mob());
							} else if (grab != null) {
								useFresh = false;
								firedAt = tick;
								if (mobs && form != NanoForm.HUMAN && form != NanoForm.GRAPPLE && mobAim(player, blocked, true, true) != null) {
									waiting = grab;
								} else {
									fireAt(grab);
								}
							} else {
								if (fresh && NanoUse.choice(player) == 0) {
									GrappleLook.reachOut(player); // (1.34.0: nothing to hold on to: the arm goes out a little, and back in, and that's all)
								}
								if (NanoUse.choice(player) == 0 && tick - grappleToldAt > 40 && (player.onGround() || tick - clickedAt > 15)) {
									grappleToldAt = tick;
									label(SwingRules.lava(player, player.getEyePosition(), player.getEyePosition().add(player.getViewVector(1.0F).scale(GrappleRules.range())))
										? Txt.s("why_not.grapple_lava", "Your arm can't reach through lava") : Txt.s("why_not.grapple_nothing", "Nothing there for your arm to hold on to"));
								}
							}
						}
					}
				}
			}
		}
	}

	public static void useBegins() {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.gameMode != null && !minecraft.gameMode.isDestroying()) {
			if (using) {
				usedPress = usingPress;
			}

			using = true;
			usingPress = press;
		}
	}

	private static int toldPress = -1;

	public static void useDidNothing() {
		using = false;
		if (toldPress != press) {
			toldPress = press; // (once a press, however long it's held)
			KeyReasons.item(tick);
		}
	}

	private static int meantFor(final Minecraft minecraft, final LocalPlayer player) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getViewVector(1.0F);
		double reach = player.blockInteractionRange() + 1.5;
		BlockHitResult seen = sees(player, eye, look, 16.0);
		double open = seen.getType() == Type.MISS ? 16.0 : seen.getLocation().distanceTo(eye);
		boolean opens = seen.getType() != Type.MISS && usable(minecraft, seen.getBlockPos());
		if (opens && open <= reach) {
			return 1;
		}

		Vec3 right = Math.abs(look.y) > 0.98 ? new Vec3(1.0, 0.0, 0.0) : look.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
		Vec3 up = right.cross(look);

		for (int k = 0; k < 8; k++) {
			BlockHitResult by = sees(
				player, eye, look.add(right.scale(Math.cos(k * Math.PI / 4.0) * 0.08)).add(up.scale(Math.sin(k * Math.PI / 4.0) * 0.08)), reach
			);
			if (by.getType() != Type.MISS && usable(minecraft, by.getBlockPos())) {
				return 1;
			}
		}

		double far = Math.min(open, player.entityInteractionRange() + 1.5);

		for (Entity one : player.level().getEntities(player, player.getBoundingBox().expandTowards(look.scale(far)).inflate(1.0), NanoInput::handy)) {
			AABB box = one.getBoundingBox().inflate(one.getPickRadius() + 0.08 * eye.distanceTo(one.position()));
			if (box.contains(eye) || box.clip(eye, eye.add(look.scale(far))).isPresent()) {
				return 1;
			}
		}

		return opens ? 2 : 0;
	}

	private static boolean usable(final Minecraft minecraft, final BlockPos pos) {
		Identifier id = BuiltInRegistries.BLOCK.getKey(minecraft.level.getBlockState(pos).getBlock());

		return switch (id.getNamespace()) {
			case "minecraft" -> USABLE.matcher(id.getPath()).find() && !NOT_BARE.matcher(id.getPath()).find();
			case "nanotechbody" -> OURS.matcher(id.getPath()).find();
			default -> SeedClient.opens(minecraft, pos);
		};
	}

	private static BlockHitResult sees(final LocalPlayer player, final Vec3 eye, final Vec3 look, final double far) {
		return player.level().clip(new ClipContext(eye, eye.add(look.scale(far)), Block.OUTLINE, Fluid.NONE, player));
	}

	private static boolean handy(final Entity one) {
		return one instanceof PlayerRideable
			|| one instanceof TamableAnimal tame && tame.isTame()
			|| HANDY.matcher(BuiltInRegistries.ENTITY_TYPE.getKey(one.getType()).getPath()).find();
	}

	private static void fireAt(final NanoInput.Grab grab) {
		rememberFlight();
		fired(false);
		GrappleRules.pullsNext = grab.pulls();
		GrappleRules.ridesNext = grab.rides();
		send(new NanoPayloads.Grapple(grab.block().getLocation()));
		if (grab.pulls()) {
			send(new NanoPayloads.Action(68));
		}
	}

	private static @Nullable Entity pullable(final LocalPlayer player) {
		BlockHitResult far = grappleAim(player);
		return ClientPlayNetworking.canSend(NanoPayloads.Yank.TYPE) ? mobAim(player, far != null ? far.getLocation() : null, true, true) : null;
	}

	/** (1.32.0) The mob the arm would go for where you look: to pull it to you, or to hold you; locking on to hostile ones near your aim, or not. */
	private static net.minecraft.world.entity.@Nullable Entity mobAim(final LocalPlayer player, final net.minecraft.world.phys.@Nullable Vec3 blocked,
		final boolean pull, final boolean lock) {
		return nanotechbody.form.YankRules.aim(player, player.getEyePosition(), player.getViewVector(1.0F), blocked, pull, lock);
	}

	static NanoInput.@Nullable Grab grappleGrab(final LocalPlayer player) {
		return choose(player, ClientPlayNetworking.canSend(NanoPayloads.Yank.TYPE) && YankRules.from(NanoAttachments.get(player).form()), true);
	}

	/** (1.32.0) The power wheel fires the arm at a mob or a block: no button's held down, so it holds on by itself until you right-click. */
	public static void grappleFromWheel(@Nullable final Entity mob, @Nullable final BlockHitResult block) {
		grappleFromWheel(mob == null && block == null ? null : new NanoInput.Grab(block, mob, false, false));
	}

	public static void grappleFromWheel(final NanoInput.@Nullable Grab grab) {
		if (grab != null) {
			waiting = null;
			if (grab.mob() != null) {
				GrappleRules.pullsNext = grab.pulls();
				GrappleRules.ridesNext = false;
				fireAt(Minecraft.getInstance().player, grab.mob());
			} else {
				fireAt(grab);
			}

			latched = true;
			latchTold = false;
		}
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
		rememberFlight();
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
		firedAtMob = atMob;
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
	 * (1.34.0) What the arm would go for now: the mob you're looking at; exactly the block you're looking at, if you plainly mean that one
	 * (looking steeply up at it, jump held in the air, in the water, or flying on the thrusters); else a hold for a swing the way you look, wherever there's a good
	 * one (see SwingRules.find); or, with a wall right in front of you, up that; or what you're looking at, if it's somewhere the arm can
	 * take you (see SwingRules.worthGoing). Null: nothing, and then it leaves you where you are.
	 */
	private static NanoInput.@Nullable Grab choose(final LocalPlayer player, final boolean mobs, final boolean sure) {
		final BlockHitResult far = grappleAim(player);
		final Vec3 eye = player.getEyePosition();
		final Entity mob = mobs ? mobAim(player, far != null ? far.getLocation() : null, false, far == null) : null;
		if (mob != null) {
			final Vec3 at = mob.getBoundingBox().getCenter();
			return new NanoInput.Grab(null, mob, at.y - eye.y < at.distanceTo(eye) * 0.34, false);
		}
		if (far != null && (NanoAttachments.get(player).form() == NanoForm.THRUST || player.getXRot() < -50.0F || Minecraft.getInstance().options.keyJump.isDown() && !player.onGround() || player.isInWater())) {
			return new NanoInput.Grab(far, null, true, false);
		}
		if (!player.isInWater()) {
			final long start = System.nanoTime();
			final boolean room = SwingRules.room(player);
			swingSpot = room ? SwingRules.find(player, swingSpot, sure) : null;
			final BlockHitResult up = room || swingSpot != null ? null : upAhead(player, far);
			spotNanos += System.nanoTime() - start;
			spotPicks++;
			if (swingSpot != null) {
				return new NanoInput.Grab(swingSpot.hit(), null, false, true);
			}
			if (up != null) {
				return new NanoInput.Grab(up, null, true, false);
			}
		}
		return far != null && (NanoAttachments.get(player).form() == NanoForm.GLIDER || SwingRules.worthGoing(player, far)) ? new NanoInput.Grab(far, null, true, false) : null;
	}

	/** (1.34.0) There's a wall right in front of you: as far up it as the arm takes you at once, or its top edge if that's nearer. */
	private static @Nullable BlockHitResult upAhead(final LocalPlayer player, final @Nullable BlockHitResult far) {
		final Vec3 eye = player.getEyePosition();
		BlockHitResult best = null;
		for (float up = Math.max(0.0F, -player.getXRot()); up <= 75.0F; up += 2.5F) {
			final Vec3 to = eye.add(Vec3.directionFromRotation(-up, player.getYRot()).scale(24.0));
			final BlockHitResult hit = player.level().clip(new ClipContext(eye, to, Block.COLLIDER, Fluid.NONE, CollisionContext.empty()));
			if (hit.getType() != Type.BLOCK || hit.getLocation().y > eye.y + UP_WALL) {
				break;
			}
			best = hit;
		}
		return best == null || best.getLocation().y < eye.y + 0.9 || SwingRules.lava(player, eye, best.getLocation()) ? null : best;
	}

	/** How far up a wall in front of you the arm takes you at once (blocks over your eyes). */
	private static final double UP_WALL = 14.0;
	/** (1.34.0) The hold for a swing it found last time, so the next one's about there, too. */
	private static SwingRules.@Nullable Spot swingSpot;

	/** For the tests: how long picking spots has taken in all, and how many times. */
	public static long spotNanos;
	public static int spotPicks;
	/** The mark's looked for again this often (ticks) as you move or look about, and when you're standing still; and it goes once you've stood still this long. */
	private static final int SPOT_EVERY = 2;
	private static final int SPOT_STILL = 20;
	private static final int SPOT_IDLE = 70;
	private static final BooleanSupplier VISOR_ZOOM = VisorZoom::held;

	/** Where the grapple arm would grab, aiming where you look (within its reach), or null if there's nothing there. */
	static @Nullable BlockHitResult grappleAim(final LocalPlayer player) {
		final net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
		final net.minecraft.world.phys.Vec3 end = eye.add(player.getViewVector(1.0F).scale(GrappleRules.range()));
		// (the blocks' own shapes, not the ones you get while you can slip through them: you still grab leaves and bars)
		final BlockHitResult far = player.level().clip(new net.minecraft.world.level.ClipContext(eye, end,
			net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE,
			net.minecraft.world.phys.shapes.CollisionContext.empty()));
		// (1.33.3) never through lava: the strand would pull you in after it (in it already, anything to get out)
		return far.getType() == HitResult.Type.BLOCK && !SwingRules.lava(player, eye, far.getLocation()) ? far : null;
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
		if (state.form() == NanoForm.CLIMB && (ClimbRules.lost(player) || ClimbRules.leapt(player)) && tick - climbLostAt > 5) {
			climbLostAt = tick;
			send(new NanoPayloads.Action(27));
		}

		SwingCamera.tick(player);
		boolean useDown = minecraft.options.keyUse.isDown();
		boolean screen = minecraft.gui.screen() != null;
		if (activeHold(player) == null && !yankFired && !holdFired) {
			latched = false;
		} else if (screen && useWas && !useDown) {
			latched = true;
			latchTold = false;
		}

		useWas = useDown;
		if (latched && !latchTold && !screen) {
			latchTold = true;
			if (latchNotes < 3) {
				latchNotes++;
				label(Txt.s("label.grapple_latched2", "Holding on by itself: right-click or jump twice to let go", new Object[0]));
			}
		}

		if (chains && (!useDown || screen || press != clickedPress || NanoUse.choice(player) != 0)) {
			chains = false;
			flyOn(player);
		}
		SwingRules.between = chains;
		if (chains) {
			if (waiting == null && !yankFired && !holdFired && activeHold(player) == null && tick - chainAt >= 2
				&& (player.onGround() ? tick - chainAt >= 6 : player.getDeltaMovement().y < SwingRules.NEXT)) {
				nextStrand(player, state);
			}
		} else if (useDown
			&& useFresh
			&& !screen
			&& press == clickedPress
			&& tick > clickedAt
			&& (tick & 1) == 0
			&& waiting == null
			&& !yankFired
			&& !holdFired
			&& activeHold(player) == null
			&& !player.onGround()
			&& !player.isUsingItem()
			&& NanoUse.choice(player) == 0) {
			grappleClick(minecraft);
		} else if (useDown
			&& useFresh
			&& !screen
			&& press == clickedPress
			&& tick >= clickedAt + 6
			&& waiting == null
			&& !yankFired
			&& !holdFired
			&& activeHold(player) == null
			&& player.onGround()
			&& minecraft.options.keyUp.isDown()
			&& player.getMainHandItem().isEmpty()
			&& !player.isUsingItem()
			&& NanoUse.choice(player) == 0
			&& (minecraft.hitResult == null || minecraft.hitResult.getType() == Type.MISS)) {
			nextStrand(player, state); // (1.34.0: nothing there when it was pressed, and you're running on with the button down: as soon as there's a hold, off you go)
		}

		boolean held = useDown || latched;
		int since = tick - firedAt;
		SwingRules.gripped = latched || useDown && since > TAP;
		if (waiting != null) {
			if (held && since >= 4) {
				final NanoInput.Grab grab = waiting;
				waiting = null;
				fireAt(grab);
			} else if (!held && since > 8) {
				waiting = null;
				tapNote(false);
			}
		}

		if (yankFired) {
			boolean out = GrappleLook.yankOf(player.getId()) >= 0;
			yankSeen |= out;
			if (yankSeen ? out : since <= 40) {
				if (yankPull) {
					if (!held && !yankLet) {
						grappleLetGo(player);
					}
				} else if (held && since >= 4) {
					yankFired = false;
					holdFired = true;
					send(new NanoPayloads.Action(67));
				} else if (!held && since > 8 && !yankLet) {
					yankFired = false;
					holdFired = true;
					latched = true;
					latchTold = false;
					send(new NanoPayloads.Action(67));
				}
			} else {
				yankFired = false;
			}
		}

		GrappleHold hold = activeHold(player);
		mark(player, state, hold);
		if (hold == null) {
			GrappleRules.reelIn = false;
			GrappleRules.letOut = false;
			if (holdFired && !held) {
				latched = true;
				latchTold = false;
			} else if (holdFired && since > 40) {
				holdFired = false;
			}
		} else {
			holdFired = false;
			if (!held) {
				if (since > 5) {
					grappleLetGo(player);
					flyOn(player);
					return;
				}

				latched = true;
				latchTold = false;
			}

			boolean energy = !EnergyRules.fair(player) || NanoAttachments.energy(player) >= 1.0F;
			GrappleRules.strong = energy;
			GrappleRules.reelIn = minecraft.options.keyJump.isDown() && energy;
			GrappleRules.letOut = minecraft.options.keyShift.isDown() && !GrappleRules.reelIn;
			final boolean goesOn = useDown && !latched && minecraft.options.keyUp.isDown();
			if (GrappleRules.riding(hold) ? SwingRules.done : goesOn && GrappleRules.pulling(hold) && GrappleRules.onTop(player, hold)) {
				// (1.34.0) the top of the swing (or the edge it took you up over): it lets go by itself, and on you go
				SwingRules.done = false;
				grappleLetGo(player);
				if (goesOn) {
					chains = true;
					chainAt = tick;
					clickedPress = press;
				}
				return;
			}
			if (GrappleRules.riding(hold) && SwingRules.atWall && climbAsked != hold.start() && minecraft.options.keyUp.isDown()
				&& state.feature(NanoFeatures.CLIMB) && ClimbRules.canHold(player) && ClimbRules.wall(player) != null) {
				climbAsked = hold.start(); // (into a wall you're looking at: the wall climber takes hold of it)
				send(new NanoPayloads.Action(15));
			}
			if (GrappleRules.reelIn
				&& climbAsked != hold.start()
				&& GrappleRules.elapsed(player, hold) >= GrappleRules.shoot(player)
				&& !hold.onMob()
				&& (GrappleRules.wall(player.level(), hold) && ClimbRules.wall(player) != null
					|| hold.face() == Direction.DOWN && !Double.isNaN(ClimbRules.roof(player)))
				&& GrappleRules.arrived(player, hold)
				&& state.feature(64L)
				&& ClimbRules.canHold(player)) {
				climbAsked = hold.start();
				send(new NanoPayloads.Action(15));
			}
		}
	}

	/** The arm last went for a mob (the world may still be answering). */
	private static boolean firedAtMob;
	/** So many ticks after the first click the second one still counts as the second; on a mob's strand a little longer. */
	private static final int TWICE = 8;
	private static final int TWICE_ON_MOB = 13;

	/** (1.34.1) Is a click now the second of two? At a mob it may come late: by then the first one has put you on its strand already. */
	private static boolean secondClick(final LocalPlayer player) {
		final GrappleHold hold = activeHold(player);
		final boolean onMob = hold != null ? hold.onMob() : firedAtMob;
		return tick - clickedAt <= (onMob ? TWICE_ON_MOB : TWICE);
	}

	/** (1.34.1) The arm goes out: what are you flying with? (The next strand of a swing is still the same flight.) */
	private static void rememberFlight() {
		final LocalPlayer player = Minecraft.getInstance().player;
		final NanoForm form = player == null ? NanoForm.HUMAN : NanoAttachments.get(player).form();
		if (!chains && form != NanoForm.GRAPPLE) {
			flewWith = form == NanoForm.THRUST || form == NanoForm.GLIDER ? form : null;
		}
	}

	/** (1.34.1) You've let go: in the air, you fly on with what you flew with (not with crouch held, or in the water). */
	private static void flyOn(final LocalPlayer player) {
		final NanoForm with = flewWith;
		flewWith = null;
		if (with != null && !player.onGround() && !player.isInWater() && !Minecraft.getInstance().options.keyShift.isDown()) {
			send(new NanoPayloads.Action(with == NanoForm.THRUST ? NanoPayloads.Action.THRUST : NanoPayloads.Action.GLIDE));
		}
	}

	/** (1.34.0) Swinging along: the next strand goes out, if there's a hold for it (or up the wall in front of you). */
	private static void nextStrand(final LocalPlayer player, final NanoState state) {
		if (!state.feature(NanoFeatures.GRAPPLE) || player.isSpectator() || player.isPassenger() || player.getAbilities().flying || player.isInWater()
			|| state.form() != NanoForm.GRAPPLE && !FormSwitch.byKey(state.form(), NanoForm.GRAPPLE) || !EnergyRules.affords(player, EnergyRules.GRAPPLE)) {
			return;
		}
		final NanoInput.Grab grab = choose(player, false, true);
		if (grab != null && (grab.rides() || grab.pulls() && grab.at().y > player.getY() + 2.5 && grab.at().distanceTo(player.position()) < 24.0)) {
			useFresh = false;
			clickedAt = tick - 20; // (not the first of two clicks)
			fireAt(grab);
			chains = false;
		}
	}

	private static void mark(final LocalPlayer player, final NanoState state, @Nullable final GrappleHold hold) {
		boolean stays = player.onGround()
			&& player.position().distanceToSqr(stoodAt) < 0.06
			&& Math.abs(Mth.wrapDegrees(player.getYRot() - stoodYaw)) + Math.abs(player.getXRot() - stoodPitch) < 4.0F;
		stood = stays ? stood + 1 : 0;
		if (!stays) {
			stoodAt = player.position();
			stoodYaw = player.getYRot();
			stoodPitch = player.getXRot();
		}

		Minecraft minecraft = Minecraft.getInstance();
		if (hold == null
			&& !yankFired
			&& !holdFired
			&& stood <= SPOT_IDLE
			&& !chains
			&& !player.isInWater()
			&& player.getMainHandItem().isEmpty()
			&& !player.isUsingItem()
			&& NanoSettings.aimMark
			&& state.absorbed()
			&& state.feature(131072L)
			&& !player.isSpectator()
			&& !player.isPassenger()
			&& !player.getAbilities().flying
			&& !handsBusy(minecraft)
			&& (state.form() == NanoForm.HUMAN || state.form() == NanoForm.THRUST)
			&& FormSwitch.byKey(state.form(), NanoForm.GRAPPLE)
			&& NanoUse.choice(player) == 0
			&& !VISOR_ZOOM.getAsBoolean()
			&& (minecraft.hitResult == null || minecraft.hitResult.getType() == Type.MISS)
			&& EnergyRules.affords(player, 1.0F)) {
			if (tick - spotAt >= (stood > 4 ? SPOT_STILL : SPOT_EVERY)) {
				spotAt = tick;
				spot = meantFor(minecraft, player) != 0
					? null
					: choose(player, ClientPlayNetworking.canSend(NanoPayloads.Yank.TYPE) && YankRules.from(state.form()), false);
			}

		} else {
			spot = null;
		}
		GrabMark.show(spot == null ? null : spot.at(), spot == null || spot.block() == null ? null : spot.block().getDirection(), spot == null ? null : spot.mob(), spot != null && spot.pulls());
	}

	public static @Nullable String markNow() {
		return spot == null
			? null
			: (spot.mob() != null ? "mob " + spot.mob().getId() : spot.block().getBlockPos().toShortString()) + (spot.pulls() ? " pulls" : spot.rides() ? " rides" : " swings");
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
			if (pressed(keys[k])) {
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
	 * A tap of jump that was over before the game looked at the key again (it looks 20 times a second): the game never saw it,
	 * so the wings stayed shut. They open for it now, wherever a longer press would have opened them.
	 */
	private static void quickTapWings(final LocalPlayer player) {
		if (player.onGround() || player.getAbilities().flying || player.isFallFlying() || player.isSpectator() || FormRules.hasRealGlider(player)
			|| grappleHolding(player) || WaterRules.pulling(player)) {
			return;
		}
		if (player.tryToStartFallFlying()) {
			player.connection.send(new net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket(player,
				net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
		}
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
		boolean quick = tick - lastJumpTap <= 7;
		boolean quickAir = tick - lastJumpTap <= 11;
		lastJumpTap = tick;
		presses = tick - hopPress > HOP ? 1 : presses + 1;
		hopPress = tick;
		if (presses == 1) {
			litNow = false;
		} else if (presses > 3 && nearGround(player)) {
			hoppedAt = tick;
		}

		// (1.33.7) on an elytra inside you it takes one press more: the first one in the air opens the wings (your own game at once, the
		// world's word for it comes a moment later), the next one lights the thrusters. It used to count as hopping along, and from
		// flat ground nothing came of it.
		final boolean wings = state.form() == NanoForm.GLIDER || state.form() == NanoForm.HUMAN && glidedBefore && player.isFallFlying()
			&& !FormRules.hasRealGlider(player);
		if (state.form() == NanoForm.THRUST ? litNow : state.form() != NanoForm.CLIMB && presses > (wings ? 3 : 2) && nearGround(player)) {
			lastJumpTap = -100;
			return;
		}

		if (!state.feature(64L)
			|| (state.form() != NanoForm.CLIMB || !ClimbRules.justCaught(player))
				&& (state.form() != NanoForm.HUMAN || !NanoSettings.gesture(128) || !ClimbRules.pushesAt(player, ClimbRules.input(player)))) {
			if (state.form() == NanoForm.PLATFORM) {
				if (quick) {
					lastJumpTap = -100;
					send(new NanoPayloads.Action(52));
				}
			} else if (quickAir && RiptideRules.airSwimming(player) && state.form() == NanoForm.HUMAN) {
				lastJumpTap = -100;
				rainTakeOff(player, state);
			} else if (!state.feature(32768L)) {
				if (quickAir && !player.onGround() && FormSwitch.thrustGesture(state.form()) && NanoSettings.gesture(8)) {
					cold(state, 32768L);
				}
			} else {
				if (state.form() == NanoForm.THRUST) {
					if (quick) {
						lastJumpTap = -100;
						send(new NanoPayloads.Action(12));
					}
				} else if (NanoSettings.gesture(8) && wings) {
					lastJumpTap = -100;
					litNow = true;
					litAt = tick;
					send(new NanoPayloads.Action(11));
				} else if (NanoSettings.gesture(8)
					&& FormSwitch.thrustGesture(state.form())
					&& quickAir
					&& player.getAbilities().mayfly
					&& player.getAbilities().flying
					&& flewBefore
					&& !player.isSpectator()
					&& !player.isInWater()
					&& !player.isPassenger()
					&& !FormRules.hasRealGlider(player)) {
					lastJumpTap = -100;
					player.getAbilities().flying = false;
					player.onUpdateAbilities();
					lightThrusters(player);
				} else if (quickAir && doubleJumpLights(player, state)) {
					lastJumpTap = -100;
					if (tick - hoppedAt < HOPPER || !(player.getDeltaMovement().y > -0.16) && !player.level().noCollision(player, player.getBoundingBox().move(0.0, -1.0, 0.0))) {
						thrustPending = tick;
					} else {
						lightThrusters(player);
					}
				}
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
	/** (1.33.7) The same for the wings: were they open before this tick's press? (The press that opens them doesn't light the thrusters too.) */
	private static boolean lastGliding;
	private static boolean glidedBefore;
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
				: Txt.s("label.power_off", "%s is switched off (switch it on with %s)", name, keyName(MENU_KEY)));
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
		litNow = true;
		litAt = tick;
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
		if (pressed(COPY_KEY)) {
			KeyReasons.copy(player, state, tick);
			doubleTap(player, state);
		}
		if (pressed(PLATFORM_KEY)) {
			KeyReasons.ask(player, state, tick, "platform", nanotechbody.form.NanoFeatures.PLATFORM, Txt.s("wheel.platform", "Building platform"));
			platformKey(state);
		}
		if (pressed(LISTEN_KEY)) {
			nanotechbody.client.look.ListenLook.start(net.minecraft.client.Minecraft.getInstance());
		}
		if (pressed(MARKER_KEY)) {
			nanotechbody.client.look.MarkerLook.use(net.minecraft.client.Minecraft.getInstance());
		}
		if (pressed(BALL_KEY)) {
			KeyReasons.ask(player, state, tick, "ball", nanotechbody.form.NanoFeatures.BALL, Txt.s("wheel.ball", "Ball"));
			if (state.form() == NanoForm.BALL) {
				send(new NanoPayloads.Action(NanoPayloads.Action.UNBALL));
			} else if (!unavailable(state, NanoFeatures.BALL, Txt.s("wheel.ball", "Ball")) && !cantSwitch(state, NanoForm.BALL)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.BALL_KEY));
			}
		}
		if (pressed(SWARM_KEY)) {
			KeyReasons.ask(player, state, tick, "swarm", nanotechbody.form.NanoFeatures.SWARM, Txt.s("wheel.swarm", "Scout swarm"));
			if (state.form() == NanoForm.SWARM) {
				send(new NanoPayloads.Action(NanoPayloads.Action.UNSWARM));
			} else if (!unavailable(state, NanoFeatures.SWARM, Txt.s("wheel.swarm", "Scout swarm")) && !cantSwitch(state, NanoForm.SWARM)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.SWARM));
			}
		}
		if (pressed(THRUST_KEY)) {
			KeyReasons.ask(player, state, tick, "thrust", 32768L, Txt.s("wheel.thrusters", "Thrusters"));
			thrustKey(player, state);
		}
		KeyReasons.tick(player, state, tick);
		if (thrustAfterHop >= 0 && tick >= thrustAfterHop) {
			thrustAfterHop = -1;
			if (!player.onGround() && FormSwitch.byKey(state.form(), NanoForm.THRUST)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.THRUST));
			}
		}
		if (pressed(GLIDE_KEY)) {
			if (state.form() != NanoForm.GLIDER) {
				KeyReasons.ask(player, state, tick, "glider", 8L, Txt.s("wheel.glider", "Glider"));
			}

			send(new NanoPayloads.Action(NanoPayloads.Action.GLIDE));
		}
		if (pressed(BLAST_KEY)) {
			if (nanotechbody.form.KineticRules.releasesFrom(state.form()) && state.feature(NanoFeatures.KINETIC)
				&& NanoAttachments.charge(player) >= nanotechbody.form.KineticRules.MIN_RELEASE) {
				send(new NanoPayloads.Action(NanoPayloads.Action.KINETIC_KEY));
			} else if (state.feature(NanoFeatures.KINETIC)) {
				label(Txt.s("label.not_charged", "Not charged up yet: take some hits first"));
			}
		}
		if (pressed(BRIDGE_KEY)) {
			KeyReasons.ask(player, state, tick, "bridge", 1024L, Txt.s("wheel.bridge", "Bridge"));
			if (!cold(state, NanoFeatures.BRIDGE)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.BRIDGE));
			}
		}
		if (pressed(CLIMB_KEY)) {
			KeyReasons.ask(player, state, tick, "climb", 64L, Txt.s("wheel.climb", "Wall climber"));
			if (!cold(state, NanoFeatures.CLIMB)) {
				send(new NanoPayloads.Action(NanoPayloads.Action.CLIMB));
			}
		}
		if (pressed(SWARM_SHOT_KEY)) {
			KeyReasons.ask(player, state, tick, "swarmshot", nanotechbody.form.NanoFeatures.SWARM_SHOT, Txt.s("wheel.swarm_shot", "Swarm shot"));
			swarmShot(player, state, false);
		}
	}

	/**
	 * A punch at a mob out of reach, with an empty hand (crouching, only with nothing close enough for the kinetic blast): a swarm shot at it. (1.33.0:
	 * at an end crystal, a shulker's bullet, a fireball or a wind charge too.) Only at one of those (punching the air at
	 * nothing does nothing, as always); the punch itself still happens.
	 */
	public static void swarmPunch(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || !worldHasMod() || player.isShiftKeyDown() && !FarPunch.shoots(minecraft, player, NanoAttachments.get(player)) || !player.getMainHandItem().isEmpty()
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
		final BlockHitResult wall = nanotechbody.form.SwarmShotRules.inTheWay(player.level(), eye, eye.add(look.scale(nanotechbody.form.SwarmShotRules.RANGE)),
			net.minecraft.world.phys.shapes.CollisionContext.of(player));
		final net.minecraft.world.entity.Entity target = nanotechbody.form.SwarmShotRules.aim(player, eye, look, wall != null ? wall.getLocation() : null, mobsOnly);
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
			if (player.onGround() && state.form() != NanoForm.WALL && state.form() != NanoForm.PLATFORM && state.form() != NanoForm.BRIDGE
				&& state.form() != NanoForm.SWARM) {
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

	/** What the arm goes for: a block's spot or a mob; it {@code pulls} you to it, or you swing: along, the way you look ({@code rides}), or from it. */
	record Grab(@Nullable BlockHitResult block, @Nullable Entity mob, boolean pulls, boolean rides) {
		Vec3 at() {
			return this.mob != null ? this.mob.getBoundingBox().getCenter() : this.block.getLocation();
		}
	}
}
