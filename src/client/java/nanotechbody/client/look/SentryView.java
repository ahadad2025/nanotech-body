package nanotechbody.client.look;

import nanotechbody.client.NanoInput;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import nanotechbody.NanoSounds;
import nanotechbody.Txt;
import nanotechbody.bloom.TameSentry;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class SentryView {
	private static final int CYAN = 4646130;
	private static final float COMES = 0.35F;
	private static @Nullable TameSentry through;
	private static float yaw;
	private static float pitch;
	private static float sentYaw;
	private static float sentPitch;
	private static int sentAt;
	private static int tick;
	private static int last;
	private static float health;
	private static long since;
	private static CameraType before = CameraType.FIRST_PERSON;

	private SentryView() {
	}

	public static void init() {
		TameSentry.here = sentry -> sentry == through ? new float[]{yaw, pitch} : null;
	}

	public static boolean on() {
		return through != null;
	}

	public static List<TameSentry> mine(final Minecraft minecraft) {
		List<TameSentry> all = new ArrayList<>();
		if (minecraft.level != null && minecraft.player != null) {
			for (Entity entity : minecraft.level.entitiesForRendering()) {
				if (entity instanceof TameSentry sentry && sentry.isAlive() && sentry.isOwner(minecraft.player)) {
					all.add(sentry);
				}
			}
		}

		all.sort(Comparator.comparingInt(Entity::getId));
		return all;
	}

	public static @Nullable String whyNot(final LocalPlayer player) {
		return NanoAttachments.get(player).form() != NanoForm.HUMAN ? Txt.s("wheel.sentry.why_not", "Go back to your own body first", new Object[0]) : null;
	}

	public static void start(final Minecraft minecraft) {
		List<TameSentry> all = mine(minecraft);
		if (!all.isEmpty() && minecraft.player != null && whyNot(minecraft.player) == null) {
			TameSentry one = all.stream().min(Comparator.comparingDouble(sentryx -> sentryx.distanceToSqr(minecraft.player))).orElseThrow();

			for (TameSentry sentry : all) {
				if (sentry.getId() == last) {
					one = sentry;
				}
			}

			for (TameSentry sentry : all) {
				if (sentry.sees() != 0) {
					one = sentry;
				}
			}

			before = minecraft.options.getCameraType();
			minecraft.options.setCameraType(CameraType.FIRST_PERSON);
			health = minecraft.player.getHealth();
			look(minecraft, one);
		}
	}

	private static void look(final Minecraft minecraft, final TameSentry sentry) {
		if (through != null) {
			tell(through, false);
		}

		through = sentry;
		last = sentry.getId();
		since = System.nanoTime();
		Vec3 way = sentry.lensWay(1.0F);
		yaw = (float)(Mth.atan2(way.z, way.x) * (180.0 / Math.PI)) - 90.0F;
		pitch = (float)(-(Math.asin(Math.clamp(way.y, -1.0, 1.0)) * (180.0 / Math.PI)));
		minecraft.setCameraEntity(sentry);
		tell(sentry, true);
		if (minecraft.player != null) {
			minecraft.player.playSound(NanoSounds.SENTRY_EYE_ON, 0.5F, 0.8F);
		}
	}

	public static void stop(final Minecraft minecraft) {
		if (through != null) {
			tell(through, false);
			through = null;
			if (minecraft.player != null) {
				minecraft.setCameraEntity(minecraft.player);
				minecraft.options.setCameraType(before);
				minecraft.player.playSound(NanoSounds.SENTRY_EYE_OFF, 0.5F, 0.8F);
			}
		}
	}

	private static void tell(final TameSentry sentry, final boolean on) {
		sentYaw = yaw;
		sentPitch = pitch;
		sentAt = tick;
		if (ClientPlayNetworking.canSend(TameSentry.Look.TYPE)) {
			ClientPlayNetworking.send(new TameSentry.Look(sentry.getId(), yaw, pitch, on));
		}
	}

	public static boolean tick(final Minecraft minecraft) {
		tick++;
		if (through == null) {
			return false;
		}

		LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null || through.isRemoved() || !through.isAlive() || minecraft.level.getEntity(through.getId()) != through) {
			stop(minecraft);
			return false;
		}

		if (!(player.getHealth() < health - 0.01F) && player.hurtTime <= 0 && player.isAlive() && minecraft.gui.screen() == null) {
			health = player.getHealth();
			player.xxa = 0.0F;
			player.zza = 0.0F;
			player.setJumping(false);
			if (minecraft.getCameraEntity() != through) {
				minecraft.setCameraEntity(through);
			}

			if (tick - sentAt >= 2 && (Math.abs(Mth.wrapDegrees(yaw - sentYaw)) > 0.4F || Math.abs(pitch - sentPitch) > 0.4F) || tick - sentAt >= 15) {
				tell(through, true);
			}

			return true;
		} else {
			stop(minecraft);
			return false;
		}
	}

	public static void keys(final Minecraft minecraft) {
		boolean back = NanoInput.pressed(minecraft.options.keyShift)
			| NanoInput.pressed(minecraft.options.keyInventory)
			| NanoInput.pressed(minecraft.options.keyTogglePerspective);
		int next = (NanoInput.pressed(minecraft.options.keyRight) | NanoInput.pressed(minecraft.options.keyUp) ? 1 : 0)
			- (NanoInput.pressed(minecraft.options.keyLeft) | NanoInput.pressed(minecraft.options.keyDown) ? 1 : 0);

		for (KeyMapping key : minecraft.options.keyMappings) {
			while (key.consumeClick()) {
			}
		}

		if (back) {
			stop(minecraft);
		} else {
			List<TameSentry> all = mine(minecraft);
			if (next != 0 && all.size() > 1) {
				look(minecraft, all.get(Math.floorMod(all.indexOf(through) + next, all.size())));
			}
		}
	}

	public static void turn(final double x, final double y) {
		yaw = Mth.wrapDegrees(yaw + (float)x * 0.15F);
		pitch = Math.clamp(pitch + (float)y * 0.15F, -90.0F, 90.0F);
	}

	public static boolean draw(final GuiGraphicsExtractor graphics) {
		TameSentry sentry = through;
		Minecraft minecraft = Minecraft.getInstance();
		if (sentry != null && minecraft.player != null) {
			float t = Math.clamp((float)(System.nanoTime() - since) / 1.0E9F / 0.35F, 0.0F, 1.0F);
			float a = t * t * (3.0F - 2.0F * t);
			int w = graphics.guiWidth();
			int h = graphics.guiHeight();
			Font font = minecraft.font;
			if (a < 1.0F) {
				int shut = Math.round(h * 0.5F * (1.0F - a));
				graphics.fill(0, 0, w, shut, -16117226);
				graphics.fill(0, h - shut, w, h, -16117226);
			}

			int in = Math.round(Math.min(w, h) * (0.06F + 0.05F * (1.0F - a)));
			int long1 = Math.max(10, h / 14);
			int line = color(4646130, 0.75F * a);

			for (int k = 0; k < 4; k++) {
				boolean right = (k & 1) != 0;
				boolean low = (k & 2) != 0;
				int x = right ? w - in : in;
				int y = low ? h - in : in;
				graphics.fill(right ? x - long1 : x, low ? y - 1 : y, right ? x : x + long1, low ? y : y + 1, line);
				graphics.fill(right ? x - 1 : x, low ? y - long1 : y, right ? x : x + 1, low ? y : y + long1, line);
			}

			int r = 9;
			boolean sees = sentry.sees() != 0;

			for (int k = 0; k < 40; k++) {
				double turn = (Math.PI * 2) * k / 40.0;
				if (!(Math.abs(Math.IEEEremainder(turn + (Math.PI / 4), Math.PI / 2)) < 0.3)) {
					int x = w / 2 + (int)Math.round(Math.cos(turn) * 9.0);
					int y = h / 2 + (int)Math.round(Math.sin(turn) * 9.0);
					graphics.fill(x, y, x + 1, y + 1, color(sees ? 16777215 : 4646130, (sees ? 0.9F : 0.5F) * a));
				}
			}

			graphics.fill(w / 2, h / 2, w / 2 + 1, h / 2 + 1, color(16777215, 0.8F * a));
			List<TameSentry> all = mine(minecraft);
			Vec3 you = minecraft.player.position();
			double far = you.distanceTo(sentry.position());
			String name = sentry.getDisplayName().getString();
			if (all.size() > 1) {
				name = name + "  " + (all.indexOf(sentry) + 1) + "/" + all.size();
			}

			String where = far < 3.0
				? Txt.s("sentry_view.here", "right by you", new Object[0])
				: Txt.s(
					"sentry_view.where",
					"%s blocks %s of you",
					new Object[]{String.format(Locale.ROOT, "%d", Math.round(far)), TameSentry.way(you, sentry.position()).getString()}
				);
			graphics.text(font, name, (w - font.width(name)) / 2, in + 5, color(16777215, a), true);
			graphics.text(font, where, (w - font.width(where)) / 2, in + 16, color(4646130, 0.9F * a), true);
			if (sees && minecraft.level != null && minecraft.level.getEntity(sentry.sees()) instanceof Entity one) {
				String what = one.getDisplayName().getString() + ", " + Math.round(one.distanceTo(sentry)) + " m";
				graphics.text(font, what, w / 2 + 9 + 6, h / 2 - 4, color(16777215, 0.95F * a), true);
			}

			String keys = Txt.s("sentry_view.back", "%s: back to yourself", new Object[]{minecraft.options.keyShift.getTranslatedKeyMessage().getString()});
			if (all.size() > 1) {
				keys = Txt.s(
						"sentry_view.next",
						"%s / %s: the next one",
						new Object[]{
							minecraft.options.keyLeft.getTranslatedKeyMessage().getString(), minecraft.options.keyRight.getTranslatedKeyMessage().getString()
						}
					)
					+ "     "
					+ keys;
			}

			graphics.text(font, keys, (w - font.width(keys)) / 2, h - in - 14, color(14214376, 0.85F * a), true);
			double open = Math.tan(Math.toRadians(17.0)) / Math.tan(Math.toRadians(minecraft.options.fov().get().intValue() * 0.5));
			int light = (int)Math.round(h * 0.5 * open);

			for (int k = 0; k < 180; k += 3) {
				double turn = (Math.PI * 2) * k / 180.0;
				int x = w / 2 + (int)Math.round(Math.cos(turn) * light);
				int y = h / 2 + (int)Math.round(Math.sin(turn) * light);
				graphics.fill(x, y, x + 1, y + 1, color(4646130, 0.4F * a));
			}

			return true;
		} else {
			return false;
		}
	}

	private static int color(final int rgb, final float a) {
		return Math.clamp(Math.round(a * 255.0F), 0, 255) << 24 | rgb & 16777215;
	}
}
