package nanotechbody.client.cloud;

import com.mojang.blaze3d.vertex.VertexConsumer;
import nanotechbody.client.look.Glow;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * (1.21.0) Rings of the suit's light racing out across the ground from a landing: a thin bright line that widens out to
 * how far the landing reached, fading as it goes, with a softer second ring just behind it. Local space, staying put in
 * the world as the body moves on (like the sparks).
 */
public final class LightRings {
	private static final int MAX = 8;
	/** Line pieces round each ring. */
	private static final int PIECES = 56;
	/** Laid this far over the ground where the landing was (the ground can be a little higher than the body's own idea of it). */
	private static final float RAISE = 0.1F;

	private final float[] pos = new float[MAX * 3];
	private final float[] reach = new float[MAX];
	private final float[] age = new float[MAX];
	private final float[] life = new float[MAX];
	private final float[] strength = new float[MAX];
	private int count;
	/** How many rings have been started (for tests). */
	public static int made;

	/** A ring from {@code x, y, z} (the ground there) out to {@code reach} blocks over {@code seconds}. */
	void add(final float x, final float y, final float z, final float reach, final float seconds, final float strength) {
		if (this.count >= MAX) {
			return;
		}
		final int i = this.count++;
		made++;
		this.pos[i * 3] = x;
		this.pos[i * 3 + 1] = y;
		this.pos[i * 3 + 2] = z;
		this.reach[i] = reach;
		this.age[i] = 0.0F;
		this.life[i] = seconds;
		this.strength[i] = strength;
	}

	boolean any() {
		return this.count > 0;
	}

	void step(final float dt, final float moveX, final float moveY, final float moveZ) {
		for (int i = 0; i < this.count; i++) {
			this.age[i] += dt;
			if (this.age[i] >= this.life[i]) {
				this.remove(i--);
				continue;
			}
			this.pos[i * 3] -= moveX;
			this.pos[i * 3 + 1] -= moveY;
			this.pos[i * 3 + 2] -= moveZ;
		}
	}

	private void remove(final int i) {
		final int last = --this.count;
		if (i != last) {
			System.arraycopy(this.pos, last * 3, this.pos, i * 3, 3);
			this.reach[i] = this.reach[last];
			this.age[i] = this.age[last];
			this.life[i] = this.life[last];
			this.strength[i] = this.strength[last];
		}
	}

	/**
	 * Every ring, in the light color {@code rgb} (see SuitColors), into the glow buffer; {@code lift}: how far the body is drawn
	 * sunk below where it stands right now (a superhero landing's kneel), so the rings stay on the ground.
	 */
	void draw(final Matrix4f m, final VertexConsumer buffer, final int rgb, final float lift) {
		final Vector3f c = new Vector3f();
		final Vector3f n = new Vector3f();
		for (int i = 0; i < this.count; i++) {
			final float t = this.age[i] / this.life[i];
			// fast at first, easing out as it reaches the edge
			final float out = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
			final float fade = (1.0F - t) * Math.min(1.0F, this.age[i] / 0.04F);
			m.transformPosition(this.pos[i * 3], this.pos[i * 3 + 1] + lift, this.pos[i * 3 + 2], c);
			m.transformDirection(0.0F, 1.0F, 0.0F, n);
			final float scale = n.length();
			if (scale < 1.0E-5F) {
				continue;
			}
			n.div(scale);
			// (drawn as flat glowing boxes laid round the circle, the way the forms' light lines are)
			final float[] axes = new float[9];
			final Vector3f along = new Vector3f();
			final Vector3f across = new Vector3f();
			final Vector3f at = new Vector3f();
			for (int ring = 0; ring < 2; ring++) {
				final float r = Math.max(0.15F, this.reach[i] * out * (ring == 0 ? 1.0F : 0.8F));
				final float s = this.strength[i] * fade * (ring == 0 ? 1.0F : 0.4F);
				if (s < 0.02F) {
					continue;
				}
				final float w = (ring == 0 ? 0.06F : 0.16F) * (0.7F + 0.3F * (1.0F - t));
				final int color = Glow.color(s, 0.2F + 0.35F * (1.0F - t), 0.0F, rgb);
				final float piece = (float) (Math.PI * r / PIECES) * 1.05F;
				for (int k = 0; k < PIECES; k++) {
					final float a = (float) (Math.PI * 2.0 * (k + 0.5) / PIECES);
					final float cos = (float) Math.cos(a);
					final float sin = (float) Math.sin(a);
					m.transformPosition(this.pos[i * 3] + cos * r, this.pos[i * 3 + 1] + lift + RAISE, this.pos[i * 3 + 2] + sin * r, at);
					m.transformDirection(-sin * piece, 0.0F, cos * piece, along);
					m.transformDirection(cos * w, 0.0F, sin * w, across);
					axes[0] = along.x;
					axes[1] = along.y;
					axes[2] = along.z;
					axes[3] = across.x;
					axes[4] = across.y;
					axes[5] = across.z;
					axes[6] = n.x * 0.012F * scale;
					axes[7] = n.y * 0.012F * scale;
					axes[8] = n.z * 0.012F * scale;
					Glow.box(buffer, at.x, at.y, at.z, axes, color);
				}
			}
		}
	}
}
