package nanotechbody.client.seed;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import nanotechbody.NanotechBody;
import nanotechbody.bloom.LatticeBlock;
import nanotechbody.bloom.LatticePart;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.look.Glow;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * (1.33.0) Lattice takes a part in (a repeater, a comparator, a torch, an observer, a copper bulb): it comes apart in front
 * of the lattice, on the side you put it in from, the lattice's own nanites reach out for it from the corners of that side,
 * and its cubes stream in one after the other to where they belong, the loose cubes you see in there afterwards. While it's
 * on, this game (only this one) shows the plain lattice it was. The cubes are read from the block's own model, so they end
 * up exactly on it; how they move is the same on Bedrock Edition.
 */
public final class LatticeTakeIn {
	private LatticeTakeIn() {
	}

	/** The part comes loose; its cubes set off, the front ones first; how long each is on its way; all of it (seconds). */
	private static final float LOOSE = 0.2F;
	private static final float SET_OFF = 0.36F;
	private static final float WAY = 0.32F;
	private static final float ALL = 0.81F;
	/** The real part's back in the world by then: what's drawn here stays a moment longer, until that shows. */
	private static final float OVER = 0.12F;
	/** How far in front of the lattice's middle the part comes apart (pixels). */
	private static final float OUT = 25.0F;
	/** The lattice's nanites: seven from each corner. */
	private static final int ROWS = 4;
	private static final int EACH = 7;
	private static final int[] NANITES = {0xFF5CF2E8, 0xFF96FAF2, 0xFFE8FFFF};
	private static final int FULL_BRIGHT = 0xF000F0;

	/** One of a part's loose cubes: its middle (pixels from the block's), half its size, and each side's picture and piece of it. */
	private record Cube(float x, float y, float z, float half, Identifier[] pictures, float[] uv, boolean glows) {
	}

	/** A part as its model has it: its cubes, the pictures on them, and how the block is turned. */
	private record Part(List<Cube> cubes, List<Identifier> pictures, Quaternionf turn) {
	}

	private static final class One {
		final BlockPos pos;
		/** The lattice it was. */
		final BlockState plain;
		final double asked;
		/** What it is now (null: the world hasn't said so yet), as cubes, and since when they've been on their way. */
		@Nullable BlockState is;
		@Nullable Part part;
		double since;
		boolean done;

		One(final BlockPos pos, final BlockState plain, final double asked) {
			this.pos = pos;
			this.plain = plain;
			this.asked = asked;
		}
	}

	private static final Map<BlockPos, One> GOING = new HashMap<>();
	private static final Map<BlockState, Part> PARTS = new HashMap<>();
	/** (For the tests: how many have been taken in from start to end.) */
	public static int finished;

	/** (The world's clock, in seconds: it stands still while the game's paused.) */
	private static double now() {
		return SeedLook.now();
	}

	/** The world says that this lattice takes a part in ({@code plain}: the lattice it was until now). */
	static void begin(final BlockPos pos, final BlockState plain) {
		final ClientLevel level = Minecraft.getInstance().level;
		if (level == null || !(plain.getBlock() instanceof LatticeBlock)) {
			return;
		}
		GOING.put(pos.immutable(), new One(pos.immutable(), plain, now()));
		arrived(level, pos, level.getBlockState(pos));
	}

	/** The world has changed this block: a part on its way in stays out of sight until it's there. */
	public static void arrived(final ClientLevel level, final BlockPos pos, final BlockState state) {
		final One one = GOING.isEmpty() ? null : GOING.get(pos);
		if (one == null || one.done || state == one.plain) {
			return;
		}
		if (!(state.getBlock() instanceof LatticePart)) {
			if (one.is != null || !(state.getBlock() instanceof LatticeBlock)) {
				GOING.remove(one.pos); // (broken meanwhile)
			}
			return;
		}
		if (one.part == null || one.is == null || one.is.getBlock() != state.getBlock()) {
			one.part = PARTS.computeIfAbsent(state, LatticeTakeIn::read);
			one.since = now();
			if (one.part.cubes().isEmpty()) {
				GOING.remove(one.pos);
				return;
			}
		}
		one.is = state;
		level.setBlock(one.pos, one.plain, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
	}

	/** Gone with the world, and what it read with the resource packs. */
	public static void clear() {
		GOING.clear();
		PARTS.clear();
	}

	// ---------------------------------------------------------------- the part's cubes, out of its own model

	private static @Nullable JsonObject json(final Identifier id) {
		final Optional<Resource> file = Minecraft.getInstance().getResourceManager().getResource(id);
		if (file.isEmpty()) {
			return null;
		}
		try (Reader reader = file.get().openAsReader()) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		} catch (IOException | RuntimeException e) {
			NanotechBody.LOG.debug("Couldn't read {}: {}", id, e.toString());
			return null;
		}
	}

