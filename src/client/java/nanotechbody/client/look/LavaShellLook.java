package nanotechbody.client.look;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import nanotechbody.NanotechBody;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/**
 * The lava shell, on screen (1.13.0, see server LavaShellServer): a glowing orange box of hardened cubes around anyone whose
 * shell is up, giving off smoke, and for you in first person a hot glow at the edges of the screen.
 */
public final class LavaShellLook {
	private LavaShellLook() {
	}

	/** Hot edges (pale yellow: they show against the lava) and an orange glow between them. */
	private static final int EDGE = 0xFFFFEBA6;
	private static final int ORANGE = 0xFFFF6A1A;
	/** A shell lasts 2 s at most: past this with no word, it's gone anyway (ms). */
	private static final long LONGEST = 3000L;

	/** Shells up: entity id to when they came up (ms). */
	private static final Map<Integer, Long> SHELLS = new HashMap<>();

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "lava_shell"),
			(graphics, delta) -> LavaShellLook.draw(graphics));
	}

	public static void receive(final NanoPayloads.LavaShell shell) {
		final Minecraft minecraft = Minecraft.getInstance();
		final boolean mine = minecraft.player != null && minecraft.player.getId() == shell.entity();
		if (shell.state() == NanoPayloads.LavaShell.UP) {
			SHELLS.put(shell.entity(), System.currentTimeMillis());
			if (mine) {
				Notices.lavaShell(); // ("Your nanites took the heat")
			}
			return;
		}
		SHELLS.remove(shell.entity());
		if (mine && shell.state() == NanoPayloads.LavaShell.CRACKED) {
			Notices.lavaShellCracked();
		}
	}

	public static void clear() {
		SHELLS.clear();
	}

	/** Is this entity's shell up (for tests)? */
	public static boolean up(final int entity) {
		return SHELLS.containsKey(entity);
	}

	public static void tick(final Minecraft minecraft) {
		if (minecraft.level == null || SHELLS.isEmpty()) {
			return;
		}
		final long now = System.currentTimeMillis();
		final Iterator<Map.Entry<Integer, Long>> it = SHELLS.entrySet().iterator();
		while (it.hasNext()) {
			final Map.Entry<Integer, Long> shell = it.next();
			final Entity entity = minecraft.level.getEntity(shell.getKey());
			if (entity == null || now - shell.getValue() > LONGEST) {
				it.remove();
				continue;
			}
			final float pulse = 0.75F + 0.25F * (float) Math.sin((now - shell.getValue()) / 90.0);
			final boolean mine = entity == minecraft.player && minecraft.options.getCameraType() == CameraType.FIRST_PERSON;
			if (!mine) {
				final AABB box = entity.getBoundingBox().inflate(0.18);
				// (seen through the lava around them: that's what it's in)
				Gizmos.cuboid(box, GizmoStyle.strokeAndFill(ARGB.multiplyAlpha(EDGE, pulse), 3.0F, ARGB.multiplyAlpha(ORANGE, 0.32F * pulse)))
					.setAlwaysOnTop();
			}
			if (!mine && minecraft.level.getRandom().nextInt(2) == 0) {
				final AABB box = entity.getBoundingBox();
				minecraft.level.addParticle(ParticleTypes.LARGE_SMOKE, box.minX + minecraft.level.getRandom().nextDouble() * box.getXsize(),
					box.maxY + 0.1, box.minZ + minecraft.level.getRandom().nextDouble() * box.getZsize(), 0.0, 0.06, 0.0);
			}
		}
	}

	/** Your own shell, in first person: the screen's edges glow hot. */
	private static void draw(final GuiGraphicsExtractor graphics) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.options.getCameraType() != CameraType.FIRST_PERSON) {
			return;
		}
		final Long since = SHELLS.get(minecraft.player.getId());
		if (since == null) {
			return;
		}
		final float pulse = 0.7F + 0.3F * (float) Math.sin((System.currentTimeMillis() - since) / 90.0);
		final int w = graphics.guiWidth();
		final int h = graphics.guiHeight();
		final int band = Math.max(24, h / 5);
		final int full = ARGB.multiplyAlpha(0xCCFF6A10, pulse);
		final int clear = 0x00FF6A10;
		graphics.fillGradient(0, 0, w, band, full, clear);
		graphics.fillGradient(0, h - band, w, h, clear, full);
		for (int i = 0; i < band; i += 2) {
			final int color = ARGB.multiplyAlpha(full, 1.0F - (float) i / band);
			graphics.fill(i, 0, i + 2, h, color);
			graphics.fill(w - i - 2, 0, w - i, h, color);
		}
	}
}
