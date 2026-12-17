package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.Inside;
import nanotechbody.form.Looks;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * (1.22.0) The suit's patterns (NANOTECH_ONLY=patterns122), the nanite companions (companion122), and the visor's threat
 * arrows (threats122).
 */
final class Gallery122Parts {
	private Gallery122Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -53600;
	private static final double CX = X + 0.5;
	private static final double CZ = 0.5;

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static boolean suited(final ClientGameTestContext context) {
		return context.computeOnClient(client -> NanoAttachments.get(client.player).suited());
	}

	private static void suit(final ClientGameTestContext context, final boolean on, final String part) {
		if (suited(context) != on) {
			context.getInput().pressKey(NanoInput.SUIT_KEY);
		}
		context.waitTicks(50);
		log(part, "suited " + suited(context) + " (expect " + on + ")");
	}

	private static void still(final ClientGameTestContext context, final float yaw) {
		context.runOnClient(client -> {
			client.player.setYBodyRot(yaw);
			client.player.yBodyRotO = yaw;
			client.player.setYHeadRot(yaw);
			client.player.yHeadRotO = yaw;
			client.player.setYRot(yaw);
			client.player.yRotO = yaw;
			client.player.setXRot(0.0F);
			client.player.xRotO = 0.0F;
		});
	}

	/** The camera at (dx, y, dz) from (x0, ground, z0), looking at height {@code at} there. */
	private static void camera(final ClientGameTestContext context, final double x0, final double z0, final double dx, final double y, final double dz,
		final double at) {
		final float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
		final float pitch = (float) Math.toDegrees(Math.atan2(y - at, Math.hypot(dx, dz)));
		FixedCamera.set(x0 + dx, GROUND + y, z0 + dz, yaw, pitch);
		context.waitTicks(8);
	}

	/**
	 * Waits (at most 4 seconds) until no band of light is sweeping over the body (it does now and then, and after a look
	 * changes), so a picture shows the look itself.
	 */
	private static void calm(final ClientGameTestContext context) {
		for (int t = 0; t < 80; t++) {
			final float band = context.computeOnClient(client -> {
				final float age = client.player.tickCount;
				return nanotechbody.client.look.BodyGlow.resting(client.player.getId(), age / 20.0F,
					nanotechbody.client.cloud.FormClock.gameSecondsSinceLookChange(client.player.getId(), age), client.player.getBbHeight(), 0.0F).scanStrength();
			});
			if (band < 0.01F) {
				return;
			}
			context.waitTick();
		}
	}

	private static void snap(final ClientGameTestContext context, final String name) {
		calm(context);
		ActionScreenshots.snap(context, name);
	}

