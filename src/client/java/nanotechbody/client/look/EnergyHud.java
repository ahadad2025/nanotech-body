package nanotechbody.client.look;

import nanotechbody.NanoMath;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.PowerWheel;
import nanotechbody.client.mixin.HudAccessor;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.SizeRules;
import nanotechbody.form.ThrustRules;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;

/**
 * The energy bar (where powers cost energy, see EnergyRules): a thin bar just above your hunger, with a nanite cube at
 * its start and the number after it. It shows while energy is being used or isn't full, and fades away a moment after
 * it fills up again. Cyan, amber when it's low; while a power you're in is draining it, it shimmers. Above the air
 * bubbles when those show, and above a mount's hearts when you ride one.
 */
public final class EnergyHud {
	private EnergyHud() {
	}

	private static final int CYAN = 0x7FE8FF;
	private static final int AMBER = 0xFFB030;
	/** How long the bar stays after filling up (seconds), the last part fading. */
	private static final float LINGER = 1.5F;
	private static final float FADE = 0.5F;

	private static long fullSince = -1L;
	/** The amount shown, eased toward the real one so the bar doesn't jump between server updates. */
	private static float shown = EnergyRules.MAX;
	private static float lastEnergy = EnergyRules.MAX;
	private static long lastDrop = -1L;