	private static Part read(final BlockState state) {
		final List<Cube> cubes = new ArrayList<>();
		final Quaternionf turn = new Quaternionf();
		final TreeSet<Identifier> pictures = new TreeSet<>();
		try {
			final Identifier block = BuiltInRegistries.BLOCK.getKey(state.getBlock());
			final JsonObject states = json(block.withPath(path -> "blockstates/" + path + ".json"));
			if (states != null) {
				for (Map.Entry<String, JsonElement> variant : states.getAsJsonObject("variants").entrySet()) {
					if (fits(state, variant.getKey())) {
						final JsonObject shown = (variant.getValue() instanceof JsonArray several ? several.get(0) : variant.getValue()).getAsJsonObject();
						turn.rotateYXZ((float) Math.toRadians(shown.has("y") ? -shown.get("y").getAsInt() : 0),
							(float) Math.toRadians(shown.has("x") ? -shown.get("x").getAsInt() : 0), 0.0F);
						cubes(Identifier.parse(shown.get("model").getAsString()), cubes, pictures);
						break;
					}
				}
			}
		} catch (RuntimeException e) {
			NanotechBody.LOG.debug("Couldn't take {} apart: {}", state, e.toString()); // (a resource pack's own idea of it: no show then)
			cubes.clear();
		}
		return new Part(cubes, List.copyOf(pictures), turn);
	}

	private static boolean fits(final BlockState state, final String variant) {
		for (String one : variant.split(",")) {
			final int eq = one.indexOf('=');
			final Property<?> property = eq < 0 ? null : state.getBlock().getStateDefinition().getProperty(one.substring(0, eq));
			if (property != null && !name(state, property).equals(one.substring(eq + 1))) {
				return false;
			}
		}
		return true;
	}

	private static <T extends Comparable<T>> String name(final BlockState state, final Property<T> property) {
		return property.getName(state.getValue(property));
	}

	private static void cubes(final Identifier model, final List<Cube> out, final TreeSet<Identifier> pictures) {
		final JsonObject d = json(model.withPath(path -> "models/" + path + ".json"));
		if (d == null) {
			return;
		}
		final JsonObject names = d.getAsJsonObject("textures");
		for (JsonElement e : d.getAsJsonArray("elements")) {
			final JsonObject element = e.getAsJsonObject();
			final float[] from = floats(element.getAsJsonArray("from"));
			final float[] to = floats(element.getAsJsonArray("to"));
			final JsonObject faces = element.getAsJsonObject("faces");
			if (to[0] - from[0] > 4.0F || to[1] - from[1] > 4.0F || faces.size() < 6) {
				continue; // (the lattice's frame, the light between the cubes)
			}
			final Identifier[] on = new Identifier[6];
			final float[] uv = new float[24];
			for (int side = 0; side < 6; side++) {
				final JsonObject face = faces.getAsJsonObject(SIDES[side]);
				on[side] = Identifier.parse(names.get(face.get("texture").getAsString().substring(1)).getAsString()).withPath(path -> "textures/" + path + ".png");
				pictures.add(on[side]);
				System.arraycopy(floats(face.getAsJsonArray("uv")), 0, uv, side * 4, 4);
			}
			out.add(new Cube((from[0] + to[0]) / 2.0F - 8.0F, (from[1] + to[1]) / 2.0F - 8.0F, (from[2] + to[2]) / 2.0F - 8.0F, (to[0] - from[0]) / 2.0F, on, uv,
				element.has("shade") && !element.get("shade").getAsBoolean()));
		}
	}

	private static float[] floats(final JsonArray a) {
		final float[] out = new float[a.size()];
		for (int i = 0; i < out.length; i++) {
			out[i] = a.get(i).getAsFloat();
		}
		return out;
	}

	// ---------------------------------------------------------------- how they move (the same numbers as on Bedrock Edition)

	private static float ease(final float x) {
		final float v = Math.max(0.0F, Math.min(1.0F, x));
		return v * v * (3.0F - 2.0F * v);
	}

	/** The same small dice on both editions: 0 to 1, for cube k's n-th throw. */
	private static float rnd(final int k, final int n) {
		return ((k * 73856093 ^ n * 19349663) * 0x9E3779B1 >>> 9) / 8388608.0F;
	}

