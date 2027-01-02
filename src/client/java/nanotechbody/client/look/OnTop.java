package nanotechbody.client.look;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import nanotechbody.client.gadget.ShaderCheck;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * (1.33.9) What you see through walls: the scan's ores and caves, the vein your pickaxe is about to take, a lava shell.
 * The game draws that with a depth of its own, and with a shader pack on there's no such thing: it was all gone behind the
 * first wall. So with a pack on it's drawn on the screen instead, over the finished picture, in the same places.
 */
public final class OnTop {
	private OnTop() {
	}

	private record Line(Vec3 from, Vec3 to, int color, float width) {
	}

	private record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
	}

	/** Nearer than this (blocks) is behind your eye. */
	private static final float NEAR = 0.05F;
	private static final List<Line> LINES = new ArrayList<>();
	private static final List<Face> FACES = new ArrayList<>();

	/** Every tick, before anything adds to it: what was there a tick ago goes. */
	public static void tick() {
		LINES.clear();
		FACES.clear();
	}

	public static void line(final Vec3 from, final Vec3 to, final int color, final float width) {
		if (ShaderCheck.shadersOn()) {
			LINES.add(new Line(from, to, color, width));
		} else {
			Gizmos.line(from, to, color, width).setAlwaysOnTop();
		}
	}

	/** A flat piece of ground, lying at {@code from.y}. */
	public static void ground(final Vec3 from, final Vec3 to, final int color) {
		if (ShaderCheck.shadersOn()) {
			FACES.add(new Face(from, new Vec3(from.x, from.y, to.z), new Vec3(to.x, from.y, to.z), new Vec3(to.x, from.y, from.z), color));
		} else {
			Gizmos.rect(from, to, Direction.UP, GizmoStyle.fill(color)).setAlwaysOnTop();
		}
	}

	public static void box(final AABB box, final int stroke, final float width, final int fill) {
		if (!ShaderCheck.shadersOn()) {
			Gizmos.cuboid(box, GizmoStyle.strokeAndFill(stroke, width, fill)).setAlwaysOnTop();
			return;
		}
		// (corners: bit 0 = the larger x, bit 1 = y, bit 2 = z)
		final Vec3[] at = new Vec3[8];
		for (int k = 0; k < 8; k++) {
			at[k] = new Vec3((k & 1) != 0 ? box.maxX : box.minX, (k & 2) != 0 ? box.maxY : box.minY, (k & 4) != 0 ? box.maxZ : box.minZ);
		}
		for (int bit = 1; bit < 8; bit <<= 1) {
			final int one = bit == 1 ? 2 : 1;
			final int two = bit == 4 ? 2 : 4;
			for (int side = 0; side <= bit; side += bit) {
				FACES.add(new Face(at[side], at[side | one], at[side | one | two], at[side | two], fill));
			}
			for (int k = 0; k < 4; k++) {
				final int corner = ((k & 1) != 0 ? one : 0) | ((k & 2) != 0 ? two : 0);
				LINES.add(new Line(at[corner], at[corner | bit], stroke, width));
			}
		}
	}

	/** Under everything else on the screen (LensHudMixin), and there with the screen hidden (F1) too, like the game's own. */
	public static void draw(final GuiGraphicsExtractor graphics) {
		if (LINES.isEmpty() && FACES.isEmpty()) {
			return;
		}
		final Minecraft minecraft = Minecraft.getInstance();
		final CameraRenderState camera = minecraft.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
		if (minecraft.level == null || camera.entityRenderState == null) {
			return;
		}
		final Matrix4f view = new Matrix4f(camera.projectionMatrix);
		if (minecraft.options.bobView().get() && camera.entityRenderState.isPlayer) {
			// (the picture sways as you walk, and so does this)
			final float step = camera.entityRenderState.backwardsInterpolatedWalkDistance * Mth.PI;
			final float bob = camera.entityRenderState.bob;
			view.translate(Mth.sin(step) * bob * 0.5F, -Math.abs(Mth.cos(step) * bob), 0.0F);
			view.rotateZ(Mth.sin(step) * bob * 3.0F * Mth.DEG_TO_RAD);
			view.rotateX(Math.abs(Mth.cos(step - 0.2F) * bob) * 5.0F * Mth.DEG_TO_RAD);
		}
		view.mul(camera.viewRotationMatrix);
		final int w = graphics.guiWidth();
		final int h = graphics.guiHeight();
		final float pixel = Math.max(1.0F, minecraft.getWindow().getHeight() / 1080.0F) / minecraft.getWindow().getGuiScale();
		final Drawn drawn = new Drawn(new ScreenRectangle(0, 0, w, h));
		for (Face face : FACES) {
			drawn.face(new Vector4f[] {seen(view, camera.pos, face.a), seen(view, camera.pos, face.b), seen(view, camera.pos, face.c), seen(view, camera.pos, face.d)},
				w, h, face.color);
		}
		for (Line line : LINES) {
			drawn.line(seen(view, camera.pos, line.from), seen(view, camera.pos, line.to), w, h, line.width * pixel * 0.5F, line.color);
		}
		if (drawn.count > 0) {
			graphics.guiRenderState.addGuiElement(drawn);
		}
	}

	private static Vector4f seen(final Matrix4f view, final Vec3 eye, final Vec3 at) {
		return view.transform(new Vector4f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z), 1.0F));
	}

	/** All of it, as one thing on the screen: four corners (gui pixels) and a color each. */
	private static final class Drawn implements GuiElementRenderState {
		private static final Matrix3x2f AS_IT_IS = new Matrix3x2f();
		private final ScreenRectangle screen;
		private float[] at = new float[2048];
		private int[] colors = new int[256];
		private int count;

		private Drawn(final ScreenRectangle screen) {
			this.screen = screen;
		}

		private void line(final Vector4f from, final Vector4f to, final int w, final int h, final float half, final int color) {
			if (from.w < NEAR && to.w < NEAR) {
				return;
			}
			if (from.w < NEAR) {
				from.lerp(to, (NEAR - from.w) / (to.w - from.w));
			} else if (to.w < NEAR) {
				to.lerp(from, (NEAR - to.w) / (from.w - to.w));
			}
			final float x0 = x(from, w);
			final float y0 = y(from, h);
			final float x1 = x(to, w);
			final float y1 = y(to, h);
			final float length = Mth.sqrt((x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0));
			if (length < 1.0E-3F || Math.max(x0, x1) < 0 || Math.min(x0, x1) > w || Math.max(y0, y1) < 0 || Math.min(y0, y1) > h) {
				return;
			}
			final float sx = -(y1 - y0) / length * half;
			final float sy = (x1 - x0) / length * half;
			this.quad(x0 - sx, y0 - sy, x0 + sx, y0 + sy, x1 + sx, y1 + sy, x1 - sx, y1 - sy, color);
		}

		private void face(final Vector4f[] p, final int w, final int h, final int color) {
			// (what's behind your eye is cut off: up to five corners are left)
			final float[] out = new float[12];
			int n = 0;
			for (int k = 0; k < 4; k++) {
				final Vector4f a = p[k];
				final Vector4f b = p[(k + 1) % 4];
				if (a.w >= NEAR) {
					out[n++] = x(a, w);
					out[n++] = y(a, h);
				}
				if (a.w >= NEAR != b.w >= NEAR) {
					final Vector4f cut = new Vector4f(a).lerp(b, (NEAR - a.w) / (b.w - a.w));
					cut.w = NEAR;
					out[n++] = x(cut, w);
					out[n++] = y(cut, h);
				}
			}
			if (n < 6) {
				return;
			}
			if (n == 6) {
				out[6] = out[4];
				out[7] = out[5];
			}
			this.quad(out[0], out[1], out[2], out[3], out[4], out[5], out[6], out[7], color);
			if (n > 8) {
				this.quad(out[0], out[1], out[6], out[7], out[8], out[9], out[8], out[9], color);
			}
		}

		private static float x(final Vector4f p, final int w) {
			return (p.x / p.w * 0.5F + 0.5F) * w;
		}

		private static float y(final Vector4f p, final int h) {
			return (0.5F - p.y / p.w * 0.5F) * h;
		}

		/** (Always the same way round as the game's own squares on the screen, or it wouldn't be drawn.) */
		private void quad(final float x0, final float y0, final float x1, final float y1, final float x2, final float y2, final float x3, final float y3, final int color) {
			if (this.count * 8 + 8 > this.at.length) {
				this.at = Arrays.copyOf(this.at, this.at.length * 2);
				this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
			}
			final boolean turn = x0 * y1 - x1 * y0 + x1 * y2 - x2 * y1 + x2 * y3 - x3 * y2 + x3 * y0 - x0 * y3 > 0.0F;
			final int i = this.count * 8;
			this.at[i] = x0;
			this.at[i + 1] = y0;
			this.at[i + 2] = turn ? x3 : x1;
			this.at[i + 3] = turn ? y3 : y1;
			this.at[i + 4] = x2;
			this.at[i + 5] = y2;
			this.at[i + 6] = turn ? x1 : x3;
			this.at[i + 7] = turn ? y1 : y3;
			this.colors[this.count++] = color;
		}

		@Override
		public void buildVertices(final VertexConsumer buffer) {
			for (int k = 0; k < this.count * 4; k++) {
				buffer.addVertexWith2DPose(AS_IT_IS, this.at[k * 2], this.at[k * 2 + 1]).setColor(this.colors[k >> 2]);
			}
		}

		@Override
		public RenderPipeline pipeline() {
			return RenderPipelines.GUI;
		}

		@Override
		public TextureSetup textureSetup() {
			return TextureSetup.noTexture();
		}

		@Override
		public ScreenRectangle scissorArea() {
			return null;
		}

		@Override
		public ScreenRectangle bounds() {
			return this.screen;
		}
	}
}
