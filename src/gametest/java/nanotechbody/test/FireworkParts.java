package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.Looks;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * An elytra inside, as it looks (NANOTECH_ONLY=firework, 1.8.0): the glider's wings are the elytra in cubes (held still in
 * the air to look at them), and each of the digital firework's pictures (star, ring, heart, a shield's banner, your face)
 * bursting in the sky in front of the camera, from the stream to its coming back.
 */
final class FireworkParts {
	private FireworkParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -27200;
	private static final double CX = X + 0.5;
	private static final int HIGH = GROUND + 30;

	private static void log(final String text) {
		System.out.println("[nanotech-test] firework: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	static void firework(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 10) + " " + GROUND + " -10 " + (X + 10) + " " + (GROUND + 12) + " 20 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			Inside.set(p, Inside.EMPTY.with(InsideKind.ELYTRA, new ItemStack(Items.ELYTRA)));
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});

		// 1. the elytra glider: its wings in cubes, seen from a camera flying alongside
		server.runCommand("tp @a " + CX + " " + (HIGH + 60) + " 0.5 0 12");
		context.waitTicks(3);
		context.runOnClient(client -> nanotechbody.client.NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.GLIDE)));
		context.waitTicks(20);
		context.runOnClient(client -> log("gliding: form " + NanoAttachments.get(client.player).form() + " (expect GLIDER), the elytra inside seen as "
			+ Inside.looksOf(client.player, InsideKind.ELYTRA).getItem()));
		final double[][] views = {{2.4, 2.2, -1.2}, {-2.6, -1.4, 1.6}};
		final String[] viewNames = {"above", "below"};
		for (int v = 0; v < views.length; v++) {
			final double[] off = views[v];
			for (int tick = 0; tick < 4; tick++) {
				context.runOnClient(client -> {
					final Vec3 at = client.player.position().add(0.0, 0.3, 0.0);
					final Vec3 eye = at.add(off[0], off[1], off[2]);
					final Vec3 d = at.subtract(eye);
					FixedCamera.set(eye.x, eye.y, eye.z, (float) Math.toDegrees(Math.atan2(-d.x, d.z)),
						(float) Math.toDegrees(-Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z))));
				});
				context.waitTick();
			}
			ActionScreenshots.snap(context, "firework-elytra-wings-" + viewNames[v]);
		}
		FixedCamera.active = false;
		server.runOnServer(s -> {
			player(s).stopFallFlying();
			NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withForm(NanoForm.HUMAN));
		});
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(10);

		// 2. each picture, bursting in the sky in front of the camera (a shield with a banner inside, for the banner)
		server.runOnServer(s -> {
			final ItemStack shield = new ItemStack(Items.SHIELD);
			shield.set(net.minecraft.core.component.DataComponents.BASE_COLOR, net.minecraft.world.item.DyeColor.LIME);
			final var patterns = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN);
			shield.set(net.minecraft.core.component.DataComponents.BANNER_PATTERNS, new net.minecraft.world.level.block.entity.BannerPatternLayers.Builder()
				.add(patterns.getOrThrow(net.minecraft.world.level.block.entity.BannerPatterns.CREEPER), net.minecraft.world.item.DyeColor.BLACK)
				.add(patterns.getOrThrow(net.minecraft.world.level.block.entity.BannerPatterns.BORDER), net.minecraft.world.item.DyeColor.YELLOW).build());
			Inside.set(player(s), Inside.of(player(s)).with(InsideKind.SHIELD, shield));
		});
		context.waitTicks(3);
		FixedCamera.set(CX + 0.5, GROUND + 2.0, -9.0, 0.0F, -24.0F);
		final String[] names = {"star", "ring", "heart", "banner", "face"};
		final int[] pictures = {Looks.STAR, Looks.RING, Looks.HEART, Looks.BANNER, Looks.FACE};
		for (int k = 0; k < pictures.length; k++) {
			final int picture = pictures[k];
			final String name = names[k];
			context.runOnClient(client -> nanotechbody.client.look.FireworkLook.receive(new NanoPayloads.Firework(client.player.getId(),
				client.player.position().add(0.0, 1.0, 0.0), new Vec3(CX, GROUND + 9.0, 6.0), 10, picture)));
			context.waitTicks(5);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "firework-%s-1-stream", name));
			context.waitTicks(6);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "firework-%s-2-burst", name));
			context.waitTicks(8);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "firework-%s-3-shine", name));
			context.waitTicks(22);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "firework-%s-4-back", name));
			context.waitTicks(16);
			context.runOnClient(client -> log(name + ": " + nanotechbody.client.look.FireworkLook.going() + " still going once it's back (expect 0)"));
		}
		FixedCamera.active = false;
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY));
		server.runCommand("effect clear @a");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
	}
}
