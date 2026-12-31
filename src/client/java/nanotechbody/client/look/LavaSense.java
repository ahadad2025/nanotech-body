package nanotechbody.client.look;

import java.util.List;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Lava warning (1.12.0): your nanites feel heat through the block you're digging. Start digging a block with lava right
 * behind it (or beside it, any side but yours), and that edge of the screen flashes orange, a quiet sizzle, and a note:
 * "Lava right behind this block". Only the block you're digging and the ones touching it: never further (no seeing
 * through the ground). Always on with nanites in you (with the powers on at all).
 */
public final class LavaSense {
	private LavaSense() {
	}

	/** Where the flash is: the edge of the screen facing the lava (all four when it's straight ahead). */
	private enum Side {
		LEFT, RIGHT, TOP, BOTTOM, AHEAD
	}

	/** How long the flash lasts (seconds). */
	private static final double FLASH = 0.7;
	private static final int ORANGE = 0xFF6A10;

	private static @Nullable BlockPos checked;
	private static @Nullable Side side;
	private static long flashed = -1L;
	/** How many warnings this session (for tests). */
	private static int warnings;

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "lava_sense"),
			graphics -> LavaSense.draw(graphics, graphics.deltaTracker()));
	}

	public static int warnings() {
		return warnings;
	}

	/** Every tick: a new block being dug is felt for lava around it, once. */
	public static void tick(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null || minecraft.gameMode == null || !minecraft.gameMode.isDestroying()
			|| !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
			|| !NanoAttachments.get(player).feature(NanoFeatures.MASTER)) {
			checked = null;
			return;
		}
		final BlockPos pos = hit.getBlockPos();
		if (pos.equals(checked)) {
			return;
		}
		checked = pos.immutable();
		// (behind it first: that's where you're about to break through to)
		final Direction yours = hit.getDirection();
		Direction lava = null;
		if (minecraft.level.getFluidState(pos.relative(yours.getOpposite())).is(FluidTags.LAVA)) {
			lava = yours.getOpposite();
		} else {
			for (Direction direction : Direction.values()) {
				if (direction != yours && minecraft.level.getFluidState(pos.relative(direction)).is(FluidTags.LAVA)) {
					lava = direction;
					break;
				}
			}
		}
		if (lava == null) {
			return;
		}
		side = side(minecraft.gameRenderer.mainCamera(), lava);
		flashed = System.currentTimeMillis();
		warnings++;
		player.playSound(SoundEvents.LAVA_EXTINGUISH, 0.25F, 1.7F);
		Notices.show(Txt.s("lava.title", "Lava"), List.<Notices.Piece[]>of(new Notices.Piece[] {new Notices.Piece(lava == yours.getOpposite()
			? Txt.s("lava.behind", "Lava right behind this block") : Txt.s("lava.beside", "Lava right beside this block"), 0xFFFFA050)}), 3.0F);
	}

	/** Which edge of the screen faces the lava, from where you look. */
	private static Side side(final Camera camera, final Direction lava) {
		final Vector3f way = new Vector3f(lava.getStepX(), lava.getStepY(), lava.getStepZ());
		final float ahead = way.dot(camera.forwardVector().x(), camera.forwardVector().y(), camera.forwardVector().z());
		final float left = way.dot(camera.leftVector().x(), camera.leftVector().y(), camera.leftVector().z());
		final float up = way.dot(camera.upVector().x(), camera.upVector().y(), camera.upVector().z());
		if (ahead >= Math.abs(left) && ahead >= Math.abs(up)) {
			return Side.AHEAD;
		}
		if (Math.abs(left) >= Math.abs(up)) {
			return left > 0.0F ? Side.LEFT : Side.RIGHT;
		}
		return up > 0.0F ? Side.TOP : Side.BOTTOM;
	}

	private static void draw(final GuiGraphicsExtractor graphics, final net.minecraft.client.DeltaTracker delta) {
		if (flashed < 0L || side == null) {
			return;
		}
		final double t = (System.currentTimeMillis() - flashed) / 1000.0;
		if (t > FLASH) {
			flashed = -1L;
			return;
		}
		final double strength = t < 0.08 ? t / 0.08 : 1.0 - (t - 0.08) / (FLASH - 0.08);
		final int w = graphics.guiWidth();
		final int h = graphics.guiHeight();
		final int band = Math.max(20, Math.min(w, h) / 7);
		final int full = (int) Math.round(0.55 * strength * 255.0) << 24 | ORANGE;
		final int clear = ORANGE;
		final boolean all = side == Side.AHEAD;
		if (all || side == Side.TOP) {
			graphics.fillGradient(0, 0, w, all ? band / 2 : band, full, clear);
		}
		if (all || side == Side.BOTTOM) {
			graphics.fillGradient(0, h - (all ? band / 2 : band), w, h, clear, full);
		}
		if (all || side == Side.LEFT || side == Side.RIGHT) {
			// (the sides: thin bars fading inwards, as gradients only run up and down)
			final int width = all ? band / 2 : band;
			final int steps = 12;
			for (int i = 0; i < steps; i++) {
				final float k = 1.0F - i / (float) steps;
				final int color = (int) Math.round(0.55 * strength * k * k * 255.0) << 24 | ORANGE;
				final int x0 = i * width / steps;
				final int x1 = (i + 1) * width / steps;
				if (all || side == Side.LEFT) {
					graphics.fill(x0, 0, x1, h, color);
				}
				if (all || side == Side.RIGHT) {
					graphics.fill(w - x1, 0, w - x0, h, color);
				}
			}
		}
	}
}
