package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoUse;
import nanotechbody.form.SuitEnchants;
import nanotechbody.client.water.WaterClient;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import nanotechbody.water.WaterShape;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Pictures of 1.9.0 for the mod's page (NANOTECH_ONLY=gallery190): no checks, only framing. The water you hold seen
 * from behind you, swimming through the rain, the trident in flight, and the rain curtain from in front.
 */
final class Gallery190Parts {
	private Gallery190Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -34800;
	private static final double CX = X + 0.5;

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %.2f %.1f %.1f %.1f", CX, y, z, yaw, pitch));
	}

	private static void camera(final ClientGameTestContext context, final CameraType type) {
		context.runOnClient(client -> client.options.setCameraType(type));
	}

	static void gallery(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(40);
		server.runCommand("fill " + (X - 12) + " " + GROUND + " -20 " + (X + 12) + " " + (GROUND + 24) + " 40 minecraft:air");
		server.runCommand("fill " + (X - 12) + " " + (GROUND - 1) + " -20 " + (X + 12) + " " + (GROUND - 1) + " 40 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs off");
		server.runCommand("time set 6000");
		server.runCommand("weather rain 6000");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			NanoServer.setForm(p, NanoAttachments.get(p).withChill(0L));
			SuitEnchants.set(p, new ItemEnchantments.Mutable(ItemEnchantments.EMPTY) {{
				set(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.RIPTIDE), 3);
			}}.toImmutable());
		});
		context.waitTicks(80); // (the rain takes a moment to start)

		// 1. the water you hold, seen from just behind you
		tp(server, GROUND, 0.5, 0.0F, 10.0F);
		context.waitTicks(4);
		context.runOnClient(client -> WaterClient.send(NanoPayloads.Action.WATER_GATHER));
		context.waitTicks(4);
		context.runOnClient(client -> WaterClient.send(NanoPayloads.Action.WATER_SHAPE_FIRST + WaterShape.BALL.ordinal()));
		context.runOnClient(client -> WaterClient.send(NanoPayloads.Action.WATER_FARTHER));
		camera(context, CameraType.THIRD_PERSON_BACK);
		context.waitTicks(16);
		ActionScreenshots.snap(context, "gallery190-held-water");
		// and as a wall held up in front of you
		context.runOnClient(client -> WaterClient.send(NanoPayloads.Action.WATER_SHAPE_FIRST + WaterShape.WALL.ordinal()));
		context.waitTicks(12);
		ActionScreenshots.snap(context, "gallery190-held-wall");
		context.runOnClient(client -> WaterClient.send(NanoPayloads.Action.WATER_LET_GO));
		context.waitTicks(10);

		// 2. swimming through the rain
		tp(server, GROUND, 0.5, 0.0F, -15.0F);
		context.waitTicks(6);
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		context.waitTicks(3);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(16);
		final int fov = context.computeOnClient(client -> client.options.fov().get());
		context.runOnClient(client -> client.options.fov().set(40)); // (closer in: at speed the game widens the view)
		context.waitTicks(2);
		ActionScreenshots.snap(context, "gallery190-rain-swim");
		context.runOnClient(client -> client.options.fov().set(fov));
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keySprint);
		context.waitTicks(40);

		// 3. the trident inside, in flight (no rain for this one: with Riptide in the rain it would be a launch)
		server.runCommand("weather clear");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
			Inside.set(p, Inside.EMPTY.with(InsideKind.TRIDENT, new ItemStack(Items.TRIDENT)).withRightClick(NanoUse.TRIDENT));
			p.getInventory().setSelectedSlot(0);
		});
		context.waitTicks(120); // (the rain takes a few seconds to stop)
		tp(server, GROUND, 0.5, 0.0F, -8.0F);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(6);
		context.getInput().holdKey(options -> options.keyUse);
		camera(context, CameraType.THIRD_PERSON_FRONT);
		context.waitTicks(14);
		ActionScreenshots.snap(context, "gallery190-trident-ready");
		camera(context, CameraType.THIRD_PERSON_BACK);
		context.waitTicks(2);
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(1);
		ActionScreenshots.snap(context, "gallery190-trident-thrown");
		context.waitTicks(60);
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY));

		// 4. the rain curtain, from in front
		server.runCommand("weather rain 6000");
		server.runOnServer(s -> SuitEnchants.set(player(s), new ItemEnchantments.Mutable(ItemEnchantments.EMPTY) {{
			set(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.RIPTIDE), 3);
		}}.toImmutable()));
		context.waitTicks(80);
		tp(server, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(6);
		context.getInput().holdKey(nanotechbody.client.NanoInput.WALL_KEY);
		camera(context, CameraType.THIRD_PERSON_FRONT);
		context.waitTicks(16);
		ActionScreenshots.snap(context, "gallery190-rain-curtain");
		context.getInput().releaseKey(nanotechbody.client.NanoInput.WALL_KEY);
		camera(context, CameraType.FIRST_PERSON);
		context.waitTicks(10);
		server.runOnServer(s -> SuitEnchants.set(player(s), ItemEnchantments.EMPTY));
		server.runCommand("weather clear");
	}
}
