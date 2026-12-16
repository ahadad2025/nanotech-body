package nanotechbody.test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import nanotechbody.client.look.ControlHints;
import nanotechbody.client.water.WaterClient;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.RiptideRules;
import nanotechbody.form.SuitEnchants;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import nanotechbody.server.SwarmShotServer;
import nanotechbody.water.HeldWater;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.AABB;

/**
 * The controls, checked the way a player meets them (NANOTECH_ONLY=controlmap, 1.9.0), on a mouse and on a trackpad:
 * - the hints in the corner in each state (in the rain with Riptide, swimming through it, in the water, holding
 *   gathered water while charged up) say what each key does, and no key or click is listed for two things;
 * - a trackpad's scrolling (many small nudges) moves held water a step for each notch's worth, not a step a nudge, and
 *   a mouse wheel's notch is a step; the hotbar doesn't scroll meanwhile; the power wheel's pages turn the same way;
 * - a click does one thing: holding water, crouch + left-click lets it go (no kinetic blast as well), and a left-click
 *   at a far mob throws it (no swarm shot as well).
 */
final class ControlMapParts {
	private ControlMapParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -35600;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] controlmap: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %.2f %.1f %.1f %.1f", CX, y, z, yaw, pitch));
	}

	/**
	 * The hints in the corner now, and any key or click listed for two different things ("punch" is the attack button: a
	 * line "Shift + punch" and a line "Shift + Left Button" are the same press).
	 */
	private static String hints(final Minecraft client) {
		final List<String[]> lines = ControlHints.current(client.player);
		final String attack = client.options.keyAttack.getTranslatedKeyMessage().getString();
		final Map<String, String> seen = new HashMap<>();
		final List<String> twice = new ArrayList<>();
		for (String[] line : lines) {
			final String press = line[0].replace("punch", attack).toLowerCase(Locale.ROOT);
			final String before = seen.putIfAbsent(press, line[1]);
			if (before != null && !before.equals(line[1])) {
				twice.add("\"" + line[0] + "\" for both \"" + before + "\" and \"" + line[1] + "\"");
			}
		}
		final StringBuilder text = new StringBuilder();
		for (String[] line : lines) {
			text.append(text.isEmpty() ? "" : "; ").append(line[0]).append(": ").append(line[1]);
		}
		return "[" + text + "]; keys listed twice: " + (twice.isEmpty() ? "none" : String.join(", ", twice));
	}

	private static float distance(final ServerPlayer p) {
		final List<HeldWater> held = p.level().getEntitiesOfClass(HeldWater.class, new AABB(p.blockPosition()).inflate(20.0), w -> w.mode() == HeldWater.HELD);
		return held.isEmpty() ? -1.0F : (float) held.getFirst().position().distanceTo(p.getEyePosition());
	}

	/**
	 * Scrolls as a trackpad does: {@code nudges} small scroll events of {@code each} (through the game's own handling of
	 * the scroll, as from the device), a tick apart now and then.
	 */
	private static void trackpad(final ClientGameTestContext context, final int nudges, final double each) {
		for (int i = 0; i < nudges; i++) {
			context.getInput().scroll(each);
			if (i % 5 == 4) {
				context.waitTick();
			}
		}
		context.waitTicks(12); // (the water eases to where it's held)
	}

	static void controls(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(40);
		server.runCommand("fill " + (X - 10) + " " + GROUND + " -10 " + (X + 10) + " " + (GROUND + 16) + " 40 minecraft:air");
		server.runCommand("fill " + (X - 10) + " " + (GROUND - 3) + " -10 " + (X + 10) + " " + (GROUND - 1) + " 40 minecraft:grass_block");
		// a pool, 2 deep, its top level with the ground (z 20 to 30)
		server.runCommand("fill " + (X - 3) + " " + (GROUND - 2) + " 20 " + (X + 3) + " " + (GROUND - 1) + " 30 minecraft:water");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs off");
		server.runCommand("time set 6000");
		server.runCommand("weather rain 6000");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.discreteMouseScroll().set(false);
			client.options.mouseWheelSensitivity().set(1.0);
			client.player.getInventory().setSelectedSlot(0);
		});
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			NanoServer.setForm(p, NanoAttachments.get(p).withChill(0L));
			SuitEnchants.set(p, new ItemEnchantments.Mutable(ItemEnchantments.EMPTY) {{
				set(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.RIPTIDE), 3);
			}}.toImmutable());
			NanoAttachments.setCharge(p, 0); // (no charge left from an earlier part: its line would join the hints)
		});
		// (the hotbar's first slot, picked on the player's side, so the world hears of it too)
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		context.waitTicks(80); // (the rain takes a moment to start)

		// 1. in the rain with Riptide, on the ground: how to swim through it, and how to gather it
		context.runOnClient(client -> log("in the rain with Riptide: " + hints(client) + " (expect sprint + jump: swim through the rain; U: gather rain)"));

		// 2. swimming through it
		tp(server, GROUND, 0.5, 0.0F, -12.0F);
		context.waitTicks(4);
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		context.waitTicks(3);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(10);
		context.runOnClient(client -> log("swimming through the rain (" + RiptideRules.airSwimming(client.player) + "): " + hints(client)
			+ " (expect W: swim where you look; jump / crouch: up / down; land, or leave the rain: let go)"));
		context.getInput().releaseKey(options -> options.keyUp);
		context.getInput().releaseKey(options -> options.keySprint);
		context.waitTicks(40);

		// 3. in the water: at the top you're the boat; under it, swimming
		tp(server, GROUND - 1.0, 25.5, 0.0F, 0.0F);
		context.waitTicks(20);
		context.runOnClient(client -> log("at the top of the water with Riptide (form " + NanoAttachments.get(client.player).form() + "): " + hints(client)
			+ " (expect the boat's lines: dive under, much faster with Riptide; gather the sea)"));
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(10);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(4);
		context.runOnClient(client -> log("dived under (form " + NanoAttachments.get(client.player).form() + ", in the water " + client.player.isInWater() + "): " + hints(client)
			+ " (expect Riptide: in the water, swim up fast: leap out, gather the sea)"));

		// 4. holding gathered water, charged up: its own lines, and the blast not listed for a click that lets the water go
		tp(server, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(6);
		server.runOnServer(s -> NanoAttachments.setCharge(player(s), 6));
		context.runOnClient(client -> WaterClient.send(NanoPayloads.Action.WATER_GATHER));
		context.waitTicks(16);
		context.runOnClient(client -> log("holding water, charged up: " + hints(client) + " (expect no key twice; the blast not on crouch + punch)"));

		// 5. a trackpad's scrolling: a step for each notch's worth
		final float[] at = new float[1];
		server.runOnServer(s -> at[0] = distance(player(s)));
		trackpad(context, 8, 0.125);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "a trackpad's small swipe (8 nudges of 1/8, one notch's worth): %.1f -> %.1f blocks off (expect one step: +1)",
			at[0], at[0] = distance(player(s)))));
		trackpad(context, 24, 0.125);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "  a longer swipe (24 nudges, three notches' worth): %.1f -> %.1f (expect 3 steps, but no farther than 8)",
			at[0], at[0] = distance(player(s)))));
		trackpad(context, 5, -0.125);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "  a tiny swipe back (5 nudges, under a notch): %.1f -> %.1f (expect no step)", at[0], at[0] = distance(player(s)))));
		trackpad(context, 2, -1.0);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "  a mouse wheel, 2 notches back: %.1f -> %.1f (expect 2 steps nearer)", at[0], at[0] = distance(player(s)))));
		context.runOnClient(client -> log("  the hotbar meanwhile: slot " + client.player.getInventory().getSelectedSlot() + " (expect 0: the wheel was the water's)"));
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(2);
		trackpad(context, 8, 0.125);
		server.runOnServer(s -> {
			final List<HeldWater> held = player(s).level().getEntitiesOfClass(HeldWater.class, new AABB(player(s).blockPosition()).inflate(20.0), w -> true);
			log("  crouched, a notch's worth of trackpad: stretch " + (held.isEmpty() ? "-" : held.getFirst().stretch()) + " (expect 1)");
		});

		// 6. one click, one thing: crouch + left-click, charged up, lets the water go (no kinetic blast as well)
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(8);
		context.getInput().releaseKey(options -> options.keyShift);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "crouch + left-click holding water, charged up: water held %s (expect false: let go); the charge %d (expect 6: no blast)",
			distance(player(s)) >= 0.0F, NanoAttachments.charge(player(s)))));

		// 7. a left-click at a far mob holding water: thrown (no swarm shot as well)
		server.runCommand("summon minecraft:zombie " + CX + " " + GROUND + " 14.5 {NoAI:1b,PersistenceRequired:1b}");
		tp(server, GROUND, 0.5, 0.0F, 4.0F);
		context.waitTicks(6);
		context.runOnClient(client -> WaterClient.send(NanoPayloads.Action.WATER_GATHER));
		context.waitTicks(12);
		context.runOnClient(client -> log("  aiming: at " + (client.hitResult == null ? "nothing" : client.hitResult.getType())));
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(3);
		server.runOnServer(s -> log("a left-click at a far zombie holding water: water held " + (distance(player(s)) >= 0.0F) + " (expect false: thrown); swarm shots out "
			+ SwarmShotServer.out(player(s)) + " (expect 0)"));
		context.waitTicks(20);
		server.runCommand("kill @e[type=minecraft:zombie]");

		// 8. the power wheel's pages on a trackpad: half a notch's worth turns nothing, a whole one a page
		context.runOnClient(client -> ActionScreenshots.openWheel(client));
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				final List<String> first = wheel.names();
				for (int i = 0; i < 4; i++) {
					wheel.mouseScrolled(0.0, 0.0, 0.0, -0.125);
				}
				final boolean half = !wheel.names().equals(first);
				for (int i = 0; i < 4; i++) {
					wheel.mouseScrolled(0.0, 0.0, 0.0, -0.125);
				}
				final boolean whole = !wheel.names().equals(first);
				log("the power wheel on a trackpad: half a notch's worth turned the page " + half + " (expect false), a whole one " + whole + " (expect true)");
			} else {
				log("the power wheel didn't open");
			}
		});
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(4);

		// 9. the power wheel: only a box under the pointer counts (not just its direction); the Inside you page's switches
		// are labeled; and "Keep items with nanites" is on the powers screen too
		context.runOnClient(client -> ActionScreenshots.openWheel(client));
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				final int[] box = wheel.slotAt(0);
				final double cx = client.gui.screen().width / 2.0;
				final double cy = client.gui.screen().height / 2.0;
				log(String.format(Locale.ROOT, "the power wheel: pointing at the top box: %s; just off its corner: %s; the same way but far past it: %s; in the middle: %s"
					+ " (expect a name, a name, none, none)", wheel.pointing(box[0], box[1]), wheel.pointing(box[0] + 13, box[1] + 13),
					wheel.pointing(cx + (box[0] - cx) * 2.5, cy + (box[1] - cy) * 2.5), wheel.pointing(cx, cy)));
			}
		});
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(2);
		context.runOnClient(client -> nanotechbody.client.PowerWheel.openInside(client, client.player));
		context.waitTicks(4);
		// (1.18.0: the switches are on the Nanites page now, named when you point at them: no labels under them)
		context.runOnClient(client -> log("what's inside you on the wheel: opens on " + (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel
			? wheel.tabName() + ", Keep items with nanites on it " + wheel.allNames().contains("Keep items with nanites") : "no wheel")
			+ " (expect Inside you, true)"));
		ActionScreenshots.snap(context, "controlmap-inside-page");
		context.runOnClient(client -> client.gui.setScreen(new nanotechbody.client.NanoScreen(null)));
		context.waitTicks(4);
		context.runOnClient(client -> {
			final var keep = ActionScreenshots.findWidget(client, "Keep items with nanites");
			log("the powers screen's Keep items with nanites: " + (keep == null ? "none" : keep.getMessage().getString()) + " (expect it, On or Off)");
		});
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(4);

		server.runOnServer(s -> {
			NanoAttachments.setCharge(player(s), 0);
			SuitEnchants.set(player(s), ItemEnchantments.EMPTY);
		});
		server.runCommand("weather clear");
	}
}
