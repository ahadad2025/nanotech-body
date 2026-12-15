package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.Looks;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * What's inside you, on your body (NANOTECH_ONLY=onbody, 1.8.0): a sword, a mace, a bow, a shield with a banner, a
 * purple shulker box, a pickaxe and an axe inside, shown each way the Look page offers (sheathed, shoulders, spikes,
 * etched, orbit, hidden), from behind and from the front.
 */
final class OnBodyParts {
	private OnBodyParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -28800;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] onbody: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	static void onBody(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		// (drops coming to you, from 1.12.0, would land in the empty hand these looks need: off for this part)
		context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
			new nanotechbody.net.NanoPayloads.Toggle(nanotechbody.form.NanoFeatures.PULL, false)));
		server.runCommand("clear @a");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 6) + " " + GROUND + " -6 " + (X + 6) + " " + (GROUND + 5) + " 6 minecraft:air");
		server.runCommand("fill " + (X - 6) + " " + (GROUND - 1) + " -6 " + (X + 6) + " " + (GROUND - 1) + " 6 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set 6000");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			final ItemStack shield = new ItemStack(Items.SHIELD);
			shield.set(net.minecraft.core.component.DataComponents.BASE_COLOR, net.minecraft.world.item.DyeColor.BLUE);
			final var patterns = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN);
			shield.set(net.minecraft.core.component.DataComponents.BANNER_PATTERNS, new net.minecraft.world.level.block.entity.BannerPatternLayers.Builder()
				.add(patterns.getOrThrow(net.minecraft.world.level.block.entity.BannerPatterns.CROSS), net.minecraft.world.item.DyeColor.WHITE).build());
			Inside.set(p, Inside.EMPTY.with(InsideKind.SWORD, new ItemStack(Items.DIAMOND_SWORD)).with(InsideKind.MACE, new ItemStack(Items.MACE))
				.with(InsideKind.BOW, new ItemStack(Items.BOW)).with(InsideKind.SHIELD, shield)
				.with(InsideKind.SHULKER_BOX, new ItemStack(Items.DYED_SHULKER_BOX.purple()))
				.with(InsideKind.PICKAXE, new ItemStack(Items.IRON_PICKAXE)).with(InsideKind.AXE, new ItemStack(Items.GOLDEN_AXE)));
		});
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		context.waitTicks(10);
		context.runOnClient(client -> log("seen inside you: " + Inside.looksOf(client.player, InsideKind.SWORD).getItem() + ", "
			+ Inside.looksOf(client.player, InsideKind.SHIELD).getItem() + ", " + Inside.looksOf(client.player, InsideKind.SHULKER_BOX).getItem()));
		final String[] names = {"sheathed", "shoulders", "spikes", "etched", "orbit", "hidden"};
		final int[] showings = {Looks.SHEATHED, Looks.SHOULDERS, Looks.SPIKES, Looks.ETCHED, Looks.ORBIT, Looks.HIDDEN};
		for (int k = 0; k < showings.length; k++) {
			final int showing = showings[k];
			context.runOnClient(client -> {
				nanotechbody.client.NanoSettings.looks = Looks.pack(0, showing, 0, 0, false);
				nanotechbody.client.NanoInput.sendLooks();
			});
			context.waitTicks(4);
			final String name = names[k];
			server.runOnServer(s -> log(String.format(Locale.ROOT, "%s: the world has your looks as showing %d (expect %d)", name,
				Looks.showing(Looks.of(player(s))), showing)));
			// straight from behind, from the side, from the front
			FixedCamera.set(CX, GROUND + 1.9, 0.5 - 2.9, 0.0F, 14.0F);
			server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
			context.waitTicks(2);
			context.runOnClient(client -> {
				client.player.setYBodyRot(0.0F);
				client.player.yBodyRotO = 0.0F;
			});
			context.waitTicks(1);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "onbody-%s-behind", names[k]));
			FixedCamera.set(CX + 2.9, GROUND + 1.9, 0.5, 90.0F, 14.0F);
			context.runOnClient(client -> log("  facing " + client.player.getYRot() + ", body " + client.player.yBodyRot));
			server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
			context.waitTicks(2);
			context.runOnClient(client -> {
				client.player.setYBodyRot(0.0F);
				client.player.yBodyRotO = 0.0F;
			});
			context.waitTicks(1);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "onbody-%s-side", names[k]));
			FixedCamera.set(CX, GROUND + 1.9, 0.5 + 2.9, 180.0F, 14.0F);
			server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
			context.waitTicks(2);
			context.runOnClient(client -> {
				client.player.setYBodyRot(0.0F);
				client.player.yBodyRotO = 0.0F;
			});
			context.waitTicks(1);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "onbody-%s-front", names[k]));
		}
		context.runOnClient(client -> {
			nanotechbody.client.NanoSettings.looks = 0;
			nanotechbody.client.NanoInput.sendLooks();
		});

		// the shield wall wears the shield's banner (a banner down each column): seen from in front
		server.runOnServer(s -> {
			final ItemStack shield = new ItemStack(Items.SHIELD);
			shield.set(net.minecraft.core.component.DataComponents.BASE_COLOR, net.minecraft.world.item.DyeColor.RED);
			final var patterns = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN);
			shield.set(net.minecraft.core.component.DataComponents.BANNER_PATTERNS, new net.minecraft.world.level.block.entity.BannerPatternLayers.Builder()
				.add(patterns.getOrThrow(net.minecraft.world.level.block.entity.BannerPatterns.DIAGONAL_LEFT), net.minecraft.world.item.DyeColor.YELLOW)
				.add(patterns.getOrThrow(net.minecraft.world.level.block.entity.BannerPatterns.STRIPE_TOP), net.minecraft.world.item.DyeColor.BLACK).build());
			Inside.set(player(s), Inside.of(player(s)).with(InsideKind.SHIELD, shield));
		});
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(3);
		context.getInput().holdKey(nanotechbody.client.NanoInput.WALL_KEY);
		context.waitTicks(12);
		FixedCamera.set(CX + 0.6, GROUND + 1.4, 0.5 + 5.0, 172.0F, 4.0F);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "onbody-wall-banner");
		context.runOnClient(client -> log("the wall: form " + NanoAttachments.get(client.player).form() + " (expect WALL)"));
		context.getInput().releaseKey(nanotechbody.client.NanoInput.WALL_KEY);
		context.waitTicks(10);

		// a spear inside, jabbing a zombie: the forearm becomes the spear
		server.runOnServer(s -> {
			Inside.set(player(s), Inside.EMPTY.with(InsideKind.SPEAR, new ItemStack(Items.IRON_SPEAR)));
			final var zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(player(s).level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			zombie.setPos(CX, GROUND, 3.2);
			zombie.setNoAi(true);
			zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
			player(s).level().addFreshEntity(zombie);
		});
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(6);
		FixedCamera.set(CX + 3.2, GROUND + 1.5, 1.6, 90.0F, 6.0F);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(3);
		ActionScreenshots.snap(context, "onbody-spear-jab");
		context.runOnClient(client -> log("jabbing: the hand's shape " + nanotechbody.client.look.ToolLook.update(client.player, 0.0F).to() + " (expect SPEAR)"));
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(20);

		// a mace inside, falling onto a smash: the fist becomes the mace's head
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY.with(InsideKind.MACE, new ItemStack(Items.MACE))));
		server.runCommand("effect give @a minecraft:resistance 30 4 true");
		server.runCommand("tp @a " + CX + " " + (GROUND + 30) + " 0.5 0 0");
		context.waitTicks(12);
		context.runOnClient(client -> {
			final net.minecraft.world.phys.Vec3 at = client.player.position();
			FixedCamera.set(at.x + 3.0, at.y + 0.6, at.z + 0.2, 90.0F, 6.0F);
		});
		context.waitTicks(1);
		ActionScreenshots.snap(context, "onbody-mace-fall");
		context.runOnClient(client -> {
			final nanotechbody.client.look.ToolLook.Pose pose = nanotechbody.client.look.ToolLook.update(client.player, 0.0F);
			log(String.format(Locale.ROOT, "falling: the hand's shape %s (expect MACE), %.2f times as big, %.1f blocks down",
				pose.to(), pose.grow(), GROUND + 30 - client.player.getY()));
		});
		// farther down: the head has grown
		context.waitTicks(8);
		context.runOnClient(client -> {
			final net.minecraft.world.phys.Vec3 at = client.player.position();
			FixedCamera.set(at.x + 3.0, at.y + 0.6, at.z + 0.2, 90.0F, 6.0F);
		});
		context.waitTicks(1);
		ActionScreenshots.snap(context, "onbody-mace-fall-long");
		context.runOnClient(client -> {
			final nanotechbody.client.look.ToolLook.Pose pose = nanotechbody.client.look.ToolLook.update(client.player, 0.0F);
			log(String.format(Locale.ROOT, "falling farther: the hand's shape %s, %.2f times as big (expect bigger), %.1f blocks down",
				pose.to(), pose.grow(), GROUND + 30 - client.player.getY()));
		});
		context.waitTicks(8);
		context.runOnClient(client -> {
			final nanotechbody.client.look.ToolLook.Pose pose = nanotechbody.client.look.ToolLook.update(client.player, 0.0F);
			log(String.format(Locale.ROOT, "landed: on the ground %s, the hand's shape %s, %.2f times as big (expect it held for the landing)",
				client.player.onGround(), pose.to(), pose.grow()));
		});
		context.waitTicks(40);
		context.runOnClient(client -> {
			final nanotechbody.client.look.ToolLook.Pose pose = nanotechbody.client.look.ToolLook.update(client.player, 0.0F);
			log(String.format(Locale.ROOT, "two seconds on: the hand's shape %s (expect NONE), %.2f times as big (expect 1.00)", pose.to(), pose.grow()));
		});

		FixedCamera.active = false;
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY));
		server.runCommand("effect clear @a");
		context.runOnClient(client -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(
			new nanotechbody.net.NanoPayloads.Toggle(nanotechbody.form.NanoFeatures.PULL, true)));
		context.waitTicks(3);
	}
}