	/** Where cube k is, t seconds in ({@code at}: where it belongs; into {@code out}: the place, then its turn in degrees). */
	private static void way(final Cube at, final int k, final float t, final float[] out) {
		final float start = 0.13F + (0.72F * (at.z + 8.0F) / 16.0F + 0.28F * rnd(k, 0)) * SET_OFF;
		final double w = rnd(k, 1) * 2.0 * Math.PI;
		final float up = rnd(k, 2) * 2.0F - 1.0F;
		final float far = 1.1F + 2.3F * rnd(k, 3);
		final float flat = (float) Math.sqrt(1.0F - up * up);
		// loose, in front of the lattice, turning slowly
		final float s = ease(t / LOOSE);
		final double a = 0.9 * ease(t / 0.7F);
		final float px = at.x * 0.86F + (float) Math.cos(w) * flat * far * s;
		final float py = at.y * 0.86F + up * far * s;
		final float pz = at.z * 0.86F + (float) Math.sin(w) * flat * far * s;
		float x = (float) (px * Math.cos(a) - py * Math.sin(a));
		float y = (float) (px * Math.sin(a) + py * Math.cos(a));
		float z = pz + OUT;
		if (t > start) {
			// in through the opening, to its place
			float u = Math.min(1.0F, (t - start) / WAY);
			u = u * u * (3.0F - 2.0F * u) * 0.6F + u * 0.4F;
			final float v = 1.0F - u;
			x = v * v * x + 2.0F * u * v * Math.clamp(at.x, -4.0F, 4.0F) + u * u * at.x;
			y = v * v * y + 2.0F * u * v * Math.clamp(at.y, -4.0F, 4.0F) + u * u * at.y;
			z = v * v * z + 2.0F * u * v * 10.5F + u * u * at.z;
		}
		final float left = 1.0F - ease((t - start) / WAY);
		out[0] = x;
		out[1] = y;
		out[2] = z;
		for (int n = 0; n < 3; n++) {
			out[3 + n] = (rnd(k, 4 + n) - 0.5F) * 150.0F * ease(t / LOOSE) * left;
		}
	}

	/** Nanite n of a row that reaches out for it, from a corner of the opening towards it and back in with it. */
	private static void reach(final int row, final int n, final float t, final float[] out) {
		final float cx = (row & 1) != 0 ? 5.4F : -5.4F;
		final float cy = (row & 2) != 0 ? 5.4F : -5.4F;
		final float o = t < 0.3F ? ease(t / 0.17F) : 1.0F - ease((t - 0.3F - 0.03F * (EACH - 1 - n)) / 0.26F);
		final float far = o * (n + 1) / EACH;
		final float bow = (float) Math.sin(far * Math.PI) * 1.6F;
		out[0] = cx * (1.0F - 0.55F * far) + bow * Math.signum(cx);
		out[1] = cy * (1.0F - 0.55F * far) + bow * Math.signum(cy);
		out[2] = 7.4F + (OUT - 11.5F) * far;
		out[3] = Math.min(1.0F, t / 0.05F) * (1.0F - ease((t - 0.6F) / 0.14F)); // (its size)
	}

	// ---------------------------------------------------------------- drawing it

	private static final String[] SIDES = {"down", "up", "north", "south", "west", "east"};
	/** Each side's corners the way the game goes round them (bit 0: +x, bit 1: +y, bit 2: +z), and its way out. */
	private static final int[][] CORNERS = {{4, 0, 1, 5}, {2, 6, 7, 3}, {3, 1, 0, 2}, {6, 4, 5, 7}, {2, 0, 4, 6}, {7, 5, 1, 3}};
	private static final float[][] AWAY = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

	static void draw(final LevelSubmitContext context) {
		final Minecraft minecraft = Minecraft.getInstance();
		final ClientLevel level = minecraft.level;
		if (level == null || GOING.isEmpty()) {
			return;
		}
		final double now = now();
		for (One one : List.copyOf(GOING.values())) {
			if (one.is == null) {
				if (now - one.asked > 1.0) {
					GOING.remove(one.pos); // (it never came)
				}
			} else if (!one.done && now - one.since >= ALL) {
				one.done = true;
				finished++;
				if (level.getBlockState(one.pos) == one.plain) {
					level.setBlock(one.pos, one.is, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				}
			} else if (now - one.since >= ALL + OVER) {
				GOING.remove(one.pos);
			}
		}
		final Vec3 eye = minecraft.gameRenderer.mainCamera().position();
		final PoseStack poseStack = context.poseStack();
		for (One one : List.copyOf(GOING.values())) {
			final Part part = one.part;
			if (one.is == null || part == null) {
				continue;
			}
			final float t = Math.min(ALL, (float) (now - one.since));
			final int light = MassSwarms.brightestAround(level, one.pos);
			poseStack.pushPose();
			poseStack.translate(one.pos.getX() + 0.5 - eye.x, one.pos.getY() + 0.5 - eye.y, one.pos.getZ() + 0.5 - eye.z);
			for (Identifier picture : part.pictures()) {
				context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entityCutout(picture), (pose, buffer) -> cubes(part, picture, t, light, pose, buffer));
			}
			if (t < 0.75F) {
				context.submitNodeCollector().submitCustomGeometry(poseStack, RenderTypes.entityCutout(CloudDraw.WHITE), (pose, buffer) -> nanites(part, t, pose, buffer));
				if (NanoSettings.glow) {
					context.submitNodeCollector().submitCustomGeometry(poseStack, nanotechbody.client.look.Glow.haloType(), (pose, buffer) -> shine(part, t, pose, buffer));
				}
			}
			poseStack.popPose();
		}
	}

