package nanotechbody.client.look;

import nanotechbody.NanoMath;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.cloud.SayShape;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Saying it big, in first person (1.8.0): as the letters take off, your view floats out in front of them and turns round
 * so you can read them (they face it, the way they face everyone watching), the way the game's own front view sits in
 * front of you. The mouse swings it round them. As they pour back in, the view follows them down into you, then floats
 * back into your eyes (straight away if you're moving off).
 */
public final class SayView {
	private SayView() {
	}

	/** Where the view goes this frame, and which way it looks. */
	public record View(Vec3 position, float yaw, float pitch) {
	}

	/** Out and back: how long it takes (seconds). */
	private static final float OUT = 0.9F;
	private static final float BACK = 0.6F;
	/** How far round it can swing up or down (degrees): it stays in front of them, not under or over. */
	private static final float MOST_PITCH = 25.0F;

	/** Following the letters down as they pour back into you (seconds), before floating back into your eyes. */
	private static final float FOLLOW = 1.3F;
	/** Where the view looks once they've poured back in: your middle. */
	private static final float BODY = 1.0F;

	/** How far out the view is (0: your eyes, 1: in front of the letters). */
	private static float out;
	private static long lastNanos;
	/** Where the letters' middle is (above your feet) and how far out to look at them from, kept for floating back. */
	private static float middle = SayShape.BOTTOM + 1.0F;
	private static float away = 3.0F;
	/** When they started pouring back in (System.nanoTime; 0: not yet), and whether the view is following them down. */
	private static long pouredNanos;
	private static boolean following;

	/** Your own letters in first person, floating out or back: where the view goes (null: your eyes, as usual). */
	public static @Nullable View view(final @Nullable Entity entity, final Vec3 eyes, final float yaw, final float pitch, final boolean thirdPerson) {
		final long now = System.nanoTime();
		final float dt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
		lastNanos = now;
		if (!(entity instanceof LocalPlayer player) || thirdPerson || !NanoSettings.enabled) {
			out = 0.0F;
			pouredNanos = 0L;
			return null;
		}
		final boolean saying = NanoAttachments.get(player).form() == NanoForm.SAY;
		float look = middle;
		if (saying) {
			out = Math.min(1.0F, out + dt / OUT);
			pouredNanos = 0L;
			middle = SayShape.BOTTOM + SayShape.ownHeight() * 0.5F;
			away = fit(SayShape.ownWidth(), SayShape.ownHeight());
			look = middle;
		} else if (out > 0.0F) {
			if (pouredNanos == 0L) {
				pouredNanos = now;
				following = out >= 1.0F; // (cut short before it was all up: straight back)
			}
			following &= !moving(Minecraft.getInstance());
			final float since = (now - pouredNanos) / 1.0E9F;
			final float down = following ? smooth(since / FOLLOW) : 0.0F;
			look = middle + (BODY - middle) * down;
			if (!following || since >= FOLLOW) {
				out = Math.max(0.0F, out - dt / BACK);
			}
		}
		if (out <= 0.0F) {
			return null;
		}
		final float scale = player.getScale();
		final float a = smooth(out);
		// like the game's front view, but round the letters' middle instead of your head
		final Vec3 feet = eyes.subtract(0.0, player.getEyeHeight(), 0.0);
		final Vec3 pivot = feet.add(0.0, look * scale, 0.0);
		final float swing = nanotechbody.NanoMath.clamp(pitch, -MOST_PITCH, MOST_PITCH);
		final Vec3 front = room(player, pivot, pivot.add(Vec3.directionFromRotation(swing, yaw).scale(away * scale)));
		return new View(eyes.lerp(front, a), yaw + 180.0F * a, Mth.lerp(a, pitch, -swing));
	}

	/** Heading off (any of the movement keys down)? Then the view comes straight back. */
	private static boolean moving(final Minecraft minecraft) {
		final net.minecraft.client.Options keys = minecraft.options;
		return keys.keyUp.isDown() || keys.keyDown.isDown() || keys.keyLeft.isDown() || keys.keyRight.isDown() || keys.keyJump.isDown()
			|| keys.keyShift.isDown();
	}

	private static float smooth(final float x) {
		final float t = Math.max(0.0F, Math.min(1.0F, x));
		return t * t * (3.0F - 2.0F * t);
	}

	/** How far out to stand to see all of them, with a little room around. */
	private static float fit(final float width, final float height) {
		final Minecraft minecraft = Minecraft.getInstance();
		final double tall = Math.tan(Math.toRadians(minecraft.options.fov().get()) * 0.5);
		final double wide = tall * Math.max(0.5, minecraft.getWindow().getWidth() / (double) Math.max(1, minecraft.getWindow().getHeight()));
		final double need = Math.max((width * 0.5 + 0.6) / wide, (height * 0.5 + 0.5) / tall);
		return (float) Math.max(3.0, need);
	}

	/** Out toward there, but not into a wall: stopping a little short of whatever's in the way. */
	private static Vec3 room(final Entity entity, final Vec3 from, final Vec3 want) {
		final HitResult hit = entity.level().clip(new ClipContext(from, want, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, entity));
		if (hit.getType() == HitResult.Type.MISS) {
			return want;
		}
		final Vec3 way = hit.getLocation().subtract(from);
		final double length = way.length();
		return length < 1.0E-3 ? from : from.add(way.scale(Math.max(0.0, length - 0.3) / length));
	}

	/** Is the view out in front of your letters (or floating back), so your own cubes need drawing? */
	public static boolean out() {
		return out > 0.0F;
	}
}
