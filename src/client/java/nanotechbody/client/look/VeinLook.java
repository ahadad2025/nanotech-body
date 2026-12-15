package nanotechbody.client.look;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.net.NanoPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;

/**
 * A whole vein coming out (1.12.0, see server VeinServer): for a moment every block of it lights up in the nanites' light,
 * through the stone, so you see what's coming; each one goes dark as it's dug.
 */
public final class VeinLook {
	private VeinLook() {
	}

	/** How long the blocks stay lit (milliseconds), the last part fading. */
	private static final long HOLD = 1600L;
	private static final long FADE = 500L;
	private static final int COLOR = 0xFF9FF0FF;

	private static final List<BlockPos> BLOCKS = new ArrayList<>();
	private static long since;

	public static void receive(final NanoPayloads.Vein message) {
		if (message.blocks().isEmpty()) {
			// (none: you dug one standing, where crouching would have taken the rest; said once ever)
			Minecraft.getInstance().execute(Notices::veinHint);
			return;
		}
		synchronized (BLOCKS) {
			BLOCKS.clear();
			BLOCKS.addAll(message.blocks());
			since = System.currentTimeMillis();
		}
	}

	public static void clear() {
		synchronized (BLOCKS) {
			BLOCKS.clear();
		}
	}

	/** How many blocks the last vein lit (for tests). */
	public static int count() {
		synchronized (BLOCKS) {
			return BLOCKS.size();
		}
	}

	/** Every tick: the lit blocks still there. */
	public static void tick(final Minecraft minecraft) {
		if (minecraft.level == null) {
			return;
		}
		synchronized (BLOCKS) {
			if (BLOCKS.isEmpty()) {
				return;
			}
			final long age = System.currentTimeMillis() - since;
			if (age > HOLD) {
				BLOCKS.clear();
				return;
			}
			final float light = Math.min(Math.min(1.0F, age / 120.0F), (HOLD - age) / (float) FADE);
			if (light <= 0.0F) {
				return;
			}
			for (BlockPos pos : BLOCKS) {
				if (minecraft.level.getBlockState(pos).isAir()) {
					continue; // (dug already)
				}
				Gizmos.cuboid(new AABB(pos).deflate(0.02), GizmoStyle.strokeAndFill(ARGB.multiplyAlpha(COLOR, light), 2.0F,
					ARGB.multiplyAlpha(COLOR, light * 0.18F))).setAlwaysOnTop();
			}
		}
	}
}
