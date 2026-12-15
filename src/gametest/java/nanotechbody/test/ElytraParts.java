package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * An elytra inside (NANOTECH_ONLY=elytra, 1.8.0): the glider flies the way an elytra does (faster in a dive than the
 * nanites' own glider); the elytra inside wears as it flies; energy refills while gliding (slower than on the ground);
 * the empty hand's right-click in the air boosts (energy spent, a push, and a burst behind that hurts a zombie but
 * not your own wolf).
 */
final class ElytraParts {
	private ElytraParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -25600;
	private static final double CX = X + 0.5;
	private static final int HIGH = GROUND + 200;

	private static void log(final String text) {
		System.out.println("[nanotech-test] elytra: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** Up high, facing along the field, gliding (opened with the glider's own key, the way a player would). */
	private static void launch(final ClientGameTestContext context, final TestServerContext server, final float pitch) {
		server.runCommand("tp @a " + CX + " " + HIGH + " 0.5 0 " + pitch);
		context.waitTicks(3);
		context.runOnClient(client -> nanotechbody.client.NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.GLIDE)));
		context.waitTicks(3);
	}

	/** Back down on the ground, walking. */
	private static void land(final ClientGameTestContext context, final TestServerContext server) {
		server.runOnServer(s -> {
			player(s).stopFallFlying();
			NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withForm(NanoForm.HUMAN));
		});
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(10);
	}

	private static double speed(final ClientGameTestContext context) {
		return context.computeOnClient(client -> client.player.getDeltaMovement().length() * 20.0);
	}

	static void elytra(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 8) + " " + (GROUND - 2) + " -8 " + (X + 8) + " " + (GROUND - 1) + " 8 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			Inside.set(p, Inside.EMPTY);
		});
		context.waitTicks(5);

		// 1. the nanites' own glider, diving at 60 degrees for three seconds: its speed
		launch(context, server, 60.0F);
		context.waitTicks(60);
		final double glider = speed(context);
		log(String.format(Locale.ROOT, "the nanites' own glider after 3 s at 60 degrees down: %.1f blocks a second (it tops out at 24)", glider));
		land(context, server);

		// 2. with an elytra inside: the elytra's own flight (faster in the dive), its wear, and energy refilling while gliding
		server.runOnServer(s -> {
			Inside.set(player(s), Inside.EMPTY.with(InsideKind.ELYTRA, new ItemStack(Items.ELYTRA)));
			NanoAttachments.setEnergy(player(s), 40.0F);
		});
		launch(context, server, 60.0F);
		context.waitTicks(60);
		final double elytra = speed(context);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "with an elytra inside, the same dive: %.1f blocks a second (expect more than %.1f); the form %s,"
			+ " gliding %s; the elytra inside worn %d (expect 3); energy 40 -> %.1f (expect about 55: 5 a second while gliding)", elytra, glider,
			NanoAttachments.get(player(s)).form(), player(s).isFallFlying(), Inside.of(player(s)).get(InsideKind.ELYTRA).getDamageValue(),
			NanoAttachments.energy(player(s)))));
		ActionScreenshots.snap(context, "elytra-gliding");

		// 3. the boost: the empty hand's right-click in the air (a zombie, and your own wolf, waiting where the burst goes off)
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setXRot(0.0F);
			final Vec3 heading = p.getDeltaMovement().normalize();
			final Vec3 burst = p.position().add(0.0, p.getBbHeight() * 0.5, 0.0).subtract(heading.scale(nanotechbody.server.ElytraServer.BURST_BEHIND));
			final net.minecraft.world.entity.monster.zombie.Zombie zombie = EntityTypes.ZOMBIE.create(p.level(), EntitySpawnReason.COMMAND);
			zombie.setPos(burst.x, burst.y - 1.0, burst.z);
			zombie.setNoAi(true);
			zombie.setNoGravity(true);
			p.level().addFreshEntity(zombie);
			final net.minecraft.world.entity.animal.wolf.Wolf wolf = EntityTypes.WOLF.create(p.level(), EntitySpawnReason.COMMAND);
			wolf.setPos(burst.x + 1.0, burst.y - 0.5, burst.z);
			wolf.setNoAi(true);
			wolf.setNoGravity(true);
			wolf.tame(p);
			p.level().addFreshEntity(wolf);
			NanoAttachments.setEnergy(p, 50.0F);
		});
		context.waitTicks(1);
		final double before = speed(context);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(8);
		final double during = speed(context);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "boosted: speed %.1f -> %.1f blocks a second; energy 50 -> %.1f (expect 40); a rocket pushing %s; the grapple"
				+ " stayed put (form %s)", before, during, NanoAttachments.energy(p),
				!p.level().getEntitiesOfClass(FireworkRocketEntity.class, new AABB(p.blockPosition()).inflate(6.0)).isEmpty(), NanoAttachments.get(p).form()));
		});
		ActionScreenshots.snap(context, "elytra-boost");
		// the digital firework behind you: seen from in front (looking back past you), as it bursts into the picture and comes back
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(1);
		context.runOnClient(client -> log("the firework: " + nanotechbody.client.look.FireworkLook.going() + " going (expect 1)"));
		for (int frame = 0; frame < 16; frame++) {
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "elytra-firework-%02d", frame));
		}
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final var zombies = p.level().getEntitiesOfClass(net.minecraft.world.entity.monster.zombie.Zombie.class, new AABB(p.blockPosition()).inflate(300.0));
			final var wolves = p.level().getEntitiesOfClass(net.minecraft.world.entity.animal.wolf.Wolf.class, new AABB(p.blockPosition()).inflate(300.0));
			log("the burst behind: the zombie's health " + (zombies.isEmpty() ? "-" : zombies.getFirst().getHealth()) + " (expect under 20), your wolf's "
				+ (wolves.isEmpty() ? "-" : wolves.getFirst().getHealth() + " of " + wolves.getFirst().getMaxHealth()) + " (expect full)");
		});
		context.waitTicks(30);
		context.runOnClient(client -> log("a moment later: " + nanotechbody.client.look.FireworkLook.going() + " going (expect 0: back in you)"));

		// 3b. (1.9.0) the right-click picked for the trident instead: gliding on the elytra, it's still the boost, and the
		// glider's hints say so
		server.runOnServer(s -> {
			Inside.set(player(s), Inside.of(player(s)).with(InsideKind.TRIDENT, new ItemStack(Items.TRIDENT)).withRightClick(nanotechbody.form.NanoUse.TRIDENT));
			NanoAttachments.setEnergy(player(s), 50.0F);
		});
		context.waitTicks(3);
		context.runOnClient(client -> log("the right-click picked for the trident, gliding: the hints say " + nanotechbody.client.look.ControlHints.describe(client.player)
			+ " (expect a line for the right-click: boost)"));
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(8);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "  boosted anyway: energy 50 -> %.1f (expect 40); thrown tridents %d (expect 0); still gliding %s", NanoAttachments.energy(p),
				p.level().getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.ThrownTrident.class, new AABB(p.blockPosition()).inflate(60.0)).size(),
				p.isFallFlying()));
			Inside.set(p, Inside.of(p).with(InsideKind.TRIDENT, ItemStack.EMPTY).withRightClick(nanotechbody.form.NanoUse.GRAPPLE));
		});
		context.waitTicks(20);

		// 4. the firework's banner picture: a shield with a banner inside, picked on the Look page
		server.runOnServer(s -> {
			final ItemStack shield = new ItemStack(Items.SHIELD);
			shield.set(net.minecraft.core.component.DataComponents.BASE_COLOR, net.minecraft.world.item.DyeColor.LIME);
			final var patterns = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN);
			shield.set(net.minecraft.core.component.DataComponents.BANNER_PATTERNS, new net.minecraft.world.level.block.entity.BannerPatternLayers.Builder()
				.add(patterns.getOrThrow(net.minecraft.world.level.block.entity.BannerPatterns.CREEPER), net.minecraft.world.item.DyeColor.BLACK).build());
			Inside.set(player(s), Inside.of(player(s)).with(InsideKind.SHIELD, shield));
			NanoAttachments.setEnergy(player(s), 50.0F);
		});
		context.runOnClient(client -> {
			nanotechbody.client.NanoSettings.looks = nanotechbody.form.Looks.pack(nanotechbody.form.Looks.BANNER, 0, 0, 0, false);
			nanotechbody.client.NanoInput.sendLooks();
		});
		context.waitTicks(3);
		context.getInput().pressKey(options -> options.keyUse);
		for (int frame = 0; frame < 12; frame++) {
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "elytra-firework-banner-%02d", frame));
		}
		context.runOnClient(client -> {
			nanotechbody.client.NanoSettings.looks = 0;
			nanotechbody.client.NanoInput.sendLooks();
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		land(context, server);
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY));
		server.runCommand("kill @e[type=!player]");
		server.runCommand("nanoworld costs off");
		server.runCommand("effect clear @a");
		context.waitTicks(5);
	}
}
