package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoUse;
import nanotechbody.form.RiptideRules;
import nanotechbody.form.SuitEnchants;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Riptide in your nanites (NANOTECH_ONLY=riptide, 1.9.0): soaked, with what it does on the Blast page, and its clash with
 * Channeling; swimming through the rain (sprinting in the air, posed swimming, on both sides; none without rain); much
 * faster underwater; a dolphin leap out of the water; the trident inside launching you; the cold stopping it all.
 */
final class RiptideParts {
	private RiptideParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -32400;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] riptide: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static Holder<Enchantment> holder(final MinecraftServer server, final ResourceKey<Enchantment> key) {
		return server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	private static void suit(final TestServerContext server, final boolean riptide, final boolean channeling) {
		server.runOnServer(s -> {
			final ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
			if (riptide) {
				all.set(holder(s, Enchantments.RIPTIDE), 3);
			}
			if (channeling) {
				all.set(holder(s, Enchantments.CHANNELING), 1);
			}
			SuitEnchants.set(player(s), all.toImmutable());
		});
	}

	private static void keys(final ClientGameTestContext context, final boolean down) {
		if (down) {
			context.getInput().holdKey(options -> options.keyUp);
			context.getInput().holdKey(options -> options.keySprint);
		} else {
			context.getInput().releaseKey(options -> options.keyUp);
			context.getInput().releaseKey(options -> options.keySprint);
		}
	}

	private static void look(final TestServerContext server, final double y, final double z, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %.2f %.1f 0 %.1f", CX, y, z, pitch));
	}

	/** Over {@code ticks}, the player's speed (blocks a second, from where they went) and their height at the end. */
	private static double[] travel(final ClientGameTestContext context, final int ticks) {
		final double[] from = new double[3];
		context.runOnClient(client -> {
			from[0] = client.player.getX();
			from[1] = client.player.getY();
			from[2] = client.player.getZ();
		});
		context.waitTicks(ticks);
		final double[] out = new double[2];
		context.runOnClient(client -> {
			out[0] = Math.sqrt(Math.pow(client.player.getX() - from[0], 2) + Math.pow(client.player.getZ() - from[2], 2)) * 20.0 / ticks;
			out[1] = client.player.getY();
		});
		return out;
	}

	static void riptide(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		look(server, GROUND, 0.5, 0.0F);
		context.waitTicks(40);
		server.runCommand("fill " + (X - 8) + " " + GROUND + " -58 " + (X + 8) + " " + (GROUND + 21) + " 20 minecraft:air");
		server.runCommand("fill " + (X - 8) + " " + (GROUND - 1) + " -58 " + (X + 8) + " " + (GROUND - 1) + " 20 minecraft:grass_block");
		// a glass pool, 4 deep, from z -56 to -12 (behind where you start)
		server.runCommand("fill " + (X - 4) + " " + GROUND + " -57 " + (X + 4) + " " + (GROUND + 4) + " -11 minecraft:glass");
		server.runCommand("fill " + (X - 3) + " " + GROUND + " -56 " + (X + 3) + " " + (GROUND + 3) + " -12 minecraft:water");
		server.runCommand("fill " + (X - 3) + " " + (GROUND + 4) + " -56 " + (X + 3) + " " + (GROUND + 4) + " -12 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runCommand("weather rain 6000");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			NanoServer.setForm(p, NanoAttachments.get(p).withChill(0L));
			Inside.set(p, Inside.EMPTY);
		});
		suit(server, true, false);
		context.waitTicks(60); // (the rain takes a moment to start)

		// 1. soaked: what it does, and on in both games; with Channeling too, only one of them is on
		server.runOnServer(s -> log("Riptide soaked: does \"" + SuitEnchants.does(holder(s, Enchantments.RIPTIDE)) + "\"; on in the world "
			+ RiptideRules.on(player(s)) + "; raining on the player " + RiptideRules.inRain(player(s))));
		context.runOnClient(client -> log("  on in this game " + RiptideRules.on(client.player)));
		suit(server, true, true);
		context.waitTicks(3);
		server.runOnServer(s -> {
			SuitEnchants.toggle(player(s), holder(s, Enchantments.CHANNELING), true);
			log("Channeling switched on: Riptide " + SuitEnchants.level(player(s), SuitEnchants.Part.BLAST, Enchantments.RIPTIDE)
				+ ", Channeling " + SuitEnchants.level(player(s), SuitEnchants.Part.BLAST, Enchantments.CHANNELING) + " (expect 0 and 1: they clash), the powers on "
				+ RiptideRules.on(player(s)) + " (expect false)");
			SuitEnchants.toggle(player(s), holder(s, Enchantments.RIPTIDE), true);
			log("  Riptide switched back on: Riptide " + SuitEnchants.level(player(s), SuitEnchants.Part.BLAST, Enchantments.RIPTIDE)
				+ ", Channeling " + SuitEnchants.level(player(s), SuitEnchants.Part.BLAST, Enchantments.CHANNELING) + " (expect 3 and 0)");
		});
		suit(server, true, false);
		context.waitTicks(3);

		// 2. swimming through the rain: sprint, jump, and you swim on through the air where you look
		look(server, GROUND, 0.5, -12.0F);
		context.waitTicks(5);
		keys(context, true);
		context.waitTicks(3);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(6);
		final double[] swim = travel(context, 20);
		context.runOnClient(client -> log(String.format(Locale.ROOT,
			"swimming through the rain: this game's pose %s, swimming through the air %s, %.1f blocks a second, %.1f blocks up",
			client.player.getPose(), RiptideRules.airSwimming(client.player), swim[0], swim[1] - GROUND)));
		server.runOnServer(s -> log("  the world sees the pose " + player(s).getPose() + " (expect SWIMMING)"));
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(4);
		ActionScreenshots.snap(context, "riptide-rain-swim");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		// out of energy, where powers cost it: you just fall
		server.runCommand("nanoworld costs on");
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 0.0F));
		context.waitTicks(10);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "  out of energy: swimming through the air %s, pose %s (expect false, not SWIMMING: you fall)",
			RiptideRules.airSwimming(client.player), client.player.getPose())));
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		server.runCommand("nanoworld costs off");
		keys(context, false);
		context.waitTicks(40);
		context.runOnClient(client -> log("  let go: pose " + client.player.getPose() + ", on the ground " + client.player.onGround() + " (expect STANDING, true)"));

		// 3. no rain: a sprint-jump is only a jump
		server.runCommand("weather clear");
		context.waitTicks(110); // (the rain takes a few seconds to stop)
		look(server, GROUND, 0.5, -12.0F);
		context.waitTicks(5);
		keys(context, true);
		context.waitTicks(3);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(20);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "no rain: pose %s, %.1f blocks up after a sprint-jump (expect STANDING, 0)",
			client.player.getPose(), client.player.getY() - GROUND)));
		keys(context, false);
		context.waitTicks(10);

		// 4. underwater: much faster with Riptide
		for (boolean riptide : new boolean[] {false, true}) {
			suit(server, riptide, false);
			look(server, GROUND + 1, -52.5, 0.0F);
			context.waitTicks(6);
			keys(context, true);
			context.waitTicks(16);
			final double[] water = travel(context, 20);
			context.runOnClient(client -> log(String.format(Locale.ROOT, "underwater %s Riptide: swimming %s, %.1f blocks a second",
				riptide ? "with" : "without", client.player.isSwimming(), water[0])));
			keys(context, false);
			context.waitTicks(10);
		}

		// 5. the dolphin leap: swimming fast and up through the surface, you leap out, posed swimming
		suit(server, true, false);
		look(server, GROUND + 0.1, -52.5, -32.0F);
		context.waitTicks(6);
		keys(context, true);
		final double[] top = {-99.0};
		final String[] posed = {"none"};
		boolean shot = false;
		for (int t = 0; t < 50; t++) {
			context.waitTicks(1);
			final double[] y = new double[1];
			context.runOnClient(client -> y[0] = client.player.getY());
			top[0] = Math.max(top[0], y[0] - (GROUND + 3.89));
			if (y[0] > GROUND + 4.8) {
				server.runOnServer(s -> posed[0] = player(s).getPose().toString());
				if (!shot) {
					shot = true;
					context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
					context.waitTicks(1);
					ActionScreenshots.snap(context, "riptide-dolphin-leap");
					context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
				}
			}
		}
		keys(context, false);
		log(String.format(Locale.ROOT, "the dolphin leap: rose %.1f blocks over the water (expect 2 or more); the world's pose in the air %s (expect SWIMMING)",
			top[0], posed[0]));
		context.waitTicks(20);

		// 6. the trident inside, with Riptide: launched (in the rain)
		server.runCommand("weather rain 6000");
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY.with(InsideKind.TRIDENT, new ItemStack(Items.TRIDENT)).withRightClick(NanoUse.TRIDENT)));
		look(server, GROUND, 0.5, -20.0F);
		context.waitTicks(60); // (the rain takes a moment to start)
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(14);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(3);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "the trident inside, with Riptide, in the rain: spinning %s, %.1f blocks a second (expect true, fast)",
			client.player.isAutoSpinAttack(), client.player.getDeltaMovement().length() * 20.0)));
		server.runOnServer(s -> log("  thrown tridents: " + player(s).level().getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.ThrownTrident.class,
			player(s).getBoundingBox().inflate(60.0)).size() + " (expect 0: a launch, not a throw); worn " + Inside.of(player(s)).get(InsideKind.TRIDENT).getDamageValue()));
		context.waitTicks(40);

		// 7. chilled: none of it
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withChill(s.overworld().getGameTime() + 200L)));
		context.waitTicks(3);
		server.runOnServer(s -> log("chilled: Riptide's powers on " + RiptideRules.on(player(s)) + " (expect false)"));
		server.runOnServer(s -> {
			NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withChill(0L));
			Inside.set(player(s), Inside.EMPTY);
			SuitEnchants.set(player(s), ItemEnchantments.EMPTY);
		});

		// 8. lent: none soaked, a Riptide trident inside lends it (and a soaked Channeling, which clashes, keeps it out)
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ItemStack trident = new ItemStack(Items.TRIDENT);
			trident.enchant(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.RIPTIDE), 2);
			Inside.set(p, Inside.EMPTY.with(InsideKind.TRIDENT, trident));
			final boolean lent = RiptideRules.on(p);
			SuitEnchants.set(p, new ItemEnchantments.Mutable(ItemEnchantments.EMPTY) {{
				set(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.CHANNELING), 1);
			}}.toImmutable());
			log("a Riptide trident inside, none soaked: Riptide's powers on " + lent + " (expect true); with Channeling soaked: " + RiptideRules.on(p)
				+ " (expect false: they clash)");
			Inside.set(p, Inside.EMPTY);
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
		});

		// 9. the water powers' switch: the player's own, and the world's
		suit(server, true, false);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final boolean before = RiptideRules.on(p);
			NanoServer.setForm(p, NanoAttachments.get(p).withFeatures(NanoAttachments.get(p).features() & ~nanotechbody.form.NanoFeatures.WATER));
			final boolean own = RiptideRules.on(p);
			NanoServer.setForm(p, NanoAttachments.get(p).withFeatures(NanoAttachments.get(p).features() | nanotechbody.form.NanoFeatures.WATER));
			log("the water powers switched off (yours): on " + before + " -> " + own + " (expect true -> false); back on: " + RiptideRules.on(p));
		});
		server.runCommand("nanoworld water off");
		server.runOnServer(s -> log("  /nanoworld water off: on " + RiptideRules.on(player(s)) + " (expect false)"));
		server.runCommand("nanoworld water on");
		server.runOnServer(s -> {
			log("  /nanoworld water on: on " + RiptideRules.on(player(s)) + " (expect true)");
			SuitEnchants.set(player(s), ItemEnchantments.EMPTY);
		});
		server.runCommand("weather clear");
	}
}
