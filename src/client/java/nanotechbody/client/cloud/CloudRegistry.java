package nanotechbody.client.cloud;

import nanotechbody.client.look.ClimbLook;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import nanotechbody.form.NanoState;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.jspecify.annotations.Nullable;

/** Keeps one {@link PlayerFrame} per player being drawn. */
public final class CloudRegistry {
	private CloudRegistry() {
	}

	/** The player's form, copied onto the render state when the game gathers what to draw. */
	public static final RenderStateDataKey<NanoState> NANO = RenderStateDataKey.create(() -> "nanotechbody form");
	/** The hurt flash and which way the last hit came from. */
	public static final RenderStateDataKey<PlayerFrame.Hit> HIT = RenderStateDataKey.create(() -> "nanotechbody hit");
	/** Whether this player is made of nanites (absorbed them, or the world doesn't have the mod at all). */
	public static final RenderStateDataKey<Boolean> CUBES = RenderStateDataKey.create(() -> "nanotechbody cubes");
	/** A nanite mob (its entity id; see NaniteMobLayer). */
	public static final RenderStateDataKey<Integer> NANITE_MOB = RenderStateDataKey.create(() -> "nanotechbody nanite mob");
	/** (1.18.0) A nanite sheep's wool, the color of the ground under it (see SheepWool); none for the game's own. */
	public static final RenderStateDataKey<Integer> WOOL = RenderStateDataKey.create(() -> "nanotechbody nanite wool");
	/** What a nanite slime has swallowed, ready to draw (see SwallowedLook). */
	public static final RenderStateDataKey<java.util.List<net.minecraft.client.renderer.item.ItemStackRenderState>> SWALLOWED =
		RenderStateDataKey.create(() -> "nanotechbody swallowed");
	/** Clinging to a wall: which wall, and how far along the climb (for the pose and the strands). */
	public static final RenderStateDataKey<ClimbLook.Pose> CLIMB = RenderStateDataKey.create(() -> "nanotechbody climb");
	/** The nano-tool hand: what shape the empty main hand is in (see ToolLook). */
	public static final RenderStateDataKey<nanotechbody.client.look.ToolLook.Pose> TOOL = RenderStateDataKey.create(() -> "nanotechbody tool");
	/** Suited up (and how far along the change is). */
	public static final RenderStateDataKey<nanotechbody.client.look.SuitLook.Pose> SUIT = RenderStateDataKey.create(() -> "nanotechbody suit");
	/** Suited up: which armor slots get a nanite piece (bits from SuitRules.bit). */
	public static final RenderStateDataKey<Integer> NANITE_ARMOR = RenderStateDataKey.create(() -> "nanotechbody nanite armor");
	/** Suited up: which nanite pieces carry suit enchantments (bits from SuitRules.bit), so they shimmer. */
	public static final RenderStateDataKey<Integer> SUIT_GLINT = RenderStateDataKey.create(() -> "nanotechbody suit glint");
	/** The suit's colors (SuitColors, packed: plates and lights). */
	public static final RenderStateDataKey<Integer> SUIT_COLORS = RenderStateDataKey.create(() -> "nanotechbody suit colors");
	/** The player's look (Looks, packed: what shows, the suit's style, the mask, the nanites' shape...). */
	public static final RenderStateDataKey<Integer> LOOKS = RenderStateDataKey.create(() -> "nanotechbody looks");
	/** Just soaked an enchanted book in: how bright the suit's violet flash is (0 to 1). */
	public static final RenderStateDataKey<Float> SUIT_FLASH = RenderStateDataKey.create(() -> "nanotechbody suit flash");
	/** A change of skin running down (or up) the body, after copying someone's skin or going back to your own. */
	public static final RenderStateDataKey<nanotechbody.client.look.MimicLook.Sweep> MIMIC = RenderStateDataKey.create(() -> "nanotechbody mimic");
	/** Flying on thrusters: how hard the jets burn and how far the body leans into the flight. */
	public static final RenderStateDataKey<nanotechbody.client.look.ThrustLook.Pose> THRUST = RenderStateDataKey.create(() -> "nanotechbody thrust");
	/** The grapple arm: how far out it is and what it's reaching for. */
	public static final RenderStateDataKey<nanotechbody.client.look.GrappleLook.Pose> GRAPPLE = RenderStateDataKey.create(() -> "nanotechbody grapple");
	/** (1.32.0) Hanging from the grapple arm's strand: how the whole body leans along it (see GrappleLook.lean). */
	public static final RenderStateDataKey<org.joml.Vector3f> LEAN = RenderStateDataKey.create(() -> "nanotechbody lean");
	/** The nano tool's other hand: the arm darting out for what a dug block dropped, and the drop it's carrying back. */
	public static final RenderStateDataKey<nanotechbody.client.look.GrabLook.Pose> GRAB = RenderStateDataKey.create(() -> "nanotechbody grab");
	/** A mob copy: the copied mob, gathered to be drawn in the player's place once the change has finished. */
	public static final RenderStateDataKey<nanotechbody.client.look.MobLook.Drawn> MOB = RenderStateDataKey.create(() -> "nanotechbody mob");
	/** A superhero landing: how far into the pose (down on one knee) the body is. */
	public static final RenderStateDataKey<nanotechbody.client.look.LandingLook.Pose> LANDING = RenderStateDataKey.create(() -> "nanotechbody landing");
	/** The bars, fences and doors right around a player who can stream through them (world boxes), or null. */
	public static final RenderStateDataKey<double[]> SLIP = RenderStateDataKey.create(() -> "nanotechbody slip");
	/** A step up or off an edge, fresh from the last couple of ticks (the body pours over it), or null. */
	public static final RenderStateDataKey<nanotechbody.client.world.FlowEvents.Step> STEP = RenderStateDataKey.create(() -> "nanotechbody step");
	/** The gaps of the bars, fence or door this player is streaming through right now, or null. */
	public static final RenderStateDataKey<nanotechbody.client.world.GapMap> GAPS = RenderStateDataKey.create(() -> "nanotechbody gaps");
	/** (1.33.7) How far what they carry has come apart for the way through a gap (see FlowEvents.packed); none for not at all. */
	public static final RenderStateDataKey<Float> PACKED = RenderStateDataKey.create(() -> "nanotechbody packed");
	/** Your own body pouring up a step: how far below the player it's drawn (blocks, 0 or less). */
	public static final RenderStateDataKey<Float> FLOW = RenderStateDataKey.create(() -> "nanotechbody flow");
	/** Kinetic charge: how full it is and how bright the flash of a blast still is. */
	public static final RenderStateDataKey<nanotechbody.client.look.KineticLook.Charge> KINETIC = RenderStateDataKey.create(() -> "nanotechbody kinetic");

