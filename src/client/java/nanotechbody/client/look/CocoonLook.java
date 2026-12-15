package nanotechbody.client.look;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import nanotechbody.form.NanoAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.GlobalPos;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Your Nanite Cocoons, on your screen (1.13.0, see server CocoonServer): a faint beam of nanite light (your suit's light
 * colour) up from each one near you, and with every scan, each one in this world shows where it is with how far, however
 * far it is.
 */
public final class CocoonLook {
	private CocoonLook() {
	}

	/** How near a cocoon has to be for its beam to show (blocks), and how high the beam goes. */
	private static final double BEAM_SEEN = 64.0;
	private static final double BEAM = 24.0;

	private static List<GlobalPos> mine(final LocalPlayer player) {
		final List<GlobalPos> cocoons = player.getAttached(NanoAttachments.COCOONS);
		return cocoons != null ? cocoons : List.of();
	}

	/** Every tick: the beams. */
	public static void tick(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null) {
			return;
		}
		final double pulse = 0.6 + 0.4 * Math.sin(System.currentTimeMillis() / 600.0);
		// (in your suit's light colour: your nanites)
		final int light = nanotechbody.form.SuitColors.lightColor(nanotechbody.form.SuitColors.lights(nanotechbody.form.SuitColors.of(player)));
		for (GlobalPos cocoon : mine(player)) {
			final Vec3 base = Vec3.atCenterOf(cocoon.pos());
			if (cocoon.dimension() != minecraft.level.dimension() || base.distanceToSqr(player.position()) > BEAM_SEEN * BEAM_SEEN) {
				continue;
			}
			final int color = (int) Math.round(110 * pulse) << 24 | light;
			Gizmos.line(base, base.add(0.0, BEAM, 0.0), color, 3.0F);
		}
	}

	/** A scan went out: every cocoon of yours in this world, however far. */
	public static void scanned(final Minecraft minecraft, final float seconds) {
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null) {
			return;
		}
		final List<HorizonMarks.Mark> marks = new ArrayList<>();
		final ItemStack icon = new ItemStack(nanotechbody.item.NanoItems.NANITES);
		for (GlobalPos cocoon : mine(player)) {
			if (cocoon.dimension() == minecraft.level.dimension()) {
				marks.add(new HorizonMarks.Mark(icon, Txt.s("marks.cocoon", "Your cocoon"), Vec3.atCenterOf(cocoon.pos()), cocoon.dimension(), 0xFF9FF0FF));
			}
		}
		if (!marks.isEmpty()) {
			HorizonMarks.show("cocoons", marks, seconds);
		}
	}
}