	public static void register() {
		HudElementRegistry.attachElementAfter(VanillaHudElements.AIR_BAR, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "energy_bar"),
			graphics -> EnergyHud.draw(graphics, graphics.deltaTracker()));
		HudElementRegistry.attachElementAfter(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "energy_bar"),
			Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "chill"), ChillHud::draw);
	}

	/** Drawn this frame (the chill's row goes above it then: see ChillHud)? */
	static boolean drawn;

	/** The row the bar sits in: just above hunger (above the air bubbles while they show, and a mount's hearts). */
	static int rowY(final GuiGraphicsExtractor graphics, final LocalPlayer player) {
		int y = graphics.guiHeight() - 39 - 8;
		// a mount's hearts take the hunger row's place (and rows above it)
		final LivingEntity mount = player.getVehicle() instanceof LivingEntity living && living.showVehicleHealth() ? living : null;
		if (mount != null) {
			final int hearts = Math.min(30, (int) (mount.getMaxHealth() + 0.5F) / 2);
			y -= Math.max(0, Mth.ceil(hearts / 10.0F) - 1) * 10;
		}
		// the air bubbles sit just above the hunger row while they show
		if (player.isEyeInFluid(FluidTags.WATER) || player.getAirSupply() < player.getMaxAirSupply()) {
			y -= 10;
		}
		return y;
	}

	private static void draw(final GuiGraphicsExtractor graphics, final DeltaTracker delta) {
		drawn = false;
		if (!SentryView.on()) {
			Minecraft minecraft = Minecraft.getInstance();
			LocalPlayer player = minecraft.player;
			if (player != null && NanoSettings.enabled && minecraft.gameMode != null) {
				NanoState state = NanoAttachments.get(player);
				ItemStack repeat = state.absorbed() ? PowerWheel.lastIcon(player) : null;
				if (repeat != null && !NanoInput.WHEEL_KEY.isUnbound()) {
					graphics.pose().pushMatrix();
					graphics.pose().translate(graphics.guiWidth() / 2, rowY(graphics, player) - 2.0F);
					graphics.pose().scale(0.5F, 0.5F);
					graphics.item(repeat, 0, 0);
					graphics.pose().popMatrix();
				}

				if (minecraft.gameMode.canHurtPlayer()) {
					if (state.absorbed() && EnergyRules.fair(player)) {
						float energy = NanoAttachments.energy(player);
						long now = System.nanoTime();
						if (energy < lastEnergy - 0.001F) {
							lastDrop = now;
						}

						lastEnergy = energy;
						shown = shown + (energy - shown) * 0.35F;
						if (Math.abs(energy - shown) < 0.05F) {
							shown = energy;
						}

						boolean draining = EnergyRules.upkeep(player, state, SizeRules.size(player), false, false) > 0.0F;
						float most = EnergyRules.max(player);
						float alpha;
						if (energy >= most - 0.001F && energy <= most + 0.5F && !draining) {
							if (fullSince < 0L) {
								fullSince = now;
							}

							float since = (float)(now - fullSince) / 1.0E9F;
							alpha = NanoMath.clamp((1.5F - since) / 0.5F, 0.0F, 1.0F);
							if (alpha <= 0.0F) {
								return;
							}
						} else {
							fullSince = -1L;
							alpha = 1.0F;
						}

						float slideIn = BigMoment.energyIn();
						if (!(slideIn <= 0.0F)) {
							alpha *= slideIn;
							int xRight = graphics.guiWidth() / 2 + 91;
							int y = rowY(graphics, player) + Math.round((1.0F - slideIn) * 10.0F);
							drawn = true;
							float seconds = (float)(now % 1000000000000L) / 1.0E9F;
							int left = flightLeft(player, state, energy);
							if (left >= 0 && lastLeft > 10 && left <= 10 || left >= 0 && lastLeft > 5 && left <= 5) {
								minecraft.getSoundManager()
									.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, left <= 5 ? 1.6F : 1.1F, left <= 5 ? 0.5F : 0.3F));
							}

							lastLeft = left;
							Component said = ((HudAccessor)minecraft.gui.hud).nanotech$getOverlayMessage();
							boolean shortOf = said != null
								&& ((HudAccessor)minecraft.gui.hud).nanotech$getOverlayMessageTime() > 20
								&& said.getContents() instanceof TranslatableContents words
								&& words.getKey().equals("nanotechbody.energy.not_enough");
							boolean warning = (left >= 0 && left <= 10 || shortOf) && Mth.sin(seconds * ((left < 0 || left > 5) && !shortOf ? 10.0F : 18.0F)) > 0.0F;
							boolean low = energy <= 20.0F || warning;
							int color = low ? 16756784 : 8382719;
							float ceiling = EnergyRules.ceiling(player);
							float over = Math.max(0.0F, shown - most);
							float total = ceiling + over;
							int width = Math.round(80.0F * Math.min(total, 175.0F) / 100.0F);
							int cubeLeft = xRight - 1 - width;
							graphics.fill(cubeLeft, y, cubeLeft + 6, y + 6, ARGB.color((int)(230.0F * alpha), 16, 24, 28));
							graphics.fill(cubeLeft + 1, y + 1, cubeLeft + 5, y + 5, ARGB.color((int)(255.0F * alpha), color));
							graphics.fill(cubeLeft + 1, y + 1, cubeLeft + 5, y + 2, ARGB.color((int)(255.0F * alpha), 16777215));
							int barLeft = cubeLeft + 8;
							int barRight = xRight - 1;
							graphics.fill(barLeft - 1, y, barRight + 1, y + 6, ARGB.color((int)(200.0F * alpha), 8, 12, 16));
							int filled = Math.round((barRight - barLeft) * NanoMath.clamp(Math.min(shown, most) / total, 0.0F, 1.0F));
							if (filled > 0) {
								float glow = 1.0F;
								if (draining) {
									glow = 0.8F + 0.2F * Mth.sin(seconds * 9.0F);
								}

								if (low && lastDrop > 0L && (float)(now - lastDrop) / 1.0E9F < 0.4F) {
									glow = 1.25F;
								}

								graphics.fill(barLeft, y + 1, barLeft + filled, y + 5, ARGB.color((int)(255.0F * alpha), scale(color, glow)));
								graphics.fill(barLeft, y + 1, barLeft + filled, y + 2, ARGB.color((int)(200.0F * alpha), scale(color, 1.3F * glow)));
							}

							int ceilingRight = barLeft + Math.round((barRight - barLeft) * ceiling / total);
							float held = EnergyRules.held(player);
							if (held > 0.0F) {
								int heldLeft = ceilingRight - Math.round((barRight - barLeft) * held / total);
								graphics.fill(heldLeft, y + 1, ceilingRight, y + 5, ARGB.color((int)(170.0F * alpha), 42, 58, 68));

								for (int x = heldLeft + 1; x < ceilingRight; x += 3) {
									graphics.fill(x, y + 1, x + 1, y + 5, ARGB.color((int)(200.0F * alpha), 90, 122, 136));
								}
							}

							if (over > 0.0F && ceilingRight < barRight) {
								for (int x = ceilingRight; x < barRight; x++) {
									float flicker = 0.7F + 0.3F * Mth.sin(seconds * 23.0F + x * 1.7F);
									graphics.fill(x, y + 1, x + 1, y + 5, ARGB.color((int)(255.0F * alpha), scale(12577023, flicker)));
									if (Mth.sin(seconds * 31.0F + x * 2.3F) > 0.85F) {
										graphics.fill(x, y, x + 1, y + 1, ARGB.color((int)(230.0F * alpha), 16777215));
									}
								}
							}

							String number = left >= 0
								? Txt.s("hud.flight_left", "about %s s", new Object[]{left})
								: (
									NanoSettings.flightTime && state.form() == NanoForm.GLIDER && energy < EnergyRules.max(player) - 0.001F
										? "+" + Mth.floor(energy)
										: Integer.toString(Mth.floor(energy))
								);
							graphics.text(minecraft.font, number, barRight + 4, y - 1, ARGB.color((int)(255.0F * alpha), low ? 16756784 : 14219007), true);
						}
					} else {
						fullSince = -1L;
						shown = 100.0F;
					}
				}
			}
		}
	}

	/** The flight time left shown last frame (seconds; -1: none), to beep as it passes 10 and 5. */
	private static int lastLeft = -1;

	/**
	 * How many seconds of flight are left at what you're spending right now, on thrusters or as the swarm (-1: not flying
	 * that way, or the plain number's wanted: see NanoSettings.flightTime).
	 */
	public static int flightLeft(final LocalPlayer player, final NanoState state, final float energy) {
		if (!NanoSettings.flightTime || state.form() != NanoForm.THRUST && state.form() != NanoForm.SWARM) {
			return -1;
		}
		final net.minecraft.world.entity.player.Input keys = player.input.keyPresses;
		final float perTick = EnergyRules.upkeep(player, state, SizeRules.size(player), keys.sprint() && keys.forward(),
			nanotechbody.form.ThrustRules.cruising(player));
		return perTick <= 0.0F ? -1 : (int) (energy / (perTick * 20.0F));
	}

	/** A color made lighter (or darker), each channel capped. */
	private static int scale(final int rgb, final float by) {
		final int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * by));
		final int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * by));
		final int b = Math.min(255, Math.round((rgb & 0xFF) * by));
		return (r << 16) | (g << 8) | b;
	}
}
