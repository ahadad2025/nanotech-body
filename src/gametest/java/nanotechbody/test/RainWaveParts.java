package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.client.look.BridgeRide;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.SuitEnchants;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Riptide in the rain, with the bridge and the shield wall (NANOTECH_ONLY=rainwave, 1.9.0): the bridge's wave is a
 * rolling wave of rain water, and riding it is faster (about 12 blocks a second, up from 9); the shield wall is a
 * curtain of rain: a burning animal up against it is put out (without Riptide it keeps burning), and a fireball flying at
 * it fizzles out.
 */
final class RainWaveParts {
	private RainWaveParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -34000;
	private static final double CX = X + 0.5;
	/** The cliffs' tops. */
	private static final int CLIFF = GROUND + 4;

	private static void log(final String text) {
		System.out.println("[nanotech-test] rainwave: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void riptide(final TestServerContext server, final boolean on) {
		server.runOnServer(s -> SuitEnchants.set(player(s), on ? new ItemEnchantments.Mutable(ItemEnchantments.EMPTY) {{
			set(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.RIPTIDE), 3);
		}}.toImmutable() : ItemEnchantments.EMPTY));
	}

	/**
	 * Raises the wave at the near cliff's edge and rides it over the gap: blocks a second, measured on the way (with a
	 * picture then, if named). Then rides on off the far end and waits for the wave to go.
	 */
	private static double ride(final ClientGameTestContext context, final TestServerContext server, final String picture) {
		server.runCommand("tp @a " + CX + " " + CLIFF + " 5.6 0 25");
		context.waitTicks(20);
		context.getInput().holdKey(options -> options.keyShift);
		context.getInput().holdKey(options -> options.keyUp);
		for (int t = 0; t < 30 && context.computeOnClient(client -> NanoAttachments.get(client.player).form()) != NanoForm.BRIDGE; t++) {
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(4);
		final double[] z = new double[1];
		context.runOnClient(client -> z[0] = client.player.getZ());
		context.waitTicks(5);
		final double speed = context.computeOnClient(client -> (client.player.getZ() - z[0]) * 20.0 / 5.0);
		log(String.format(Locale.ROOT, "  riding %s, at z %.1f", context.computeOnClient(client -> BridgeRide.riding(client.player)),
			context.computeOnClient(client -> client.player.getZ())));
		if (picture != null) {
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
			context.waitTicks(1);
			ActionScreenshots.snap(context, picture);
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		}
		context.waitTicks(25);
		context.getInput().releaseKey(options -> options.keyUp);
		for (int t = 0; t < 160 && context.computeOnClient(client -> NanoAttachments.get(client.player).form()) != NanoForm.HUMAN; t++) {
			context.waitTick();
		}
		log(String.format(Locale.ROOT, "  off at z %.1f (the far cliff starts at 14), the wave gone: %s", context.computeOnClient(client -> client.player.getZ()),
			context.computeOnClient(client -> NanoAttachments.get(client.player).form()) == NanoForm.HUMAN));
		return speed;
	}

	static void rainwave(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs off");
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			NanoServer.setForm(p, NanoAttachments.get(p).withChill(0L));
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("tp @a " + CX + " " + (CLIFF + 2) + " 0.5 0 25");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 4) + " " + (GROUND - 3) + " -8 " + (X + 4) + " " + (CLIFF + 12) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 4) + " " + (GROUND - 3) + " -8 " + (X + 4) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("fill " + (X - 2) + " " + GROUND + " 0 " + (X + 2) + " " + (CLIFF - 1) + " 5 minecraft:stone");
		server.runCommand("fill " + (X - 2) + " " + GROUND + " 14 " + (X + 2) + " " + (CLIFF - 1) + " 19 minecraft:stone");

		// 1. the wave, dry: about 9 blocks a second
		server.runCommand("weather clear");
		riptide(server, true);
		context.waitTicks(100);
		final double dry = ride(context, server, null);
		log(String.format(Locale.ROOT, "the wave, no rain: %.1f blocks a second (still speeding up here; 9 at full speed)", dry));

