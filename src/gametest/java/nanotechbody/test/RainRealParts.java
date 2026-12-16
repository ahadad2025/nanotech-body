package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.look.ControlHints;
import nanotechbody.client.water.WaterClient;
import nanotechbody.form.Inside;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.RiptideRules;
import nanotechbody.server.NanoServer;
import nanotechbody.form.SuitEnchants;
import nanotechbody.water.HeldWater;
import nanotechbody.water.WaterBlocks;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Riptide's rain powers the way a player tries them (NANOTECH_ONLY=rainreal): a Riptide book soaked into the suit with
 * the suit key, then out in the rain with real presses only (sprint, jump, the water key, the mouse buttons and the
 * wheel), and what the corner says at each step. The older Riptide and water parts send the world its actions directly.
 */
final class RainRealParts {
	private RainRealParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -47800;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] rainreal: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static String hints(final Minecraft client) {
		final StringBuilder text = new StringBuilder();
		for (String[] line : ControlHints.current(client.player)) {
			text.append(text.isEmpty() ? "" : "; ").append(line[0]).append(": ").append(line[1]);
		}
		final var water = WaterClient.hint(client);
		if (water != null) {
			text.append(" | ").append(water.title()).append(":");
			for (String[] line : water.lines()) {
				text.append(" ").append(line[0]).append(": ").append(line[1]).append(";");
			}
		}
		return "[" + text + "]";
	}

	private static String held(final Minecraft client) {
		final HeldWater water = WaterClient.holding(client);
		return water == null ? "nothing held" : String.format(Locale.ROOT, "holding %s water, %s, %.1f blocks away", water.rain() ? "rain" : "sea",
			water.shape(), water.position().distanceTo(client.player.getEyePosition()));
	}

	private static int solidWater(final TestServerContext server) {
		final int[] out = new int[1];
		server.runOnServer(s -> {
			for (BlockPos pos : BlockPos.betweenClosed(X - 10, GROUND - 1, -6, X + 10, GROUND + 10, 14)) {
				if (s.overworld().getBlockState(pos).is(WaterBlocks.SOLID_WATER)) {
					out[0]++;
				}
			}
		});
		return out[0];
	}

	private static void home(final ClientGameTestContext context, final TestServerContext server, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 %.0f", CX, GROUND, pitch));
		context.waitTicks(10);
	}

	static void rainReal(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		home(context, server, 0.0F);
		context.waitTicks(30);
		server.runCommand("fill " + (X - 12) + " " + GROUND + " -12 " + (X + 12) + " " + (GROUND + 20) + " 30 minecraft:air");
		server.runCommand("fill " + (X - 12) + " " + (GROUND - 1) + " -12 " + (X + 12) + " " + (GROUND - 1) + " 30 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL).withChill(0L));
			Inside.set(p, Inside.EMPTY);
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
			NanoAttachments.setCharge(p, 0); // (no kinetic charge left from an earlier part: its line would join the corner's)
		});
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
		});

		// 1. a Riptide book, soaked in with the suit key (N), the way the README says
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ItemEnchantments.Mutable riptide = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
			riptide.set(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.RIPTIDE), 3);
			final ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
			book.set(DataComponents.STORED_ENCHANTMENTS, riptide.toImmutable());
			p.setItemInHand(InteractionHand.MAIN_HAND, book);
		});
		context.waitTicks(5);
		context.getInput().holdKeyFor(NanoInput.SUIT_KEY, 3);
		context.waitTicks(10);
		server.runOnServer(s -> log("a Riptide book, then N: Riptide in the suit "
			+ SuitEnchants.level(player(s), SuitEnchants.Part.BLAST, Enchantments.RIPTIDE)
			+ ", the book still in hand " + player(s).getMainHandItem().is(Items.ENCHANTED_BOOK) + ", Riptide's powers on " + RiptideRules.on(player(s))));

		// 2. no rain yet: what the corner says (and the powers screen's line for it)
		context.runOnClient(client -> log("clear sky, Riptide on: the corner says " + hints(client)));

		// 3. rain
		server.runCommand("weather rain 6000");
		context.waitTicks(80);
		context.runOnClient(client -> log("in the rain: raining on you " + RiptideRules.inRain(client.player) + "; the corner says " + hints(client)));
		ActionScreenshots.snap(context, "rainreal-1-in-the-rain");

		// 4. swimming through the rain (1.16.1): Control + Space alone starts it; the rain holds you like water: you sink
		// slowly, Space rises, W swims where you look, crouch dives, landing lets go (and no fall damage)
		final double[] at = new double[3];
		context.getInput().holdKey(options -> options.keySprint);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.getInput().releaseKey(options -> options.keySprint);
		context.waitTicks(12);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "control + space (no W): swimming through the air %b (expect true), gliding %b"
			+ " (expect false), pose %s, %.1f up", RiptideRules.airSwimming(client.player), client.player.isFallFlying(), client.player.getPose(),
			client.player.getY() - GROUND)));
		server.runOnServer(s -> log("  the world: held by the rain " + RiptideRules.airSwimming(player(s)) + " (expect true), form "
			+ NanoAttachments.get(player(s)).form() + " (expect HUMAN)"));
		context.runOnClient(client -> log("  the corner says " + hints(client)));
		ActionScreenshots.snap(context, "rainreal-2-held");
		context.runOnClient(client -> at[0] = client.player.getY());
		context.waitTicks(40);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "nothing held for 2 seconds: still swimming %b (expect true), sank %.2f blocks"
			+ " (expect about 1, slowly)", RiptideRules.airSwimming(client.player), at[0] - client.player.getY())));
		context.runOnClient(client -> at[0] = client.player.getY());
		context.getInput().holdKeyFor(options -> options.keyJump, 20);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "space held a second: rose %.2f blocks (expect 2 or more)",
			client.player.getY() - at[0])));
		context.runOnClient(client -> {
			at[0] = client.player.getX();
			at[1] = client.player.getZ();
			at[2] = client.player.getY();
		});
		context.getInput().holdKeyFor(options -> options.keyUp, 25);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "W held 1.25 seconds: swam %.1f blocks (expect about 7), pose %s",
			Math.hypot(client.player.getX() - at[0], client.player.getZ() - at[1]), client.player.getPose())));
		ActionScreenshots.snap(context, "rainreal-3-swimming");
		context.runOnClient(client -> at[2] = client.player.getY());
		context.getInput().holdKeyFor(options -> options.keyShift, 15);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "crouch held 3/4 of a second: dove %.2f blocks (expect 2 or more)",
			at[2] - client.player.getY())));
		server.runOnServer(s -> at[0] = player(s).getHealth());
		context.getInput().holdKey(options -> options.keyShift);
		for (int i = 0; i < 20; i++) {
			context.waitTicks(5);
			if (context.computeOnClient(client -> client.player.onGround())) {
				break;
			}
		}
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(10);
		context.runOnClient(client -> log("down on the ground: swimming " + RiptideRules.airSwimming(client.player) + " (expect false), pose "
			+ client.player.getPose()));
		server.runOnServer(s -> log("  the world: health " + player(s).getHealth() + " (was " + at[0] + "; expect no fall damage), held "
			+ RiptideRules.airSwimming(player(s)) + " (expect false)"));
		// the old way still works: W + control, then space
		home(context, server, -12.0F);
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		context.waitTicks(8);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(25);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "W + control held, then space: swimming through the air %b (expect true),"
			+ " %.1f up", RiptideRules.airSwimming(client.player), client.player.getY() - GROUND)));
		context.getInput().releaseKey(options -> options.keySprint);
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keyShift);
		for (int i = 0; i < 20; i++) {
			context.waitTicks(5);
			if (context.computeOnClient(client -> client.player.onGround())) {
				break;
			}
		}
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(10);
		context.runOnClient(client -> log("let go: pose " + client.player.getPose() + ", on the ground " + client.player.onGround()));

		// 5. gathering rain with U, the next shape with U again, nearer and farther with the mouse wheel
		home(context, server, 10.0F);
		context.getInput().holdKeyFor(NanoInput.WATER_KEY, 3);
		context.waitTicks(15);
		context.runOnClient(client -> log("U: " + held(client) + "; the corner says " + hints(client)));
		ActionScreenshots.snap(context, "rainreal-4-holding-rain");
		context.getInput().holdKeyFor(NanoInput.WATER_KEY, 3);
		context.waitTicks(10);
		context.runOnClient(client -> log("U again: " + held(client)));
		context.getInput().scroll(1.0);
		context.waitTicks(3);
		context.getInput().scroll(1.0);
		context.waitTicks(8);
		context.runOnClient(client -> log("scrolled up twice: " + held(client)));
		context.getInput().holdShift();
		context.getInput().scroll(1.0);
		context.waitTicks(5);
		context.getInput().releaseShift();
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(8);
		context.runOnClient(client -> log("shift + scroll: " + held(client) + ", stretch " + (WaterClient.holding(client) == null ? "-" : WaterClient.holding(client).stretch())));

		// 6. right-click: set it
		final int before = solidWater(server);
		context.getInput().holdKeyFor(options -> options.keyUse, 3);
		context.waitTicks(10);
		log("right-click: solid water " + before + " -> " + solidWater(server));
		context.runOnClient(client -> log("  after setting it: " + held(client)));
		ActionScreenshots.snap(context, "rainreal-5-set");

		// 7. U, then left-click: throw it
		context.getInput().holdKeyFor(NanoInput.WATER_KEY, 3);
		context.waitTicks(15);
		context.runOnClient(client -> log("U again (to throw): " + held(client)));
		context.getInput().holdKeyFor(options -> options.keyAttack, 3);
		context.waitTicks(10);
		context.runOnClient(client -> log("left-click: " + held(client)));

		// 8. U, then shift + left-click: let it go
		context.getInput().holdKeyFor(NanoInput.WATER_KEY, 3);
		context.waitTicks(15);
		context.getInput().holdKey(options -> options.keyShift);
		context.getInput().holdKeyFor(options -> options.keyAttack, 3);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(10);
		context.runOnClient(client -> log("shift + left-click: " + held(client)));

		// 9. the power wheel in the rain: snap it (Gather rain should be on it)
		context.runOnClient(client -> ActionScreenshots.openWheel(client));
		context.waitTicks(10);
		ActionScreenshots.snap(context, "rainreal-6-wheel-in-the-rain");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(5);

		server.runCommand("weather clear");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("fill " + (X - 12) + " " + GROUND + " -12 " + (X + 12) + " " + (GROUND + 20) + " 30 minecraft:air");
		server.runOnServer(s -> SuitEnchants.set(player(s), ItemEnchantments.EMPTY));
		home(context, server, 0.0F);
		log("done");
	}
}
