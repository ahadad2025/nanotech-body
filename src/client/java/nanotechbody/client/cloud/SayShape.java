package nanotechbody.client.cloud;

import nanotechbody.NanoMath;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import nanotechbody.form.BodyText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Body text ({@code /nano say}, {@code /nano emote}), said big (1.8.0): the body takes off like a drone show. It floats
 * up as a figure made of lights, then flies apart into giant pixel letters (or a picture) above you, the letters forming
 * one after another from the left, each cube flashing as it arrives. A ripple runs through them once they're all there,
 * they twinkle now and then while they're up, and they turn to face whoever is looking (you too: in first person your
 * view floats out in front of them, see SayView). When it's over they pour back down into you (CubeCloud.pourBack).
 *
 * The cubes keep their own colors, high on the body to high in the letters, so the letters come out striped in your
 * colors (hair along the top, shoes along the bottom); pictures take on their own colors (the face takes yours, read
 * off your skin).
 */
public final class SayShape implements LiveShape {
	private static final float PX = 1.0F / 16.0F;
	/** How high the bottom of the letters floats above your feet (your name tag sits just under them). */
	public static final float BOTTOM = 2.55F;
	/** Biggest letter pixel, in cubes across (short words get big letters, long ones smaller). */
	private static final int MOST_PER_PIXEL = 4;

	// The drone show, in seconds from when it began.
	/** Taking off: the body floats up as a figure of lights over this long, its top a moment before its feet. */
	private static final float LIFT = 0.45F;
	private static final float LIFT_SPREAD = 0.1F;
	/** Then each cube flies to its place in the letters, the flights setting off across from the left. */
	private static final float FLY = 0.6F;
	private static final float FLY_FROM = LIFT + LIFT_SPREAD;
	private static final float SWEEP = 0.5F;
	/** Every cube is in its place by now. */
	public static final float FORMED = FLY_FROM + SWEEP + 0.05F + FLY;
	/** The ripple: when it sets off, and how long it takes to run across. */
	private static final float RIPPLE_AT = FORMED + 0.1F;
	private static final float RIPPLE = 0.85F;

	/** Your own letters' size (blocks, before any growing or shrinking), for your view of them (see SayView). */
	private static float ownWidth = 3.0F;
	private static float ownHeight = 2.0F;

	private final int n;
	final String text;
	/** Each cube's place in the picture (blocks from its middle: across to the right, up, and back from the front). */
	private final float[] across;
	private final float[] up;
	private final float[] back;
	private final boolean[] shown;
	private final float[] phase;
	/** Where each cube was on the body when the show began (from the feet), and when it sets off. */
	private final float[] startX;
	private final float[] startY;
	private final float[] startZ;
	private final float[] liftAt;
	private final float[] flyAt;
	/** Colors for the cubes that take one (6 sides per cube; a picture, or a heart in text), or null if none do. */
	final int @Nullable [] colors;
	final boolean @Nullable [] colored;
	final float width;
	final float height;
	/** How far into the show it already was when these cubes started on it (seen from afar, joined late). */
	private final float startedAge;
	/** The cloud's clock when the show began (NaN until its first frame). */
	private float born = Float.NaN;

	private SayShape(final int n, final String text, final boolean pictureColors, final float width, final float height, final float startedAge) {
		this.n = n;
		this.text = text;
		this.across = new float[n];
		this.up = new float[n];
		this.back = new float[n];
		this.shown = new boolean[n];
		this.phase = new float[n];
		this.startX = new float[n];
		this.startY = new float[n];
		this.startZ = new float[n];
		this.liftAt = new float[n];
		this.flyAt = new float[n];
		this.colors = pictureColors ? new int[n * 6] : null;
		this.colored = pictureColors ? new boolean[n] : null;
		this.width = width;
		this.height = height;
		this.startedAge = startedAge;
	}

