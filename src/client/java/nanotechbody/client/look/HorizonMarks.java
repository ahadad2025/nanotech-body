package nanotechbody.client.look;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Places shown on your screen where they are (1.12.0): home after a scan, villages you listened for, your markers. Each is
 * a small icon with its name and how far it is, sitting over the place itself, or held at the edge of the screen on the
 * side it's on when it's out of view (behind you: at the side nearer to turning to it). Only places in the world you're in.
 */
public final class HorizonMarks {
	private HorizonMarks() {
	}

	/** A place to show: until when (System.currentTimeMillis), and how it fades out at the end. */
	public record Mark(ItemStack icon, @Nullable String name, Vec3 at, ResourceKey<Level> dimension, int color) {
	}

	private record Group(List<Mark> marks, long until) {
	}

	/** The last bit of a group's time, fading out (ms). */
	private static final long FADE = 1500L;
	/** How far in from the screen's edge a held mark sits (gui pixels). */
	private static final int INSET = 14;
	private static final Map<String, Group> GROUPS = new HashMap<>();

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "horizon_marks"),
			(graphics, delta) -> HorizonMarks.draw(graphics));
	}

	/** Shows these places (in place of whatever this group showed) for this many seconds. */
	public static void show(final String group, final List<Mark> marks, final float seconds) {
		synchronized (GROUPS) {
			GROUPS.put(group, new Group(List.copyOf(marks), System.currentTimeMillis() + (long) (seconds * 1000.0F)));
		}
	}

	public static void hide(final String group) {
		synchronized (GROUPS) {
			GROUPS.remove(group);
		}
	}

	public static void clear() {
		synchronized (GROUPS) {
			GROUPS.clear();
		}
	}

	/** The places a group shows right now (for tests). */
	public static List<Mark> showing(final String group) {
		synchronized (GROUPS) {
			final Group shown = GROUPS.get(group);
			return shown == null || shown.until() < System.currentTimeMillis() ? List.of() : shown.marks();
		}
	}

	/** "412 m" (or "1.3 km"). */
	public static String distance(final double blocks) {
		return blocks >= 1000.0 ? Txt.s("marks.km", "%s km", String.format(java.util.Locale.ROOT, "%.1f", blocks / 1000.0))
			: Txt.s("marks.m", "%s m", (int) Math.round(blocks));
	}

	private static void draw(final GuiGraphicsExtractor graphics) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null || minecraft.player == null) {
			return;
		}
		final long now = System.currentTimeMillis();
		final List<Mark> marks = new ArrayList<>();
		final List<Float> fades = new ArrayList<>();
		synchronized (GROUPS) {
			GROUPS.values().removeIf(group -> group.until() < now);
			for (Group group : GROUPS.values()) {
				final float fade = Math.min(1.0F, (group.until() - now) / (float) FADE);
				for (Mark mark : group.marks()) {
					if (mark.dimension() == minecraft.level.dimension()) {
						marks.add(mark);
						fades.add(fade);
					}
				}
			}
		}
		if (marks.isEmpty()) {
			return;
		}
		final Camera camera = minecraft.gameRenderer.mainCamera();
		final int w = graphics.guiWidth();
		final int h = graphics.guiHeight();
		final Font font = minecraft.font;
		for (int i = 0; i < marks.size(); i++) {
			final Mark mark = marks.get(i);
			final float[] at = place(camera, mark.at(), w, h, minecraft.options.fov().get());
			final int x = Math.round(at[0]);
			final int y = Math.round(at[1]);
			final int alpha = Math.max(8, Math.round(255.0F * fades.get(i)));
			graphics.item(mark.icon(), x - 8, y - 8);
			final double blocks = Math.sqrt(mark.at().distanceToSqr(minecraft.player.position()));
			final String label = (mark.name() != null && !mark.name().isEmpty() ? mark.name() + "  " : "") + distance(blocks);
			final int width = font.width(label);
			final int left = Math.max(2, Math.min(w - width - 2, x - width / 2));
			final int top = y + 10 > h - 12 ? y - 20 : y + 10;
			graphics.fill(left - 2, top - 1, left + width + 2, top + 9, (alpha * 3 / 8) << 24);
			graphics.text(font, label, left, top, alpha << 24 | (mark.color() & 0xFFFFFF), true);
		}
	}

	/** Where on the screen a place is: over it when it's in view, held at the nearest edge otherwise. */
	private static float[] place(final Camera camera, final Vec3 at, final int w, final int h, final int fovDegrees) {
		final Vec3 way = at.subtract(camera.position());
		final float ahead = dot(way, camera.forwardVector());
		final float left = dot(way, camera.leftVector());
		final float up = dot(way, camera.upVector());
		final double tanUp = Math.tan(Math.toRadians(fovDegrees) / 2.0);
		final double tanSide = tanUp * w / (double) h;
		float x;
		float y;
		if (ahead > 0.05F) {
			x = (float) (w / 2.0 - left / ahead / tanSide * (w / 2.0));
			y = (float) (h / 2.0 - up / ahead / tanUp * (h / 2.0));
			if (x < INSET || x > w - INSET || y < INSET || y > h - INSET) {
				// out of view: along the line from the middle of the screen out to it, stopped at the edge
				final float dx = x - w / 2.0F;
				final float dy = y - h / 2.0F;
				final float scale = Math.min(Math.abs((w / 2.0F - INSET) / (dx == 0.0F ? 1.0E-4F : dx)),
					Math.abs((h / 2.0F - INSET) / (dy == 0.0F ? 1.0E-4F : dy)));
				x = w / 2.0F + dx * Math.min(1.0F, scale);
				y = h / 2.0F + dy * Math.min(1.0F, scale);
			}
		} else {
			// behind you: on the side it's nearer to turning to, level with how high it is
			x = left > 0.0F ? INSET : w - INSET;
			y = (float) Math.max(INSET, Math.min(h - INSET, h / 2.0 - Math.signum(up) * Math.min(1.0, Math.abs(up) / Math.max(1.0, Math.abs(ahead)))
				* (h / 2.0 - INSET)));
		}
		return new float[] {x, y};
	}

	private static float dot(final Vec3 way, final Vector3fc axis) {
		return (float) (way.x * axis.x() + way.y * axis.y() + way.z * axis.z());
	}
}
