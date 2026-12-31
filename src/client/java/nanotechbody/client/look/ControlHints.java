package nanotechbody.client.look;

import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.base.Domes;
import nanotechbody.beacon.NanoBeacon;
import nanotechbody.bloom.Bloom;
import nanotechbody.client.NanoAdvancements;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.PowerWheel;
import nanotechbody.client.seed.SeedClient;
import nanotechbody.client.water.WaterClient;
import nanotechbody.form.DecoyRules;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.FormRules;
import nanotechbody.form.InsideKind;
import nanotechbody.form.KineticRules;
import nanotechbody.form.LatticeRideRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.NanoTools;
import nanotechbody.form.RiptideRules;
import nanotechbody.form.SizeRules;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.ThrustRules;
import nanotechbody.form.Upgrades;
import nanotechbody.form.Upgrades.Track;
import nanotechbody.item.NanoItems;
import nanotechbody.server.SuitEnchanting;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import org.jspecify.annotations.Nullable;

/**
 * Control hints: while you're in a form, a short list in the top-left corner of what your keys do in it right now,
 * powers that work on top of it included (dig with an empty hand on a wall, send a decoy from the glider, and so on),
 * the way superhero mods show a suit's keys. Only powers that are switched on are listed, with your own key bindings.
 * In your own body it only shows something worth knowing: a decoy out, a charge ready, a giant or tiny you.
 * Switched off with "Control hints" on the powers screen (or /nano hints off).
 */
public final class ControlHints {
	private ControlHints() {
	}

	private static final int TITLE = 0xFF7FE8FF;
	private static final int KEY = 0xFFFFFFFF;
	private static final int TEXT = 0xFFB8C4CC;
	/** (1.17.0) Saying the same thing this long (seconds), the box fades back to this much (it comes back when it changes). */
	private static final float SETTLE = 8.0F;
	private static final float FADED = 0.6F;
	private static String shownBefore = "";
	private static long shownSince;

	private static int faded(final int argb, final float by) {
		return (int) (((argb >>> 24) & 0xFF) * by) << 24 | argb & 0x00FFFFFF;
	}

