package nanotechbody.client.look;

import nanotechbody.NanoMath;
import java.util.Locale;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.Lurker;
import nanotechbody.burnt.Burnt;
import nanotechbody.burnt.Cinder;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.look.SuitLook.Pose;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.SuitColors;
import nanotechbody.form.ThrustRules;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The suit's heads-up display, drawn over your view while you're suited up: corner brackets like the edge
 * of a visor, a compass along the top, your height and speed on the left, what you're looking at on the
 * right, and warnings in the middle ("PULL UP" when you're gliding into the ground, low health). It boots
 * up when the helmet seals ("NANOSUIT ONLINE").
 */
public final class SuitHud {
	private SuitHud() {
	}

	public static float underCompass(final int bossBars) {
		bars = bossBars;
		// (1.33.3: with another mod's box in the middle the bars stay where the game has them: that box goes under them, and our compass under both)
		return Corner.box() ? 0.0F : 29.0F * room;
	}

	/** (1.33.3) Where the boss bars end (0: there are none): the boxes in the corner start below them when they're wide enough to reach them. */
	public static int bossEnd(final int tall) {
		final int end = barsEnd(tall);
		if (Corner.box()) {
			return end + Corner.BOX + Math.round(29.0F * room);
		}
		return end == 0 ? 0 : Math.round(29.0F * room) + end;
	}

	/** Where the game itself has the last bar's lower end (0: there are none). */
	private static int barsEnd(final int tall) {
		if (bars == 0) {
			return 0;
		}
		// (as the game lays them out: 19 apart, until they fill a third of the screen)
		int last = 12;
		for (int bar = 1; bar < bars && last + 19 < tall / 3; bar++) {
			last += 19;
		}
		return last + 5;
	}

	private static final int OWN = 0x7FE8FF;
	/** The display's color this frame: nanite cyan, or the suit's own lights (see SuitColors), made light enough to read. */
	private static int CYAN = OWN;
	private static final int AMBER = 0xFFC040;
	private static final int RED = 0xFF4040;
	private static final String[] POINTS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

	private static Vec3 lastPos = Vec3.ZERO;
	private static long lastNanos;
	private static double speed;
	private static float room;
	private static int bars;

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "suit_hud"), graphics -> SuitHud.draw(graphics, graphics.deltaTracker()));
	}

	private static void draw(final GuiGraphicsExtractor graphics, final DeltaTracker delta) {
		room = 0.0F;
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (player != null && NanoSettings.enabled && !SentryView.on()) {
			NanoState state = NanoAttachments.get(player);
			Pose pose = SuitLook.update(player);
			if (state.suited() && pose.on()) {
				float shown = smooth((pose.seconds() - 0.85F) / 0.5F);
				if (!(shown <= 0.0F)) {
					room = shown;
					CYAN = hudColor(SuitColors.of(player));
					Font font = minecraft.font;
					int w = graphics.guiWidth();
					int h = graphics.guiHeight();
					int line = alpha(CYAN, 0.75F * shown);
					int text = alpha(CYAN, 0.95F * shown);
					int dim = alpha(CYAN, 0.55F * shown);
					graphics.fillGradient(0, 0, w, 18, alpha(CYAN, 0.1F * shown), alpha(CYAN, 0.0F));
					graphics.fillGradient(0, h - 18, w, h, alpha(CYAN, 0.0F), alpha(CYAN, 0.1F * shown));
					int m = 8;
					int arm = 16;
					graphics.horizontalLine(8, 24, 8, line);
					graphics.verticalLine(8, 8, 24, line);
					graphics.horizontalLine(w - 8 - 16, w - 8, 8, line);
					graphics.verticalLine(w - 8, 8, 24, line);
					graphics.horizontalLine(8, 24, h - 8, line);
					graphics.verticalLine(8, h - 8 - 16, h - 8, line);
					graphics.horizontalLine(w - 8 - 16, w - 8, h - 8, line);
					graphics.verticalLine(w - 8, h - 8 - 16, h - 8, line);
					float heading = Mth.wrapDegrees(player.getYRot(delta.getGameTimeDeltaPartialTick(false)) + 180.0F + 360.0F) % 360.0F;
					float headingPositive = heading < 0.0F ? heading + 360.0F : heading;
					int cx = w / 2;
					int top = 6;
					// (1.33.3) under another mod's box about what you're looking at, if there is one
					final int down = Corner.box() ? barsEnd(h) + Corner.BOX : 0;
					int half = 70;
					float sky = SkyView.shown();
					boolean edge = sky > 0.3F;
					if (sky > 0.01F) {
						for (int k = 0; k < 8; k++) {
							graphics.fill(cx - 70 - 4 - k * 2, down, cx + 70 + 5 + k * 2, down + 30 - k, alpha(529440, 0.022F * sky * shown));
						}
					}

					graphics.horizontalLine(cx - 70, cx + 70, down + 15, dim);

					for (int deg = 0; deg < 360; deg += 15) {
						float d = deg - headingPositive;
						d = (d + 540.0F) % 360.0F - 180.0F;
						int x = cx + Math.round(d * 1.4F);
						if (Math.abs(x - cx) <= 70) {
							boolean point = deg % 45 == 0;
							graphics.verticalLine(x, down + 6 + (point ? 5 : 7), down + 15, point ? line : dim);
							if (point) {
								String label = POINTS[deg / 45];
								graphics.text(font, label, x - font.width(label) / 2, down + 2, deg % 90 == 0 ? text : dim, edge);
							}
						}
					}

					graphics.verticalLine(cx, down + 15, down + 20, text);
					String degrees = Math.round(headingPositive) % 360 + "°";
					graphics.text(font, degrees, cx - font.width(degrees) / 2, down + 21, text, edge);
					long now = System.nanoTime();
					Vec3 pos = player.position();
					if (lastNanos != 0L) {
						double dt = Math.max(0.001, (now - lastNanos) / 1.0E9);
						double moved = Math.sqrt(Math.pow(pos.x - lastPos.x, 2.0) + Math.pow(pos.y - lastPos.y, 2.0) + Math.pow(pos.z - lastPos.z, 2.0));
						speed = speed + (Math.min(moved / dt, 200.0) - speed) * Math.min(1.0, dt * 4.0);
					}

					lastPos = pos;
					lastNanos = now;
					int left = 14;
					int mid = h / 2 - 16;
					// (1.33.3) under the hints and the first steps where those come down this far (they do at the usual GUI size)
					final int boxes = ControlHints.below == 0 ? mid : Math.max(mid, ControlHints.below + 5);
					final boolean right = Corner.right();
					int from = right ? mid : boxes;
					int last = h - 19;
					graphics.text(font, "ALT " + Mth.floor(pos.y), 14, from, text, edge);
					int more = sky > 0.01F ? 11 : 0;
					if (more > 0) {
						graphics.text(font, "GND " + SkyView.ground(), 14, from + 11, alpha(CYAN, 0.95F * shown * sky), edge);
					}

					graphics.text(font, String.format("SPD %.1f", speed), 14, from + 11 + more, text, edge);
					if (from + 22 + more <= last) {
						graphics.text(font, "ARM " + player.getArmorValue(), 14, from + 22 + more, dim, edge);
					}
					int next = from + 33 + more;
					String clock = clock(minecraft);
					if (clock != null && next <= last) {
						graphics.text(font, "TIME " + clock, 14, next, dim, edge);
						next += 11;
					}

					if (state.form() == NanoForm.THRUST && next <= last) {
						float power = ThrustRules.power(speed / 20.0) / 2.0F;
						int bar = 44;
						graphics.text(font, "THR", 14, next, text, edge);
						int bx = 14 + font.width("THR ") + 1;
						graphics.fill(bx, next + 1, bx + 44, next + 7, alpha(CYAN, 0.18F * shown));
						graphics.fill(
							bx,
							next + 1,
							bx + Math.max(2, Math.round(44.0F * NanoMath.clamp(0.08F + power * 0.92F, 0.0F, 1.0F))),
							next + 7,
							alpha(power > 0.55F ? 16760896 : CYAN, 0.85F * shown)
						);
					}

					float biome = biomeShown(minecraft, player);
					if (biome > 0.02F && biomeName != null) {
						// (1.33.3: beside the degrees while a wide list is where it would be)
						final int wide = font.width(biomeName) / 2;
						final boolean aside = ControlHints.reach > w / 2 - wide - 4;
						graphics.text(font, biomeName, aside ? cx + 16 : cx - wide, aside ? down + 21 : down > 0 ? down + 33 : 33 + Math.min(3, bars) * 19, alpha(CYAN, 0.95F * shown * biome), edge);
					}

					String[] target = target(minecraft, player, delta.getGameTimeDeltaPartialTick(false));
					if (target != null) {
						for (int i = 0; i < target.length; i++) {
							graphics.text(font, target[i], w - 14 - font.width(target[i]), (right ? boxes : mid) + i * 11, i == 0 ? text : dim, edge);
						}
					}

					SkyView.draw(graphics, delta.getGameTimeDeltaPartialTick(false), cx, 6 + down, headingPositive, CYAN, shown);
					VisorZoom.draw(graphics, CYAN, shown);
					ThreatArrows.draw(graphics, delta.getGameTimeDeltaPartialTick(false), shown);
					boolean flash = now / 250000000L % 2L == 0L;
					String warning = null;
					int color = 16728128;
					if (diving(minecraft, player, state)) {
						warning = Txt.s("hud.pull_up", "PULL UP", new Object[0]);
					} else if (player.getHealth() <= 6.0F && !player.isCreative() && !player.isSpectator()) {
						warning = Txt.s("hud.low_health", "LOW HEALTH", new Object[0]);
						color = 16760896;
					}

					if (warning != null && flash) {
						graphics.text(font, warning, cx - font.width(warning) / 2, h / 2 + 14, alpha(color, shown), true);
					}

					float boot = pose.seconds() - 0.85F;
					if (boot < 1.6F) {
						String online = Txt.s("hud.online", "NANOSUIT ONLINE", new Object[0]);
						float a = smooth(boot / 0.2F) * (1.0F - smooth((boot - 1.1F) / 0.5F));
						graphics.text(font, online, cx - font.width(online) / 2, h / 2 - 30, alpha(CYAN, a), false);
					}
				}
			} else {
				biomeKey = null;
			}
		}
	}

	/** (1.23.0) The biome you're in (its name), when you came into it (System.nanoTime), and the one before (to notice a change). */
	private static net.minecraft.resources.@org.jspecify.annotations.Nullable ResourceKey<net.minecraft.world.level.biome.Biome> biomeKey;
	private static @org.jspecify.annotations.Nullable String biomeName;
	private static long biomeSince;
	/** How long a biome's name shows, and how long it takes to come and go (seconds). */
	private static final float BIOME_TIME = 4.0F;
	private static final float BIOME_FADE = 0.5F;

	/** "14:20", or null where there's no day (the Nether, the End) or with the clock switched off. */
	public static @org.jspecify.annotations.Nullable String clock(final Minecraft minecraft) {
		if (!NanoSettings.visorClock || minecraft.level == null || !minecraft.level.dimensionType().hasSkyLight()) {
			return null;
		}
		final long ofDay = Math.floorMod(minecraft.level.getOverworldClockTime(), 24000L);
		final int hour = (int) ((ofDay / 1000L + 6L) % 24L);
		final int minute = (int) (ofDay % 1000L * 60L / 1000L);
		return String.format(java.util.Locale.ROOT, "%02d:%02d", hour, minute);
	}

	/** How far the biome's name shows now (0 to 1): coming in when you come into a new biome (and when the suit comes on). */
	static float biomeShown(final Minecraft minecraft, final LocalPlayer player) {
		if (!NanoSettings.visorClock || minecraft.level == null) {
			biomeKey = null;
			return 0.0F;
		}
		final var holder = minecraft.level.getBiome(player.blockPosition());
		final var key = holder.unwrapKey().orElse(null);
		if (key == null) {
			return 0.0F;
		}
		final long now = System.nanoTime();
		if (!key.equals(biomeKey)) {
			biomeKey = key;
			biomeName = net.minecraft.network.chat.Component.translatable(net.minecraft.util.Util.makeDescriptionId("biome", key.identifier())).getString()
				.toUpperCase(java.util.Locale.ROOT);
			biomeSince = now;
		}
		final float t = (now - biomeSince) / 1.0E9F;
		if (t >= BIOME_TIME) {
			return 0.0F;
		}
		return smooth(t / BIOME_FADE) * (1.0F - smooth((t - (BIOME_TIME - BIOME_FADE)) / BIOME_FADE));
	}

	/** The biome's name as the visor shows it right now, or null (for tests). */
	public static @org.jspecify.annotations.Nullable String biomeName() {
		return biomeName;
	}

	/** Forgets the biome, so the next one shows its name (the suit coming on, or another world). */
	public static void forgetBiome() {
		biomeKey = null;
	}

	/** A line or two about what you're looking at: a creature's name, health and distance, or a block's name and distance. */
	private static String[] target(final Minecraft minecraft, final LocalPlayer player, final float partialTicks) {
		final net.minecraft.world.phys.Vec3 eye = player.getEyePosition(partialTicks);
		if (minecraft.hitResult instanceof net.minecraft.world.phys.EntityHitResult entityHit) {
			final Entity entity = entityHit.getEntity();
			final double distance = eye.distanceTo(entity.position());
			if (!nanotechbody.form.Disguise.fools(entity, player)) {
				return entity instanceof LivingEntity living
					? new String[] {living.getName().getString(), String.format("%.0f/%.0f HP  %.1fm", living.getHealth(), living.getMaxHealth(), distance)}
					: new String[] {entity.getName().getString(), String.format("%.1fm", distance)};
			}
			// (1.33.3) a disguise: what it passes for (a sleeping Lurker, too), or, blended in, what's behind it
			final net.minecraft.network.chat.Component passes = nanotechbody.form.Disguise.passesFor(entity);
			if (passes != null) {
				final float health = nanotechbody.form.Disguise.healthFor(entity);
				return new String[] {passes.getString(), health > 0.0F ? String.format("%.0f/%.0f HP  %.1fm", health, health, distance) : String.format("%.1fm", distance)};
			}
		}
		final net.minecraft.world.phys.BlockHitResult block = player.level().clip(new net.minecraft.world.level.ClipContext(eye, eye.add(player.getViewVector(partialTicks).scale(64.0)),
			net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, player));
		if (block.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
			final String name = player.level().getBlockState(block.getBlockPos()).getBlock().getName().getString();
			return new String[] {name, String.format("%.1fm", eye.distanceTo(block.getLocation()))};
		}
		return null;
	}

	/** Gliding fast toward the ground with little time left to pull up. */
	private static boolean diving(final Minecraft minecraft, final LocalPlayer player, final NanoState state) {
		if (!player.isFallFlying() && state.form() != NanoForm.GLIDER && state.form() != NanoForm.THRUST) {
			return false;
		}
		final Vec3 velocity = player.getDeltaMovement().scale(20.0);
		final double speedNow = velocity.length();
		if (speedNow < 8.0 || velocity.y > -2.0) {
			return false;
		}
		final Vec3 from = player.position();
		final BlockHitResult hit = player.level().clip(new ClipContext(from, from.add(velocity.scale(1.2)),
			ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
		return hit.getType() == HitResult.Type.BLOCK;
	}

	private static int alpha(final int rgb, final float a) {
		return (Math.max(4, Math.round(NanoMath.clamp(a, 0.0F, 1.0F) * 255.0F)) << 24) | rgb;
	}

	private static float smooth(final float x) {
		if (x <= 0.0F) {
			return 0.0F;
		}
		if (x >= 1.0F) {
			return 1.0F;
		}
		return x * x * (3.0F - 2.0F * x);
	}

	/** This player's suit lights as a screen color (see hudColor). */
	public static int lightColor(final net.minecraft.world.entity.player.Player player) {
		return hudColor(nanotechbody.form.SuitColors.of(player));
	}

	/** The suit's lights as the display's color: a dye's light lifted toward white so it reads; too dark to read (black), cyan. */
	private static int hudColor(final int colors) {
		final int index = nanotechbody.form.SuitColors.lights(colors);
		if (index == 0) {
			return OWN;
		}
		final int rgb = nanotechbody.form.SuitColors.lightColor(index);
		final int r = (rgb >> 16) & 0xFF;
		final int g = (rgb >> 8) & 0xFF;
		final int b = rgb & 0xFF;
		if (Math.max(r, Math.max(g, b)) < 60) {
			return OWN;
		}
		return (r + (255 - r) * 35 / 100) << 16 | (g + (255 - g) * 35 / 100) << 8 | (b + (255 - b) * 35 / 100);
	}
}
