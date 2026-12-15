package nanotechbody.client.look;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.ListenServer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Listening for villages (1.12.0, see server ListenServer), on your screen: your cubes settle and a slow ring of them
 * rolls out over the ground while you stand still; then a deep echo, and the villages it came back from show where they
 * are for {@link #SHOW} seconds (a bell, and how far). Nothing near: "Nothing out there".
 */
public final class ListenLook {
	private ListenLook() {
	}

	/** How long the villages stay on screen (seconds). */
	public static final float SHOW = 20.0F;

	/** Where you stood to listen, and since when (ms), or null while not listening. */
	private static @Nullable Vec3 standing;
	private static long since;
	/** When the last echo came back (ms), for the wait. */
	private static long heard = -1L;

	/** Why you can't listen right now (null: you can). */
	public static @Nullable String whyNot(final LocalPlayer player) {
		if (standing != null) {
			return Txt.s("listen.listening", "Listening...");
		}
		final long wait = heard < 0L ? 0L : ListenServer.COOLDOWN * 50L - (System.currentTimeMillis() - heard);
		if (wait > 0L) {
			return Txt.s("listen.wait", "Your ears are still ringing: %s s", (int) Math.ceil(wait / 1000.0));
		}
		return null;
	}

	/** Starts listening (said why not, when it can't). */
	public static void start(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || !NanoAttachments.get(player).feature(NanoFeatures.LISTEN)) {
			return;
		}
		final String why = whyNot(player);
		if (why != null) {
			minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal(why), false);
			return;
		}
		if (!EnergyRules.affords(player, EnergyRules.LISTEN)) {
			minecraft.gui.hud.setOverlayMessage(Txt.t("energy.not_enough", "Not enough energy (needs %s, you have %s)", (int) EnergyRules.LISTEN,
				(int) NanoAttachments.energy(player)), false);
			return;
		}
		nanotechbody.client.NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.LISTEN));
		standing = player.position();
		since = System.currentTimeMillis();
		minecraft.gui.hud.setOverlayMessage(Txt.t("listen.hold_still", "Listening: hold still..."), false);
		player.playSound(SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5F, 0.5F);
		ring(player);
	}

	/** A slow ring of faint cubes rolling out over the ground from your feet. */
	private static void ring(final LocalPlayer player) {
		final RandomSource random = player.getRandom();
		final int count = 90;
		for (int k = 0; k < count; k++) {
			final double angle = (k + random.nextFloat() * 0.5F) * Math.PI * 2.0 / count;
			final float c = (float) Math.cos(angle);
			final float s = (float) Math.sin(angle);
			final float speed = 7.0F + random.nextFloat();
			Dust.nanite(player.getX() + c * 0.3, player.getY() + 0.05, player.getZ() + s * 0.3, c * speed, 0.0F, s * speed, 1.6F,
				random.nextInt(5) == 0 ? 0xFFFFE6A8 : 0xFFE0B060, 0.028F + 0.01F * random.nextFloat(), 0.0F, 1.2F, Dust.NO_FLOOR,
				player.getId(), 1.4F, true);
		}
	}

	/** Every tick: walking off while listening spoils it (the world says so too). */
	public static void tick(final Minecraft minecraft) {
		if (standing != null && System.currentTimeMillis() - since > 6000L) {
			standing = null; // (no answer: the world must not have the mod's newer half)
		}
	}

	public static void receive(final NanoPayloads.Listened message) {
		final Minecraft minecraft = Minecraft.getInstance();
		final LocalPlayer player = minecraft.player;
		standing = null;
		if (player == null || minecraft.level == null) {
			return;
		}
		switch (message.how()) {
			case ListenServer.MOVED -> minecraft.gui.hud.setOverlayMessage(Txt.t("listen.moved", "You moved: the echo was lost"), false);
			case ListenServer.WAIT -> minecraft.gui.hud.setOverlayMessage(Txt.t("listen.wait", "Your ears are still ringing: %s s", message.value()), false);
			case ListenServer.HEARD -> {
				heard = System.currentTimeMillis();
				player.playSound(SoundEvents.BELL_RESONATE, 0.9F, 0.5F);
				if (message.villages().isEmpty()) {
					minecraft.gui.hud.setOverlayMessage(Txt.t("listen.nothing", "Nothing out there"), false);
					return;
				}
				final List<HorizonMarks.Mark> marks = new ArrayList<>();
				for (BlockPos village : message.villages()) {
					marks.add(new HorizonMarks.Mark(new ItemStack(Items.BELL), Txt.s("listen.village", "Village"), Vec3.atCenterOf(village),
						minecraft.level.dimension(), 0xFFFFD98A));
				}
				HorizonMarks.show("villages", marks, SHOW);
				minecraft.gui.hud.setOverlayMessage(message.villages().size() == 1 ? Txt.t("listen.heard_one", "An echo from a village")
					: Txt.t("listen.heard", "Echoes from %s villages", message.villages().size()), false);
			}
			default -> {
			}
		}
	}
}