	private static void cubes(final Part part, final Identifier picture, final float t, final int light, final PoseStack.Pose pose, final VertexConsumer buffer) {
		final Matrix4f m = pose.pose();
		final float[] at = new float[6];
		final Quaternionf turn = new Quaternionf();
		final Vector3f middle = new Vector3f();
		final Vector3f v = new Vector3f();
		final Vector3f up = pose.transformNormal(0.0F, 1.0F, 0.0F, new Vector3f());
		for (int k = 0; k < part.cubes().size(); k++) {
			final Cube cube = part.cubes().get(k);
			way(cube, k, t, at);
			part.turn().transform(at[0] / 16.0F, at[1] / 16.0F, at[2] / 16.0F, middle);
			turn.set(part.turn()).rotateXYZ((float) Math.toRadians(at[3]), (float) Math.toRadians(at[4]), (float) Math.toRadians(at[5]));
			final float half = cube.half() / 16.0F;
			for (int side = 0; side < 6; side++) {
				if (!cube.pictures()[side].equals(picture)) {
					continue;
				}
				// (as bright as a block's side that looks that way)
				turn.transform(AWAY[side][0], AWAY[side][1], AWAY[side][2], v);
				final float shade = cube.glows() ? 1.0F : 0.6F * v.x * v.x + (v.y > 0.0F ? 1.0F : 0.5F) * v.y * v.y + 0.8F * v.z * v.z;
				final int c = Math.round(255.0F * Math.min(1.0F, shade));
				final int color = 0xFF000000 | c << 16 | c << 8 | c;
				for (int i = 0; i < 4; i++) {
					final int corner = CORNERS[side][i];
					turn.transform((corner & 1) != 0 ? half : -half, (corner & 2) != 0 ? half : -half, (corner & 4) != 0 ? half : -half, v).add(middle);
					m.transformPosition(v);
					buffer.addVertex(v.x, v.y, v.z, color, cube.uv()[side * 4 + (i < 2 ? 0 : 2)] / 16.0F, cube.uv()[side * 4 + (i == 0 || i == 3 ? 1 : 3)] / 16.0F,
						OverlayTexture.NO_OVERLAY, cube.glows() ? FULL_BRIGHT : light, up.x, up.y, up.z);
				}
			}
		}
	}

	private static void nanites(final Part part, final float t, final PoseStack.Pose pose, final VertexConsumer buffer) {
		final CubeBatch batch = CubeBatch.of(pose);
		final float[] at = new float[4];
		final Vector3f v = new Vector3f();
		for (int row = 0; row < ROWS; row++) {
			for (int n = 0; n < EACH; n++) {
				reach(row, n, t, at);
				if (at[3] > 0.02F) {
					part.turn().transform(at[0] / 16.0F, at[1] / 16.0F, at[2] / 16.0F, v);
					batch.cube(buffer, v.x, v.y, v.z, 0.5F / 16.0F * at[3], NANITES[(row + n) % 3], FULL_BRIGHT, OverlayTexture.NO_OVERLAY, false);
				}
			}
		}
	}

	private static void shine(final Part part, final float t, final PoseStack.Pose pose, final VertexConsumer buffer) {
		final float[] at = new float[4];
		final Vector3f v = new Vector3f();
		for (int row = 0; row < ROWS; row++) {
			for (int n = 0; n < EACH; n++) {
				reach(row, n, t, at);
				if (at[3] > 0.02F) {
					part.turn().transform(at[0] / 16.0F, at[1] / 16.0F, at[2] / 16.0F, v);
					pose.pose().transformPosition(v);
					Glow.halo(buffer, v.x, v.y, v.z, 2.2F / 16.0F, Glow.color(0.3F * at[3], 0.2F, 0.0F));
				}
			}
		}
	}
}
