package nanotechbody.client.look;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import nanotechbody.client.NanoSettings;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * The visor's threat arrows (1.22.0): in the suit, a red arrow on a ring round your crosshair points to each creature within
 * 24 blocks that's after you (the server says which: see ThreatServer) and out of view, with how far it is. The ring is a map
 * seen from above, turned with you: an arrow at the top is in front of you, at the bottom behind you, at the sides to your
 * sides. Nearer, the arrow is bigger; it flashes white when one is within 5 blocks or a creeper is about to blow. A creature
 * you can see gets no arrow. Arrows fade in and out. Switch: the Look tab's Threat arrows, or /nano threats on|off. (1.23.0) An
 * arrow coming up pings softly (higher within 8 blocks; at most one ping in 1.2 seconds): the Look tab's Threat ping.
 */
public final class ThreatArrows {
	private ThreatArrows() {
	}

	/** The ring the arrows sit on, round the crosshair (gui pixels). */
	public static final int R = 44;
	private static final int INSET = 14;
	private static final int RED = 0xFF4040;
	/** How long an arrow takes to come or go (seconds). */
	private static final float FADE = 0.25F;

	private static volatile List<Integer> after = List.of();
	/** Each arrow by its creature's id: how far it has faded in (0 to 1), the way it points (radians, 0: up), how far (blocks). */
	private static final Map<Integer, float[]> ARROWS = new HashMap<>();
	private static long lastNanos;
	private static int drawn;
	/** (1.23.0) When the last ping was (System.nanoTime), and how many there have been (for tests). */
	private static long lastPing;
	private static int pings;
	/** At most one ping in this long (seconds), however many come up together. */
	private static final float PING_GAP = 1.2F;

	/** What the server last said: the creatures after you, nearest first. */
	public static void receive(final List<Integer> ids) {
		after = List.copyOf(ids);
	}

	public static void clear() {
		after = List.of();
		ARROWS.clear();
	}

	/** The creatures after you, as the server last said (for tests). */
	public static List<Integer> after() {
		return after;
	}

	/** How many arrows were drawn last frame (for tests). */
	public static int drawn() {
		return drawn;
	}

	/** How many pings there have been (for tests). */
	public static int pings() {
		return pings;
	}