	/** The decoy: on a player, see-through while their decoy is out; on a decoy, how long it's been out. */
	/** What's inside a player, shown on their body (see InsideOnBody). */
	public static final RenderStateDataKey<nanotechbody.client.look.InsideOnBody.Drawn> INSIDE = RenderStateDataKey.create(() -> "nanotechbody inside");
	/** (1.21.0) The nanite cape, if any (see NaniteCape). */
	public static final RenderStateDataKey<nanotechbody.client.look.NaniteCape.Drawn> CAPE = RenderStateDataKey.create(() -> "nanotechbody cape");
	/** (1.22.0) The nanite companion, if any (see NaniteCompanion). */
	public static final RenderStateDataKey<nanotechbody.client.look.NaniteCompanion.Drawn> COMPANION = RenderStateDataKey.create(() -> "nanotechbody companion");
	public static final RenderStateDataKey<PlayerFrame.DecoyLook> DECOY = RenderStateDataKey.create(() -> "nanotechbody decoy");

	private static final Map<Integer, PlayerFrame> FRAMES = new HashMap<>();
	private static long lastCleanup;

	/** Called as the game starts queueing a player (before its body or armor). */
	public static PlayerFrame begin(final AvatarRenderState state, final PoseStack.Pose rootPose) {
		final long now = System.nanoTime();
		if (now - lastCleanup > 5_000_000_000L) {
			lastCleanup = now;
			final Iterator<PlayerFrame> it = FRAMES.values().iterator();
			while (it.hasNext()) {
				if (now - it.next().lastSeenNanos > 10_000_000_000L) {
					it.remove();
				}
			}
		}
		final NanoState nano = nanoStateOf(state);
		FormClock.observe(state.id, nano.form());
		final net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
		if (level != null && level.getEntity(state.id) instanceof net.minecraft.client.player.AbstractClientPlayer player) {
			FormClock.look(player);
		}
		final PlayerFrame frame = FRAMES.computeIfAbsent(state.id, PlayerFrame::new);
		frame.begin(state, rootPose, nano);
		return frame;
	}

	/** The frame for this player, only while the game is in the middle of queueing them. */
	public static @Nullable PlayerFrame open(final int entityId) {
		final PlayerFrame frame = FRAMES.get(entityId);
		return frame != null && frame.open ? frame : null;
	}