	private static void setup(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 18) + " " + GROUND + " -18 " + (X + 18) + " " + (GROUND + 20) + " 18 minecraft:air");
		server.runCommand("fill " + (X - 18) + " " + (GROUND - 1) + " -18 " + (X + 18) + " " + (GROUND - 1) + " 18 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("clear @a");
		server.runCommand("effect clear @a");
		server.runCommand("gamemode creative @a");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			Inside.set(p, Inside.EMPTY);
		});
		context.runOnClient(client -> {
			NanoSettings.setSuitColors(0, 0);
			NanoSettings.hints = false;
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
	}

	private static void pick(final ClientGameTestContext context, final int packed) {
		context.runOnClient(client -> {
			NanoSettings.looks = Looks.clean(packed);
			NanoInput.sendLooks();
		});
		context.waitTicks(10);
	}

	private static int looksSeen(final TestServerContext server) {
		final int[] seen = {0};
		server.runOnServer(s -> seen[0] = Looks.of(player(s)));
		return seen[0];
	}

	/** (NANOTECH_ONLY=patterns122) Each pattern on the suit, from the front and behind, by day and at night. */
	static void patterns(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "patterns122";
		setup(context, server);
		suit(context, true, part);
		final String[] names = {"none", "circuits", "stripes", "chevrons"};
		for (int p = 0; p < names.length; p++) {
			pick(context, Looks.withPattern(0, p));
			log(part, String.format(Locale.ROOT, "%s: this game sees pattern %d, the world has %d (expect %d, %d); the cape and companion kept: %d, %d (expect 0, 0)",
				names[p], Looks.pattern(NanoSettings.looks), Looks.pattern(looksSeen(server)), p, p, Looks.cape(NanoSettings.looks),
				Looks.companion(NanoSettings.looks)));
			for (String time : new String[] {"noon", "midnight"}) {
				server.runCommand("time set " + time);
				server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
				context.waitTicks(6);
				still(context, 0.0F);
				camera(context, CX, CZ, 0.5, 1.3, 2.1, 1.0);
				snap(context, "pattern-" + names[p] + "-front-" + time);
				if (time.equals("midnight") && p > 0) {
					camera(context, CX, CZ, -0.6, 1.3, -2.1, 1.0);
					snap(context, "pattern-" + names[p] + "-back-night");
				}
				FixedCamera.active = false;
			}
		}
		// with the other looks: chevrons on the heavy suit, stripes with the long cape
		pick(context, Looks.withPattern(Looks.withStyle(0, Looks.HEAVY), Looks.PATTERN_CHEVRONS));
		server.runCommand("time set midnight");
		context.waitTicks(6);
		still(context, 0.0F);
		camera(context, CX, CZ, 0.7, 1.3, 2.2, 1.0);
		snap(context, "pattern-chevrons-heavy-night");
		FixedCamera.active = false;
		// a pattern picked, then the cape: each kept
		final int both = Looks.withCape(Looks.withPattern(0, Looks.PATTERN_STRIPES), Looks.CAPE_LONG);
		pick(context, both);
		log(part, String.format(Locale.ROOT, "stripes then the long cape: pattern %d, cape %d (expect %d, %d)", Looks.pattern(looksSeen(server)),
			Looks.cape(looksSeen(server)), Looks.PATTERN_STRIPES, Looks.CAPE_LONG));
		server.runCommand("time set noon");
		pick(context, 0);
		server.runCommand("gamerule advance_time true");
		log(part, "done");
	}

	/** (NANOTECH_ONLY=companion122) Each companion by your shoulder, by day and at night, one coming out with the suit, and the look screen's page. */
	static void companions(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "companion122";
		setup(context, server);
		suit(context, true, part);
		server.runCommand("time set noon");
		final String[] names = {"none", "orb", "ring", "cube"};
		for (int k = 1; k < names.length; k++) {
			pick(context, Looks.withCompanion(0, k));
			final int kind = k;
			final int seen = Looks.companion(looksSeen(server));
			context.runOnClient(client -> {
				final nanotechbody.client.look.NaniteCompanion.Drawn drawn = nanotechbody.client.look.NaniteCompanion.of(client.player);
				log(part, String.format(Locale.ROOT, "%s: this game sees companion %d, the world has %d (expect %d, %d); drawn %s, all the way out %.2f (expect yes, 1.00)",
					names[kind], Looks.companion(NanoSettings.looks), seen, kind, kind, drawn != null ? "yes" : "no", drawn != null ? drawn.shown() : 0.0F));
			});
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
			context.waitTicks(6);
			still(context, 0.0F);
			camera(context, CX, CZ, -1.5, 1.75, 1.6, 1.45);
			snap(context, "companion-" + names[k] + "-front");
			camera(context, CX, CZ, -2.3, 1.6, -0.9, 1.4);
			snap(context, "companion-" + names[k] + "-side");
			FixedCamera.active = false;
		}
		// at night: its light
		server.runCommand("time set midnight");
		for (int k = 1; k < names.length; k++) {
			pick(context, Looks.withCompanion(0, k));
			still(context, 0.0F);
			camera(context, CX, CZ, -1.3, 1.7, 1.5, 1.45);
			snap(context, "companion-" + names[k] + "-night");
			FixedCamera.active = false;
		}
		// looking up and to the side: it turns with your head
		pick(context, Looks.withCompanion(0, Looks.COMPANION_RING));
		context.runOnClient(client -> {
			client.player.setYHeadRot(-40.0F);
			client.player.yHeadRotO = -40.0F;
			client.player.setXRot(-30.0F);
			client.player.xRotO = -30.0F;
		});
		camera(context, CX, CZ, -1.5, 1.75, 1.6, 1.45);
		snap(context, "companion-ring-looking");
		FixedCamera.active = false;
		// coming out with the suit
		pick(context, Looks.withCompanion(0, Looks.COMPANION_ORB));
		suit(context, false, part);
		context.runOnClient(client -> log(part, "not suited: drawn " + (nanotechbody.client.look.NaniteCompanion.of(client.player) != null ? "yes" : "no") + " (expect no)"));
		still(context, 0.0F);
		camera(context, CX, CZ, -1.4, 1.7, 1.7, 1.35);
		context.getInput().pressKey(NanoInput.SUIT_KEY);
		for (int t = 0; t <= 34; t++) {
			if (t == 14 || t == 20 || t == 26 || t == 34) {
				context.runOnClient(client -> {
					final nanotechbody.client.look.NaniteCompanion.Drawn drawn = nanotechbody.client.look.NaniteCompanion.of(client.player);
					log(part, String.format(Locale.ROOT, "coming out: %.2f", drawn != null ? drawn.shown() : 0.0F));
				});
				ActionScreenshots.snap(context, "companion-coming-out-" + t);
			} else {
				context.waitTick();
			}
		}
		FixedCamera.active = false;
		// Your look's third page, the orb in the preview (whatever you are: here not suited)
		suit(context, false, part);
		server.runCommand("time set noon");
		context.runOnClient(client -> client.gui.setScreen(new nanotechbody.client.LookScreen(null)));
		context.waitTicks(10);
		context.runOnClient(client -> client.gui.screen().children().stream()
			.filter(w -> w instanceof net.minecraft.client.gui.components.Button button && button.getMessage().getString().equals("Extras"))
			.findFirst().ifPresent(w -> ((net.minecraft.client.gui.components.Button) w).onPress(null)));
		context.waitTicks(20);
		ActionScreenshots.snap(context, "companion-look-screen");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(5);
		pick(context, 0);
		server.runCommand("gamerule advance_time true");
		log(part, "done");
	}

	private static Mob spawn(final MinecraftServer server, final EntityType<? extends Mob> type, final double x, final double z, final boolean target) {
		final Mob mob = type.create(server.overworld(), EntitySpawnReason.COMMAND);
		mob.snapTo(x, GROUND, z, 0.0F, 0.0F);
		mob.setNoAi(true);
		mob.setPersistenceRequired();
		// (a helmet: no burning in the noon sun)
		mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
		server.overworld().addFreshEntity(mob);
		if (target) {
			mob.setTarget(player(server));
		}
		return mob;
	}

	/**
	 * (NANOTECH_ONLY=threats122) In survival, three creatures after you out of view (a zombie behind, a skeleton far to your
	 * left, a creeper close on your right) and a zombie that isn't: three arrows. Turned to face the zombie: two. Switched off:
	 * none. Not suited: none.
	 */
	static void threats(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "threats122";
		setup(context, server);
		server.runCommand("time set noon");
		suit(context, true, part);
		server.runCommand("gamemode survival @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", CX, GROUND, CZ));
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
			NanoSettings.threats = true;
			client.gui.hud.getChat().clearMessages(false);
		});
		context.waitTicks(10);
		still(context, 0.0F);
		server.runOnServer(s -> {
			spawn(s, EntityTypes.ZOMBIE, CX, CZ - 10.0, true);
			spawn(s, EntityTypes.SKELETON, CX + 14.0, CZ + 2.0, true);
			spawn(s, EntityTypes.CREEPER, CX - 4.0, CZ + 1.0, true);
			spawn(s, EntityTypes.ZOMBIE, CX - 12.0, CZ - 4.0, false);
		});
		context.waitTicks(25);
		still(context, 0.0F);
		context.waitTicks(4);
		context.runOnClient(client -> client.gui.hud.getChat().clearMessages(false));
		context.waitTicks(2);
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "facing south: the server says %d after you, %d arrows (expect 3, 3)",
			nanotechbody.client.look.ThreatArrows.after().size(), nanotechbody.client.look.ThreatArrows.drawn())));
		ActionScreenshots.snap(context, "threats-three");
		// facing the zombie behind (north): it's in view, no arrow for it
		still(context, 180.0F);
		context.waitTicks(12);
		still(context, 180.0F);
		context.waitTicks(2);
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "facing the zombie: %d after you, %d arrows (expect 3, 2)",
			nanotechbody.client.look.ThreatArrows.after().size(), nanotechbody.client.look.ThreatArrows.drawn())));
		ActionScreenshots.snap(context, "threats-facing-zombie");
		// switched off
		context.runOnClient(client -> NanoSettings.threats = false);
		context.waitTicks(12);
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "switched off: %d arrows (expect 0)", nanotechbody.client.look.ThreatArrows.drawn())));
		context.runOnClient(client -> NanoSettings.threats = true);
		context.waitTicks(12);
		// the creeper gone: two
		server.runCommand("kill @e[type=minecraft:creeper]");
		context.waitTicks(25);
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "the creeper gone: %d after you (expect 2)",
			nanotechbody.client.look.ThreatArrows.after().size())));
		// not suited: none
		suit(context, false, part);
		context.waitTicks(12);
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "not suited: %d after you (expect 0)",
			nanotechbody.client.look.ThreatArrows.after().size())));
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode creative @a");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			ActionScreenshots.setHud(client, false);
		});
		server.runCommand("gamerule advance_time true");
		log(part, "done");
	}
}
