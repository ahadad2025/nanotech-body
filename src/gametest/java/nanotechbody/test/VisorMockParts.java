package nanotechbody.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.mob.NaniteMobs;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * (Dec 17, design only) NANOTECH_ONLY=visormock, in a normal world: pictures from high over a village, suited up, for a
 * mockup of the visor's view from above, with where things are on the picture (pixels) logged: the mobs, the village's
 * bell, a ring on the ground round the spot below you (following the land), and that spot.
 */
final class VisorMockParts {
	private VisorMockParts() {
	}

	private static void log(final String text) {
		System.out.println("[nanotech-test] visormock: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** Where a point lands on the picture (pixels), or null behind you. */
	private static double[] onScreen(final Minecraft client, final Vec3 point) {
		final Camera camera = client.gameRenderer.mainCamera();
		final Vec3 eye = camera.position();
		final double yaw = Math.toRadians(camera.yRot());
		final double pitch = Math.toRadians(camera.xRot());
		final Vec3 forward = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
		final Vec3 right = new Vec3(-Math.cos(yaw), 0.0, -Math.sin(yaw));
		final Vec3 up = right.cross(forward);
		final Vec3 d = point.subtract(eye);
		final double z = d.dot(forward);
		if (z <= 0.1) {
			return null;
		}
		final double w = client.getWindow().getWidth();
		final double h = client.getWindow().getHeight();
		final double f = (h / 2.0) / Math.tan(Math.toRadians(client.options.fov().get()) / 2.0);
		return new double[] {w / 2.0 + d.dot(right) / z * f, h / 2.0 - d.dot(up) / z * f};
	}

	/** NANOTECH_ONLY=census: the mobs round the nearest few villages, by kind: nanite, plain, or never decided. */
	static void census(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("gamemode spectator @a");
		final List<BlockPos> villages = new ArrayList<>();
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			BlockPos from = BlockPos.ZERO;
			for (int i = 0; i < 4; i++) {
				final var found = level.getChunkSource().getGenerator().findNearestMapStructure(level,
					level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getOrThrow(net.minecraft.tags.StructureTags.VILLAGE), from, 100, true);
				if (found == null) {
					break;
				}
				villages.add(found.getFirst());
				from = found.getFirst();
			}
			log("census villages: " + villages);
		});
		final int[][] totals = new int[5][3];
		for (BlockPos village : villages) {
			server.runCommand(String.format(Locale.ROOT, "tp @a %d 150 %d", village.getX(), village.getZ()));
			context.waitTicks(300);
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final int[][] counts = new int[5][3];
				for (Mob mob : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(village).inflate(96.0, 200.0, 96.0))) {
					final int kind = mob instanceof net.minecraft.world.entity.npc.villager.AbstractVillager ? 0
						: mob instanceof net.minecraft.world.entity.animal.feline.Cat ? 1
						: mob instanceof net.minecraft.world.entity.animal.golem.AbstractGolem ? 2
						: mob instanceof Enemy ? 4 : 3;
					final Boolean nanite = mob.getAttached(NaniteMobs.NANITE);
					counts[kind][nanite == null ? 2 : nanite ? 0 : 1]++;
				}
				final String[] names = {"villagers", "cats", "golems", "animals", "monsters"};
				final StringBuilder line = new StringBuilder("census at " + village.toShortString() + ":");
				for (int k = 0; k < 5; k++) {
					line.append(String.format(Locale.ROOT, " %s %d nanite / %d plain / %d undecided;", names[k], counts[k][0], counts[k][1], counts[k][2]));
					for (int j = 0; j < 3; j++) {
						totals[k][j] += counts[k][j];
					}
				}
				log(line.toString());
			});
		}
		final String[] names = {"villagers", "cats", "golems", "animals", "monsters"};
		final StringBuilder line = new StringBuilder("census total:");
		for (int k = 0; k < 5; k++) {
			line.append(String.format(Locale.ROOT, " %s %d nanite / %d plain / %d undecided;", names[k], totals[k][0], totals[k][1], totals[k][2]));
		}
		log(line.toString());
		server.runCommand("gamemode creative @a");
	}

	static void mock(final ClientGameTestContext context, final TestServerContext server) {
		final double[] village = new double[3];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var found = level.findNearestMapStructure(net.minecraft.tags.StructureTags.VILLAGE, BlockPos.ZERO, 100, false);
			if (found != null) {
				village[0] = found.getX();
				village[2] = found.getZ();
			}
			log("the nearest village: " + (found == null ? "none" : found.toShortString()));
		});
		final int vx = (int) village[0];
		final int vz = (int) village[2];
		server.runCommand("gamemode creative @a");
		server.runCommand("time set 6000");
		server.runCommand("gamerule advance_time false");
		server.runCommand(String.format(Locale.ROOT, "tp @a %d 200 %d", vx, vz));
		context.waitTicks(100);
		final int[] ground = new int[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			ground[0] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, vx, vz);
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withForm(NanoForm.HUMAN).withSuited(true));
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			// a few mobs round the village: monsters, animals, one nanite animal
			final Object[][] mobs = {{EntityTypes.ZOMBIE, 30, 22}, {EntityTypes.SPIDER, 34, 12}, {EntityTypes.PILLAGER, 12, 36}, {EntityTypes.CREEPER, 18, -6},
				{EntityTypes.COW, -14, -4}, {EntityTypes.COW, -16, -1}, {EntityTypes.SHEEP, -12, 2}, {EntityTypes.COW, 4, -16},
				{EntityTypes.ZOMBIE, 36, 26}, {EntityTypes.WITCH, 40, -4}, {EntityTypes.SKELETON, 28, 40}};
			for (int i = 0; i < mobs.length; i++) {
				final Object[] one = mobs[i];
				@SuppressWarnings("unchecked")
				final net.minecraft.world.entity.EntityType<? extends Mob> type = (net.minecraft.world.entity.EntityType<? extends Mob>) one[0];
				final int x = vx + (int) one[1];
				final int z = vz + (int) one[2];
				final Mob mob = type.create(level, EntitySpawnReason.COMMAND);
				mob.snapTo(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z + 0.5, 0.0F, 0.0F);
				mob.setNoAi(true);
				mob.setPermanentlyInvulnerable(true);
				mob.setPersistenceRequired();
				if (type == EntityTypes.ZOMBIE || type == EntityTypes.SKELETON) {
					mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
				}
				if (i == 7) {
					NaniteMobs.set(mob, true);
				}
				level.addFreshEntity(mob);
			}
		});
		// over the village, 45 blocks up, 40 blocks back, looking at it
		final double eyeY = ground[0] + 45;
		final double sx = vx - 28.0;
		final double sz = vz - 28.0;
		final float yaw = (float) Math.toDegrees(Math.atan2(-(vx - sx), vz - sz));
		final float pitch = (float) Math.toDegrees(Math.atan2(eyeY - ground[0], Math.hypot(vx - sx, vz - sz)));
		server.runOnServer(s -> s.getPlayerList().setViewDistance(12));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %.1f %.1f %.1f %.1f", sx, eyeY - 1.62, sz, yaw, pitch));
		context.runOnClient(client -> {
			// (clean pictures: no first-steps list, no hints)
			nanotechbody.client.NanoSettings.hints = false;
			nanotechbody.client.NanoSettings.firstSteps = nanotechbody.client.look.FirstSteps.ALL | nanotechbody.client.look.FirstSteps.STARTED
				| nanotechbody.client.look.FirstSteps.FINISHED;
			log("view distance was " + client.options.renderDistance().get() + " chunks; server " + client.getSingleplayerServer().getPlayerList().getViewDistance());
			client.options.renderDistance().set(12);
			client.options.fovEffectScale().set(0.0);
			client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
		});
		// (the land takes a while to load this far out on the test machine)
		context.waitTicks(Integer.parseInt(System.getenv().getOrDefault("NANOTECH_VISORWAIT", "3600")));
		context.runOnClient(client -> {
			if (client.gui.hud.isHidden()) {
				client.gui.hud.toggle();
			}
		});
		context.waitTicks(20);
		ActionScreenshots.snap(context, "visormock-1");
		context.runOnClient(client -> {
			if (!client.gui.hud.isHidden()) {
				client.gui.hud.toggle();
			}
		});
		ActionScreenshots.snap(context, "visormock-1-clean");
		context.runOnClient(client -> {
			final List<String> out = new ArrayList<>();
			final Vec3 eye = client.gameRenderer.mainCamera().position();
			out.add(String.format(Locale.ROOT, "picture %dx%d, eye %.3f %.3f %.3f, ground below %d", client.getWindow().getWidth(), client.getWindow().getHeight(),
				eye.x, eye.y, eye.z, client.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(eye.x), (int) Math.floor(eye.z))));
			final Camera camera = client.gameRenderer.mainCamera();
			out.add(String.format(Locale.ROOT, "camera yaw %.4f pitch %.4f fov %d gui scale %d", camera.yRot(), camera.xRot(), client.options.fov().get(),
				client.getWindow().getGuiScale()));
			for (Entity e : client.level.entitiesForRendering()) {
				if (!(e instanceof Mob mob)) {
					continue;
				}
				final double[] top = onScreen(client, e.position().add(0.0, e.getBbHeight() + 0.4, 0.0));
				final double[] foot = onScreen(client, e.position());
				if (top == null || foot == null) {
					continue;
				}
				out.add(String.format(Locale.ROOT, "mob %s %s %s at %.0f %.0f foot %.0f %.0f, %.0f blocks, %s", e.getType().toShortString(),
					e instanceof Enemy ? "hostile" : "animal", NaniteMobs.is(e) ? "nanite" : "plain", top[0], top[1], foot[0], foot[1], e.position().distanceTo(eye),
					client.level.canSeeSky(BlockPos.containing(e.getX(), e.getY() + e.getBbHeight(), e.getZ())) ? "open" : "covered"));
			}
			// the village's bell
			BlockPos bell = null;
			for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(vx - 48, ground[0] - 12, vz - 48), new BlockPos(vx + 48, ground[0] + 16, vz + 48))) {
				if (client.level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.BELL)) {
					bell = pos.immutable();
					break;
				}
			}
			final Vec3 label = bell != null ? Vec3.atCenterOf(bell).add(0, 2, 0) : new Vec3(vx + 0.5, ground[0] + 2, vz + 0.5);
			final double[] at = onScreen(client, label);
			out.add(String.format(Locale.ROOT, "village %s at %s, %.0f blocks", bell != null ? "bell" : "center", at == null ? "behind" : Math.round(at[0]) + " " + Math.round(at[1]),
				label.distanceTo(eye)));
			// a ring on the ground round the spot below you, following the land (radius 2 x height above ground, at most 96), and that spot
			final int below = client.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(eye.x), (int) Math.floor(eye.z));
			final double radius = Math.min(96.0, 2.0 * (eye.y - below));
			for (final double r : new double[] {radius, radius * 0.5}) {
				final StringBuilder ring = new StringBuilder(String.format(Locale.ROOT, "ring %.0f:", r));
				for (int k = 0; k <= 72; k++) {
					final double a = Math.PI * 2.0 * k / 72.0;
					final double x = eye.x + Math.cos(a) * r;
					final double z = eye.z + Math.sin(a) * r;
					final int y = client.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
					final double[] p = onScreen(client, new Vec3(x, y + 0.1, z));
					ring.append(p == null ? " -" : " " + Math.round(p[0]) + "," + Math.round(p[1]));
				}
				out.add(ring.toString());
			}
			// the land round the village, for drawing on it later: x z height and where it is on the picture
			final StringBuilder grid = new StringBuilder("grid:");
			for (int dx = -64; dx <= 112; dx += 8) {
				for (int dz = -64; dz <= 112; dz += 8) {
					final int x = vx + dx;
					final int z = vz + dz;
					final int y = client.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
					final double[] p = onScreen(client, new Vec3(x + 0.5, y, z + 0.5));
					if (p != null) {
						grid.append(" ").append(x).append(",").append(z).append(",").append(y).append(",").append(Math.round(p[0])).append(",").append(Math.round(p[1]));
					}
				}
			}
			out.add(grid.toString());
			// where you'd come down: straight ahead and down along your view, where it meets the ground
			Vec3 point = eye;
			final Vec3 look = Vec3.directionFromRotation(client.gameRenderer.mainCamera().xRot(), client.gameRenderer.mainCamera().yRot());
			for (int k = 0; k < 400; k++) {
				point = point.add(look.scale(0.5));
				if (point.y <= client.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(point.x), (int) Math.floor(point.z))) {
					break;
				}
			}
			final double[] land = onScreen(client, point);
			out.add("landing " + (land == null ? "behind" : Math.round(land[0]) + " " + Math.round(land[1])) + String.format(Locale.ROOT, " %.0f blocks", point.distanceTo(eye)));
			for (String line : out) {
				log(line);
			}
		});
		// (1.20.0) what the sky view has: on, height over the ground, how far, what it marks and labels
		context.runOnClient(client -> {
			final var creatures = nanotechbody.client.look.SkyView.creatures();
			log(String.format(Locale.ROOT, "sky view: on %s, GND %d, reach %d, %d creatures (%d hostile, %d players, %d nanite), places %s",
				nanotechbody.client.look.SkyView.active(), nanotechbody.client.look.SkyView.ground(), nanotechbody.client.look.SkyView.reach(),
				creatures.size(), creatures.stream().filter(c -> c.kind() == nanotechbody.client.look.SkyView.HOSTILE).count(),
				creatures.stream().filter(c -> c.kind() == nanotechbody.client.look.SkyView.PLAYER).count(),
				creatures.stream().filter(nanotechbody.client.look.SkyView.Creature::nanite).count(),
				nanotechbody.client.look.SkyView.places().stream().map(nanotechbody.client.look.SkyView.Place::name).toList()));
		});
		// a scan from up high: it pours down and spreads over the land, lighting creatures out in the open as far as the sky view sees
		context.runOnClient(client -> log("scan from up high started: " + nanotechbody.client.look.ScanPulse.start(client)));
		context.waitTicks(14);
		context.runOnClient(client -> {
			log(String.format(Locale.ROOT, "scan from up high: %d creatures lit, the farthest %.0f blocks along the land (expect more than 24, up to %d)",
				nanotechbody.client.look.ScanPulse.creatureCount(), nanotechbody.client.look.ScanPulse.farthestCreature(),
				nanotechbody.client.look.SkyView.reach()));
			ActionScreenshots.setHud(client, true);
		});
		ActionScreenshots.snap(context, "visormock-1-scan");
		context.waitTicks(20);
		ActionScreenshots.snap(context, "visormock-1-scan-later");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		// gliding down toward the village: where the glide comes down
		ActionScreenshots.setFormEverywhere(server, NanoForm.GLIDER);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		});
		context.waitTicks(10);
		context.runOnClient(client -> client.player.setDeltaMovement(client.player.getViewVector(1.0F).scale(1.1)));
		context.waitTicks(8);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "gliding: form %s, speed %.1f blocks a second, falling %.1f, sky view on %s",
			NanoAttachments.get(client.player).form(), client.player.getDeltaMovement().length() * 20.0, client.player.getDeltaMovement().y * 20.0,
			nanotechbody.client.look.SkyView.active())));
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		ActionScreenshots.snap(context, "visormock-2-gliding");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("gamerule advance_time true");
		log("done");
	}
}