	/** A wall-crash splat arrived from the world; it plays the next time that player is drawn. */
	/** (1.20.0) Someone's shield wall took a hit from over there (world position): a ring runs across it from that side. */
	public static void wallStruck(final int entityId, final double x, final double y, final double z) {
		final PlayerFrame frame = FRAMES.computeIfAbsent(entityId, PlayerFrame::new);
		synchronized (frame.wallHits) {
			if (frame.wallHits.size() < 8) {
				frame.wallHits.add(new double[] {x, y, z});
			}
		}
	}

	public static void splat(final int entityId, final float speed, final float dirX, final float dirZ) {
		FRAMES.computeIfAbsent(entityId, PlayerFrame::new).pendingSplat = new PlayerFrame.Splat(speed, dirX, dirZ, System.nanoTime());
	}

	/** The arrows lately shown slipping through someone (player and arrow), so each shows once, whichever side says so first. */
	private static final java.util.Set<Long> PARTED = java.util.Collections.newSetFromMap(new java.util.LinkedHashMap<>(64, 0.75F, false) {
		@Override
		protected boolean removeEldestEntry(final java.util.Map.Entry<Long, Boolean> eldest) {
			return this.size() > 64;
		}
	});

	/** An arrow slipped through this player's body: the cubes part round it the next time they're drawn. */
	public static void part(final int entityId, final int arrowId, final double x, final double y, final double z, final float dirX, final float dirY,
		final float dirZ) {
		if (!PARTED.add(((long) entityId << 32) | (arrowId & 0xFFFFFFFFL))) {
			return; // (already showing)
		}
		nanotechbody.NanotechBody.event("[nanotech] arrow {} through {}: the hole opens", arrowId, entityId);
		FRAMES.computeIfAbsent(entityId, PlayerFrame::new).pendingPart = new PlayerFrame.Part(x, y, z, dirX, dirY, dirZ, System.nanoTime());
	}

	/** A superhero landing arrived from the world: it plays the next time that player is drawn (and the pose starts now). */
	public static void slam(final int entityId, final float power, final float radius) {
		FRAMES.computeIfAbsent(entityId, PlayerFrame::new).pendingSlam = new PlayerFrame.Slam(power, radius, System.nanoTime(), false);
		nanotechbody.client.look.LandingLook.start(entityId, power);
		groundDust(entityId, 0.6F + 0.4F * power, radius);
	}

	/** A soft landing (the cushion): the knees give, and a few cubes splash out at the feet the next time that player is drawn. */
	public static void softLanding(final int entityId, final float power) {
		final PlayerFrame frame = FRAMES.computeIfAbsent(entityId, PlayerFrame::new);
		final PlayerFrame.Slam now = frame.pendingSlam;
		if (now == null || now.soft()) {
			frame.pendingSlam = new PlayerFrame.Slam(power, 0.9F + 0.5F * power, System.nanoTime(), true);
		}
		nanotechbody.client.look.LandingLook.startSoft(entityId, power);
		groundDust(entityId, 0.25F * power, 0.0F);
	}

	/** A few grains of the real ground thrown up round a landing (the cube look only). */
	private static void groundDust(final int entityId, final float power, final float reach) {
		final net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
		final net.minecraft.world.entity.Entity body = level != null ? level.getEntity(entityId) : null;
		if (body instanceof net.minecraft.world.entity.player.Player player && nanotechbody.client.NanoSettings.enabled
			&& nanotechbody.client.NanoLook.drawsCubes(player)) {
			nanotechbody.client.look.Dust.landing(body, power, reach);
		}
	}

	/** A decoy went back to this player: its cubes fly back from where it was (world position) the next time they're drawn. */
	public static void decoyBack(final int ownerId, final float x, final float y, final float z, final boolean torn) {
		FRAMES.computeIfAbsent(ownerId, PlayerFrame::new).pendingBack = new PlayerFrame.Back(x, y, z, torn, System.nanoTime());
	}

	/** For the tests: what this player's frame and cloud are doing right now. */
	public static String describe(final int entityId) {
		final PlayerFrame frame = FRAMES.get(entityId);
		if (frame == null) {
			return "no frame";
		}
		final CubeCloud cloud = frame.cloud;
		return String.format("cubes=%s cloudMode=%s floorY=%.2f crouchDrop=%.3f rootY=%.3f cloud=%s", frame.cubes, frame.cloudMode, frame.floorY, frame.crouchDrop,
			frame.rootPose.pose().m31(), cloud == null ? "none" : cloud.describe());
	}

	public static NanoState nanoStateOf(final AvatarRenderState state) {
		final NanoState nano = ((FabricRenderState) state).getData(NANO);
		return nano != null ? nano : NanoState.DEFAULT;
	}

	public static void clear() {
		FRAMES.clear();
	}
}