	/** One line: what to press, and what it does. */
	private record Line(String keys, String does) {
	}

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "control_hints"),
			graphics -> ControlHints.draw(graphics, graphics.deltaTracker()));
	}

	/** Has the Nanites item with them already (then the goal's done: the item says to right-click it)? */
	private static boolean carriesNanites(final LocalPlayer player) {
		final net.minecraft.world.entity.player.Inventory inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (inventory.getItem(i).is(nanotechbody.item.NanoItems.NANITES)) {
				return true;
			}
		}
		return false;
	}

	/** Looking at a beacon: what a right-click does with it (null: not a beacon, or nothing to say). */
	private static @org.jspecify.annotations.Nullable Line beaconHint(final LocalPlayer player) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (!(minecraft.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
			return null;
		}
		final net.minecraft.world.level.block.state.BlockState looked = player.level().getBlockState(hit.getBlockPos());
		final String use = minecraft.options.keyUse.getTranslatedKeyMessage().getString();
		if (looked.is(nanotechbody.beacon.NanoBeacon.BLOCK)) {
			return new Line(use, Txt.s("hint.does.nanite_beacon_powers", "its powers (a Nanite Beacon)"));
		}
		if (!looked.is(net.minecraft.world.level.block.Blocks.BEACON)) {
			return null;
		}
		if (nanotechbody.base.Domes.clientBeacons.contains(hit.getBlockPos())) {
			return new Line(use, Txt.s("hint.does.nanite_beacon_powers", "its powers (a Nanite Beacon)"));
		}
		if (player.getMainHandItem().is(nanotechbody.item.NanoItems.SEED_NANITES)) { // (in the main hand: an empty one opens the beacon)
			return new Line(use, Txt.s("hint.does.make_nanite_beacon", "make it a Nanite Beacon"));
		}
		return null;
	}

	private static String key(final KeyMapping mapping) {
		return NanoInput.keyName(mapping);
	}

	/**
	 * How to start a power: (1.16.0) its own key first, if one is set (one press), else its gesture if that's on (null: no
	 * way right now but the power wheel).
	 */
	private static String starter(final int gesture, final String gestureKeys, final KeyMapping own) {
		if (!own.isUnbound()) {
			return key(own);
		}
		return NanoSettings.gesture(gesture) ? gestureKeys : null;
	}

	/**
	 * In a disguise, the ways straight out into another form (1.9.0, see FormSwitch): another mob, the swarm, the thrusters.
	 * (The power wheel has the rest.)
	 */
	private static void switchLines(final List<Line> lines, final NanoState state, final String jump, final String crouch) {
		if (state.feature(NanoFeatures.MOB_COPY)) {
			final String copy = !NanoInput.COPY_KEY.isUnbound() ? Txt.s("hint.keys.at_a_mob", "%s at a mob", key(NanoInput.COPY_KEY))
				: NanoSettings.gesture(nanotechbody.form.Gestures.TAPS) ? Txt.s("hint.keys.double_tap_mob", "Double-tap %s at a mob", crouch) : null;
			if (copy != null) {
				lines.add(new Line(copy, Txt.s("hint.does.copy_it_instead", "copy it instead")));
			}
		}
		if (state.feature(NanoFeatures.SWARM)) {
			final String start = starter(nanotechbody.form.Gestures.SWARM, crouch + " + " + jump, NanoInput.SWARM_KEY);
			if (start != null) {
				lines.add(new Line(start, Txt.s("hint.does.scout_swarm", "scout swarm")));
			}
		}
		final net.minecraft.client.player.LocalPlayer player = Minecraft.getInstance().player;
		if (player != null && (nanotechbody.form.FormRules.hasRealGlider(player) || state.feature(NanoFeatures.GLIDER)
			&& nanotechbody.form.FormRules.glidesFrom(state.form()) && !nanotechbody.form.FormRules.elytraInside(player).isEmpty())) {
			// (1.16.0) an elytra, inside or worn: two jumps open it, the way they open a worn one (the thrusters light from it)
			lines.add(new Line(Txt.s("hint.keys.twice", "%s twice", jump), Txt.s("hint.does.elytra", "elytra")));
		} else if (state.feature(NanoFeatures.THRUST)) {
			final String start = NanoSettings.gesture(nanotechbody.form.Gestures.THRUST) ? Txt.s("hint.keys.twice", "%s twice", jump)
				: NanoInput.THRUST_KEY.isUnbound() ? null : key(NanoInput.THRUST_KEY);
			if (start != null) {
				lines.add(new Line(start, Txt.s("hint.does.thrusters", "thrusters")));
			}
		}
	}

	/** When the "your nanites can take this in" hint first showed for each kind of thing (game time), this time playing. */
	private static final java.util.Map<nanotechbody.form.InsideKind, Long> TAKE_IN_SINCE = new java.util.EnumMap<>(nanotechbody.form.InsideKind.class);
	/** How long the hint shows for each kind of thing, the first time you hold one (ticks). */
	private static final long TAKE_IN_SHOWS = 200L;

	/** Is the "take this in" hint still due for this kind of thing (once for each kind, for a while: then it's had its turn)? */
	private static boolean takeInDue(final LocalPlayer player, final nanotechbody.form.InsideKind kind) {
		final int bit = 1 << kind.ordinal();
		if ((NanoSettings.takeInHinted & bit) != 0) {
			return false;
		}
		final long now = player.level().getGameTime();
		final long since = TAKE_IN_SINCE.computeIfAbsent(kind, k -> now);
		if (now - since > TAKE_IN_SHOWS || now < since) {
			NanoSettings.takeInHinted |= bit;
			NanoSettings.save();
			return false;
		}
		return true;
	}

	/** When the "feed your nanites" hint first showed for each upgrade track (1.14.0; game time), this time playing. */
	private static final java.util.Map<nanotechbody.form.Upgrades.Track, Long> FEED_SINCE = new java.util.EnumMap<>(nanotechbody.form.Upgrades.Track.class);

	/** Is the "feed your nanites" hint still due for this track (once for each, for a while; its bit is 16 up)? */
	private static boolean feedDue(final LocalPlayer player, final nanotechbody.form.Upgrades.Track track) {
		final int bit = 1 << (16 + track.ordinal());
		if ((NanoSettings.takeInHinted & bit) != 0) {
			return false;
		}
		final long now = player.level().getGameTime();
		final long since = FEED_SINCE.computeIfAbsent(track, t -> now);
		if (now - since > TAKE_IN_SHOWS || now < since) {
			NanoSettings.takeInHinted |= bit;
			NanoSettings.save();
			return false;
		}
		return true;
	}

	/** (1.30.0) When the "share your energy" hint first showed, this time playing (game time; -1: not yet). */
	private static long shareSince = -1L;
	/** Its bit in NanoSettings.takeInHinted (set once you've shared, or it's shown long enough). */
	public static final int SHARE_HINTED = 1 << 28;

	/** Is the "share your energy with a friend" hint still due (until you've shared once, or it's shown 10 seconds)? */
	private static boolean shareDue(final LocalPlayer player) {
		if ((NanoSettings.takeInHinted & SHARE_HINTED) != 0) {
			return false;
		}
		final long now = player.level().getGameTime();
		if (shareSince < 0L || now < shareSince) {
			shareSince = now;
		}
		if (now - shareSince > TAKE_IN_SHOWS) {
			NanoSettings.takeInHinted |= SHARE_HINTED;
			NanoSettings.save();
			return false;
		}
		return true;
	}

	/** The title and lines for this player right now (no lines: nothing to show). */
	static List<Line> lines(final LocalPlayer player, final NanoState state, final Options keys, final StringBuilder title) {
		final List<Line> lines = new ArrayList<>();
		final String jump = key(keys.keyJump);
		final String crouch = key(keys.keyShift);
		final boolean tools = NanoTools.on(player);
		final boolean decoy = state.feature(NanoFeatures.DECOY) && DecoyRules.sendsFrom(state.form()) || DecoyRules.out(player);
		// growing works where there's room around you and your keys are free: gliding, on thrusters, rolling (not on a wall:
		// a bigger you won't fit against it); tiny needs crouch held too, which is only free while gliding
		final boolean grow = state.feature(NanoFeatures.SIZE)
			&& (state.form() == NanoForm.GLIDER || state.form() == NanoForm.THRUST || state.form() == NanoForm.BALL);
		final boolean landing = state.feature(NanoFeatures.LANDING);
		// (what the power wheel has for you right now, on its own line's end: one line for the wheel, not two)
		String wheelFor = null;
		final boolean blast = state.feature(NanoFeatures.KINETIC) && KineticRules.releasesFrom(state.form())
			&& NanoAttachments.charge(player) >= KineticRules.MIN_RELEASE;
		switch (state.form()) {
			case CLIMB -> {
				title.append(Txt.s("hint.title.wall_climber", "Wall climber"));
				lines.add(new Line(Txt.s("hint.keys.move_keys", "Move keys"), Txt.s("hint.does.climb", "climb")));
				lines.add(new Line(jump, Txt.s("hint.does.leap_off", "leap off")));
				lines.add(new Line(crouch, Txt.s("hint.does.let_go", "let go")));
				if (state.feature(NanoFeatures.CHAMELEON)) {
					lines.add(new Line(Txt.s("hint.keys.hold_still", "Hold still"), Txt.s("hint.does.blend_into_the_wall", "blend into the wall")));
				}
				if (tools) {
					lines.add(new Line(Txt.s("hint.keys.empty_hand", "Empty hand"), Txt.s("hint.does.dig", "dig")));
				}
			}
			case GLIDER -> {
				final boolean elytra = !nanotechbody.form.FormRules.elytraInside(player).isEmpty();
				title.append(elytra ? Txt.s("hint.title.glider_elytra", "Glider (elytra)") : Txt.s("hint.title.glider", "Glider"));
				if (elytra) {
					// (1.16.0) an elytra inside: sprint is the boost, whatever's in your hand (the empty hand's right-click is too)
					lines.add(new Line(key(keys.keySprint), nanotechbody.form.EnergyRules.affords(player, nanotechbody.form.EnergyRules.ELYTRA_BOOST)
						? Txt.s("hint.does.boost_energy", "boost (%s energy)", Math.round(nanotechbody.form.EnergyRules.ELYTRA_BOOST))
						: Txt.s("hint.does.boost_no_energy", "boost (not enough energy)")));
					lines.add(new Line(Txt.s("hint.keys.look_down_up", "Look down / up"), Txt.s("hint.does.dive_float", "dive / float")));
				} else if (nanotechbody.form.ThrustRules.cruising(player)) {
					lines.add(new Line(Txt.s("hint.keys.tap", "Tap %s", key(keys.keySprint)), Txt.s("hint.does.steady_glide_off", "steady glide off")));
				} else {
					lines.add(new Line(Txt.s("hint.keys.look_down_up", "Look down / up"), Txt.s("hint.does.dive_float", "dive / float")));
					lines.add(new Line(Txt.s("hint.keys.twice", "%s twice", key(keys.keySprint)), Txt.s("hint.does.steady_glide", "steady glide")));
				}
				if (state.feature(NanoFeatures.THRUST)) {
					final String start = starter(nanotechbody.form.Gestures.THRUST, jump, NanoInput.THRUST_KEY);
					if (start != null) {
						lines.add(new Line(start, nanotechbody.form.EnergyRules.affords(player, nanotechbody.form.EnergyRules.THRUST_START)
							? Txt.s("hint.does.thrusters", "thrusters") : Txt.s("hint.does.thrusters_no_energy", "thrusters (not enough energy)")));
					}
				}
				if (landing) {
					lines.add(new Line(Txt.s("hint.keys.hold_as_you_land", "Hold %s as you land", crouch), Txt.s("hint.does.superhero_landing", "superhero landing")));
				}
				if (state.feature(NanoFeatures.CLIMB) && NanoSettings.gesture(nanotechbody.form.Gestures.CLIMB)) {
					lines.add(new Line(Txt.s("hint.keys.fly_into_wall", "Fly into a wall holding %s", key(keys.keyUp)), Txt.s("hint.does.grab_it", "grab it")));
				}
			}
			case THRUST -> {
				title.append(nanotechbody.form.ThrustRules.cruising(player) ? Txt.s("hint.title.thrusters_cruise", "Thrusters: cruising")
					: Txt.s("hint.title.thrusters", "Thrusters"));
				lines.add(new Line(jump + " / " + crouch, Txt.s("hint.does.up_down", "up / down")));
				if (nanotechbody.form.ThrustRules.cruising(player)) {
					lines.add(new Line(Txt.s("hint.keys.look", "Look"), Txt.s("hint.does.steer", "steer")));
					lines.add(new Line(Txt.s("hint.keys.tap", "Tap %s", key(keys.keySprint)), Txt.s("hint.does.cruise_off", "cruise off")));
				} else {
					lines.add(new Line(key(keys.keySprint), Txt.s("hint.does.boost", "boost")));
					lines.add(new Line(Txt.s("hint.keys.twice", "%s twice", key(keys.keySprint)), Txt.s("hint.does.cruise", "cruise (flies on by itself)")));
				}
				lines.add(new Line(Txt.s("hint.keys.twice", "%s twice", jump), Txt.s("hint.does.thrusters_off", "thrusters off")));
				if (landing) {
					lines.add(new Line(Txt.s("hint.keys.hold_as_you_land", "Hold %s as you land", crouch), Txt.s("hint.does.superhero_landing", "superhero landing")));
				}
				if (tools) {
					lines.add(new Line(Txt.s("hint.keys.empty_hand", "Empty hand"), Txt.s("hint.does.dig", "dig")));
				}
			}
			case BALL -> {
				title.append(Txt.s("hint.title.ball", "Ball"));
				lines.add(new Line(Txt.s("hint.keys.hold", "Hold %s", jump), Txt.s("hint.does.bounce_higher", "bounce higher")));
				lines.add(new Line(Txt.s("hint.keys.hold", "Hold %s", crouch), Txt.s("hint.does.brake", "brake")));
				lines.add(new Line(Txt.s("hint.keys.tap", "Tap %s", crouch), Txt.s("hint.does.stand_up", "stand up")));
				if (state.feature(NanoFeatures.KINETIC) && NanoAttachments.charge(player) >= KineticRules.MIN_RELEASE) {
					lines.add(new Line(Txt.s("hint.keys.roll_into_something", "Roll into something"), Txt.s("hint.does.kinetic_blast", "kinetic blast")));
				}
			}
			case SWARM -> {
				title.append(Txt.s("hint.title.scout_swarm", "Scout swarm"));
				if (LatticeRide.riding()) {
					// (1.27.0) riding the Lattice
					lines.add(new Line(Txt.s("hint.keys.look", "Look"), Txt.s("hint.does.lattice_way", "which way at a fork")));
					lines.add(new Line(crouch, Txt.s("hint.does.lattice_off", "off the Lattice")));
					return lines;
				}
				if (nanotechbody.form.LatticeRideRules.touching(player, 0.25) != null) {
					lines.add(new Line(jump, Txt.s("hint.does.lattice_ride", "ride the Lattice")));
				}
				lines.add(new Line(jump + " / " + crouch, Txt.s("hint.does.up_down", "up / down")));
				lines.add(new Line(key(keys.keySprint), Txt.s("hint.does.swarm_boost", "boost (faster, costs more)")));
				lines.add(new Line(NanoInput.SWARM_KEY.isUnbound() ? crouch + " + " + jump : key(NanoInput.SWARM_KEY),
					Txt.s("hint.does.pull_back_together", "pull back together")));
			}
			case BLOCK -> {
				title.append(Txt.s("hint.title.block_disguise", "Block disguise"));
				lines.add(new Line(Txt.s("hint.keys.tap", "Tap %s", crouch), Txt.s("hint.does.lock_to_the_block_grid", "lock to the block grid")));
				lines.add(new Line(NanoInput.COPY_KEY.isUnbound() ? Txt.s("hint.keys.double_tap", "Double-tap %s", crouch) : key(NanoInput.COPY_KEY),
					Txt.s("hint.does.change_back", "change back")));
				switchLines(lines, state, jump, crouch);
			}
			case SQUEEZE -> {
				title.append(Txt.s("hint.title.squeeze", "Squeeze"));
				lines.add(new Line(Txt.s("hint.keys.let_go_of", "Let go of %s", crouch), Txt.s("hint.does.stand_up_with_room", "stand up (with room)")));
				if (tools) {
					lines.add(new Line(Txt.s("hint.keys.empty_hand", "Empty hand"), Txt.s("hint.does.dig_on_ahead", "dig on ahead")));
				}
			}
			case BOAT -> {
				title.append(Txt.s("hint.title.boat", "Boat"));
				lines.add(new Line(jump, Txt.s("hint.does.get_out_and_swim", "get out and swim")));
				final boolean riptide = nanotechbody.form.RiptideRules.on(player);
				lines.add(new Line(crouch, riptide ? Txt.s("hint.does.dive_under_and_swim_fast", "dive under and swim (much faster with Riptide)")
					: Txt.s("hint.does.dive_under_and_swim", "dive under and swim")));
				if (riptide) {
					if (NanoInput.WATER_KEY.isUnbound()) {
						wheelFor = Txt.s("hint.does.gather_the_sea", "gather the sea");
					} else {
						lines.add(new Line(key(NanoInput.WATER_KEY), Txt.s("hint.does.gather_the_sea", "gather the sea")));
					}
				}
			}
			case MOB -> {
				title.append(Txt.s("hint.title.mob_copy", "Mob copy"));
				lines.add(new Line(NanoInput.COPY_KEY.isUnbound() ? Txt.s("hint.keys.double_tap_away", "Double-tap %s looking away", crouch)
					: Txt.s("hint.keys.looking_away", "%s looking away", key(NanoInput.COPY_KEY)), Txt.s("hint.does.change_back", "change back")));
				if (tools) {
					lines.add(new Line(Txt.s("hint.keys.empty_hand", "Empty hand"), Txt.s("hint.does.dig", "dig")));
				}
				switchLines(lines, state, jump, crouch);
			}
			case WALL -> {
				title.append(Txt.s("hint.title.shield_wall", "Shield wall"));
				lines.add(new Line(Txt.s("hint.keys.hold", "Hold %s", key(keys.keyUp)), Txt.s("hint.does.push_it_on", "push it on")));
				if (!NanoInput.WALL_KEY.isUnbound()) {
					lines.add(new Line(Txt.s("hint.keys.let_go_of", "Let go of %s", key(NanoInput.WALL_KEY)), Txt.s("hint.does.pull_it_back_in", "pull it back in")));
				}
			}
			case BRIDGE -> {
				title.append(Txt.s("hint.title.bridge", "Bridge"));
				if (BridgeRide.riding(player)) {
					lines.add(new Line(key(keys.keyUp) + " / " + key(keys.keyDown), Txt.s("hint.does.ride_the_wave", "ride its wave along it")));
					lines.add(new Line(jump, Txt.s("hint.does.stand_up_on_it", "stand up on it")));
				} else {
					lines.add(new Line(Txt.s("hint.keys.walk_across", "Walk across"), Txt.s("hint.does.it_pulls_in_behind_you", "it pulls in behind you")));
				}
			}
			case PLATFORM -> {
				title.append(Txt.s("hint.title.platform", "Building platform"));
				lines.add(new Line(Txt.s("hint.keys.hold", "Hold %s", jump), Txt.s("hint.does.platform_up", "raise it (a block a second)")));
				lines.add(new Line(Txt.s("hint.keys.hold", "Hold %s", crouch), Txt.s("hint.does.platform_down", "lower it")));
				lines.add(new Line(Txt.s("hint.keys.direction_twice", "A direction twice"), Txt.s("hint.does.platform_slide", "slide it a block")));
				lines.add(new Line(Txt.s("hint.keys.twice", "%s twice", jump), Txt.s("hint.does.platform_in", "take it in")));
			}
			case GRAPPLE -> {
				title.append(Txt.s("hint.title.grapple_arm", "Grapple arm"));
				lines.add(new Line(Txt.s("hint.keys.hold", "Hold %s", jump), Txt.s("hint.does.reel_in", "pull yourself in")));
				lines.add(new Line(Txt.s("hint.keys.hold", "Hold %s", crouch), Txt.s("hint.does.let_out", "let out more strand")));
				lines.add(new Line(Txt.s("hint.keys.movement", "Movement keys"), Txt.s("hint.does.swing", "swing")));
				lines.add(new Line(NanoInput.grappleLatched() ? key(keys.keyUse) : Txt.s("hint.keys.let_go_of", "Let go of %s", key(keys.keyUse)),
					Txt.s("hint.does.let_go", "let go")));
			}
			default -> {
				// your own body: only what's worth knowing right now
				if (NanoInput.grappleGrip()) {
					// (1.32.0) a mob in the grapple arm's grip
					title.append(Txt.s("hint.title.grapple_arm", "Grapple arm"));
					lines.add(new Line(NanoInput.grappleLatched() ? key(keys.keyUse) : Txt.s("hint.keys.let_go_of", "Let go of %s", key(keys.keyUse)),
						Txt.s("hint.does.let_go", "let go")));
				} else if (nanotechbody.form.FormRules.elytraBoostable(player)) {
					// (1.16.1) flying an elytra you wear: your nanites boost it, as they do one inside you
					title.append(Txt.s("hint.title.elytra", "Elytra"));
					lines.add(new Line(key(keys.keySprint), nanotechbody.form.EnergyRules.affords(player, nanotechbody.form.EnergyRules.ELYTRA_BOOST)
						? Txt.s("hint.does.boost_energy", "boost (%s energy)", Math.round(nanotechbody.form.EnergyRules.ELYTRA_BOOST))
						: Txt.s("hint.does.boost_no_energy", "boost (not enough energy)")));
					lines.add(new Line(Txt.s("hint.keys.look_down_up", "Look down / up"), Txt.s("hint.does.dive_float", "dive / float")));
				}
			}
		}
		// Riptide's water powers (1.9.0), in your own body: swimming through the rain, the rain, the water
		if (state.form() == NanoForm.HUMAN && nanotechbody.form.RiptideRules.on(player) && !NanoInput.handsBusy(Minecraft.getInstance())) {
			final String sprint = key(keys.keySprint);
			// (gathering: the water key, if it's set; else on the power wheel's line)
			final String gather = NanoInput.WATER_KEY.isUnbound() ? null : key(NanoInput.WATER_KEY);
			if (nanotechbody.form.RiptideRules.airSwimming(player)) {
				// (1.16.1: the rain holds you the way water does)
				title.append(Txt.s("hint.title.rain_swimming", "Swimming through the rain"));
				lines.add(new Line(key(keys.keyUp), Txt.s("hint.does.swim_where_you_look", "swim where you look")));
				lines.add(new Line(jump + " / " + crouch, Txt.s("hint.does.up_down", "up / down")));
				lines.add(new Line(Txt.s("hint.keys.land_or_leave_the_rain", "Land, or leave the rain"), Txt.s("hint.does.let_go", "let go")));
			} else if (player.isInWater()) {
				title.append(Txt.s("hint.title.riptide_water", "Riptide: in the water"));
				lines.add(new Line(Txt.s("hint.keys.swim_up_fast", "Swim up fast, looking up"), Txt.s("hint.does.dolphin_leap", "leap out like a dolphin")));
				if (gather != null) {
					lines.add(new Line(gather, Txt.s("hint.does.gather_the_sea", "gather the sea")));
				} else {
					wheelFor = Txt.s("hint.does.gather_the_sea", "gather the sea");
				}
			} else if (nanotechbody.form.RiptideRules.inRain(player)) {
				title.append(Txt.s("hint.title.riptide_rain", "Riptide: in the rain"));
				lines.add(new Line(Txt.s("hint.keys.crouch_plus", "%s + %s", sprint, jump), Txt.s("hint.does.swim_in_the_rain",
					"swim through the rain")));
				if (gather != null) {
					lines.add(new Line(gather, Txt.s("hint.does.gather_rain", "gather rain")));
				} else {
					wheelFor = Txt.s("hint.does.gather_rain", "gather rain");
				}
			}
		}
		if (blast) {
			// (holding gathered water or carrying Seed Nanites' blocks, crouch + punch is theirs: the blast only by its own key)
			final String start = NanoInput.handsBusy(Minecraft.getInstance()) ? (NanoInput.BLAST_KEY.isUnbound() ? null : key(NanoInput.BLAST_KEY))
				: starter(nanotechbody.form.Gestures.BLAST, Txt.s("hint.keys.punch", "%s + punch", crouch), NanoInput.BLAST_KEY);
			if (start != null) {
				lines.add(new Line(start, Txt.s("hint.does.kinetic_blast", "kinetic blast")));
			}
		}
		final boolean own = state.form() == NanoForm.HUMAN;
		if (!NanoInput.DECOY_KEY.isUnbound()) {
			if (DecoyRules.out(player)) {
				lines.add(new Line(key(NanoInput.DECOY_KEY), Txt.s("hint.does.call_your_decoy_back", "call your decoy back")));
			} else if (decoy && !own) {
				lines.add(new Line(key(NanoInput.DECOY_KEY), Txt.s("hint.does.send_out_a_decoy", "send out a decoy")));
			}
		}
		if (!NanoInput.SIZE_KEY.isUnbound()) {
			if (SizeRules.size(player) != SizeRules.NORMAL) {
				lines.add(new Line(key(NanoInput.SIZE_KEY), Txt.s("hint.does.back_to_your_own_size", "back to your own size")));
			} else if (grow) {
				// (1.16.0: one key a line; tiny is on the power wheel, and crouch + the size key still does it)
				lines.add(new Line(key(NanoInput.SIZE_KEY), Txt.s("hint.does.giant", "giant")));
			}
		}
		// (1.21.0) the visor's zoom: offered up in the sky view, and while it's held, how the wheel picks how far
		if (state.suited() && !NanoInput.ZOOM_KEY.isUnbound()) {
			if (VisorZoom.held()) {
				lines.add(new Line(Txt.s("hint.seed.mouse_wheel", "Scroll"), Txt.s("hint.does.zoom_level", "zoom in 2, 4 or 8 times")));
			} else if (SkyView.active()) {
				lines.add(new Line(Txt.s("hint.keys.hold", "Hold %s", key(NanoInput.ZOOM_KEY)), Txt.s("hint.does.visor_zoom", "visor zoom")));
			}
		}
		// nanite-ed blocks or water: carrying some, or looking at your own (first, and named, in your own body)
		// (gathered water held: its controls, the same way)
		final nanotechbody.client.seed.SeedClient.Hint water = nanotechbody.client.water.WaterClient.hint(Minecraft.getInstance());
		final nanotechbody.client.seed.SeedClient.Hint seeds = water != null ? water : nanotechbody.client.seed.SeedClient.hint(Minecraft.getInstance());
		if (seeds != null) {
			final List<Line> seedLines = new ArrayList<>();
			for (String[] line : seeds.lines()) {
				seedLines.add(new Line(line[0], line[1]));
			}
			if (own) {
				lines.addAll(0, seedLines);
				title.setLength(0); // (theirs first, so theirs is the title)
				title.append(seeds.title());
			} else {
				lines.addAll(seedLines);
			}
		}
		// Seed Nanites in hand at a beacon: they make it a Nanite Beacon (1.10.0); at a Nanite Beacon, a right-click opens its powers
		final Line beacon = beaconHint(player);
		if (beacon != null) {
			if (title.isEmpty() || own && seeds == null) {
				title.setLength(0);
				title.append(Txt.s("hint.title.beacon", "Beacon"));
				lines.add(0, beacon);
			} else {
				lines.add(beacon);
			}
		}
		// an enchanted book in hand with something the suit can take: the suit key soaks it in
		Line book = null;
		if (state.absorbed() && !NanoInput.SUIT_KEY.isUnbound()) {
			final net.minecraft.world.item.ItemStack held = nanotechbody.server.SuitEnchanting.isBook(player.getMainHandItem()) ? player.getMainHandItem()
				: nanotechbody.server.SuitEnchanting.isBook(player.getOffhandItem()) ? player.getOffhandItem() : null;
			if (held != null && nanotechbody.form.SuitEnchants.merge(nanotechbody.form.SuitEnchants.of(player),
				held.getOrDefault(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
					net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY)).any()) {
				book = new Line(key(NanoInput.SUIT_KEY), Txt.s("hint.does.soak_this_book_into_your", "soak this book into your suit"));
			}
		}
		if (own && !lines.isEmpty() && seeds == null && title.isEmpty()) {
			title.append(SizeRules.size(player) != SizeRules.NORMAL ? SizeRules.label(SizeRules.size(player))
				: DecoyRules.out(player) ? Txt.s("hint.title.decoy_out", "Decoy out") : Txt.s("hint.title.charged", "Charged up"));
		}
		if (book != null) {
			if (title.isEmpty()) {
				title.append(Txt.s("hint.title.enchanted_book", "Enchanted book"));
			}
			lines.add(0, book);
		} else if (state.absorbed() && !NanoInput.SUIT_KEY.isUnbound()) {
			// something the nanites can take in, in hand: how. Once for each kind of thing, for a few seconds (1.9.0: it used
			// to show until anything had been taken in, and top every list), and under a form's own controls
			final net.minecraft.world.item.ItemStack held = !player.getMainHandItem().isEmpty() ? player.getMainHandItem() : player.getOffhandItem();
			final nanotechbody.form.InsideKind kind = nanotechbody.form.InsideKind.of(held);
			if (kind != null && takeInDue(player, kind)) {
				final Line how = new Line(Txt.s("hint.keys.crouch_plus", "%s + %s", key(keys.keyShift), key(NanoInput.SUIT_KEY)),
					Txt.s("hint.does.take_in", "take it in (it works from inside you)"));
				if (title.isEmpty()) {
					title.append(Txt.s("hint.title.take_in", "Your nanites can take this in"));
					lines.add(0, how);
				} else {
					lines.add(how);
				}
			}
			// 1.14.0: an upgrade's food in hand: feeding it to your nanites (once for each track, for a few seconds)
			final nanotechbody.form.Upgrades.Track track = nanotechbody.form.Upgrades.feeds(held);
			if (track != null && nanotechbody.form.Upgrades.level(nanotechbody.form.Upgrades.of(player), track) < nanotechbody.form.Upgrades.MOST
				&& feedDue(player, track)) {
				final int level = nanotechbody.form.Upgrades.level(nanotechbody.form.Upgrades.of(player), track);
				final Line how = new Line(Txt.s("hint.keys.crouch_plus", "%s + %s", key(keys.keyShift), key(NanoInput.SUIT_KEY)),
					Txt.s("hint.does.feed", "feed it to your nanites (%s at once)", track.cost(level)));
				if (title.isEmpty()) {
					title.append(Txt.s("hint.title.feed", "An upgrade for your nanites"));
					lines.add(0, how);
				} else {
					lines.add(how);
				}
			}
			// 1.29.0: a Swarm Heart in hand: it takes an upgrade from III to IV
			if (held.is(nanotechbody.bloom.Bloom.SWARM_HEART)) {
				final Line how = new Line(Txt.s("hint.keys.crouch_plus", "%s + %s", key(keys.keyShift), key(NanoInput.SUIT_KEY)),
					Txt.s("hint.does.heart", "take one of your upgrades from III to IV"));
				if (title.isEmpty()) {
					title.append(Txt.s("hint.title.heart", "A Swarm Heart"));
					lines.add(0, how);
				} else {
					lines.add(how);
				}
			}
		}
		// (1.30.0) sharing energy, empty-handed: giving now (how to stop), or a friend with nanites in view (how to start, until
		// you have once)
		if (state.absorbed() && !NanoInput.SUIT_KEY.isUnbound() && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
			final String how = NanoSettings.simpleControls ? key(NanoInput.SUIT_KEY)
				: Txt.s("hint.keys.crouch_plus", "%s + %s", key(keys.keyShift), key(NanoInput.SUIT_KEY));
			Line share = null;
			if (NanoAttachments.sharing(player) != 0) {
				share = new Line(how, Txt.s("hint.does.share_stop", "stop sharing energy"));
			} else if (nanotechbody.client.look.ShareStream.aimed(player) instanceof net.minecraft.world.entity.player.Player friend && shareDue(player)) {
				share = new Line(how, Txt.s("hint.does.share", "share your energy with %s", friend.getName().getString()));
			}
			if (share != null) {
				if (title.isEmpty()) {
					title.append(Txt.s("hint.title.share", "Suit to suit"));
					lines.add(0, share);
				} else {
					lines.add(share);
				}
			}
		}
		if (player.getMainHandItem().is(nanotechbody.item.NanoItems.NANITES) || player.getOffhandItem().is(nanotechbody.item.NanoItems.NANITES)) {
			// spare Nanites in hand, with yours already in you: right-click does nothing with them (design 10)
			if (title.isEmpty()) {
				title.append(Txt.s("notice.nanites.title", "Nanites"));
			}
			lines.add(0, new Line(key(keys.keyUse), Txt.s("hint.does.nanites_spare", "nothing: yours are already in you")));
		}
		if (own && lines.isEmpty() && !NanoSettings.wheelUsed && !NanoInput.WHEEL_KEY.isUnbound()) {
			// new to the powers: where to find them all (until the wheel's been opened once)
			title.append(Txt.s("hint.title.nanotech_body", "Nanotech Body"));
			lines.add(new Line(key(NanoInput.MENU_KEY), Txt.s("hint.does.your_powers_and_how_to", "your powers, and how to use them")));
		}
		if (!lines.isEmpty() && !NanoInput.WHEEL_KEY.isUnbound()) {
			lines.add(new Line(Txt.s("hint.keys.hold", "Hold %s", key(NanoInput.WHEEL_KEY)), wheelFor != null
				? Txt.s("hint.does.power_wheel_for", "power wheel: %s", wheelFor) : Txt.s("hint.does.power_wheel", "power wheel")));
		}
		return lines;
	}

	/** A one-time note, in the same kind of box as the hints: its title, then its lines (each in its pieces' colors). */
	private static int drawNotice(final GuiGraphicsExtractor graphics, final Font font, final Notices.Notice notice, final boolean suited) {
		final int screen = graphics.guiWidth();
		List<FormattedCharSequence> rows = noticeRows(font, notice, room(screen));
		int width = widest(font, notice.title(), rows);
		int y = top(suited, width, graphics);
		if (9 + width > screen / 2 - 10 && y + 11 + rows.size() * 10 > graphics.guiHeight() / 2 - 10) {
			// (1.33.3) it would cover the crosshair: beside it, then
			rows = noticeRows(font, notice, screen / 2 - 22);
			width = widest(font, notice.title(), rows);
			y = top(suited, width, graphics);
		}
		final int x = Corner.x(screen, width);
		reach = 9 + width;
		graphics.fill(x - 3, y - 3, x + width + 3, y + 11 + rows.size() * 10, 0x90000000);
		graphics.text(font, notice.title(), x, y, TITLE, true);
		int at = y + 12;
		for (FormattedCharSequence row : rows) {
			graphics.text(font, row, x, at, -1, true);
			at += 10;
		}
		return y + 11 + rows.size() * 10;
	}

	private static int widest(final Font font, final String title, final List<FormattedCharSequence> rows) {
		int width = font.width(title);
		for (FormattedCharSequence row : rows) {
			width = Math.max(width, font.width(row));
		}
		return width;
	}

	private static List<FormattedCharSequence> noticeRows(final Font font, final Notices.Notice notice, final int room) {
		final List<FormattedCharSequence> rows = new ArrayList<>();
		for (Notices.Piece[] line : notice.lines()) {
			final net.minecraft.network.chat.MutableComponent words = Component.empty();
			for (Notices.Piece piece : line) {
				words.append(Component.literal(piece.text()).withStyle(style -> style.withColor(piece.color() & 0xFFFFFF)));
			}
			rows.addAll(font.split(words, room));
		}
		return rows;
	}

	/** The hint box as text, for the tests: "title: keys does; keys does" (empty: none). */
	/** The lines in the corner right now, each as [what to press, what it does] (for the checks). */
	public static List<String[]> current(final LocalPlayer player) {
		final List<String[]> out = new ArrayList<>();
		for (Line line : lines(player, NanoAttachments.get(player), Minecraft.getInstance().options, new StringBuilder())) {
			out.add(new String[] {line.keys(), line.does()});
		}
		return out;
	}

	public static String describe(final LocalPlayer player) {
		final StringBuilder title = new StringBuilder();
		final List<Line> lines = lines(player, NanoAttachments.get(player), Minecraft.getInstance().options, title);
		final StringBuilder text = new StringBuilder(title).append(':');
		for (Line line : lines) {
			text.append(' ').append(line.keys()).append(' ').append(line.does()).append(';');
		}
		return lines.isEmpty() ? "nothing" : text.toString();
	}

	/** (1.33.3) Where the boxes in this corner end (0: there are none): the suit's numbers go under them, not through them. */
	static int below;
	/** (1.33.3) How far into the screen the box in this corner comes, from its side (0: there's none). */
	static int reach;
	/** (1.33.3) Where a box in the corner starts: at the top, or below the boss bars if it's wide enough to reach them. */
	private static int top(final boolean suited, final int width, final GuiGraphicsExtractor graphics) {
		final int y = Math.max(suited ? 30 : 6, Corner.under());
		final int end = SuitHud.bossEnd(graphics.guiHeight());
		return end == 0 || 9 + width < graphics.guiWidth() / 2 - 95 ? y : Math.max(y, end + 7);
	}

	/** (1.33.3) No row gets wider than this (or than the left half of a big screen): longer ones, as some languages have them, go on two. */
	static final int WIDEST = 236;

	static int room(final int wide) {
		return Math.max(WIDEST, wide / 2 - 19);
	}

	/**
	 * (1.33.3) The list's rows as they're drawn. A box so wide that it reaches the crosshair ends above it: left out are the lines every
	 * shape has (the power wheel's, the last one, stays).
	 */
	private static List<FormattedCharSequence> rows(final Font font, final StringBuilder title, final List<Line> lines, final int wide, final int tall, final int y) {
		final int above = (tall / 2 - 12 - y - 11) / 10;
		// (too low to end above the crosshair: narrow enough to go down beside it)
		final boolean beside = above < WITH_STEPS;
		final int room = beside ? wide / 2 - 22 : room(wide);
		final List<List<FormattedCharSequence>> all = new ArrayList<>();
		int width = font.width(title.toString());
		int many = 0;
		for (Line line : lines) {
			final List<FormattedCharSequence> one = font.split(Component.literal(line.keys()).withStyle(style -> style.withColor(0xFFFFFF))
				.append(Component.literal("  " + line.does()).withStyle(style -> style.withColor(0xB8C4CC))), room);
			for (FormattedCharSequence row : one) {
				width = Math.max(width, font.width(row));
			}
			all.add(one);
			many += one.size();
		}
		final int most = Math.max(WITH_STEPS, beside ? (tall - 64 - y - 11) / 10 : above);
		while ((beside || 9 + width > wide / 2 - 10) && many > most && all.size() > 2) {
			many -= all.remove(all.size() - 2).size();
		}
		final List<FormattedCharSequence> rows = new ArrayList<>();
		all.forEach(rows::addAll);
		return rows;
	}

	/** So many rows while the first steps are up: this form's own keys. The rest comes back once you've done those. */
	private static final int WITH_STEPS = 4;

	private static void draw(final GuiGraphicsExtractor graphics, final DeltaTracker delta) {
		below = 0;
		reach = 0;
		if (!SentryView.draw(graphics)) {
			Minecraft minecraft = Minecraft.getInstance();
			LocalPlayer player = minecraft.player;
			if (player != null && NanoInput.worldHasMod() && !minecraft.debugEntries.isOverlayVisible() && !(minecraft.gui.screen() instanceof PowerWheel)) {
				if (minecraft.gui.screen() == null) {
					ScanPulse.drawLook(graphics, player);
				}

				if (NanoSettings.hints) {
					NanoState state = NanoAttachments.get(player);
					Notices.Notice notice = Notices.current(minecraft);
					if (notice != null) {
						below = drawNotice(graphics, minecraft.font, notice, state.suited());
					} else if (!state.absorbed()) {
						if (NanoAdvancements.done("root") && !NanoInput.MENU_KEY.isUnbound() && !carriesNanites(player)) {
							String goal = Txt.s("hint.goal_nanites", "Your goal: craft Nanites (press %s)", new Object[]{key(NanoInput.MENU_KEY)});
							final int wide = minecraft.font.width(goal);
							final int x = Corner.x(graphics.guiWidth(), wide);
							final int y = top(false, wide, graphics);
							graphics.fill(x - 3, y - 3, x + wide + 3, y + 10, 1879048192);
							graphics.text(minecraft.font, goal, x, y, -8394497, true);
						}
					} else if (state.feature(1L)) {
						StringBuilder title = new StringBuilder();
						List<ControlHints.Line> lines = lines(player, state, minecraft.options, title);
						if (lines.size() > WITH_STEPS && FirstSteps.showing()) {
							lines = lines.subList(0, WITH_STEPS);
						}
						Font font = minecraft.font;
						if (lines.isEmpty()) {
							shownBefore = "";
							final int from = top(state.suited(), WIDEST, graphics);
							final int tall = FirstSteps.draw(graphics, font, from);
							below = tall == 0 ? 0 : from + tall;
						} else {
							int y = state.suited() ? 30 : 6;
							List<FormattedCharSequence> rows = rows(font, title, lines, graphics.guiWidth(), graphics.guiHeight(), y);
							int width = font.width(title.toString());
							for (FormattedCharSequence part : rows) {
								width = Math.max(width, font.width(part));
							}
							final int under = top(state.suited(), width, graphics);
							if (under != y) {
								// (boss bars are up)
								y = under;
								rows = rows(font, title, lines, graphics.guiWidth(), graphics.guiHeight(), y);
								width = font.width(title.toString());
								for (FormattedCharSequence part : rows) {
									width = Math.max(width, font.width(part));
								}
							}
							int height = 11 + rows.size() * 10;
							String said = title + lines.toString();
							if (!said.equals(shownBefore)) {
								shownBefore = said;
								shownSince = System.currentTimeMillis();
							}

							float age = (float)(System.currentTimeMillis() - shownSince) / 1000.0F;
							float seen = age < 8.0F ? 1.0F : Math.max(0.6F, 1.0F - (age - 8.0F) / 2.0F);
							final int x = Corner.x(graphics.guiWidth(), width);
							reach = 9 + width;
							graphics.fill(x - 3, y - 3, x + width + 3, y + height, (int)(88.0F * seen) << 24);
							graphics.text(font, title.toString(), x, y, faded(-8394497, seen), true);
							int row = y + 12;
							for (FormattedCharSequence part : rows) {
								graphics.text(font, part, x, row, faded(-1, seen), true);
								row += 10;
							}
							final int tall = FirstSteps.draw(graphics, font, y + height + 6);
							below = tall == 0 ? y + height : y + height + 6 + tall;
						}
					}
				}
			}
		}
	}
}
