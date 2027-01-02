package nanotechbody.client.beacon;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.ArrayList;
import java.util.List;
import nanotechbody.NanotechBody;
import nanotechbody.base.Dome;
import nanotechbody.beacon.NaniteBeaconBlock;
import nanotechbody.beacon.NaniteBeaconBlockEntity;
import nanotechbody.client.base.ClientDomes;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.look.SoftLight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BeaconBeamOwner;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * How a Nanite Beacon looks (1.19.5), drawn in light (added on top, never hiding what's behind it):
 * - its core: a ball of glowing cubes turning slowly inside the glass, breathing, tightening and flashing with each
 *   signal (every 4 seconds), with a soft glow and a thin horizontal streak of light, as through a camera lens;
 * - its beam: a hair-thin white-hot line in a round, soft cyan beam (energy running up it) inside a wide faint glow,
 *   little bright cubes ("data") streaming up in a slow spiral, and with each signal a ring racing up it and another
 *   running out across the pyramid; stained glass above tints it, as with a beacon;
 * - inside a dome, the beam meets the roof (the dome lights up from there: see DomeBeams and DomeLook) and goes on up
 *   fainter;
 * - coming together: from a beacon, Seed Nanites stream from the hand into it, cyan lines crawl over its glass, the old
 *   beam flickers out, it comes apart into a whirl of cubes, the cubes pull in and click into place, a flash and a
 *   ring along the ground, and the new beam bursts up to the sky. Set down from its item, a cloud of cubes clicks
 *   together.
 */
public final class NaniteBeaconRenderer implements BlockEntityRenderer<NaniteBeaconBlockEntity, NaniteBeaconRenderer.State> {
	/** Where the core floats (block units, up from its bottom), and where the beam starts. */
	private static final double CORE_Y = 0.56;
	/** How far up the beam is drawn in short pieces (where it's seen close), and to where it goes at all. */
	private static final double NEAR_TOP = 96.0;
	private static final double FAR_TOP = 1024.0;
	private static final int WHITE = 0xFFFFFF;

	private static @Nullable RenderType glow;

	public static final class State extends BlockEntityRenderState {
		final List<int[]> sections = new ArrayList<>();
		int levels;
		boolean active;
		long gameTime;
		float partial;
		long formStart = -1L;
		int formKind;
		int stage;
		/** The camera, from the block's lowest corner. */
		double ex;
		double ey;
		double ez;
		/** The maker's hand (for the stream of seeds), from the block's lowest corner. */
		@Nullable Vec3 hand;
		/** How high above the block a dome's roof is over it (-1: not inside a dome that's on). */
		double roof = -1.0;
		/** The block's world position (for the dome's light). */
		double wx;
		double wy;
		double wz;
		int seed;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(final NaniteBeaconBlockEntity beacon, final State state, final float partial, final Vec3 camera,
		final ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
		BlockEntityRenderer.super.extractRenderState(beacon, state, partial, camera, breaking);
		state.sections.clear();
		for (BeaconBeamOwner.Section section : beacon.getBeamSections()) {
			state.sections.add(new int[] {section.getColor(), section.getHeight()});
		}
		state.levels = beacon.levels();
		state.active = state.levels > 0 && !state.sections.isEmpty();
		state.gameTime = beacon.getLevel() != null ? beacon.getLevel().getGameTime() : 0L;
		state.partial = partial;
		state.formStart = beacon.formStart();
		state.formKind = beacon.formKind();
		state.stage = beacon.getBlockState().hasProperty(NaniteBeaconBlock.STAGE) ? beacon.getBlockState().getValue(NaniteBeaconBlock.STAGE) : 0;
		state.ex = camera.x - state.blockPos.getX();
		state.ey = camera.y - state.blockPos.getY();
		state.ez = camera.z - state.blockPos.getZ();
		state.wx = state.blockPos.getX() + 0.5;
		state.wy = state.blockPos.getY();
		state.wz = state.blockPos.getZ() + 0.5;
		state.seed = state.blockPos.hashCode();
		state.hand = null;
		if (beacon.forming(state.gameTime) && beacon.maker() >= 0 && beacon.getLevel() != null) {
			final Entity maker = beacon.getLevel().getEntity(beacon.maker());
			if (maker instanceof LivingEntity living) {
				state.hand = hand(living, partial).subtract(state.blockPos.getX(), state.blockPos.getY(), state.blockPos.getZ());
			}
		}
		state.roof = -1.0;
		for (Dome dome : ClientDomes.domes()) {
			if (dome.on && dome.contains(state.wx, state.wy + 0.5, state.wz)) {
				final double roof = dome.roofY(state.wx, state.wz) - state.wy;
				if (roof > 1.5) {
					state.roof = roof;
				}
				break;
			}
		}
		if (state.active && state.roof > 0.0 && !beacon.forming(state.gameTime)) {
			DomeBeams.report(new Vec3(state.wx, state.wy + state.roof, state.wz), state.sections.get(0)[0], (state.roof - CORE_Y) / 64.0);
		}
	}

	/** Roughly where a living thing's main hand is (for the seeds streaming from it). */
	private static Vec3 hand(final LivingEntity living, final float partial) {
		final Vec3 at = living.getPosition(partial);
		final float yaw = Mth.lerp(partial, living.yBodyRotO, living.yBodyRot) * Mth.DEG_TO_RAD;
		final double side = living.getMainArm() == HumanoidArm.RIGHT ? -0.38 : 0.38;
		return at.add(Math.cos(yaw) * side - Math.sin(yaw) * 0.25, living.getBbHeight() * 0.62, Math.sin(yaw) * side + Math.cos(yaw) * 0.25);
	}

	@Override
	public void submit(final State state, final PoseStack poseStack, final SubmitNodeCollector collector, final CameraRenderState camera) {
		final double t = (state.gameTime % 72000L + state.partial) / 20.0;
		final double into = state.formStart >= 0L ? state.gameTime - state.formStart + state.partial : 1.0E9;
		final boolean fromBeacon = state.formKind == NaniteBeaconBlockEntity.FROM_BEACON;
		final double formTicks = fromBeacon ? NaniteBeaconBlockEntity.FORM_TICKS : NaniteBeaconBlockEntity.PLACE_TICKS;
		final boolean forming = into >= 0.0 && into < formTicks + 0.5;
		collector.submitCustomGeometry(poseStack, glow(), SoftLight.lit((pose, buffer) -> {
			final Fx fx = new Fx(pose.pose(), buffer, state.ex, state.ey, state.ez);
			if (forming) {
				if (fromBeacon) {
					transformation(fx, state, into, t);
				} else {
					placing(fx, state, into, t);
				}
			} else {
				core(fx, state, t, 1.0);
				if (state.active) {
					beam(fx, state, t, Double.MAX_VALUE, 1.0);
				}
			}
		}));
		if (forming && state.stage == NaniteBeaconBlock.CUBES) {
			// the cubes it's come apart into: solid, glass and obsidian turning to nanites
			collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(CloudDraw.WHITE), (pose, buffer) ->
				solidCubes(pose, buffer, state, into, fromBeacon));
		}
	}

	@Override
	public boolean shouldRenderOffScreen() {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 256;
	}

	// ---------------------------------------------------------------- the core

	/** The ball of glowing cubes, its glow and streak; brighter while it works, tightening and flashing with each signal. */
	private static void core(final Fx fx, final State state, final double t, final double strength) {
		final double sincePulse = (state.gameTime % 80L + state.partial) / 20.0;
		final double kick = state.active && sincePulse < 0.45 ? 1.0 - sincePulse / 0.45 : 0.0;
		final double live = state.active ? 1.0 : 0.45;
		final double breathe = 0.5 + 0.5 * Math.sin(t * 1.7);
		final double radius = (0.21 + 0.02 * breathe) * (1.0 - 0.3 * kick * kick);
		final int count = 34;
		final double spin = t * 0.55;
		for (int i = 0; i < count; i++) {
			// (spread evenly over a ball: the golden angle)
			final double k = (i + 0.5) / count;
			final double lat = Math.acos(1.0 - 2.0 * k);
			final double lon = i * 2.399963 + spin * (i % 2 == 0 ? 1.0 : -0.6);
			final double r = radius * (0.9 + 0.12 * Math.sin(t * 2.3 + i * 1.7));
			final double x = 0.5 + r * Math.sin(lat) * Math.cos(lon);
			final double y = CORE_Y + r * Math.cos(lat);
			final double z = 0.5 + r * Math.sin(lat) * Math.sin(lon);
			final double size = 0.03 + 0.009 * ((i * 7) % 3);
			final float a = (float) Math.min(1.0, (0.42 + 0.35 * kick) * live * strength);
			fx.cube(x, y, z, size, lon * 0.7, lerp(0x5CF2E8, WHITE, 0.12 + 0.5 * kick), a);
		}
		// the heart of it, and its glow
		fx.cube(0.5, CORE_Y, 0.5, 0.06 + 0.025 * kick, spin * 1.4, WHITE, (float) (0.7 * live * strength));
		// three thin rings turning round it, each on its own tilt
		for (int k = 0; k < 3; k++) {
			final double yaw = t * (0.9 + 0.35 * k) * (k == 1 ? -1.0 : 1.0) + k * 2.1;
			final double tilt = 0.95 + 0.32 * k + 0.12 * Math.sin(t * 0.7 + k);
			final double nx = Math.sin(tilt) * Math.cos(yaw);
			final double ny = Math.cos(tilt);
			final double nz = Math.sin(tilt) * Math.sin(yaw);
			fx.tiltedRing(0.5, CORE_Y, 0.5, 0.3 + 0.045 * k + 0.03 * kick, 0.016, nx, ny, nz, lerp(0x5CF2E8, WHITE, 0.3 + 0.4 * kick),
				(float) ((0.5 + 0.35 * kick) * live * strength));
		}
		fx.glow(0.5, CORE_Y, 0.5, 0.42 + 0.35 * kick, 0x7FF4FF, (float) ((0.3 + 0.4 * kick) * live * strength));
		if (state.active) {
			fx.glow(0.5, CORE_Y, 0.5, 1.7 + 0.6 * kick, 0x5CF2E8, (float) ((0.13 + 0.12 * kick) * strength));
			fx.streak(0.5, CORE_Y, 0.5, 3.2 + 1.4 * kick, 0.035, 0x9FF8FF, (float) ((0.22 + 0.25 * kick) * strength));
		}
	}

	// ---------------------------------------------------------------- the beam

	/** The beam from the core up (to `limit` above the block), with its data, rings and the ripple across the pyramid. */
	private static void beam(final Fx fx, final State state, final double t, final double limit, final double strength) {
		final double roof = state.roof;
		double sectionStart = 0.0;
		for (int s = 0; s < state.sections.size(); s++) {
			final int color = state.sections.get(s)[0];
			final boolean last = s == state.sections.size() - 1;
			final double sectionEnd = last ? FAR_TOP : sectionStart + state.sections.get(s)[1];
			final double from = Math.max(CORE_Y, sectionStart);
			final double to = Math.min(sectionEnd, limit);
			if (to > from) {
				if (roof > 0.0 && roof < to) {
					// inside a dome: bright up to its roof, fainter past it
					if (roof > from) {
						beamPiece(fx, t, from, roof, color, strength);
					}
					beamPiece(fx, t, Math.max(from, roof), to, color, strength * 0.38);
				} else {
					beamPiece(fx, t, from, to, color, strength);
				}
			}
			sectionStart = sectionEnd;
			if (sectionStart >= limit) {
				break;
			}
		}
		final int color = state.sections.get(0)[0];
		final double reach = Math.min(limit, roof > 0.0 ? roof : NEAR_TOP);
		data(fx, t, reach, color, strength);
		helix(fx, t, Math.min(reach, 40.0), color, strength);
		pulses(fx, state, reach, color, strength);
		if (roof > 0.0 && roof < limit) {
			// where it meets the roof: a bright splash, bigger the further off it's seen, flaring with each signal
			final double sincePulse = (state.gameTime % 80L + state.partial) / 20.0;
			final double arrive = roof / 64.0;
			final double since = sincePulse - arrive;
			final double hit = since >= 0.0 && since < 0.7 ? 1.0 - since / 0.7 : 0.0;
			final double far = Math.max(1.0, Math.sqrt(fx.distance(0.5, roof, 0.5)) / 4.0);
			fx.glow(0.5, roof - 0.1, 0.5, (2.2 + 3.0 * hit) * far, lerp(color, WHITE, 0.45), (float) ((0.55 + 0.4 * hit) * strength));
			fx.glow(0.5, roof - 0.1, 0.5, (6.0 + 6.0 * hit) * far, color, (float) ((0.16 + 0.2 * hit) * strength));
			fx.streak(0.5, roof - 0.1, 0.5, (7.0 + 9.0 * hit) * far, 0.06 * far, lerp(color, WHITE, 0.6), (float) ((0.3 + 0.45 * hit) * strength));
			fx.ring(0.5, roof - 0.05, 0.5, 1.1 + 0.15 * Math.sin(t * 3.0), 0.3, lerp(color, WHITE, 0.3), (float) (0.5 * strength));
		}
	}

	/** One stretch of the beam: the core line, the soft round beam and its wide glow, energy running up them. */
	private static void beamPiece(final Fx fx, final double t, final double from, final double to, final int color, final double strength) {
		final int hot = lerp(color, WHITE, 0.82);
		final int body = lerp(color, WHITE, 0.22);
		// (seen from far off, a little wider, so it still reads as a line of light)
		final double grow = Math.pow(Math.max(1.0, fx.flatDistance() / 18.0), 0.8);
		double y = from;
		while (y < to) {
			// short pieces low down (the light running up shows), longer higher up
			final double step = y < 24.0 ? 0.5 : y < NEAR_TOP ? 2.0 : y < 256.0 ? 16.0 : 96.0;
			final double y1 = Math.min(to, y + step);
			final float f0 = (float) (flow(y, t) * height(y) * strength);
			final float f1 = (float) (flow(y1, t) * height(y1) * strength);
			fx.column(y, y1, 0.035 * grow, hot, 0.95F * f0, 0.95F * f1);
			fx.column(y, y1, 0.2 * Math.sqrt(grow), body, 0.5F * f0, 0.5F * f1);
			fx.column(y, y1, 0.75 * Math.sqrt(grow), color, 0.16F * f0, 0.16F * f1);
			if (y < 8.0) {
				// a wide haze round its foot
				final float h0 = (float) (0.1 * (1.0 - y / 8.0) * strength);
				final float h1 = (float) (0.1 * Math.max(0.0, 1.0 - y1 / 8.0) * strength);
				fx.column(y, y1, 2.2, color, h0, h1);
			}
			y = y1;
		}
	}

	/** Light running up the beam: a steady glow with brighter bands rising through it. */
	private static double flow(final double y, final double t) {
		final double band = Math.max(0.0, Math.sin((y - t * 14.0) * 0.32));
		final double fine = 0.5 + 0.5 * Math.sin((y - t * 22.0) * 1.3);
		return 0.78 + 0.28 * band * band * band * band * band * band + 0.08 * fine;
	}

	/** Fading a little with height (it still shows far up, as a beacon's does). */
	private static double height(final double y) {
		return y < 160.0 ? 1.0 : Math.max(0.45, 1.0 - (y - 160.0) / 900.0);
	}

	/** Two thin strands of light winding up round the beam from the core, fading as they climb. */
	private static void helix(final Fx fx, final double t, final double reach, final int color, final double strength) {
		final double from = CORE_Y + 0.35;
		if (reach <= from + 1.0) {
			return;
		}
		final int strand = lerp(color, WHITE, 0.45);
		for (int k = 0; k < 2; k++) {
			Vec3 last = null;
			float lastAlpha = 0.0F;
			for (double y = from; y <= reach; y += 0.3) {
				final double angle = t * 2.1 + y * 0.62 + k * Math.PI;
				final double r = 0.27 + 0.03 * Math.sin(y * 0.4 + t * 1.3 + k);
				final Vec3 at = new Vec3(0.5 + Math.cos(angle) * r, y, 0.5 + Math.sin(angle) * r);
				final double rise = (y - from) / (reach - from);
				// (a bright bead running up each strand)
				final double bead = Math.max(0.0, Math.sin((y - t * 7.0 - k * 3.0) * 0.35));
				// (dimmer where it passes behind the beam)
				final double behind = fx.behind(at.x, at.z) ? 0.45 : 1.0;
				final float alpha = (float) ((0.26 + 0.5 * Math.pow(bead, 8.0)) * Math.pow(1.0 - rise, 1.4) * Math.min(1.0, (y - from) * 2.0)
					* behind * strength);
				if (last != null) {
					fx.beamLine(last, at, 0.022, strand, lastAlpha, alpha);
				}
				last = at;
				lastAlpha = alpha;
			}
		}
	}

	/** Little bright cubes streaming up the beam in a slow spiral: what it sends. */
	private static void data(final Fx fx, final double t, final double reach, final int color, final double strength) {
		final int count = 40;
		final double span = Math.min(reach, 72.0) - CORE_Y;
		if (span <= 1.0) {
			return;
		}
		for (int i = 0; i < count; i++) {
			final double speed = 5.5 + (i * 37 % 11) * 0.7;
			final double phase = frac(i * 0.6180339 + t * speed / span);
			final double y = CORE_Y + 0.4 + phase * span;
			final double angle = i * 2.39996 + t * 1.6 + y * 0.18;
			final double r = 0.2 + 0.07 * Math.sin(i * 1.3 + t * 2.0);
			final double size = i % 7 == 0 ? 0.05 : 0.028 + (i % 3) * 0.006;
			// (fading in off the core, out near the top)
			final double fade = Math.min(1.0, phase * 8.0) * Math.min(1.0, (1.0 - phase) * 4.0);
			fx.cube(0.5 + Math.cos(angle) * r, y, 0.5 + Math.sin(angle) * r, size, angle, lerp(color, WHITE, i % 7 == 0 ? 0.85 : 0.6),
				(float) (0.85 * fade * strength));
		}
	}

	/** With each signal (every 4 seconds): a ring racing up the beam, and one running out over the pyramid. */
	private static void pulses(final Fx fx, final State state, final double reach, final int color, final double strength) {
		final double since = (state.gameTime % 80L + state.partial) / 20.0;
		if (since < 1.6) {
			for (int k = 0; k < 2; k++) {
				final double s = since - k * 0.09;
				if (s <= 0.0) {
					continue;
				}
				final double y = CORE_Y + s * 64.0;
				if (y > reach) {
					continue;
				}
				final double fade = Math.pow(1.0 - s / 1.6, 1.5) * (k == 0 ? 1.0 : 0.45);
				fx.ring(0.5, y, 0.5, 0.42 + s * 0.35, 0.16, lerp(color, WHITE, 0.5), (float) (0.85 * fade * strength));
			}
		}
		if (since < 1.3) {
			final double u = since / 1.3;
			final double r = 0.7 + Math.sqrt(u) * (2.0 + state.levels * 2.6);
			fx.ring(0.5, 0.03, 0.5, r, 0.18 + 0.25 * u, color, (float) (0.55 * (1.0 - u) * (1.0 - u) * strength));
		}
	}

	// ---------------------------------------------------------------- coming together

	/** The whole change from a beacon (see the class comment), at `into` ticks. */
	private static void transformation(final Fx fx, final State state, final double into, final double t) {
		final int color = NaniteBeaconBlock.COLOR & 0xFFFFFF;
		// seeds streaming from the hand into it
		if (into < 16.0 && state.hand != null) {
			stream(fx, state.hand, new Vec3(0.5, CORE_Y, 0.5), into, 16.0);
		}
		// the old beam, steady, then flickering out
		if (into < NaniteBeaconBlockEntity.BREAK_AT && state.levels > 0) {
			final double tick = Math.floor(into);
			final boolean on = into < 8.0 || hash(state.seed, (int) tick) > 0.35 + (into - 8.0) / 16.0 * 0.6;
			if (on) {
				final double top = state.roof > 0.0 ? state.roof : FAR_TOP;
				final float a = (float) (into < 8.0 ? 0.7 : 0.7 * (1.0 - (into - 8.0) / 16.0));
				fx.column(0.2, top, 0.05, WHITE, a, a * 0.7F);
				fx.column(0.2, top, 0.24, 0xF2F8FF, a * 0.55F, a * 0.4F);
				fx.column(0.2, top, 0.36, 0xDDEEFF, a * 0.22F, a * 0.16F);
			}
		}
		// cyan lines crawling over the glass
		if (into >= 4.0 && into < NaniteBeaconBlockEntity.BREAK_AT + 2) {
			crawl(fx, state.seed, Math.min(1.0, (into - 4.0) / 18.0), into >= NaniteBeaconBlockEntity.BREAK_AT ? 1.0 - (into - NaniteBeaconBlockEntity.BREAK_AT) / 2.0 : 1.0);
		}
		// the whirl: the glowing parts of the cubes (the solid ones are drawn apart: solidCubes)
		if (into >= NaniteBeaconBlockEntity.BREAK_AT && into < NaniteBeaconBlockEntity.CLICK_AT) {
			for (Bit bit : bits(state.seed, true)) {
				final Vec3 at = bitAt(bit, into, true);
				if (bit.kind == Bit.CORE) {
					fx.cube(at.x, at.y, at.z, bit.size, into * 0.3 + bit.phase, lerp(color, WHITE, 0.5), 0.9F);
				} else {
					// (the nanites taking the glass and the obsidian over: a cyan glow growing in each)
					final double taken = Math.clamp((into - NaniteBeaconBlockEntity.BREAK_AT - bit.phase * 6.0) / 18.0, 0.0, 1.0);
					fx.cube(at.x, at.y, at.z, bit.size * 1.06, into * 0.2 + bit.phase, color, (float) (0.5 * taken));
				}
				final double arrive = arrival(bit, into, true);
				if (arrive >= 1.0 && arrive < 1.0 + 2.5 / 8.0) {
					fx.glow(at.x, at.y, at.z, 0.18, WHITE, 0.7F);
				}
				if (arrive < 1.0) {
					// its trail
					final Vec3 back = bitAt(bit, into - 1.6, true);
					final double taken = Math.clamp((into - NaniteBeaconBlockEntity.BREAK_AT - bit.phase * 6.0) / 18.0, 0.0, 1.0);
					final int was = bit.kind == Bit.OBSIDIAN ? 0x8A6CFF : bit.kind == Bit.CORE ? 0xBFFBFF : 0xD8F4FF;
					fx.beamLine(back, at, bit.size * 1.2, lerp(was, color, taken), 0.0F, (float) (0.55 * Math.min(1.0, (into - NaniteBeaconBlockEntity.BREAK_AT) / 4.0)));
				}
			}
			// a soft light at the middle of the whirl
			final double u = (into - NaniteBeaconBlockEntity.BREAK_AT) / (NaniteBeaconBlockEntity.CLICK_AT - NaniteBeaconBlockEntity.BREAK_AT);
			fx.glow(0.5, CORE_Y + 0.6 * Math.sin(Math.PI * u), 0.5, 1.0 + 0.8 * Math.sin(Math.PI * u), color, 0.25F);
		}
		// clicked together: a flash, a ring along the ground, and the beam bursting up
		if (into >= NaniteBeaconBlockEntity.CLICK_AT) {
			final double since = (into - NaniteBeaconBlockEntity.CLICK_AT) / 20.0;
			final double flash = Math.max(0.0, 1.0 - since / 0.55);
			core(fx, state, t, Math.min(1.0, since / 0.3 + 0.4));
			fx.glow(0.5, CORE_Y, 0.5, 0.5 + 3.2 * Math.sqrt(1.0 - flash), WHITE, (float) (0.95 * flash));
			if (since < 0.8) {
				final double u = since / 0.8;
				fx.ring(0.5, 0.04, 0.5, 0.6 + 13.0 * Math.sqrt(u), 0.3 + 0.9 * u, color, (float) (0.85 * (1.0 - u) * (1.0 - u)));
				fx.ring(0.5, 0.04, 0.5, 0.4 + 9.0 * Math.sqrt(u), 0.2 + 0.5 * u, WHITE, (float) (0.5 * (1.0 - u) * (1.0 - u)));
			}
			if (into >= NaniteBeaconBlockEntity.IGNITE_AT && state.active) {
				final double u = Math.min(1.0, (into - NaniteBeaconBlockEntity.IGNITE_AT) / 10.0);
				final double eased = u * u;
				final double top = CORE_Y + (state.roof > 0.0 ? Math.max(state.roof * 1.6, 160.0) : 320.0) * eased;
				beam(fx, state, t, top, Math.min(1.0, 0.4 + u));
				if (u < 1.0) {
					// the front of it, racing up
					fx.glow(0.5, top, 0.5, 1.6, WHITE, (float) (0.9 * (1.0 - u * 0.5)));
					fx.streak(0.5, top, 0.5, 2.5, 0.05, WHITE, (float) (0.5 * (1.0 - u)));
				}
			}
		}
	}

	/** Set down from its item: a cloud of cubes pulls in and clicks together, and a small flash. */
	private static void placing(final Fx fx, final State state, final double into, final double t) {
		final int color = NaniteBeaconBlock.COLOR & 0xFFFFFF;
		if (into < NaniteBeaconBlockEntity.PLACE_CLICK_AT) {
			for (Bit bit : bits(state.seed, false)) {
				final Vec3 at = bitAt(bit, into, false);
				fx.cube(at.x, at.y, at.z, bit.size * (bit.kind == Bit.CORE ? 1.0 : 0.7), into * 0.25 + bit.phase,
					bit.kind == Bit.CORE ? lerp(color, WHITE, 0.5) : color, bit.kind == Bit.CORE ? 0.9F : 0.45F);
			}
		} else {
			final double since = (into - NaniteBeaconBlockEntity.PLACE_CLICK_AT) / 20.0;
			final double flash = Math.max(0.0, 1.0 - since / 0.3);
			fx.glow(0.5, CORE_Y, 0.5, 0.5 + 1.4 * (1.0 - flash), WHITE, (float) (0.8 * flash));
			core(fx, state, t, Math.min(1.0, 0.5 + since * 3.0));
			if (state.active) {
				beam(fx, state, t, Double.MAX_VALUE, Math.min(1.0, since * 4.0));
			}
		}
	}

	/** A stream of seeds from the hand to the core: bright beads along a little arc. */
	private static void stream(final Fx fx, final Vec3 from, final Vec3 to, final double into, final double ticks) {
		final double reach = Math.min(1.0, into / 4.0);
		final double fade = into > ticks - 4.0 ? (ticks - into) / 4.0 : 1.0;
		final int beads = 18;
		for (int i = 0; i < beads; i++) {
			final double f = frac(i / (double) beads + into * 0.07);
			if (f > reach) {
				continue;
			}
			final Vec3 at = from.lerp(to, f).add(0.0, Math.sin(Math.PI * f) * 0.45, 0.0);
			final double near = Math.min(1.0, 0.35 + f * 2.5);
			fx.cube(at.x, at.y, at.z, 0.026 * near, f * 9.0 + i, lerp(0x5CF2E8, WHITE, 0.4), (float) (0.9 * fade));
		}
	}

	/** Cyan lines branching over the beacon's glass from its foot (and over its top from the middle). */
	private static void crawl(final Fx fx, final int seed, final double progress, final double fade) {
		for (int face = 0; face < 5; face++) {
			final List<double[]> lines = paths(seed, face);
			final int shown = (int) Math.ceil(lines.size() * progress);
			for (int i = 0; i < shown; i++) {
				final double[] line = lines.get(i);
				final boolean head = i >= shown - 3;
				final Vec3 a = onFace(face, line[0], line[1]);
				final Vec3 b = onFace(face, line[2], line[3]);
				fx.flatLine(a, b, normalOf(face), 0.045, head ? lerp(0x5CF2E8, WHITE, 0.6) : 0x5CF2E8, (float) ((head ? 0.95 : 0.6) * fade));
			}
		}
	}

	/** A face's point (u, v from 0 to 1), just outside the glass: faces 0-3 the sides, 4 the top. */
	private static Vec3 onFace(final int face, final double u, final double v) {
		final double out = 0.004;
		return switch (face) {
			case 0 -> new Vec3(u, v, -out);
			case 1 -> new Vec3(1.0 - u, v, 1.0 + out);
			case 2 -> new Vec3(-out, v, 1.0 - u);
			case 3 -> new Vec3(1.0 + out, v, u);
			default -> new Vec3(u, 1.0 + out, v);
		};
	}

	private static Vec3 normalOf(final int face) {
		return switch (face) {
			case 0 -> new Vec3(0, 0, -1);
			case 1 -> new Vec3(0, 0, 1);
			case 2 -> new Vec3(-1, 0, 0);
			case 3 -> new Vec3(1, 0, 0);
			default -> new Vec3(0, 1, 0);
		};
	}

	/** The lines over one face: a random walk on a grid of eighths, branching, from the foot's middle (the top's middle). */
	private static List<double[]> paths(final int seed, final int face) {
		final List<double[]> out = new ArrayList<>();
		final int grid = 8;
		final List<int[]> tips = new ArrayList<>();
		tips.add(face == 4 ? new int[] {4, 4} : new int[] {4, 0});
		final boolean[][] seen = new boolean[grid + 1][grid + 1];
		seen[tips.get(0)[0]][tips.get(0)[1]] = true;
		int step = 0;
		while (out.size() < 34 && !tips.isEmpty() && step < 400) {
			step++;
			final int which = (int) (hash(seed + face * 31, step) * tips.size());
			final int[] tip = tips.get(Math.min(tips.size() - 1, which));
			final int dir = (int) (hash(seed * 7 + face, step * 13) * 4.0);
			// (on the sides, mostly up and along)
			final int[][] moves = face == 4 ? new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}} : new int[][] {{0, 1}, {1, 0}, {-1, 0}, {0, 1}};
			final int nx = tip[0] + moves[dir][0];
			final int ny = tip[1] + moves[dir][1];
			if (nx < 0 || ny < 0 || nx > grid || ny > grid || seen[nx][ny]) {
				if (hash(seed, step * 3 + face) < 0.2) {
					tips.remove(tip);
				}
				continue;
			}
			seen[nx][ny] = true;
			out.add(new double[] {tip[0] / (double) grid, tip[1] / (double) grid, nx / (double) grid, ny / (double) grid});
			if (hash(seed + 3, step + face * 17) < 0.3) {
				tips.add(new int[] {nx, ny});
			} else {
				tip[0] = nx;
				tip[1] = ny;
			}
		}
		return out;
	}

	// ---------------------------------------------------------------- the cubes it comes apart into

	/** One cube of the whirl: where it starts, where it ends, what it was. */
	private record Bit(int kind, double sx, double sy, double sz, double tx, double ty, double tz, double size, double phase, double delay) {
		static final int GLASS = 0;
		static final int OBSIDIAN = 1;
		static final int CORE = 2;
	}

	/**
	 * The cubes (the same every time for one beacon): from a beacon, its glass (on its faces), its obsidian and its
	 * star, ending as the Nanite Beacon's edges, foot and core; set down from the item, a loose cloud ending the same.
	 */
	private static List<Bit> bits(final int seed, final boolean fromBeacon) {
		final List<double[]> targets = new ArrayList<>();
		// the new shape: its 12 edges (3 cubes each), its foot (a ring of 8), its core (14 on a ball)
		final double[][] corners = {{0, 0, 0}, {1, 0, 0}, {0, 0, 1}, {1, 0, 1}, {0, 1, 0}, {1, 1, 0}, {0, 1, 1}, {1, 1, 1}};
		final int[][] edges = {{0, 1}, {0, 2}, {1, 3}, {2, 3}, {4, 5}, {4, 6}, {5, 7}, {6, 7}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
		for (int[] edge : edges) {
			for (int k = 1; k <= 3; k++) {
				final double f = k / 4.0;
				final double[] a = corners[edge[0]];
				final double[] b = corners[edge[1]];
				targets.add(new double[] {Bit.GLASS, inset(Mth.lerp(f, a[0], b[0])), inset(Mth.lerp(f, a[1], b[1])), inset(Mth.lerp(f, a[2], b[2])), 0.07});
			}
		}
		for (int k = 0; k < 8; k++) {
			final double angle = k * Math.PI / 4.0;
			targets.add(new double[] {Bit.OBSIDIAN, 0.5 + Math.cos(angle) * 0.33, 0.09, 0.5 + Math.sin(angle) * 0.33, 0.1});
		}
		for (int k = 0; k < 14; k++) {
			final double lat = Math.acos(1.0 - 2.0 * (k + 0.5) / 14.0);
			final double lon = k * 2.399963;
			targets.add(new double[] {Bit.CORE, 0.5 + 0.15 * Math.sin(lat) * Math.cos(lon), CORE_Y + 0.15 * Math.cos(lat),
				0.5 + 0.15 * Math.sin(lat) * Math.sin(lon), 0.03});
		}
		final List<Bit> out = new ArrayList<>();
		int g = 0;
		for (double[] target : targets) {
			final int kind = (int) target[0];
			final double sx;
			final double sy;
			final double sz;
			if (fromBeacon) {
				if (kind == Bit.GLASS) {
					// on the old glass: a spot on one of its faces
					final int face = g % 5;
					final double u = 0.15 + 0.7 * hash(seed, g * 2 + 1);
					final double v = 0.15 + 0.7 * hash(seed, g * 2 + 2);
					final Vec3 p = onFace(face, u, v);
					sx = p.x;
					sy = p.y;
					sz = p.z;
					g++;
				} else if (kind == Bit.OBSIDIAN) {
					sx = 0.2 + 0.6 * hash(seed, out.size() * 5 + 7);
					sy = 0.1;
					sz = 0.2 + 0.6 * hash(seed, out.size() * 5 + 9);
				} else {
					sx = 0.5 + 0.12 * (hash(seed, out.size() * 3) - 0.5);
					sy = 0.5 + 0.2 * (hash(seed, out.size() * 3 + 1) - 0.5);
					sz = 0.5 + 0.12 * (hash(seed, out.size() * 3 + 2) - 0.5);
				}
			} else {
				final double angle = hash(seed, out.size() * 4) * Math.PI * 2.0;
				final double r = 0.6 + 0.55 * hash(seed, out.size() * 4 + 1);
				sx = 0.5 + Math.cos(angle) * r;
				sy = 0.3 + 1.0 * hash(seed, out.size() * 4 + 2);
				sz = 0.5 + Math.sin(angle) * r;
			}
			out.add(new Bit(kind, sx, sy, sz, target[1], target[2], target[3], kind == Bit.GLASS && fromBeacon ? 0.075 : target[4],
				hash(seed, out.size() * 11 + 5), hash(seed, out.size() * 13 + 3) * 5.0));
		}
		return out;
	}

	private static double inset(final double v) {
		return 0.04 + v * 0.92;
	}

	/** How far a cube is along its pull into place (from 0; 1 and over: there). */
	private static double arrival(final Bit bit, final double into, final boolean fromBeacon) {
		final double start = fromBeacon ? 50.0 : 1.0;
		final double length = fromBeacon ? 8.0 : 13.0;
		return (into - start - bit.delay) / length;
	}

	/** Where a cube is at `into` ticks. */
	private static Vec3 bitAt(final Bit bit, final double into, final boolean fromBeacon) {
		Vec3 from = new Vec3(bit.sx, bit.sy, bit.sz);
		if (fromBeacon) {
			// the whirl (from 24 to 50): round the middle, out and up, faster and faster
			final double u = Math.clamp((into - NaniteBeaconBlockEntity.BREAK_AT) / 26.0, 0.0, 1.0);
			final double dx = bit.sx - 0.5;
			final double dz = bit.sz - 0.5;
			final double r0 = Math.max(0.12, Math.hypot(dx, dz));
			final double a0 = Math.atan2(dz, dx);
			final double turn = (2.2 + 1.4 * bit.phase) * Math.PI * 2.0 * u * (0.6 + 0.4 * u);
			final double r = r0 + 0.95 * Math.pow(Math.sin(Math.PI * Math.min(1.0, u * 1.15)), 0.8) + 0.25 * u;
			final double y = bit.sy + 1.05 * smooth(u) + 0.18 * Math.sin(a0 * 3.0 + turn * 0.5);
			from = new Vec3(0.5 + Math.cos(a0 + turn) * r, y, 0.5 + Math.sin(a0 + turn) * r);
		}
		final double v = Math.clamp(arrival(bit, into, fromBeacon), 0.0, 1.0);
		if (v <= 0.0) {
			return from;
		}
		final double e = smooth(v);
		final Vec3 to = new Vec3(bit.tx, bit.ty, bit.tz);
		// (a little overshoot past the middle, then in)
		return from.lerp(to, e).add(0.0, Math.sin(Math.PI * e) * 0.15, 0.0);
	}

	/** The solid cubes of the whirl: glass and obsidian, their color turning to the nanites' as they're taken over. */
	private static void solidCubes(final PoseStack.Pose pose, final VertexConsumer buffer, final State state, final double into,
		final boolean fromBeacon) {
		if (!fromBeacon) {
			return;
		}
		final nanotechbody.client.seed.CubeBatch batch = nanotechbody.client.seed.CubeBatch.of(pose);
		final int light = 15728880;
		for (Bit bit : bits(state.seed, true)) {
			if (bit.kind == Bit.CORE) {
				continue;
			}
			final Vec3 at = bitAt(bit, into, true);
			final double taken = Math.clamp((into - NaniteBeaconBlockEntity.BREAK_AT - bit.phase * 6.0) / 18.0, 0.0, 1.0);
			final int was = bit.kind == Bit.GLASS ? 0xCFEFF6 : 0x231A33;
			final int now = bit.kind == Bit.GLASS ? 0x2B4A5C : 0x16222C;
			final int rgb = lerp(was, now, taken);
			final int alpha = bit.kind == Bit.GLASS ? (int) (150 + 80 * taken) : 255;
			batch.cube(buffer, (float) at.x, (float) at.y, (float) at.z, (float) bit.size, alpha << 24 | rgb, light, OverlayTexture.NO_OVERLAY, true);
		}
	}

	// ---------------------------------------------------------------- small helpers

	private static double smooth(final double x) {
		final double c = Math.clamp(x, 0.0, 1.0);
		return c * c * (3.0 - 2.0 * c);
	}

	private static double frac(final double x) {
		return x - Math.floor(x);
	}

	/** A steady random number in [0, 1) from two ints. */
	private static double hash(final int a, final int b) {
		long h = a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 27;
		return (h >>> 11) * 0x1.0p-53;
	}

	/** Blends two colors (rgb). */
	static int lerp(final int a, final int b, final double k) {
		final double c = Math.clamp(k, 0.0, 1.0);
		final int r = (int) Math.round(Mth.lerp(c, a >> 16 & 255, b >> 16 & 255));
		final int g = (int) Math.round(Mth.lerp(c, a >> 8 & 255, b >> 8 & 255));
		final int bl = (int) Math.round(Mth.lerp(c, a & 255, b & 255));
		return r << 16 | g << 8 | bl;
	}

	/**
	 * What its light is drawn with: added on top (like lightning), seen from both sides, tested against what's in front
	 * but never hiding what's behind it.
	 */
	public static RenderType glow() {
		if (nanotechbody.client.gadget.ShaderCheck.shadersOn()) {
			return SoftLight.bright(true);
		}
		if (glow == null) {
			final RenderPipeline plain = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
				.withLocation(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "pipeline/beacon_glow"))
				.withVertexShader(Identifier.withDefaultNamespace("core/rendertype_lightning"))
				.withFragmentShader(Identifier.withDefaultNamespace("core/rendertype_lightning"))
				.withVertexBinding(0, DefaultVertexFormat.POSITION_COLOR)
				.withPrimitiveTopology(PrimitiveTopology.QUADS)
				.withCull(false)
				.withDepthStencilState(new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false))
				.withColorTargetState(new ColorTargetState(BlendFunction.LIGHTNING))
				.build();
			glow = RenderType.create("nanotechbody_beacon_glow", RenderSetup.builder(stage -> stage == null ? plain
				: RenderPipelines.additiveVisualEffect(new RenderPipelines.AdditiveVisualEffectParameters(PrimitiveTopology.QUADS, stage)))
				.sortOnUpload().createRenderSetup());
		}
		return glow;
	}

	/** Writes the light's shapes, in the block's own space (from its lowest corner), knowing where the camera is. */
	static final class Fx {
		private final Matrix4f matrix;
		private final VertexConsumer buffer;
		private final double ex;
		private final double ey;
		private final double ez;
		private final Vector3f v = new Vector3f();

		Fx(final Matrix4f matrix, final VertexConsumer buffer, final double ex, final double ey, final double ez) {
			this.matrix = matrix;
			this.buffer = buffer;
			this.ex = ex;
			this.ey = ey;
			this.ez = ez;
		}

		private void vertex(final double x, final double y, final double z, final int rgb, final float alpha) {
			this.matrix.transformPosition((float) x, (float) y, (float) z, this.v);
			this.buffer.addVertex(this.v.x, this.v.y, this.v.z).setColor(Math.clamp((int) (alpha * 255.0F), 0, 255) << 24 | rgb & 0xFFFFFF);
		}

		void quad(final double x0, final double y0, final double z0, final double x1, final double y1, final double z1,
			final double x2, final double y2, final double z2, final double x3, final double y3, final double z3,
			final int rgb, final float a0, final float a1, final float a2, final float a3) {
			if (a0 <= 0.002F && a1 <= 0.002F && a2 <= 0.002F && a3 <= 0.002F) {
				return;
			}
			this.vertex(x0, y0, z0, rgb, a0);
			this.vertex(x1, y1, z1, rgb, a1);
			this.vertex(x2, y2, z2, rgb, a2);
			this.vertex(x3, y3, z3, rgb, a3);
		}

		/**
		 * A stretch of upright beam on its middle line (x, z = 0.5), facing the camera so it always looks round: bright on
		 * its middle line, fading to nothing at its edges (half as wide as `half` either side).
		 */
		void column(final double y0, final double y1, final double half, final int rgb, final float a0, final float a1) {
			double dx = this.ex - 0.5;
			double dz = this.ez - 0.5;
			final double length = Math.sqrt(dx * dx + dz * dz);
			if (length < 1.0E-4) {
				dx = 1.0;
				dz = 0.0;
			} else {
				dx /= length;
				dz /= length;
			}
			final double rx = -dz * half;
			final double rz = dx * half;
			this.quad(0.5 - rx, y0, 0.5 - rz, 0.5, y0, 0.5, 0.5, y1, 0.5, 0.5 - rx, y1, 0.5 - rz, rgb, 0.0F, a0, a1, 0.0F);
			this.quad(0.5, y0, 0.5, 0.5 + rx, y0, 0.5 + rz, 0.5 + rx, y1, 0.5 + rz, 0.5, y1, 0.5, rgb, a0, 0.0F, 0.0F, a1);
		}

		/** A soft round glow facing the camera: bright in the middle, fading out to `radius`. */
		void glow(final double x, final double y, final double z, final double radius, final int rgb, final float alpha) {
			if (alpha <= 0.003F) {
				return;
			}
			final Vec3[] basis = this.facing(x, y, z);
			final Vec3 right = basis[0];
			final Vec3 up = basis[1];
			final int segments = 20;
			// rings out from the middle, with how bright each is (a soft falloff)
			final double[] at = {0.0, 0.18, 0.42, 0.7, 1.0};
			final float[] bright = {1.0F, 0.62F, 0.24F, 0.07F, 0.0F};
			for (int r = 0; r < at.length - 1; r++) {
				for (int s = 0; s < segments; s++) {
					final double a = s * Math.PI * 2.0 / segments;
					final double b = (s + 1) * Math.PI * 2.0 / segments;
					final double ca = Math.cos(a);
					final double sa = Math.sin(a);
					final double cb = Math.cos(b);
					final double sb = Math.sin(b);
					final double r0 = at[r] * radius;
					final double r1 = at[r + 1] * radius;
					this.quad(
						x + (right.x * ca + up.x * sa) * r0, y + (right.y * ca + up.y * sa) * r0, z + (right.z * ca + up.z * sa) * r0,
						x + (right.x * ca + up.x * sa) * r1, y + (right.y * ca + up.y * sa) * r1, z + (right.z * ca + up.z * sa) * r1,
						x + (right.x * cb + up.x * sb) * r1, y + (right.y * cb + up.y * sb) * r1, z + (right.z * cb + up.z * sb) * r1,
						x + (right.x * cb + up.x * sb) * r0, y + (right.y * cb + up.y * sb) * r0, z + (right.z * cb + up.z * sb) * r0,
						rgb, alpha * bright[r], alpha * bright[r + 1], alpha * bright[r + 1], alpha * bright[r]);
				}
			}
		}

		/** A thin line of light across the view (as a lens shows a bright light), fading toward its ends. */
		void streak(final double x, final double y, final double z, final double length, final double thick, final int rgb, final float alpha) {
			final Vec3[] basis = this.facing(x, y, z);
			final Vec3 right = basis[0].scale(length);
			final Vec3 up = basis[1].scale(thick);
			this.quad(x - right.x - up.x, y - right.y - up.y, z - right.z - up.z, x - up.x, y - up.y, z - up.z,
				x + up.x, y + up.y, z + up.z, x - right.x + up.x, y - right.y + up.y, z - right.z + up.z, rgb, 0.0F, alpha, alpha, 0.0F);
			this.quad(x - up.x, y - up.y, z - up.z, x + right.x - up.x, y + right.y - up.y, z + right.z - up.z,
				x + right.x + up.x, y + right.y + up.y, z + right.z + up.z, x + up.x, y + up.y, z + up.z, rgb, alpha, 0.0F, 0.0F, alpha);
		}

		/** How far the camera is from (x, y, z). */
		double distance(final double x, final double y, final double z) {
			return Math.sqrt((this.ex - x) * (this.ex - x) + (this.ey - y) * (this.ey - y) + (this.ez - z) * (this.ez - z));
		}

		/** How far the camera is from the beam's middle line, seen from above. */
		double flatDistance() {
			return Math.sqrt((this.ex - 0.5) * (this.ex - 0.5) + (this.ez - 0.5) * (this.ez - 0.5));
		}

		/** Is (x, z) on the far side of the beam's middle line from the camera? */
		boolean behind(final double x, final double z) {
			return (x - 0.5) * (this.ex - 0.5) + (z - 0.5) * (this.ez - 0.5) < 0.0;
		}

		/** A thin line of light from a to b, turned to face the camera, its brightness going from a0 to a1. */
		void beamLine(final Vec3 a, final Vec3 b, final double width, final int rgb, final float a0, final float a1) {
			if (a0 <= 0.003F && a1 <= 0.003F) {
				return;
			}
			final Vec3 along = b.subtract(a);
			final Vec3 toEye = new Vec3(this.ex - (a.x + b.x) / 2.0, this.ey - (a.y + b.y) / 2.0, this.ez - (a.z + b.z) / 2.0);
			Vec3 side = along.cross(toEye);
			if (side.lengthSqr() < 1.0E-12) {
				return;
			}
			side = side.normalize().scale(width / 2.0);
			this.quad(a.x - side.x, a.y - side.y, a.z - side.z, b.x - side.x, b.y - side.y, b.z - side.z,
				b.x + side.x, b.y + side.y, b.z + side.z, a.x + side.x, a.y + side.y, a.z + side.z, rgb, a0, a1, a1, a0);
		}

		/** A thin flat ring round (x, y, z) on the plane facing (nx, ny, nz). */
		void tiltedRing(final double x, final double y, final double z, final double radius, final double width, final double nx,
			final double ny, final double nz, final int rgb, final float alpha) {
			if (alpha <= 0.003F) {
				return;
			}
			final Vec3 n = new Vec3(nx, ny, nz).normalize();
			Vec3 u = n.cross(Math.abs(n.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize();
			final Vec3 w = n.cross(u).normalize();
			final int segments = 40;
			final double inner = radius - width / 2.0;
			final double outer = radius + width / 2.0;
			for (int s = 0; s < segments; s++) {
				final double a = s * Math.PI * 2.0 / segments;
				final double b = (s + 1) * Math.PI * 2.0 / segments;
				final double ax = u.x * Math.cos(a) + w.x * Math.sin(a);
				final double ay = u.y * Math.cos(a) + w.y * Math.sin(a);
				final double az = u.z * Math.cos(a) + w.z * Math.sin(a);
				final double bx = u.x * Math.cos(b) + w.x * Math.sin(b);
				final double by = u.y * Math.cos(b) + w.y * Math.sin(b);
				final double bz = u.z * Math.cos(b) + w.z * Math.sin(b);
				// (brighter on one side, as if lit from the core and turning)
				final float shade = (float) (0.65 + 0.35 * Math.sin(a * 1.0));
				this.quad(x + ax * inner, y + ay * inner, z + az * inner, x + ax * outer, y + ay * outer, z + az * outer,
					x + bx * outer, y + by * outer, z + bz * outer, x + bx * inner, y + by * inner, z + bz * inner, rgb,
					alpha * shade, alpha * shade, alpha * shade, alpha * shade);
			}
		}

		/** A flat ring lying level at height y: bright along its middle, soft at both edges (faded when seen edge-on). */
		void ring(final double x, final double y, final double z, final double radius, final double width, final int rgb, final float alpha0) {
			if (alpha0 <= 0.003F) {
				return;
			}
			final double height = Math.abs(this.ey - y);
			final int segments = Math.max(24, Math.min(96, (int) (radius * 10.0)));
			final double inner = Math.max(0.0, radius - width / 2.0);
			final double outer = radius + width / 2.0;
			for (int s = 0; s < segments; s++) {
				final double a = s * Math.PI * 2.0 / segments;
				final double b = (s + 1) * Math.PI * 2.0 / segments;
				final double ca = Math.cos(a);
				final double sa = Math.sin(a);
				final double cb = Math.cos(b);
				final double sb = Math.sin(b);
				// (each piece faded by how edge-on it's seen from here)
				final double px = x + (ca + cb) * 0.5 * radius;
				final double pz = z + (sa + sb) * 0.5 * radius;
				final double flat = Math.max(0.001, Math.sqrt((this.ex - px) * (this.ex - px) + (this.ez - pz) * (this.ez - pz)));
				final float alpha = alpha0 * (float) Math.clamp((height / flat - 0.04) * 6.0, 0.0, 1.0);
				if (alpha <= 0.003F) {
					continue;
				}
				this.quad(x + ca * inner, y, z + sa * inner, x + ca * radius, y, z + sa * radius, x + cb * radius, y, z + sb * radius,
					x + cb * inner, y, z + sb * inner, rgb, 0.0F, alpha, alpha, 0.0F);
				this.quad(x + ca * radius, y, z + sa * radius, x + ca * outer, y, z + sa * outer, x + cb * outer, y, z + sb * outer,
					x + cb * radius, y, z + sb * radius, rgb, alpha, 0.0F, 0.0F, alpha);
			}
		}

		/** A little glowing cube, turned `turn` about the upright, its top brighter than its sides. */
		void cube(final double x, final double y, final double z, final double half, final double turn, final int rgb, final float alpha) {
			if (alpha <= 0.003F) {
				return;
			}
			final double c = Math.cos(turn) * half;
			final double s = Math.sin(turn) * half;
			// the four corners round the upright
			final double[] px = {x - c + s, x + c + s, x + c - s, x - c - s};
			final double[] pz = {z - s - c, z + s - c, z + s + c, z - s + c};
			final double lo = y - half;
			final double hi = y + half;
			this.quad(px[0], hi, pz[0], px[1], hi, pz[1], px[2], hi, pz[2], px[3], hi, pz[3], rgb, alpha, alpha, alpha, alpha);
			this.quad(px[0], lo, pz[0], px[3], lo, pz[3], px[2], lo, pz[2], px[1], lo, pz[1], rgb, alpha * 0.45F, alpha * 0.45F, alpha * 0.45F, alpha * 0.45F);
			for (int i = 0; i < 4; i++) {
				final int j = (i + 1) % 4;
				final float side = alpha * (i % 2 == 0 ? 0.78F : 0.62F);
				this.quad(px[i], lo, pz[i], px[j], lo, pz[j], px[j], hi, pz[j], px[i], hi, pz[i], rgb, side, side, side, side);
			}
		}

		/** A thin strip lying on a surface (facing `normal`) from a to b. */
		void flatLine(final Vec3 a, final Vec3 b, final Vec3 normal, final double width, final int rgb, final float alpha) {
			final Vec3 along = b.subtract(a);
			Vec3 side = along.cross(normal);
			if (side.lengthSqr() < 1.0E-9) {
				return;
			}
			side = side.normalize().scale(width / 2.0);
			// (a little past each end, so joined lines meet)
			final Vec3 ext = along.normalize().scale(width / 2.0);
			final Vec3 a2 = a.subtract(ext);
			final Vec3 b2 = b.add(ext);
			this.quad(a2.x - side.x, a2.y - side.y, a2.z - side.z, b2.x - side.x, b2.y - side.y, b2.z - side.z,
				b2.x + side.x, b2.y + side.y, b2.z + side.z, a2.x + side.x, a2.y + side.y, a2.z + side.z, rgb, alpha, alpha, alpha, alpha);
		}

		/** Right and up, for something at (x, y, z) facing the camera. */
		private Vec3[] facing(final double x, final double y, final double z) {
			Vec3 forward = new Vec3(x - this.ex, y - this.ey, z - this.ez);
			if (forward.lengthSqr() < 1.0E-8) {
				forward = new Vec3(0, 0, 1);
			}
			forward = forward.normalize();
			Vec3 right = forward.cross(new Vec3(0, 1, 0));
			if (right.lengthSqr() < 1.0E-6) {
				right = new Vec3(1, 0, 0);
			}
			right = right.normalize();
			final Vec3 up = right.cross(forward).normalize();
			return new Vec3[] {right, up};
		}
	}
}
