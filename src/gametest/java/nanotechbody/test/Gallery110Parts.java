package nanotechbody.test;

import java.util.Locale;
import java.util.UUID;
import nanotechbody.base.BaseItems;
import nanotechbody.base.Rods;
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
import net.minecraft.world.item.ItemStack;

/**
 * Pictures of 1.10.0 for the mod's page (NANOTECH_ONLY=gallery110): no checks, only framing. A little base under its dome
 * at sunset with zombies kept out, the same base from inside at night with its sky set to sunset and lit up, the Base
 * screen, and the building platform high up with a bridge being built from it.
 */
final class Gallery110Parts {
	private Gallery110Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -41600;

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %.2f %.1f %.1f %.1f", x, y, z, yaw, pitch));
	}

	private static void fill(final TestServerContext server, final int x1, final int y1, final int z1, final int x2, final int y2, final int z2,
		final String block) {
		server.runCommand("fill " + (X + x1) + " " + (GROUND + y1) + " " + z1 + " " + (X + x2) + " " + (GROUND + y2) + " " + z2 + " " + block);
	}

	/** A small cabin, a field and a lamp post: something worth a dome. */
	private static void cabin(final TestServerContext server) {
		fill(server, -4, 0, -3, 2, 3, 3, "minecraft:spruce_planks");
		fill(server, -3, 0, -2, 1, 2, 2, "minecraft:air");
		fill(server, -4, 0, 0, -4, 1, 0, "minecraft:air");
		server.runCommand("setblock " + (X - 4) + " " + GROUND + " 0 minecraft:spruce_door[facing=west,half=lower]");
		server.runCommand("setblock " + (X - 4) + " " + (GROUND + 1) + " 0 minecraft:spruce_door[facing=west,half=upper]");
		fill(server, -5, 4, -4, 3, 4, 4, "minecraft:dark_oak_slab");
		fill(server, -4, 1, -3, -4, 1, -2, "minecraft:glass_pane");
		fill(server, 2, 1, -1, 2, 1, 1, "minecraft:glass_pane");
		fill(server, 4, -1, -4, 9, -1, 4, "minecraft:farmland");
		fill(server, 4, 0, -4, 9, 0, 4, "minecraft:wheat[age=7]");
		fill(server, 6, -1, 0, 6, -1, 0, "minecraft:water");
		fill(server, 6, 0, 0, 6, 0, 0, "minecraft:air");
		server.runCommand("setblock " + (X - 7) + " " + GROUND + " 5 minecraft:spruce_fence");
		server.runCommand("setblock " + (X - 7) + " " + (GROUND + 1) + " 5 minecraft:spruce_fence");
		server.runCommand("setblock " + (X - 7) + " " + (GROUND + 2) + " 5 minecraft:lantern");
		server.runCommand("summon minecraft:cow " + (X - 6) + " " + GROUND + " -6");
		server.runCommand("summon minecraft:chicken " + (X + 1) + " " + GROUND + " 7");
	}

	static void gallery(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, X + 0.5, GROUND, 30.5, 180.0F, 0.0F);
		context.waitTicks(40);
		fill(server, -40, 0, -40, 40, 30, 60, "minecraft:air");
		fill(server, -40, -3, -40, 40, -1, 60, "minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode creative @a");
		server.runCommand("nanoworld costs off");
		server.runCommand("weather clear 6000");
		server.runCommand("time set 12300");
		server.runCommand("gamerule advance_time false");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
		});
		cabin(server);
		// the dome: four rods around the cabin and the field
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			ItemStack item = new ItemStack(BaseItems.ITEM);
			final int[][] spots = {{-12, -10}, {13, -10}, {13, 11}, {-12, 11}};
			for (int[] spot : spots) {
				final BlockPos rod = new BlockPos(X + spot[0], GROUND, spot[1]);
				level.setBlockAndUpdate(rod, BaseItems.ROD.defaultBlockState());
				final UUID id = Rods.placed(level, p, rod, item);
				item = item.copy();
				item.set(BaseItems.ROD_SET, id);
			}
		});
		context.waitTicks(100); // (its rising)
		server.runCommand("summon minecraft:zombie " + (X - 3) + " " + GROUND + " 20 {PersistenceRequired:1b}");
		server.runCommand("summon minecraft:zombie " + (X + 5) + " " + GROUND + " 19 {PersistenceRequired:1b}");
		server.runCommand("summon minecraft:skeleton " + (X + 16) + " " + GROUND + " 18 {PersistenceRequired:1b}");

		// 1. from outside at sunset, a little above, the zombies trying to get in
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		tp(server, X + 0.5, GROUND + 6, 34.5, 180.0F, 12.0F);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(100);
		ActionScreenshots.snap(context, "gallery110-1-dome-sunset");
		tp(server, X + 26.5, GROUND + 10, 30.5, 135.0F, 14.0F);
		context.waitTicks(40);
		ActionScreenshots.snap(context, "gallery110-2-dome-corner");

		// 2. inside at night: its sky set to sunset and lit up
		server.runCommand("kill @e[type=zombie]");
		server.runCommand("kill @e[type=skeleton]");
		server.runCommand("time set 18000");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final nanotechbody.base.Bases bases = nanotechbody.base.Bases.get(level);
			for (nanotechbody.base.Dome dome : bases.domes()) {
				final nanotechbody.base.BaseData.RodSet set = bases.set(dome.set);
				if (set != null) {
					bases.put(set.look(2, 3));
				}
			}
		});
		tp(server, X + 10.5, GROUND, 7.5, 135.0F, -8.0F);
		context.waitTicks(80);
		ActionScreenshots.snap(context, "gallery110-3-inside-sunset");

		// 3. the Base screen, at a rod
		tp(server, X - 11.5, GROUND, -7.0, 180.0F, 30.0F);
		context.waitTicks(10);
		final net.minecraft.core.BlockPos clicked = new net.minecraft.core.BlockPos(X - 12, GROUND, -10);
		context.runOnClient(client -> client.gameMode.useItemOn(client.player, net.minecraft.world.InteractionHand.MAIN_HAND,
			new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(clicked), net.minecraft.core.Direction.SOUTH, clicked, false)));
		context.waitTicks(20);
		ActionScreenshots.snap(context, "gallery110-4-base-screen");
		context.runOnClient(client -> client.gui.setScreen(null));

		// 4. the building platform high up, a bridge built from it (seen from beside you)
		server.runCommand("time set 6000");
		server.runCommand("gamemode creative @a");
		tp(server, X + 30.5, GROUND + 14, 0.5, 90.0F, 30.0F);
		context.waitTicks(10);
		server.runCommand("gamemode survival @a");
		context.runOnClient(client -> {
			NanoInput.PLATFORM_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(com.mojang.blaze3d.platform.InputConstants.KEY_K));
			NanoInput.ZOOM_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.UNKNOWN); // (1.21.0: the zoom's on K too)
			net.minecraft.client.KeyMapping.resetMapping();
		});
		context.getInput().pressKey(NanoInput.PLATFORM_KEY);
		context.waitTicks(20);
		fill(server, 22, 13, 0, 28, 13, 0, "minecraft:stone_bricks");
		fill(server, 22, 14, -1, 28, 14, -1, "minecraft:stone_brick_wall");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(40);
		ActionScreenshots.snap(context, "gallery110-5-platform");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(20);
		ActionScreenshots.snap(context, "gallery110-6-platform-back");
		context.getInput().pressKey(NanoInput.PLATFORM_KEY);
		context.waitTicks(40);
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			NanoInput.PLATFORM_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.UNKNOWN);
			net.minecraft.client.KeyMapping.resetMapping();
		});
		server.runCommand("gamerule advance_time true");
		server.runCommand("gamemode survival @a");
	}
}
