package nanotechbody.client.voxel;

import nanotechbody.NanoMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.client.look.Glow;
import nanotechbody.client.look.NaniteArmor;
import nanotechbody.client.look.Pixels;
import nanotechbody.client.look.SuitLook;
import nanotechbody.client.mixin.ModelPartAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Suited up. The suit is built around whatever armor you wear: every armor slot you leave empty gets a nanite
 * piece (the same shape as real armor, see {@link NaniteArmor}), and the nanites add what real armor leaves
 * open: a mask over your face (a dark faceplate with two glowing eye slits) and gauntlets from the elbows
 * down. Your skin's outer layers (hat, jacket, sleeves, trouser legs) fold away under it all.
 *
 * Going on, it ripples out from the chest: the nanite pieces grow into place a cube at a time, with a flash
 * of light, and the face and forearms flip over into plates. Coming off, it lets go the same way.
 *
 * Three kinds of drawing, each told apart by {@link Frame}:
 *  - the skin: the normal cube pass leaves out the cubes that are mask or gauntlet now ({@link #active} tells
 *    it which), and the plates are drawn in a pass of their own (plain tiles, given their colors), then their light
 *  - a nanite armor piece: its cubes grow into place as the ripple passes, and its light lines glow
 *  - real armor: drawn as it always is
 */
public final class SuitRenderer {
	private SuitRenderer() {
	}

	/** How fast the change runs out from the chest (blocks a second), and how long each cube takes to change. */
	private static final float RIPPLE_SPEED = 1.7F;
	private static final float FLIP_TIME = 0.2F;
	/** (1.21.0) Once formed, a wave of light runs out over the suit from the chest: how fast (blocks a second), how wide, how long. */
	private static final float WAVE_SPEED = 1.7F;
	private static final float WAVE_WIDTH = 0.2F;
	private static final float WAVE_TIME = 0.9F;
	/** First person (just your arm): the whole arm changes over this long. */
	private static final float ARM_TIME = 0.35F;
	/** Plates sit a hair apart, so the machined tiles still read as separate plates. */
	private static final float PLATE_FILL = 0.97F;
	/** Where the elbow is, in the arm's own pixels: below it, the gauntlet (real armor's sleeves stop about here). */
	private static final float ELBOW = 3.0F;
	/** The wrist: a band of light around each gauntlet. */
	private static final float WRIST = 6.5F;

	/** What a part does when suiting up. */
	static final int UNTOUCHED = 0;
	static final int OVERLAY = 2;
	static final int ARMOR = 3;
	static final int MASK = 4;
	static final int GAUNTLET = 5;
	static final int WHOLE = 6;
	/** The mask set to eye slits only (see Looks.MASK_EYES): just the slits are plates, the face shows round them. */
	static final int EYES = 7;

	private static final int FACEPLATE = 0xFF20242C;
	private static final int VISOR = 0xFF0C1C24;
	private static final int GAUNTLET_BASE = 0xFF3A404A;
	private static final int GAUNTLET_EDGE = 0xFF626C7A;
	private static final int GAUNTLET_SEAM = 0xFF21252C;

	/** The suit of the model being drawn right now (set around a draw), or null. */
	static @Nullable Frame active;

	/** One player's suit for one draw: how far along the change is, and which parts do what. */
	public static final class Frame {
		final SuitLook.Pose pose;
		final Set<ModelPart> overlays;
		final @Nullable ModelPart head;
		final Set<ModelPart> arms;
		final boolean uniform;
		/** A nanite armor piece (its texture tells which of its cubes glow). */
		final boolean armor;
		final @Nullable Identifier texture;
		/** A nanite armor piece's model (to tell which piece a part belongs to), or null. */
		@Nullable PlayerModel model;
		/** Which pieces carry suit enchantments (bits from SuitRules.bit): those shimmer violet, the way enchanted armor glints. */
		int glint;
		/** Just soaked an enchanted book in: the whole suit flashes violet (0 to 1). */
		float flash;
		/** The suit's colors (SuitColors, packed): the plates' and the lights'. */
		int colors;
		/** The player's look (Looks, packed): the suit's style, the mask, the nanites' shape. */
		int looks;
		private float chestX;
		private float chestY;
		private float chestZ;
		/** Model blocks per camera-space unit, as a normal-sized player in the world (1 there). */
		private float perBlock = 1.0F;

		Frame(final SuitLook.Pose pose, final Set<ModelPart> overlays, final @Nullable ModelPart head, final Set<ModelPart> arms,
			final boolean uniform, final boolean armor, final @Nullable Identifier texture) {
			this.pose = pose;
			this.overlays = overlays;
			this.head = head;
			this.arms = arms;
			this.uniform = uniform;
			this.armor = armor;
			this.texture = texture;
		}

		/**
		 * Where the chest is (camera space), from the model's own placement: the ripple starts there. Also how big the
		 * model is drawn, so the ripple takes the same time on a player in the world as on the one in your inventory
		 * screen (drawn many times bigger, which used to leave its nanite armor waiting for a ripple that never came).
		 */
		void place(final PoseStack.Pose root) {
			final Vector3f chest = root.pose().transformPosition(0.0F, 4.0F / 16.0F, -2.0F / 16.0F, new Vector3f());
			this.chestX = chest.x;
			this.chestY = chest.y;
			this.chestZ = chest.z;
			final float size = root.pose().transformDirection(0.0F, 1.0F, 0.0F, new Vector3f()).length();
			this.perBlock = size > 1.0E-4F ? 0.9375F / size : 1.0F;
		}

		/** How far this cube (camera space) has changed: 0 not yet, 1 done. */
		float progress(final float wx, final float wy, final float wz) {
			float done;
			if (this.uniform) {
				done = smooth(this.pose.seconds() / ARM_TIME);
			} else {
				final float dx = wx - this.chestX;
				final float dy = wy - this.chestY;
				final float dz = wz - this.chestZ;
				final float arrive = (float) Math.sqrt(dx * dx + dy * dy + dz * dz) * this.perBlock / RIPPLE_SPEED;
				done = smooth((this.pose.seconds() - arrive) / FLIP_TIME);
			}
			return this.pose.on() ? done : 1.0F - done;
		}

		/** (1.17.0) A worn piece's sleeve: -1 the right (its outside toward -x), 1 the left, 0 not a sleeve. */
		int arm(final ModelPart part) {
			final PlayerModel model = this.model;
			if (!this.armor || model == null) {
				return 0;
			}
			return part == model.rightArm ? -1 : part == model.leftArm ? 1 : 0;
		}

		/** Which of the suit's pieces a part of a nanite armor piece's model is part of (a bit from SuitRules.bit; 0: none). */
		int piece(final ModelPart part) {
			final PlayerModel model = this.model;
			if (model == null) {
				return 0;
			}
			final boolean leggings = this.texture != null && this.texture.getPath().contains("humanoid_leggings");
			if (part == model.head || part == model.hat) {
				return 1;
			}
			if (part == model.body || part == model.rightArm || part == model.leftArm) {
				return leggings ? 4 : 2;
			}
			if (part == model.rightLeg || part == model.leftLeg) {
				return leggings ? 4 : 8;
			}
			return 0;
		}

		/** What this part does when suiting up. */
		int role(final ModelPart part) {
			if (this.armor) {
				return ARMOR;
			}
			if (this.overlays.contains(part)) {
				return OVERLAY;
			}
			if (this.uniform) {
				return WHOLE;
			}
			if (part == this.head) {
				return nanotechbody.form.Looks.mask(this.looks) == nanotechbody.form.Looks.MASK_EYES ? EYES : MASK;
			}
			return this.arms.contains(part) ? GAUNTLET : UNTOUCHED;
		}

		/** The suit's style (Looks.SLEEK, HEAVY, SCALES, SYMBIOTE). */
		/** (1.20.0) The mask's eyes (Looks.EYES_...). */
		public int eyes() {
			return nanotechbody.form.Looks.eyes(this.looks);
		}

		/** (1.20.0) The chest light (Looks.CHEST_...). */
		public int chest() {
			return nanotechbody.form.Looks.chest(this.looks);
		}

		public int style() {
			return nanotechbody.form.Looks.style(this.looks);
		}

		/** The plain tiles the plates are drawn with: cut to the nanites' shape, shaded in the suit's style. */
		public int plateTiles() {
			return nanotechbody.client.look.TileTextures.variant(nanotechbody.form.Looks.shape(this.looks), this.style(), false);
		}
	}

	/**
	 * The suit to draw for this model: the skin's (the mask, gauntlets and folding layers), a nanite armor piece's,
	 * or none (real armor, a trim, or not suited).
	 *
	 * @param skinPass whether this is the body's own skin (armor passes are drawn on the armor's own models)
	 */
	public static @Nullable Frame frame(final Model model, final Object state, final @Nullable Identifier texture, final boolean skinPass) {
		if (!(model instanceof PlayerModel player) || !(state instanceof FabricRenderState data)) {
			return null;
		}
		final SuitLook.Pose pose = data.getData(CloudRegistry.SUIT);
		if (pose == null || !pose.any()) {
			return null;
		}
		if (!skinPass) {
			if (!NaniteArmor.isNanite(texture)) {
				return null;
			}
			final Frame armor = new Frame(pose, Set.of(), null, Set.of(), false, true, texture);
			armor.model = player;
			final Integer glint = data.getData(CloudRegistry.SUIT_GLINT);
			armor.glint = glint != null ? glint : 0;
			final Float flash = data.getData(CloudRegistry.SUIT_FLASH);
			armor.flash = flash != null ? flash : 0.0F;
			armor.colors = colors(data);
			armor.looks = looks(data);
			return armor;
		}
		final int looks = looks(data);
		final int mask = nanotechbody.form.Looks.mask(looks);
		// the mask hidden (it still works) or just its eye slits: the face shows, and so does the hat layer over it
		final Set<ModelPart> folding = mask == nanotechbody.form.Looks.MASK_SHOWN
			? Set.of(player.hat, player.jacket, player.leftSleeve, player.rightSleeve, player.leftPants, player.rightPants)
			: Set.of(player.jacket, player.leftSleeve, player.rightSleeve, player.leftPants, player.rightPants);
		final Frame skin = new Frame(pose, folding, mask == nanotechbody.form.Looks.MASK_HIDDEN ? null : player.head,
			Set.of(player.rightArm, player.leftArm), false, false, texture);
		skin.colors = colors(data);
		skin.looks = looks;
		return skin;
	}

	private static int colors(final FabricRenderState data) {
		final Integer colors = data.getData(CloudRegistry.SUIT_COLORS);
		return colors != null ? colors : 0;
	}

	private static int looks(final FabricRenderState data) {
		final Integer looks = data.getData(CloudRegistry.LOOKS);
		return looks != null ? looks : 0;
	}

	/** Your own arm in first person (no ripple: the whole arm turns into a gauntlet together). */
	public static @Nullable Frame arm(final PlayerModel model, final SuitLook.Pose pose, final @Nullable Identifier skin) {
		if (!pose.any()) {
			return null;
		}
		final Frame frame = new Frame(pose, Set.of(model.leftSleeve, model.rightSleeve), null, Set.of(), true, false, skin);
		final net.minecraft.client.player.LocalPlayer self = net.minecraft.client.Minecraft.getInstance().player;
		frame.colors = self != null ? nanotechbody.form.SuitColors.of(self) : 0;
		frame.looks = self != null ? nanotechbody.form.Looks.of(self) : 0;
		return frame;
	}

	/** Around a normal cube pass: the cubes that are plates now are left out of it. */
	public static void begin(final @Nullable Frame frame, final PoseStack.Pose root) {
		if (frame != null) {
			frame.place(root);
		}
		active = frame;
	}

	public static void end() {
		active = null;
	}

	/**
	 * Is this cube (in its part's own pixels) part of the mask or a gauntlet? ({@code fine}: one cube per pixel; the eye
	 * slits only show at that detail.)
	 */
	private static boolean plated(final Frame frame, final int role, final float x, final float y, final float z, final float[] box,
		final boolean fine) {
		return role == WHOLE || role == MASK && z < box[2] - box[5] + 1.0F || role == GAUNTLET && y > ELBOW
			|| role == EYES && fine && z < box[2] - box[5] + 1.0F && eyes(frame.style(), frame.eyes(), x, y);
	}

	/** A heavy suit's or a symbiote's armor pieces: one solid slab, their cubes all but touching and holding still. */
	static boolean solid(final Frame frame, final int role) {
		final int style = frame.style();
		return role == ARMOR && (style == nanotechbody.form.Looks.HEAVY || style == nanotechbody.form.Looks.SYMBIOTE);
	}

	/** The normal pass: how big to draw this cube (0 = leave it out: a plate now, a folded-away layer, or armor not formed yet). */
	static float skinScale(final Frame frame, final int role, final float wx, final float wy, final float wz,
		final float x, final float y, final float z, final float[] box, final boolean fine, final float fill) {
		if (role == UNTOUCHED) {
			return 1.0F;
		}
		if (role == ARMOR) {
			// grows into place, overshooting a little as it lands (a heavy suit's or a symbiote's cubes close up, all
			// but touching: one solid slab of plate, one smooth skin; {@code fill} is the usual share before any
			// sizing, so the lights still sit proud of the plates, and a giant's suit stays spread out)
			final float p = frame.progress(wx, wy, wz);
			// (the lights' picture is drawn 3% bigger, see EquipmentLayerRendererMixin: they end up 4% proud of the plates)
			final float target = NaniteArmor.isLights(frame.texture) ? 0.995F : 0.985F;
			final float solid = solid(frame, role) && fill > 0.0F ? Math.max(1.0F, target / fill) : 1.0F;
			return p <= 0.02F ? 0.0F : p * (1.0F + 0.25F * Mth.sin(p * Mth.PI)) * solid;
		}
		if (role == OVERLAY) {
			final float p = frame.progress(wx, wy, wz);
			return p >= 0.98F ? 0.0F : 1.0F - p;
		}
		if (!plated(frame, role, x, y, z, box, fine)) {
			return 1.0F;
		}
		// swells a little as the change reaches it, then flips over to a plate
		final float p = frame.progress(wx, wy, wz);
		return p >= 0.5F ? 0.0F : 1.0F + 0.35F * Mth.sin(p * Mth.PI);
	}

	// ------------------------------------------------------------------ the plates (mask and gauntlets)

	public static void renderPlates(
		final ModelPart root, final PoseStack.Pose pose, final VertexConsumer buffer, final int light, final int overlay,
		final Frame frame, final VoxelLevels.Detail detail, final boolean tiled
	) {
		frame.place(pose);
		final PoseStack poseStack = new PoseStack();
		poseStack.last().set(pose);
		platePart(root, poseStack, buffer, light, overlay, frame, detail, tiled);
	}

	/** Your first-person arm's plates. */
	public static void renderPlatesPart(
		final ModelPart part, final PoseStack poseStack, final VertexConsumer buffer, final int light, final int overlay,
		final Frame frame, final VoxelLevels.Detail detail, final boolean tiled
	) {
		platePart(part, poseStack, buffer, light, overlay, frame, detail, tiled);
	}

	private static void platePart(
		final ModelPart part, final PoseStack poseStack, final VertexConsumer buffer, final int light, final int overlay,
		final Frame frame, final VoxelLevels.Detail detail, final boolean tiled
	) {
		if (!part.visible || VoxelStretch.stretches(part)) {
			return; // (a stretched grapple arm draws only its own cubes)
		}
		final ModelPartAccessor access = (ModelPartAccessor) (Object) part;
		final List<ModelPart.Cube> cubes = access.nanotech$getCubes();
		final Map<String, ModelPart> children = access.nanotech$getChildren();
		poseStack.pushPose();
		part.translateAndRotate(poseStack);
		final int role = frame.role(part);
		if (!part.skipDraw && (role == MASK || role == EYES || role == GAUNTLET || role == WHOLE)) {
			for (ModelPart.Cube cube : cubes) {
				drawPlates(VoxelCube.of(cube, detail.texture(), detail.level()), role, poseStack.last(), buffer, light, overlay, frame, tiled);
			}
		}
		for (ModelPart child : children.values()) {
			platePart(child, poseStack, buffer, light, overlay, frame, detail, tiled);
		}
		poseStack.popPose();
	}

	private static void drawPlates(
		final VoxelCube voxels, final int role, final PoseStack.Pose pose, final VertexConsumer buffer, final int light, final int overlay,
		final Frame frame, final boolean tiled
	) {
		if (voxels.count == 0) {
			return;
		}
		final Matrix4f m = pose.pose();
		final float xx = m.m00() / 16.0F, xy = m.m01() / 16.0F, xz = m.m02() / 16.0F;
		final float yx = m.m10() / 16.0F, yy = m.m11() / 16.0F, yz = m.m12() / 16.0F;
		final float zx = m.m20() / 16.0F, zy = m.m21() / 16.0F, zz = m.m22() / 16.0F;
		final float tx = m.m30(), ty = m.m31(), tz = m.m32();
		final float[] normals = new float[18];
		final Vector3f scratch = new Vector3f();
		for (int face = 0; face < 6; face++) {
			pose.transformNormal(FACE_NORMALS[face][0], FACE_NORMALS[face][1], FACE_NORMALS[face][2], scratch);
			normals[face * 3] = scratch.x();
			normals[face * 3 + 1] = scratch.y();
			normals[face * 3 + 2] = scratch.z();
		}
		final boolean upsideDown = m.m11() > 0.0F;
		final float half = tiled ? 0.5F : 0.0F;
		final float[] data = voxels.data;
		final float[] box = voxels.box;
		final boolean fine = voxels.merge == 1;
		final float[] corners = new float[24];
		for (int n = 0; n < voxels.count; n++) {
			final int o = n * VoxelCube.STRIDE;
			final float cx = data[o];
			final float cy = data[o + 1];
			final float cz = data[o + 2];
			if (!plated(frame, role, cx, cy, cz, box, fine)) {
				continue;
			}
			final float wx = xx * cx + yx * cy + zx * cz + tx;
			final float wy = xy * cx + yy * cy + zy * cz + ty;
			final float wz = xz * cx + yz * cy + zz * cz + tz;
			final float p = frame.progress(wx, wy, wz);
			if (p < 0.5F) {
				continue;
			}
			final float grow = PLATE_FILL * (1.0F + 0.35F * Mth.sin(p * Mth.PI));
			final int style = frame.style();
			final int color;
			if (role == EYES) {
				color = visorColor(frame.colors, style);
			} else if (role == MASK) {
				color = fine && eyes(style, frame.eyes(), cx, cy) ? visorColor(frame.colors, style) : plate(frame.colors, FACEPLATE, 0.33F, style);
			} else if (cy > box[1] + box[4] - 1.0F) {
				color = plate(frame.colors, GAUNTLET_SEAM, 0.35F, style); // the palm and knuckles
			} else if (Math.abs(cy - WRIST) < 0.5F) {
				color = plate(frame.colors, GAUNTLET_SEAM, 0.35F, style);
			} else {
				color = edge(cx, cy, cz, box) ? plate(frame.colors, GAUNTLET_EDGE, 1.0F, style) : plate(frame.colors, GAUNTLET_BASE, 0.6F, style);
			}
			final float hx = data[o + VoxelCube.HALF] * grow;
			final float hy = data[o + VoxelCube.HALF + 1] * grow;
			final float hz = data[o + VoxelCube.HALF + 2] * grow;
			final float ex = xx * hx, ey = xy * hx, ez = xz * hx;
			final float fx = yx * hy, fy = yy * hy, fz = yz * hy;
			final float gx = zx * hz, gy = zy * hz, gz = zz * hz;
			for (int corner = 0; corner < 8; corner++) {
				final float sx = (corner & 1) != 0 ? 1.0F : -1.0F;
				final float sy = (corner & 2) != 0 ? 1.0F : -1.0F;
				final float sz = (corner & 4) != 0 ? 1.0F : -1.0F;
				corners[corner * 3] = wx + sx * ex + sy * fx + sz * gx;
				corners[corner * 3 + 1] = wy + sx * ey + sy * fy + sz * gy;
				corners[corner * 3 + 2] = wz + sx * ez + sy * fz + sz * gz;
			}
			final int mask = (int) data[o + VoxelCube.FACES];
			for (int face = 0; face < 6; face++) {
				if ((mask & (1 << face)) == 0) {
					continue;
				}
				final int[] faceCorners = FACE_CORNERS[face];
				for (int k = 0; k < 4; k++) {
					final int corner = faceCorners[k];
					final float u = half > 0.0F ? (k == 0 || k == 3 ? 0.5F - half : 0.5F + half) : 0.5F;
					final float v = half > 0.0F ? ((k < 2) != upsideDown ? 0.5F - half : 0.5F + half) : 0.5F;
					buffer.addVertex(corners[corner * 3], corners[corner * 3 + 1], corners[corner * 3 + 2], color, u, v, overlay, light,
						normals[face * 3], normals[face * 3 + 1], normals[face * 3 + 2]);
				}
			}
		}
	}

	/**
	 * A plate's color: the suit's own shade, or that shade of the player's plate color ({@code level}: how bright the
	 * shade is next to the plates' brightest edges, the way the armor pieces' gray picture is painted).
	 */
	/** (1.21.0) The suit's plates as the nanite cape takes them (RGB): dark like a gauntlet's, or its plates' color. */
	public static int capeColor(final int colors, final int style) {
		return plate(colors, GAUNTLET_BASE, 0.6F, style) & 0xFFFFFF;
	}

	private static int plate(final int colors, final int own, final float level, final int style) {
		final int index = nanotechbody.form.SuitColors.plates(colors);
		if (style == nanotechbody.form.Looks.SYMBIOTE) {
			// near black, with only a hint of the plates' color
			return index == 0 ? 0xFF101217 : 0xFF000000 | times(nanotechbody.form.SuitColors.plateTint(index), 0.16F);
		}
		final int rgb = index == 0 ? own & 0xFFFFFF : times(nanotechbody.form.SuitColors.plateTint(index), level);
		return 0xFF000000 | (style == nanotechbody.form.Looks.HEAVY ? times(rgb, 0.82F) : rgb);
	}

	/** Under the eye slits' light: a dark shade of the lights' color (a symbiote's big eyes: white). */
	private static int visorColor(final int colors, final int style) {
		if (style == nanotechbody.form.Looks.SYMBIOTE) {
			return 0xFFE8ECF0;
		}
		final int index = nanotechbody.form.SuitColors.lights(colors);
		return index == 0 ? VISOR : 0xFF000000 | times(nanotechbody.form.SuitColors.lightColor(index), 0.2F);
	}

	/** The lights' color: the suit's (a symbiote's, unless picked: a soft white). */
	private static int lightRgb(final int colors, final int style) {
		final int index = nanotechbody.form.SuitColors.lights(colors);
		if (style == nanotechbody.form.Looks.SYMBIOTE && index == 0) {
			return 0xFFFFFF;
		}
		return nanotechbody.form.SuitColors.lightColor(index);
	}

	/** How bright the suit's lights are for its style: a heavy suit's dimmer, a symbiote's dim. */
	private static float lightLevel(final int style) {
		return style == nanotechbody.form.Looks.HEAVY ? 0.72F : style == nanotechbody.form.Looks.SYMBIOTE ? 0.5F : 1.0F;
	}

	/**
	 * On the faceplate: the eyes (the slits, or a symbiote's big slanting ones; 1.20.0: or the ones picked on the Look page,
	 * whatever the style). {@code x} across the face from its middle, {@code y} up from the chin (pixels, negative).
	 */
	private static boolean eyes(final int style, final int shape, final float x, final float y) {
		final float ax = Math.abs(x);
		switch (shape) {
			case nanotechbody.form.Looks.EYES_ROUND -> {
				// big eyes: 2 across, 2 high
				return ax > 1.0F && ax < 3.0F && y > -4.0F && y < -2.0F;
			}
			case nanotechbody.form.Looks.EYES_BAND -> {
				return Math.abs(y + 3.5F) < 0.5F && ax < 3.6F;
			}
			case nanotechbody.form.Looks.EYES_ANGRY -> {
				// the inner corners low, the outer ones high
				return ax > 0.8F && ax < 3.3F && Math.abs(y - (-3.4F - 0.55F * (ax - 1.0F))) < 0.55F;
			}
			case nanotechbody.form.Looks.EYES_T -> {
				return Math.abs(y + 3.5F) < 0.5F && ax < 3.6F || ax < 0.6F && y > -3.5F && y < -1.0F;
			}
			default -> {
			}
		}
		if (style != nanotechbody.form.Looks.SYMBIOTE) {
			return visor(x, y);
		}
		if (Math.abs(y + 4.5F) < 0.5F) {
			return ax > 2.0F; // the outer corners sweep up
		}
		if (Math.abs(y + 3.5F) < 0.5F) {
			return ax > 1.0F;
		}
		return Math.abs(y + 2.5F) < 0.5F && ax > 1.0F && ax < 3.0F;
	}

	private static int times(final int rgb, final float by) {
		final int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * by));
		final int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * by));
		final int b = Math.min(255, Math.round((rgb & 0xFF) * by));
		return r << 16 | g << 8 | b;
	}

	/** On the faceplate: the two eye slits (where a skin's eyes are). */
	private static boolean visor(final float x, final float y) {
		final float ax = Math.abs(x);
		return Math.abs(y + 3.5F) < 0.5F && ax > 1.0F && ax < 3.0F;
	}

	// ------------------------------------------------------------------ the light

	/** The skin's light (the eye slits, the wrist bands, the flash of the change), or a nanite armor piece's (its light lines). */
	public static void renderGlow(final ModelPart root, final PoseStack.Pose pose, final VertexConsumer buffer, final Frame frame,
		final VoxelLevels.Detail detail, final float time) {
		frame.place(pose);
		final PoseStack poseStack = new PoseStack();
		poseStack.last().set(pose);
		glowPart(root, poseStack, buffer, frame, detail, time);
	}

	public static void renderGlowPart(final ModelPart part, final PoseStack poseStack, final VertexConsumer buffer, final Frame frame,
		final VoxelLevels.Detail detail, final float time) {
		glowPart(part, poseStack, buffer, frame, detail, time);
	}

	private static void glowPart(final ModelPart part, final PoseStack poseStack, final VertexConsumer buffer, final Frame frame,
		final VoxelLevels.Detail detail, final float time) {
		if (!part.visible || VoxelStretch.stretches(part)) {
			return; // (a stretched grapple arm draws only its own cubes)
		}
		final ModelPartAccessor access = (ModelPartAccessor) (Object) part;
		poseStack.pushPose();
		part.translateAndRotate(poseStack);
		final int role = frame.role(part);
		if (!part.skipDraw && (role == MASK || role == EYES || role == GAUNTLET || role == WHOLE || role == ARMOR)) {
			final boolean glint = role == ARMOR && (frame.glint & frame.piece(part)) != 0;
			final int arm = frame.arm(part);
			for (ModelPart.Cube cube : access.nanotech$getCubes()) {
				glowCube(VoxelCube.of(cube, detail.texture(), detail.level()), role, poseStack.last(), buffer, frame, time, glint, arm);
			}
		}
		for (ModelPart child : access.nanotech$getChildren().values()) {
			glowPart(child, poseStack, buffer, frame, detail, time);
		}
		poseStack.popPose();
	}

	/**
	 * (1.18.0) This pass draws the soft glow round each steady light instead of the lights themselves (see Glow.halo): from
	 * lights this bright, this many times the light's size across, this strong at its middle.
	 */
	public static boolean halos;
	private static final float HALO_FROM = 0.3F;
	private static final float HALO_SIZE = 3.0F;
	private static final float HALO_STRENGTH = 0.18F;
	/** A face's lights are many and close together: their glows, all together, would fog the face over. */
	private static final float HALO_FACE = 0.4F;
	/** How far toward you a glow floats off its light, as a share of its size. */
	private static final float HALO_LIFT = 0.7F;

	/** An enchanted piece's shimmer: a band of violet light that sweeps slowly up across it (blocks, per tick, band's share). */
	private static final float GLINT_SPACING = 1.5F;
	private static final float GLINT_SPEED = 0.016F;
	private static final float GLINT_BAND = 0.12F;
	private static final float GLINT_STRENGTH = 0.36F;

	private static void glowCube(final VoxelCube voxels, final int role, final PoseStack.Pose pose, final VertexConsumer buffer,
		final Frame frame, final float time, final boolean glint, final int arm) {
		final Matrix4f m = pose.pose();
		final float xx = m.m00() / 16.0F, xy = m.m01() / 16.0F, xz = m.m02() / 16.0F;
		final float yx = m.m10() / 16.0F, yy = m.m11() / 16.0F, yz = m.m12() / 16.0F;
		final float zx = m.m20() / 16.0F, zy = m.m21() / 16.0F, zz = m.m22() / 16.0F;
		final float tx = m.m30(), ty = m.m31(), tz = m.m32();
		final float[] axes = new float[9];
		final float[] shaped = new float[7];
		final float[] data = voxels.data;
		final float[] box = voxels.box;
		final boolean fine = voxels.merge == 1;
		final byte[] lights = role == ARMOR ? lights(voxels, frame.texture, frame.chest(), nanotechbody.form.Looks.pattern(frame.looks)) : null;
		final int style = frame.style();
		final int lightRgb = lightRgb(frame.colors, style);
		// the game's accessibility settings: the shimmer's speed and strength, and soft flashes
		final float glintSpeed = GLINT_SPEED * nanotechbody.client.NanoLook.glintSpeed();
		final float glintStrength = GLINT_STRENGTH * nanotechbody.client.NanoLook.glintStrength();
		final float flashes = nanotechbody.client.NanoLook.flash(1.0F);
		// (1.21.0) once the suit has formed, its lights all come up together in one bright pulse, then settle
		final float since = frame.pose.on() ? frame.pose.seconds() - SuitLook.CHANGE_TIME : -1.0F;
		final float boot = since >= 0.0F && since < 1.0F
			? 1.0F + 1.5F * flashes * (float) Math.exp(-since / 0.3F) * Math.min(1.0F, since / 0.05F) : 1.0F;
		final float level = lightLevel(style) * boot;
		final float pulse = 0.88F + 0.12F * Mth.sin(time * 0.12F);
		for (int n = 0; n < voxels.count; n++) {
			final int o = n * VoxelCube.STRIDE;
			float cx = data[o];
			float cy = data[o + 1];
			float cz = data[o + 2];
			if (role != ARMOR && !plated(frame, role, cx, cy, cz, box, fine)) {
				continue;
			}
			if (role == ARMOR) {
				// (1.17.0) the style's own silhouette, the same as the piece's cubes (see SuitFit.shape)
				SuitFit.shape(style, arm, box, data, o, shaped);
				cx = shaped[0];
				cy = shaped[1];
				cz = shaped[2];
			} else {
				shaped[3] = 1.0F;
				shaped[4] = 1.0F;
				shaped[5] = 1.0F;
			}
			final float wx = xx * cx + yx * cy + zx * cz + tx;
			final float wy = xy * cx + yy * cy + zy * cz + ty;
			final float wz = xz * cx + yz * cy + zz * cz + tz;
			final float p = frame.progress(wx, wy, wz);
			if (p <= 0.0F) {
				continue;
			}
			float strength = 0.0F;
			float hot = 0.0F;
			// (the light it has the whole time it's on: its lines, its eyes, its wrist bands; not flashes or sweeps)
			float steady = 0.0F;
			// the front of the change: a bright flash as each cube flips or lands
			if (p < 0.98F) {
				strength = 0.85F * flashes * Mth.sin(p * Mth.PI);
				hot = 0.5F;
			}
			if (role == ARMOR) {
				final int light = lights != null ? lights[n] : 0;
				if (light == 2) {
					steady = p * pulse * level;
					strength = Math.max(strength, steady);
					hot = 0.9F;
				} else if (light == 1) {
					steady = 0.55F * p * pulse * level;
					strength = Math.max(strength, steady);
					hot = Math.max(hot, 0.3F);
				} else if (light == 3) {
					// (1.22.0) the picked pattern: a little fainter than the suit's own lines, breathing slowly; as bright whatever the
					// style (a heavy suit's or a symbiote's own lights are dimmer), and never dipping under where its soft glow starts
					steady = (0.40F + 0.04F * Mth.sin(time * 0.07F + cy * 0.35F)) * p * pulse * (level / lightLevel(style));
					strength = Math.max(strength, steady);
					hot = Math.max(hot, 0.22F);
				}
			} else if (p >= 0.5F) {
				if ((role == MASK || role == EYES) && fine && eyes(style, frame.eyes(), cx, cy)) {
					steady = 0.95F * p * level;
					strength = Math.max(strength, steady);
					hot = 0.65F;
				} else if (role != MASK && role != EYES && Math.abs(cy - WRIST) < 0.5F) {
					// the wrist band
					steady = 0.4F * p * pulse * level;
					strength = Math.max(strength, steady);
					hot = Math.max(hot, 0.25F);
				}
			}
			float violet = 0.0F;
			if (role == ARMOR && frame.flash > 0.0F && p > 0.5F) {
				// a book just soaked in: every piece lights up violet, then fades
				final float shine = 0.42F * flashes * frame.flash * p;
				if (shine > strength) {
					strength = shine;
					hot = 0.25F;
					violet = 1.0F;
				}
			}
			if (glint && p > 0.5F && glintStrength > 0.0F) {
				// enchanted: a slanting band of violet light passes over the piece every few seconds
				final float phase = (wy + (wx + wz) * 0.35F) * frame.perBlock / GLINT_SPACING - time * glintSpeed;
				final float band = phase - (float) Math.floor(phase);
				if (band < GLINT_BAND) {
					final float shine = glintStrength * Mth.sin(band / GLINT_BAND * Mth.PI) * p;
					if (shine > strength) {
						strength = shine;
						hot = 0.3F;
						violet = 1.0F;
					}
				}
			}
			if (boot > 1.0F && steady > 0.0F) {
				// (1.21.0) the suit's lights coming up together: whiter for the moment
				hot = Math.max(hot, 0.85F * (boot - 1.0F) / 1.5F);
			}
			if (!halos && since >= 0.0F && since < WAVE_TIME && p > 0.95F) {
				// (1.21.0) and once, a wave of light runs out over the whole suit from the chest
				final float dx = wx - frame.chestX;
				final float dy = wy - frame.chestY;
				final float dz = wz - frame.chestZ;
				final float off = Math.abs((float) Math.sqrt(dx * dx + dy * dy + dz * dz) * frame.perBlock - since * WAVE_SPEED);
				if (off < WAVE_WIDTH) {
					final float wave = 0.9F * flashes * (1.0F - off / WAVE_WIDTH) * (1.0F - 0.6F * since / WAVE_TIME);
					if (wave > strength) {
						strength = wave;
						hot = Math.max(hot, 0.55F);
					}
				}
			}
			if (halos) {
				// the soft glow round a steady light, as wide as a few of its cubes (light lines' glows run together into a band),
				// only for a light facing you (one on the far side of the body would glow through it), floated a little toward
				// you off the surface it's on (lying on it, the surface cut it off in a straight line)
				if (steady >= HALO_FROM) {
					final float ox = data[o + VoxelCube.OUTWARD];
					final float oy = data[o + VoxelCube.OUTWARD + 1];
					final float oz = data[o + VoxelCube.OUTWARD + 2];
					final float nx = xx * ox + yx * oy + zx * oz;
					final float ny = xy * ox + yy * oy + zy * oz;
					final float nz = xz * ox + yz * oy + zz * oz;
					final float nLength = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
					final float distance = (float) Math.sqrt(wx * wx + wy * wy + wz * wz);
					if (nLength < 1.0E-6F || distance < 1.0E-3F) {
						continue;
					}
					final float facing = -(nx * wx + ny * wy + nz * wz) / (nLength * distance);
					if (facing <= 0.05F) {
						continue;
					}
					final float size = (float) (Math.sqrt(xx * xx + xy * xy + xz * xz) * data[o + VoxelCube.HALF] * shaped[3]
						+ Math.sqrt(yx * yx + yy * yy + yz * yz) * data[o + VoxelCube.HALF + 1] * shaped[4]
						+ Math.sqrt(zx * zx + zy * zy + zz * zz) * data[o + VoxelCube.HALF + 2] * shaped[5]) * (2.0F / 3.0F);
					final float radius = size * HALO_SIZE;
					final float lift = radius * HALO_LIFT / distance;
					Glow.halo(buffer, wx - wx * lift, wy - wy * lift, wz - wz * lift, radius,
						Glow.color(steady * HALO_STRENGTH * Math.min(1.0F, facing / 0.35F) * (role == MASK || role == EYES ? HALO_FACE : 1.0F), hot * 0.4F,
							0.0F, lightRgb));
				}
				continue;
			}
			if (strength < 0.02F) {
				continue;
			}
			final float grow = 1.06F;
			final float hx = data[o + VoxelCube.HALF] * grow * shaped[3];
			final float hy = data[o + VoxelCube.HALF + 1] * grow * shaped[4];
			final float hz = data[o + VoxelCube.HALF + 2] * grow * shaped[5];
			axes[0] = xx * hx; axes[1] = xy * hx; axes[2] = xz * hx;
			axes[3] = yx * hy; axes[4] = yy * hy; axes[5] = yz * hy;
			axes[6] = zx * hz; axes[7] = zy * hz; axes[8] = zz * hz;
			Glow.box(buffer, wx, wy, wz, axes, Glow.color(strength, hot, violet, lightRgb));
		}
	}


	/** On an edge of its box (at the outside of two of its three directions). */
	private static boolean edge(final float x, final float y, final float z, final float[] box) {
		int out = 0;
		if (Math.abs(x - box[0]) > box[3] - 1.0F) {
			out++;
		}
		if (Math.abs(y - box[1]) > box[4] - 1.0F) {
			out++;
		}
		if (Math.abs(z - box[2]) > box[5] - 1.0F) {
			out++;
		}
		return out >= 2;
	}

	// ------------------------------------------------------------------ which armor cubes are lights

	private static final Map<VoxelCube, byte[]> LIGHTS = Collections.synchronizedMap(new WeakHashMap<>());
	/** (1.20.0) The same with the chest light picked on the Look page, one map per choice (but the usual). */
	@SuppressWarnings("unchecked")
	private static final Map<VoxelCube, byte[]>[] CHEST_LIGHTS = new Map[nanotechbody.form.Looks.CHESTS * nanotechbody.form.Looks.PATTERNS];

	static {
		for (int i = 0; i < CHEST_LIGHTS.length; i++) {
			CHEST_LIGHTS[i] = Collections.synchronizedMap(new WeakHashMap<>());
		}
	}

	/**
	 * (1.20.0) A nanite armor piece's lights with the chest light picked on the Look page: on the chestplate's front, the 6 by 6
	 * pixels round the usual little core take the picked shape (a ring, a triangle, a star, a bar) or go dark.
	 */
	private static byte @Nullable [] lights(final VoxelCube voxels, final @Nullable Identifier texture, final int chest, final int pattern) {
		final byte[] usual = lights(voxels, texture);
		if (usual == null || texture == null) {
			return usual;
		}
		final boolean body = texture.getPath().contains("/humanoid/");
		final boolean legs = texture.getPath().contains("humanoid_leggings");
		if ((chest == nanotechbody.form.Looks.CHEST_CORE || !body) && (pattern == nanotechbody.form.Looks.PATTERN_NONE || !body && !legs)) {
			return usual;
		}
		return CHEST_LIGHTS[chest * nanotechbody.form.Looks.PATTERNS + pattern].computeIfAbsent(voxels, v -> {
			final byte[] out = usual.clone();
			if (pattern != nanotechbody.form.Looks.PATTERN_NONE && (body || legs)) {
				// (1.22.0) the pattern: lines of the suit's light across its plates, where the picture has no light of its own
				for (int n = 0; n < v.count; n++) {
					if (out[n] != 0) {
						continue;
					}
					final int o = n * VoxelCube.STRIDE;
					final int faces = (int) v.data[o + VoxelCube.FACES];
					for (int face = 0; face < 6; face++) {
						if ((faces & (1 << face)) == 0) {
							continue;
						}
						final int px = (int) Math.floor(v.data[o + VoxelCube.UV + face * 2] * 64.0F);
						final int py = (int) Math.floor(v.data[o + VoxelCube.UV + face * 2 + 1] * 32.0F);
						// (not on the helmet: the top half of the picture)
						if (py >= 16 && onPattern(pattern, px, py)) {
							out[n] = 3;
						}
						break;
					}
				}
			}
			if (chest == nanotechbody.form.Looks.CHEST_CORE || !body) {
				return out;
			}
			for (int n = 0; n < v.count; n++) {
				final int o = n * VoxelCube.STRIDE;
				final int faces = (int) v.data[o + VoxelCube.FACES];
				for (int face = 0; face < 6; face++) {
					if ((faces & (1 << face)) == 0) {
						continue;
					}
					// (the chestplate's front, in its 64 by 32 picture: 20..28 across, 20..32 down; the core sits round 24, 24)
					final float px = (float) Math.floor(v.data[o + VoxelCube.UV + face * 2] * 64.0F) + 0.5F;
					final float py = (float) Math.floor(v.data[o + VoxelCube.UV + face * 2 + 1] * 32.0F) + 0.5F;
					if (px < 20.0F || px >= 28.0F || py < 20.0F || py >= 32.0F) {
						continue;
					}
					final float dx = Math.abs(px - 24.0F);
					final float dy = py - 24.0F;
					if (dx < 3.0F && Math.abs(dy) < 3.0F) {
						out[n] = (byte) (chestShape(chest, dx, dy) ? 2 : 0);
					}
					break;
				}
			}
			return out;
		});
	}

	/**
	 * (1.22.0) Is this pixel of an armor piece's picture (64 by 32: legs, body and arms side by side, each face 12 pixels tall) on the
	 * picked pattern? Worked out on each face: across it (from its left edge) and down it (from the top). Stripes: a band every 4
	 * rows, all the way round; chevrons: Vs pointing down, every 6 rows; circuits: a trace down each face that steps across at row 5
	 * (two on a wide face, mirrored, joined at row 8), like a circuit board's.
	 */
	static boolean onPattern(final int pattern, final int px, final int py) {
		if (py < 20 || py >= 32 || px < 0 || px >= 56) {
			return false;
		}
		final int fy = py - 20;
		// which face: legs 0..16 and arms 40..56 are four faces 4 wide; the body 16..40 is a side 4, the front 8, a side 4, the back 8
		final int start;
		final int wide;
		if (px >= 16 && px < 40) {
			final int b = px - 16;
			start = b < 4 ? 16 : b < 12 ? 20 : b < 16 ? 28 : 32;
			wide = b < 4 || b >= 12 && b < 16 ? 4 : 8;
		} else {
			start = px - Math.floorMod(px, 4);
			wide = 4;
		}
		final int fx = px - start;
		return switch (pattern) {
			case nanotechbody.form.Looks.PATTERN_STRIPES -> fy % 4 == 1;
			case nanotechbody.form.Looks.PATTERN_CHEVRONS -> {
				// (from the face's middle: the point of each V there, its arms rising to the edges)
				final int d = (int) (Math.abs(fx - (wide - 1) / 2.0F) - 0.5F);
				yield (fy + d) % 6 == 5;
			}
			case nanotechbody.form.Looks.PATTERN_CIRCUITS -> {
				if (fy < 1 || fy > 10) {
					yield false;
				}
				// a trace down the face that steps across one at row 5 (on a wide face, two, mirrored, joined at row 8)
				final int left = Math.min(fx, wide - 1 - fx);
				final boolean mirrored = wide >= 8 && fx >= wide / 2;
				final int across = wide >= 8 ? left : fx;
				final boolean trace = fy <= 4 ? across == 1 : fy == 5 ? across == 1 || across == 2 : across == 2;
				final boolean bus = wide >= 8 && fy == 8 && left >= 2;
				yield trace && (wide >= 8 || !mirrored) || bus;
			}
			default -> false;
		};
	}

	/** Is this pixel (from the chest light's middle: across, down) lit in the picked chest light? */
	private static boolean chestShape(final int chest, final float dx, final float dy) {
		final float ady = Math.abs(dy);
		return switch (chest) {
			case nanotechbody.form.Looks.CHEST_RING -> {
				final float r = (float) Math.sqrt(dx * dx + dy * dy);
				yield r > 1.6F && r < 2.9F;
			}
			case nanotechbody.form.Looks.CHEST_TRIANGLE -> dy <= 1.5F && dx <= 0.5F + (dy + 2.5F) * 0.55F;
			case nanotechbody.form.Looks.CHEST_STAR -> dx <= 0.5F && ady <= 2.5F || ady <= 0.5F && dx <= 2.5F || dx <= 1.5F && ady <= 1.5F && dx + ady <= 2.0F;
			case nanotechbody.form.Looks.CHEST_BAR -> ady <= 0.5F && dx <= 2.5F;
			default -> false;
		};
	}
	private static final Map<Identifier, Pixels.@Nullable Image> PICTURES = new HashMap<>();

	/** For each cube of a nanite armor piece: 2 for its brightest light (the chest's core), 1 for a light line, 0 for none. */
	private static byte @Nullable [] lights(final VoxelCube voxels, final @Nullable Identifier texture) {
		if (texture == null) {
			return null;
		}
		final boolean lightsPicture = NaniteArmor.isLights(texture);
		return LIGHTS.computeIfAbsent(voxels, v -> {
			final Pixels.Image image = PICTURES.computeIfAbsent(texture, Pixels::read);
			final byte[] out = new byte[v.count];
			if (image == null) {
				return out;
			}
			for (int n = 0; n < v.count; n++) {
				final int o = n * VoxelCube.STRIDE;
				final int faces = (int) v.data[o + VoxelCube.FACES];
				for (int face = 0; face < 6; face++) {
					if ((faces & (1 << face)) == 0) {
						continue;
					}
					final float u = v.data[o + VoxelCube.UV + face * 2];
					final float w = v.data[o + VoxelCube.UV + face * 2 + 1];
					final int argb = image.at(NanoMath.clamp((int) (u * image.width()), 0, image.width() - 1),
						NanoMath.clamp((int) (w * image.height()), 0, image.height() - 1));
					out[n] = (byte) Math.max(out[n], NaniteArmor.light(argb, lightsPicture));
				}
			}
			return out;
		});
	}

	/** Forgets what it read off pictures (a skin or resource pack can change between worlds). */
	public static void clear() {
		LIGHTS.clear();
		for (Map<VoxelCube, byte[]> map : CHEST_LIGHTS) {
			map.clear();
		}
		PICTURES.clear();
	}

	private static float smooth(final float x) {
		if (x <= 0.0F) {
			return 0.0F;
		}
		if (x >= 1.0F) {
			return 1.0F;
		}
		return x * x * (3.0F - 2.0F * x);
	}

	private static final int[][] FACE_CORNERS = {
		{0, 4, 6, 2}, {5, 1, 3, 7}, {5, 4, 0, 1}, {3, 2, 6, 7}, {1, 0, 2, 3}, {4, 5, 7, 6}
	};
	private static final float[][] FACE_NORMALS = {
		{-1.0F, 0.0F, 0.0F}, {1.0F, 0.0F, 0.0F}, {0.0F, -1.0F, 0.0F}, {0.0F, 1.0F, 0.0F}, {0.0F, 0.0F, -1.0F}, {0.0F, 0.0F, 1.0F}
	};
}