	/**
	 * @param again a new text while the last one's still up: the show starts over from where the cubes are now
	 */
	static SayShape of(final int n, final float[] pos, final float[] phase, final byte[] priority, final PlayerFrame frame, final boolean again) {
		final String text = frame.nano.text();
		Identifier skin = null;
		for (Layer layer : frame.layers) {
			if (skin == null && layer.model instanceof PlayerModel) {
				skin = layer.texture; // (the body comes first; armor over it is a player's model too)
			}
		}
		BodyFont.Picture picture = BodyText.picture(text) ? BodyFont.picture(text.substring(1), skin) : null;
		if (picture == null) {
			picture = BodyFont.text(text.isEmpty() ? "?" : text);
		}
		boolean pictureColors = false;
		for (int color : picture.colors()) {
			pictureColors |= color != 0;
		}

		// the cubes that show, highest on the body first
		final List<Integer> cubes = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			if (priority[i] > 0) {
				cubes.add(i);
			}
		}
		cubes.sort(Comparator.<Integer>comparingDouble(i -> -pos[i * 3 + 1]).thenComparingDouble(i -> pos[i * 3]));
		final int count = picture.count();
		final int perPixel = NanoMath.clamp((int) Math.sqrt(cubes.size() / (double) Math.max(1, count)), 1, MOST_PER_PIXEL);
		// a second layer behind the first when there are enough cubes (the letters get some thickness)
		final int layers = cubes.size() >= count * perPixel * perPixel * 2 ? 2 : 1;
		final float width = picture.width() * perPixel * PX;
		final float height = picture.height() * perPixel * PX;

		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player != null && frame.entityId == minecraft.player.getId()) {
			ownWidth = width;
			ownHeight = height;
		}
		// seen for the first time partway through (walked into view): it picks up from there
		final float startedAge = again ? 0.0F : Math.min(30.0F, Math.max(0.0F, FormClock.secondsSinceChange(frame.entityId)));
		final SayShape shape = new SayShape(n, text, pictureColors, width, height, startedAge);
		System.arraycopy(phase, 0, shape.phase, 0, n);
		for (int i = 0; i < n; i++) {
			shape.startX[i] = pos[i * 3];
			shape.startY[i] = pos[i * 3 + 1];
			shape.startZ[i] = pos[i * 3 + 2];
			// the top of the body lifts off first, its feet last
			shape.liftAt[i] = LIFT_SPREAD * (1.0F - NanoMath.clamp(pos[i * 3 + 1] / 1.9F, 0.0F, 1.0F));
			shape.flyAt[i] = FLY_FROM + SWEEP * 0.5F + 0.05F * (phase[i] % 1.0F);
		}

		// every spot: each picture pixel is a little square of cubes; top rows first, so they get the cubes from high on the body
		final List<float[]> spots = new ArrayList<>();
		for (int p = 0; p < count; p++) {
			for (int a = 0; a < perPixel; a++) {
				for (int b = 0; b < perPixel; b++) {
					for (int layer = 0; layer < layers; layer++) {
						final float x = (picture.xs()[p] * perPixel + a + 0.5F) * PX - width * 0.5F;
						final float y = height * 0.5F - (picture.ys()[p] * perPixel + b + 0.5F) * PX;
						spots.add(new float[] {x, y, layer * PX, p});
					}
				}
			}
		}
		spots.sort(Comparator.<float[]>comparingDouble(s -> -s[1]).thenComparingDouble(s -> s[0]).thenComparingDouble(s -> s[2]));
		for (int k = 0; k < cubes.size(); k++) {
			final int i = cubes.get(k);
			if (k >= spots.size()) {
				break; // more cubes than the picture needs: they tuck away inside it
			}
			final float[] spot = spots.get(k);
			shape.across[i] = spot[0];
			shape.up[i] = spot[1];
			shape.back[i] = spot[2];
			shape.shown[i] = true;
			// the letters form one after another from the left, like a drone show drawing them
			shape.flyAt[i] = FLY_FROM + SWEEP * (spot[0] + width * 0.5F) / Math.max(0.1F, width) + 0.05F * (shape.phase[i] % 1.0F);
			final int color = picture.colors()[(int) spot[3]];
			if (shape.colors != null && color != 0) {
				// this pixel has its own color (a picture, or a heart in text); the rest keep the cube's own
				Arrays.fill(shape.colors, i * 6, i * 6 + 6, color);
				shape.colored[i] = true;
			}
		}
		return shape;
	}

	@Override
	public int @Nullable [] colors() {
		return this.colors;
	}

	@Override
	public boolean @Nullable [] colored() {
		return this.colored;
	}

	/** Your own letters' width and height (blocks, before growing or shrinking), from the last time you said something. */
	public static float ownWidth() {
		return ownWidth;
	}

	public static float ownHeight() {
		return ownHeight;
	}

	/** Height of the picture's middle above the feet. */
	float middleY(final PlayerFrame frame) {
		return BOTTOM + this.height * 0.5F;
	}

	/** Seconds into the show. */
	private float age(final float time) {
		if (Float.isNaN(this.born)) {
			this.born = time - this.startedAge;
		}
		return time - this.born;
	}

	/** How much the ripple lifts this cube out toward you right now (0 to 1). */
	private float ripple(final int i, final float age) {
		final float run = (age - RIPPLE_AT) / RIPPLE;
		if (run <= 0.0F || run >= 1.0F) {
			return 0.0F;
		}
		final float front = -this.width * 0.5F - 0.6F + run * (this.width + 1.2F);
		final float d = (this.across[i] - front) / 0.35F;
		return (float) Math.exp(-d * d);
	}

	@Override
	public void place(final PlayerFrame frame, final float time, final float half, final float[] targetPos, final float[] targetRot, final float[] targetSize) {
		final float age = this.age(time);
		final float midY = this.middleY(frame);
		// turned toward whoever is looking (in first person that's your view out in front of them)
		final Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
		float faceX = (float) (camera.x - frame.worldX);
		float faceZ = (float) (camera.z - frame.worldZ);
		final float length = (float) Math.sqrt(faceX * faceX + faceZ * faceZ);
		if (length < 0.05F) {
			final float yaw = frame.bodyYaw * Mth.DEG_TO_RAD;
			faceX = -Mth.sin(yaw);
			faceZ = Mth.cos(yaw);
		} else {
			faceX /= length;
			faceZ /= length;
		}
		// right (as the viewer sees it) = up x facing
		final Vector3f right = new Vector3f(faceZ, 0.0F, -faceX);
		final Vector3f upAxis = new Vector3f(0.0F, 1.0F, 0.0F);
		final Vector3f facing = new Vector3f(faceX, 0.0F, faceZ);
		final Quaternionf turn = new Matrix3f(right, upAxis, facing).getNormalizedRotation(new Quaternionf());
		// taking off, the body rises from its middle to the letters' middle
		final float rise = midY - 1.0F;
		for (int i = 0; i < this.n; i++) {
			final int p = i * 3;
			// where it ends up: its spot in the letters (the cubes the picture doesn't need tuck away in its middle)
			float ex = 0.0F;
			float ey = midY;
			float ez = 0.0F;
			if (this.shown[i]) {
				// a slow sway along it, like a banner, and the ripple running through
				final float sway = 0.03F * Mth.sin(time * 2.4F + this.across[i] * 2.0F);
				final float bulge = 0.32F * this.ripple(i, age);
				ex += right.x * this.across[i] - facing.x * (this.back[i] - bulge);
				ey += this.up[i] + sway + 0.06F * bulge / 0.32F;
				ez += right.z * this.across[i] - facing.z * (this.back[i] - bulge);
			}
			// on its way: up with the body as a figure of lights, then off along a curve to its spot, swinging out
			// toward whoever's watching as it comes in
			final float lift = smooth((age - this.liftAt[i]) / LIFT);
			final float fly = smooth((age - this.flyAt[i]) / FLY);
			float x = this.startX[i];
			float y = this.startY[i] + rise * lift;
			float z = this.startZ[i];
			if (fly > 0.0F) {
				final float ly = this.startY[i] + rise;
				final float u = 1.0F - fly;
				final float b0 = u * u * u;
				final float b1 = 3.0F * u * u * fly;
				final float b2 = 3.0F * u * fly * fly;
				final float b3 = fly * fly * fly;
				x = b0 * x + b1 * x + b2 * (ex + facing.x * 0.7F) + b3 * ex;
				y = b0 * ly + b1 * (ly + 0.4F) + b2 * ey + b3 * ey;
				z = b0 * z + b1 * z + b2 * (ez + facing.z * 0.7F) + b3 * ez;
			}
			targetPos[p] = x;
			targetPos[p + 1] = y;
			targetPos[p + 2] = z;
			targetRot[i * 4] = turn.x;
			targetRot[i * 4 + 1] = turn.y;
			targetRot[i * 4 + 2] = turn.z;
			targetRot[i * 4 + 3] = turn.w;
			final float size = this.shown[i] ? half : half * (1.0F - fly);
			targetSize[p] = size;
			targetSize[p + 1] = size;
			targetSize[p + 2] = size;
		}
	}

	/**
	 * Lit like a drone show: the cubes light up as they take off, flash as each arrives in its place, then keep a faint
	 * light, twinkling now and then. The ripple carries a band of light across.
	 */
	@Override
	public float glow(final int i, final float time) {
		if (!this.shown[i]) {
			return 0.0F;
		}
		final float age = this.age(time);
		if (age < this.liftAt[i]) {
			return 0.0F;
		}
		final float landed = age - (this.flyAt[i] + FLY);
		float light = landed < 0.0F ? 0.45F * Math.min(1.0F, (age - this.liftAt[i]) / 0.2F) : 0.12F + 0.75F * (float) Math.exp(-landed * 6.0F);
		light += 0.8F * this.ripple(i, age);
		final float twinkle = Math.max(0.0F, Mth.sin(time * 2.1F + this.phase[i] * 40.0F));
		light += 0.3F * (float) Math.pow(twinkle, 24.0);
		return light;
	}

	private static float smooth(final float x) {
		final float t = NanoMath.clamp(x, 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}
}