	/** Drawn with the suit's visor (see SuitHud), as far as it has booted up. */
	public static void draw(final GuiGraphicsExtractor graphics, final float partial, final float shown) {
		final long now = System.nanoTime();
		final float dt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
		lastNanos = now;
		drawn = 0;
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null || minecraft.player == null) {
			return;
		}
		final List<Integer> ids = NanoSettings.threats ? after : List.of();
		for (Integer id : ids) {
			ARROWS.computeIfAbsent(id, k -> new float[] {0.0F, Float.NaN, 0.0F});
		}
		if (ARROWS.isEmpty()) {
			return;
		}
		final Camera camera = minecraft.gameRenderer.mainCamera();
		final int w = graphics.guiWidth();
		final int h = graphics.guiHeight();
		final Font font = minecraft.font;
		final double fov = minecraft.options.fov().get() * VisorZoom.factor();
		final double yaw = Math.toRadians(camera.yRot());
		final float seconds = (now / 1_000_000L) / 1000.0F;
		final Iterator<Map.Entry<Integer, float[]>> it = ARROWS.entrySet().iterator();
		while (it.hasNext()) {
			final Map.Entry<Integer, float[]> entry = it.next();
			final float[] arrow = entry.getValue();
			final Entity entity = minecraft.level.getEntity(entry.getKey());
			boolean wanted = ids.contains(entry.getKey()) && entity != null && entity.isAlive();
			boolean urgent = false;
			if (wanted) {
				final Vec3 at = entity.getPosition(partial).add(0.0, entity.getBbHeight() * 0.6, 0.0);
				if (inView(camera, at, w, h, fov)) {
					wanted = false;
				} else {
					// from above, turned with you: 0 straight ahead (up the screen), a quarter turn to your right
					final Vec3 way = at.subtract(camera.position());
					final double ahead = -Math.sin(yaw) * way.x + Math.cos(yaw) * way.z;
					final double right = -Math.cos(yaw) * way.x - Math.sin(yaw) * way.z;
					arrow[1] = (float) Math.atan2(right, ahead);
					arrow[2] = (float) Math.sqrt(entity.distanceToSqr(minecraft.player));
					urgent = arrow[2] < 5.0F || entity instanceof Creeper creeper && creeper.getSwelling(partial) > 0.0F;
				}
			}
			if (wanted && arrow[0] <= 0.0F && NanoSettings.threatPing && (now - lastPing) / 1.0E9F > PING_GAP) {
				// (1.23.0) one coming up: a soft ping, higher when it's close
				lastPing = now;
				pings++;
				minecraft.player.playSound(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL.value(), 0.28F, arrow[2] < 8.0F ? 1.9F : 1.5F);
			}
			arrow[0] = wanted ? Math.min(1.0F, arrow[0] + dt / FADE) : arrow[0] - dt / FADE;
			if (!wanted && arrow[0] <= 0.0F) {
				it.remove();
				continue;
			}
			if (Float.isNaN(arrow[1]) || arrow[0] <= 0.0F) {
				continue;
			}
			drawArrow(graphics, font, w / 2, h / 2, arrow[1], arrow[2], arrow[0] * shown, urgent, seconds);
			drawn++;
		}
	}

	/** One arrow: a chevron on the ring pointing out the way it is, its distance just past its point. */
	private static void drawArrow(final GuiGraphicsExtractor graphics, final Font font, final int cx, final int cy, final float angle,
		final float far, final float a, final boolean urgent, final float seconds) {
		final float near = Math.clamp(1.0F - far / 24.0F, 0.0F, 1.0F);
		final float dx = Mth.sin(angle);
		final float dy = -Mth.cos(angle);
		final float px = -dy;
		final float py = dx;
		final float length = 6.0F + 3.0F * near;
		final float spread = 5.0F + 3.0F * near;
		final float tipX = cx + dx * (R + length / 2.0F);
		final float tipY = cy + dy * (R + length / 2.0F);
		final float backX = cx + dx * (R - length / 2.0F);
		final float backY = cy + dy * (R - length / 2.0F);
		final float flash = urgent ? 0.5F + 0.5F * Mth.sin(seconds * 18.0F) : 0.0F;
		final int rgb = mix(RED, 0xFFFFFF, flash * 0.8F);
		final float strength = a * (urgent ? 1.0F : 0.82F + 0.12F * Mth.sin(seconds * 4.0F));
		// a dark edge first, so it reads against snow or sky, then the chevron itself, two pixels thick
		for (int pass = 0; pass < 2; pass++) {
			final int size = pass == 0 ? 4 : 2;
			final int color = pass == 0 ? alpha(0x000000, 0.35F * a) : alpha(rgb, strength);
			for (int side = -1; side <= 1; side += 2) {
				final float wingX = backX + px * spread * side;
				final float wingY = backY + py * spread * side;
				for (int k = 0; k <= 12; k++) {
					final float t = k / 12.0F;
					final int x = Math.round(wingX + (tipX - wingX) * t) - size / 2;
					final int y = Math.round(wingY + (tipY - wingY) * t) - size / 2;
					graphics.fill(x, y, x + size, y + size, color);
				}
			}
		}
		// (past the point, far enough out that the words clear it whichever way it points)
		final String label = HorizonMarks.distance(far);
		final float out = R + length / 2.0F + 4.0F + Math.abs(dx) * font.width(label) / 2.0F + Math.abs(dy) * 5.0F;
		final int lx = Math.round(cx + dx * out) - font.width(label) / 2;
		final int ly = Math.round(cy + dy * out) - 4;
		graphics.text(font, label, lx, ly, alpha(rgb, 0.85F * a), true);
	}

	/** Is this place on the screen (not too near its edge)? */
	private static boolean inView(final Camera camera, final Vec3 at, final int w, final int h, final double fovDegrees) {
		final Vec3 way = at.subtract(camera.position());
		final float ahead = dot(way, camera.forwardVector());
		if (ahead <= 0.05F) {
			return false;
		}
		final float left = dot(way, camera.leftVector());
		final float up = dot(way, camera.upVector());
		final double tanUp = Math.tan(Math.toRadians(fovDegrees) / 2.0);
		final double tanSide = tanUp * w / (double) h;
		final double x = w / 2.0 - left / ahead / tanSide * (w / 2.0);
		final double y = h / 2.0 - up / ahead / tanUp * (h / 2.0);
		return x >= INSET && x <= w - INSET && y >= INSET && y <= h - INSET;
	}

	private static float dot(final Vec3 way, final Vector3fc axis) {
		return (float) (way.x * axis.x() + way.y * axis.y() + way.z * axis.z());
	}

	private static int mix(final int from, final int to, final float t) {
		final int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
		final int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
		final int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
		return r << 16 | g << 8 | b;
	}

	private static int alpha(final int rgb, final float a) {
		return Math.clamp(Math.round(a * 255.0F), 0, 255) << 24 | rgb & 0xFFFFFF;
	}
}
