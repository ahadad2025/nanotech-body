package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * In your shield wall (NANOTECH_ONLY=wallin, 1.8.0): raised, you step into its middle; in first person you see out
 * through it (tinted); a hit costs energy, not health; walking forward slides it on, shoving a mob; letting go pulls you
 * back onto the spot behind it; out of energy, a hit caves it in and you pour back out.
 */
final class WallInParts {
	private WallInParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -28400;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] wallin: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static int blocks(final MinecraftServer server) {
		int count = 0;
		for (BlockPos pos : BlockPos.betweenClosed(X - 4, GROUND, -4, X + 4, GROUND + 3, 20)) {
			count += server.overworld().getBlockState(pos).is(nanotechbody.block.NanoBlocks.NANITE) ? 1 : 0;
		}
		return count;
	}

	private static Zombie zombie(final ServerLevel level, final double z, final boolean ai) {
		final Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
		zombie.setPos(CX, GROUND, z);
		zombie.setNoAi(!ai);
		zombie.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 6000, 0, true, false));
		zombie.addTag("wallzombie");
		zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_HELMET));
		level.addFreshEntity(zombie);
		return zombie;
	}

	static void wallIn(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 8) + " " + GROUND + " -8 " + (X + 8) + " " + (GROUND + 6) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 8) + " " + (GROUND - 1) + " -8 " + (X + 8) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set 6000");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			NanoAttachments.setEnergy(p, 100.0F);
			NanoAttachments.setCharge(p, 0); // (an earlier test may have left it full)
		});
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(10);

		// 1. raised: you step into its middle
		context.getInput().holdKey(NanoInput.WALL_KEY);
		context.waitTicks(8);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "the wall up: form %s, you at z %.2f (expect 1.50: in its middle, a step on from 0.50),"
				+ " seeing out through it %s (expect true)", NanoAttachments.get(client.player).form(), client.player.getZ(),
			nanotechbody.client.look.WallView.inside(client.player))));
		server.runOnServer(s -> log("  its blocks " + blocks(s) + " (expect 6)"));
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		server.runOnServer(s -> zombie(player(s).level(), 4.5, false));
		context.waitTicks(4);
		ActionScreenshots.snap(context, "wallin-first-person");

		// 2. a hit costs energy, not health
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final Zombie zombie = s.overworld().getEntitiesOfClass(Zombie.class, p.getBoundingBox().inflate(8.0)).getFirst();
			final float energy = NanoAttachments.energy(p);
			p.hurtServer(p.level(), p.level().damageSources().mobAttack(zombie), 4.0F);
			log(String.format(Locale.ROOT, "a zombie's 4-point hit on you in it: health %.1f (expect 20), energy %.1f -> %.1f (expect 2 less: half a point for each point of damage)", p.getHealth(),
				energy, NanoAttachments.energy(p)));
		});

		// 2b. an arrow into its side: that's a hit on you too (energy), and it charges your cubes
		final float[] before = new float[2];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			before[0] = NanoAttachments.energy(p);
			before[1] = NanoAttachments.charge(p);
			final net.minecraft.world.entity.projectile.arrow.Arrow arrow = EntityTypes.ARROW.create(p.level(), EntitySpawnReason.COMMAND);
			arrow.setPos(CX + 1.0, GROUND + 1.0, 6.0);
			arrow.setDeltaMovement(0.0, 0.0, -2.0);
			p.level().addFreshEntity(arrow);
		});
		context.waitTicks(6);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "an arrow into its side: energy %.1f -> %.1f (expect 2 less), charge %.0f -> %d (expect more), health %.1f (expect 20)",
				before[0], NanoAttachments.energy(p), before[1], NanoAttachments.charge(p), p.getHealth()));
		});

		// 3. walking forward slides it on, shoving the zombie ahead
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(20);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(4);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "a second walking forward: you at z %.2f (expect about 3.5: slid a couple of steps), form %s",
			client.player.getZ(), NanoAttachments.get(client.player).form())));
		server.runOnServer(s -> {
			final Zombie zombie = s.overworld().getEntitiesOfClass(Zombie.class, player(s).getBoundingBox().inflate(12.0)).getFirst();
			log(String.format(Locale.ROOT, "  its blocks %d (expect 6), the zombie shoved on ahead to z %.2f (it was at 4.5)", blocks(s), zombie.getZ()));
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(4);
		ActionScreenshots.snap(context, "wallin-third-person");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));

		// 4. letting go: you pull back onto the spot behind it
		context.getInput().releaseKey(NanoInput.WALL_KEY);
		context.waitTicks(8);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "let go: form %s, you at z %.2f (expect a step back from where you were in it)",
			NanoAttachments.get(client.player).form(), client.player.getZ())));
		server.runOnServer(s -> log("  its blocks " + blocks(s) + " (expect 0)"));

		// 5. out of energy: a hit caves it in
		server.runCommand("kill @e[type=!player]");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(6);
		context.getInput().holdKey(NanoInput.WALL_KEY);
		context.waitTicks(8);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final Zombie zombie = zombie(p.level(), 4.5, false);
			NanoAttachments.setEnergy(p, 1.0F);
			p.hurtServer(p.level(), p.level().damageSources().mobAttack(zombie), 4.0F); // (that would cost 2)
			log(String.format(Locale.ROOT, "a 4-point hit with 1 energy left: form %s (expect HUMAN: caved in), health %.1f (expect 20: that one soaked up too),"
				+ " you back at z %.2f (expect 0.50), blocks %d (expect 0)", NanoAttachments.get(p).form(), p.getHealth(), p.getZ(), blocks(s)));
		});
		context.getInput().releaseKey(NanoInput.WALL_KEY);
		context.waitTicks(4);

		// 6. a real zombie, left to it: it goes for you in the wall, and its hits take energy
		server.runCommand("kill @e[type=!player]");
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(6);
		context.getInput().holdKey(NanoInput.WALL_KEY);
		context.waitTicks(8);
		server.runOnServer(s -> zombie(player(s).level(), 5.5, true));
		final float[] lowest = {100.0F};
		final int[] hits = {0};
		for (int tick = 0; tick < 100; tick++) {
			context.waitTick();
			server.runOnServer(s -> {
				final float energy = NanoAttachments.energy(player(s));
				if (energy < lowest[0] - 1.0F) {
					hits[0]++;
				}
				lowest[0] = Math.min(lowest[0], energy);
			});
		}
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final Zombie zombie = s.overworld().getEntitiesOfClass(Zombie.class, p.getBoundingBox().inflate(12.0)).getFirst();
			log(String.format(Locale.ROOT, "five seconds with a zombie after you: %d hits on the wall (expect a few), health %.1f (expect 20), energy %.1f, form %s;"
				+ " the zombie at z %.2f going for %s", hits[0], p.getHealth(), NanoAttachments.energy(p), NanoAttachments.get(p).form(), zombie.getZ(),
				zombie.getTarget() == null ? "nobody" : zombie.getTarget().getName().getString()));
		});
		context.getInput().releaseKey(NanoInput.WALL_KEY);
		context.waitTicks(6);
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		server.runCommand("kill @e[type=!player]");
		server.runCommand("nanoworld costs off");
	}
}