		// 2. in the rain, with Riptide: a wave of rain water, faster
		server.runCommand("weather rain 6000");
		context.waitTicks(80);
		final double wet = ride(context, server, "rainwave-riding");
		log(String.format(Locale.ROOT, "the wave in the rain, with Riptide: %.1f blocks a second, %.2f times as fast (expect 1.33: 12 against 9 at full speed)", wet, wet / dry));

		// 3. the shield wall in the rain: a burning pig under a roof right in front of it (the rain itself can't
		// reach it there); a fireball flying at it
		server.runCommand("fill " + (X - 4) + " " + GROUND + " -8 " + (X + 4) + " " + (CLIFF + 12) + " 30 minecraft:air");
		for (boolean on : new boolean[] {false, true}) {
			riptide(server, on);
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND));
			context.waitTicks(10);
			context.getInput().holdKey(nanotechbody.client.NanoInput.WALL_KEY);
			context.waitTicks(10);
			server.runOnServer(s -> {
				// (the wall's up, with you in it: the roof and the pig just in front of it, the roof not over you)
				final int pz = player(s).getBlockZ();
				for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(X - 2, GROUND + 2, pz + 1, X + 2, GROUND + 2, pz + 3)) {
					s.overworld().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState());
				}
				final Pig pig = new Pig(EntityTypes.PIG, s.overworld());
				pig.setPos(CX, GROUND, pz + 2.0);
				pig.setNoAi(true);
				pig.setSilent(true);
				pig.addTag("rainwave");
				pig.igniteForSeconds(30.0F);
				s.overworld().addFreshEntity(pig);
			});
			context.waitTicks(20);
			server.runOnServer(s -> {
				final List<Pig> pigs = s.overworld().getEntitiesOfClass(Pig.class, new AABB(CX - 5, GROUND - 2, -5, CX + 5, GROUND + 5, 8),
					z -> z.entityTags().contains("rainwave"));
				log(String.format(Locale.ROOT, "the wall in the rain, Riptide %s: form %s; the burning pig in front: on fire %s (expect %s)", on,
					NanoAttachments.get(player(s)).form(), pigs.isEmpty() ? "gone" : pigs.getFirst().isOnFire(), !on));
			});
			if (on) {
				context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
				context.waitTicks(4);
				ActionScreenshots.snap(context, "raincurtain");
				context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
			}
			// a fireball flying at the wall (the pig out of the way): where it was last seen (the curtain puts it out short
			// of the wall's face)
			server.runCommand("kill @e[tag=rainwave]");
			final int face = server.computeOnServer(s -> player(s).getBlockZ() + 1);
			server.runOnServer(s -> s.overworld().addFreshEntity(new SmallFireball(s.overworld(), CX, GROUND + 1.0, face + 8.5, new Vec3(0.0, 0.0, -0.4))));
			final double[] last = {Double.NaN};
			for (int t = 0; t < 40; t++) {
				context.waitTick();
				server.runOnServer(s -> s.overworld().getEntitiesOfClass(SmallFireball.class, new AABB(CX - 8, GROUND - 2, -8, CX + 8, GROUND + 8, 16), b -> true)
					.forEach(b -> last[0] = b.getZ()));
			}
			final boolean gone = server.computeOnServer(s -> s.overworld().getEntitiesOfClass(SmallFireball.class,
				new AABB(CX - 8, GROUND - 2, -8, CX + 8, GROUND + 8, 16), b -> true).isEmpty());
			log(String.format(Locale.ROOT, "  a fireball flown at it: gone %s, last seen %.1f blocks from the wall's face (expect %s)", gone, last[0] - face,
				on ? "1.5 or more: it fizzled out in the rain in front" : "under 1: it reached the wall"));
			context.getInput().releaseKey(nanotechbody.client.NanoInput.WALL_KEY);
			context.waitTicks(10);
			server.runCommand("kill @e[tag=rainwave]");
		}
		riptide(server, false);
		server.runCommand("weather clear");
	}
}
