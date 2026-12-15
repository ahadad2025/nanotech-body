package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.look.AimMark;
import nanotechbody.client.look.ControlHints;
import nanotechbody.client.look.EnergyHud;
import nanotechbody.client.look.Notices;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.ThrustRules;
import nanotechbody.item.NanoItems;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The rest of 1.9.0's controls and clarity (NANOTECH_ONLY=v191), the way a player meets them: cruise on thrusters (a
 * double tap of sprint: faster than plain flying, cheaper than the boosters, off with another tap or the back key), the
 * swarm's boost, the flight time left by the energy bar, a quick tap of the wheel's key repeating the last power, Simple
 * controls (no combos, the suit key alone takes things in), the one-time notes (Seed Nanites, the scan's colours), the
 * Seed Nanites recipe from raw copper, the kinetic blast keeping its charge with nothing in reach, the swarm shot's aiming
 * mark near and far, the grapple leaving a close villager alone, the creative triple jump, and the water key off G.
 */
final class V191Parts {
	private V191Parts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -37600;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] v191: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	private static void bind(final KeyMapping key, final int code) {
		key.setKey(com.mojang.blaze3d.platform.InputConstants.Type.KEYBOARD.getOrCreate(code));
		KeyMapping.resetMapping();
	}

	private static Vec3 pos(final TestServerContext server) {
		final Vec3[] at = {Vec3.ZERO};
		server.runOnServer(s -> at[0] = player(s).position());
		return at[0];
	}

	private static float energy(final TestServerContext server) {
		final float[] e = {0.0F};
		server.runOnServer(s -> e[0] = NanoAttachments.energy(player(s)));
		return e[0];
	}

	private static NanoForm form(final TestServerContext server) {
		return ActionScreenshots.formNow(server);
	}

	private static void tapSprint(final ClientGameTestContext context) {
		context.getInput().pressKey(options -> options.keySprint);
		context.waitTicks(2);
	}

	static void v191(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, CX, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(40);
		server.runCommand("fill " + (X - 16) + " " + GROUND + " -16 " + (X + 16) + " " + (GROUND + 40) + " 120 minecraft:air");
		server.runCommand("fill " + (X - 16) + " " + (GROUND - 3) + " -16 " + (X + 16) + " " + (GROUND - 1) + " 120 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set 6000");
		server.runCommand("weather clear");
		server.runCommand("effect give @a minecraft:resistance 900 4 true");
		server.runCommand("effect give @a minecraft:saturation 900 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			NanoServer.setForm(p, NanoAttachments.get(p).withChill(0L));
			NanoAttachments.setEnergy(p, 100.0F);
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true); // (these are about the HUD: the hints, the energy bar, the notes)
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.toggleSprint().set(false);
			client.options.toggleCrouch().set(false);
			bind(NanoInput.THRUST_KEY, com.mojang.blaze3d.platform.InputConstants.KEY_M);
			bind(NanoInput.SWARM_KEY, com.mojang.blaze3d.platform.InputConstants.KEY_Y);
			NanoSettings.hints = true;
		});
		context.waitTicks(10);

		// 1. cruise: thrusters, then a double tap of sprint
		tp(server, CX, GROUND + 10, 0.5, 0.0F, 0.0F);
		context.waitTicks(3);
		context.getInput().pressKey(NanoInput.THRUST_KEY);
		context.waitTicks(10);
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		tapSprint(context);
		context.waitTicks(2);
		tapSprint(context);
		context.waitTicks(4);
		context.runOnClient(client -> log("thrusters, sprint tapped twice: cruising " + ThrustRules.cruising(client.player) + " (expect true); hints "
			+ ControlHints.describe(client.player)));
		context.waitTicks(30); // (up to speed)
		final Vec3 a = pos(server);
		final float e0 = energy(server);
		context.waitTicks(40);
		final Vec3 b = pos(server);
		final float e1 = energy(server);
		log(String.format(Locale.ROOT, "cruising 2 seconds: %.1f blocks a second (expect about 19), %.2f energy a second (expect about 1.75)",
			a.distanceTo(b) / 2.0, (e0 - e1) / 2.0));
		context.runOnClient(client -> log("  the energy bar's number: about " + EnergyHud.flightLeft(client.player, NanoAttachments.get(client.player),
			NanoAttachments.energy(client.player)) + " s left (expect energy / 1.75)"));
		ActionScreenshots.snap(context, "v191-cruise");
		tapSprint(context);
		context.waitTicks(4);
		context.runOnClient(client -> log("  sprint tapped again: cruising " + ThrustRules.cruising(client.player) + " (expect false)"));
		tapSprint(context);
		context.waitTicks(2);
		tapSprint(context);
		context.waitTicks(6);
		context.getInput().holdKeyFor(options -> options.keyDown, 3);
		context.waitTicks(4);
		context.runOnClient(client -> log("  on again, then the back key: cruising " + ThrustRules.cruising(client.player) + " (expect false)"));
		context.getInput().pressKey(NanoInput.THRUST_KEY);
		context.waitTicks(40);

		// 2. the swarm's boost: sprint + forward, faster, costing more
		tp(server, CX, GROUND + 4, 0.5, 0.0F, 0.0F);
		context.waitTicks(3);
		context.getInput().pressKey(NanoInput.SWARM_KEY);
		context.waitTicks(12);
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(30);
		final Vec3 c = pos(server);
		final float e2 = energy(server);
		context.waitTicks(40);
		final Vec3 d = pos(server);
		final float e3 = energy(server);
		context.getInput().holdKey(options -> options.keySprint);
		context.waitTicks(30);
		final Vec3 f = pos(server);
		final float e4 = energy(server);
		context.waitTicks(40);
		final Vec3 g = pos(server);
		final float e5 = energy(server);
		context.getInput().releaseKey(options -> options.keySprint);
		context.getInput().releaseKey(options -> options.keyUp);
		log(String.format(Locale.ROOT, "the swarm: %.1f blocks a second, %.2f energy a second; boosting %.1f and %.2f (expect about 6.6 and 0.5; 12 and 1.5)",
			c.distanceTo(d) / 2.0, (e2 - e3) / 2.0, f.distanceTo(g) / 2.0, (e4 - e5) / 2.0));
		context.getInput().pressKey(NanoInput.SWARM_KEY);
		context.waitTicks(30);

		// 3. a quick tap of the wheel's key repeats the last power picked on it
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, CX, GROUND, 0.5, 0.0F, 0.0F);
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		context.waitTicks(10);
		context.runOnClient(client -> nanotechbody.client.PowerWheel.open(client, client.player));
		context.waitTicks(4);
		context.runOnClient(client -> log("picked Ball on the wheel: " + (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel && wheel.click("Ball"))));
		context.waitTicks(10);
		log("  form " + form(server) + " (expect BALL); the last power " + NanoSettings.lastPower);
		context.getInput().pressKey(options -> options.keyShift);
		context.waitTicks(12);
		log("  stood up: " + form(server));
		context.getInput().holdKeyFor(options -> NanoInput.WHEEL_KEY, 2);
		context.waitTicks(10);
		context.runOnClient(client -> log("  a quick tap of the wheel's key: form " + NanoAttachments.get(client.player).form() + " (expect BALL), the wheel "
			+ (client.gui.screen() == null ? "closed" : "open") + " (expect closed)"));
		ActionScreenshots.snap(context, "v191-repeat-icon");
		context.getInput().pressKey(options -> options.keyShift);
		context.waitTicks(12);

		// 4. Simple controls: sprint + crouch is no ball, and the suit key alone takes a tool in
		context.runOnClient(client -> nanotechbody.client.NanoScreen.setSimple(client, true));
		context.waitTicks(4);
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyShift);
		context.waitTicks(6);
		context.getInput().releaseKey(options -> options.keySprint);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(10);
		log("Simple controls, sprint + crouch: " + form(server) + " (expect HUMAN: the combos are off)");
		context.getInput().pressKey(options -> options.keyShift); // (toggle crouch: off again)
		context.waitTicks(4);
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:iron_pickaxe");
		context.waitTicks(4);
		context.getInput().pressKey(NanoInput.SUIT_KEY);
		context.waitTicks(10);
		server.runOnServer(s -> log("  the suit key alone with a pickaxe in hand: in hand " + player(s).getMainHandItem().getItem()
			+ ", inside " + nanotechbody.form.Inside.of(player(s)).count() + " (expect air, 1: taken in)"));
		context.runOnClient(client -> nanotechbody.client.NanoScreen.setSimple(client, false));
		context.waitTicks(4);
		context.runOnClient(client -> log("  back to Classic: toggle crouch " + client.options.toggleCrouch().get() + ", toggle sprint " + client.options.toggleSprint().get()
			+ " (expect false, false: as they were)"));

		// 5. one-time notes: the first Seed Nanites, and the first scan
		context.runOnClient(client -> NanoSettings.shownOnce = 0);
		server.runCommand("give @a nanotechbody:seed_nanites 2");
		context.waitTicks(6);
		context.runOnClient(client -> log("the first Seed Nanites picked up: " + Notices.describe(client) + " (expect what they're for)"));
		ActionScreenshots.snap(context, "v191-note-seeds");
		context.waitTicks(220);
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
		context.getInput().pressKey(NanoInput.SCAN_KEY);
		context.waitTicks(10);
		context.runOnClient(client -> log("the first scan: " + Notices.describe(client) + " (expect the colour key)"));
		ActionScreenshots.snap(context, "v191-note-scan");
		context.waitTicks(220);

		// 6. the Seed Nanites recipe from raw copper
		server.runCommand("clear @a");
		server.runCommand("recipe take @a nanotechbody:seed_nanites");
		server.runCommand("advancement revoke @a only nanotechbody:recipes/misc/seed_nanites");
		context.waitTicks(4);
		server.runCommand("give @a minecraft:raw_copper 1");
		context.waitTicks(6);
		server.runOnServer(s -> log("raw copper picked up: the Seed Nanites recipe known "
			+ player(s).getRecipeBook().contains(ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("nanotechbody", "seed_nanites")))
			+ " (expect true)"));

		// 7. a kinetic blast with nothing in reach keeps its charge
		server.runOnServer(s -> NanoAttachments.setCharge(player(s), 6));
		context.runOnClient(client -> NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.KINETIC_KEY)));
		context.waitTicks(6);
		server.runOnServer(s -> log("the blast's key with nothing in reach: charge " + NanoAttachments.charge(player(s)) + " (expect 6: kept)"));
		server.runCommand("summon minecraft:zombie " + CX + " " + GROUND + " 3.5 {NoAI:1b,PersistenceRequired:1b}");
		context.waitTicks(4);
		context.runOnClient(client -> NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.KINETIC_KEY)));
		context.waitTicks(6);
		server.runOnServer(s -> log("  with a zombie 3 blocks off in front: charge " + NanoAttachments.charge(player(s)) + " (expect 0: let out)"));
		server.runCommand("kill @e[type=minecraft:zombie]");
		context.waitTicks(30); // (gone: a dying one is still in the way of the crosshair)

		// 8. the swarm shot's aiming mark: near and far
		server.runCommand("summon minecraft:zombie " + CX + " " + GROUND + " 20.5 {NoAI:1b,PersistenceRequired:1b}");
		tp(server, CX, GROUND, 0.5, 0.0F, 2.0F);
		context.waitTicks(6);
		context.runOnClient(client -> log("a zombie 20 blocks ahead, empty hand: the mark " + AimMark.describe() + " (expect near)"));
		ActionScreenshots.snap(context, "v191-aim-near");
		server.runCommand("tp @e[type=minecraft:zombie] " + CX + " " + GROUND + " 42.5");
		context.waitTicks(6);
		context.runOnClient(client -> log("  42 blocks ahead: the mark " + AimMark.describe() + " (expect far)"));
		ActionScreenshots.snap(context, "v191-aim-far");
		server.runCommand("kill @e[type=minecraft:zombie]");

		// 9. the grapple arm leaves a villager within reach alone (the crosshair just off it)
		server.runCommand("summon minecraft:villager " + (CX + 0.9) + " " + GROUND + " 3.0 {NoAI:1b,PersistenceRequired:1b}");
		tp(server, CX, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(6);
		final Vec3[] before = {Vec3.ZERO};
		server.runOnServer(s -> before[0] = s.overworld().getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class,
			player(s).getBoundingBox().inflate(8.0)).getFirst().position());
		context.runOnClient(client -> log("  aiming at: " + (client.hitResult == null ? "nothing" : client.hitResult.getType())));
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		server.runOnServer(s -> log("a right-click just past a villager 2 blocks off: it moved " + String.format(Locale.ROOT, "%.2f",
			s.overworld().getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, player(s).getBoundingBox().inflate(8.0)).getFirst()
				.position().distanceTo(before[0])) + " blocks (expect 0: not yanked)"));
		server.runCommand("kill @e[type=minecraft:villager]");

		// 10. creative: jumping twice is the game's own flying; three times, the thrusters
		server.runCommand("gamemode creative @a");
		tp(server, CX, GROUND, 0.5, 0.0F, 0.0F);
		context.waitTicks(10);
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		context.waitTicks(1);
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		context.waitTicks(3);
		context.runOnClient(client -> log("creative, two jumps: flying " + client.player.getAbilities().flying + " (expect true), form "
			+ NanoAttachments.get(client.player).form() + " (expect HUMAN)"));
		context.getInput().holdKeyFor(options -> options.keyJump, 2);
		context.waitTicks(8);
		context.runOnClient(client -> log("  a third: flying " + client.player.getAbilities().flying + " (expect false), form " + NanoAttachments.get(client.player).form()
			+ " (expect THRUST)"));
		context.getInput().pressKey(NanoInput.THRUST_KEY);
		context.waitTicks(30);
		// (the notebook: N seemed dead in a world with cheats on; the game's own N is only F3 + N)
		context.getInput().pressKey(NanoInput.SUIT_KEY);
		context.waitTicks(10);
		server.runOnServer(s -> log("creative, cheats on: N alone suits up: " + NanoAttachments.get(player(s)).suited() + " (expect true)"));
		context.getInput().pressKey(NanoInput.SUIT_KEY);
		context.waitTicks(10);
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:iron_sword");
		context.waitTicks(4);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(2);
		context.getInput().pressKey(NanoInput.SUIT_KEY);
		context.waitTicks(4);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(8);
		server.runOnServer(s -> log("  crouch + N with a sword: in hand " + player(s).getMainHandItem().getItem() + " (expect air: taken in)"));
		server.runCommand("gamemode survival @a");

		// 11. the water key isn't on G (the game's quick actions) any more
		context.runOnClient(client -> log("the water key's default: " + NanoInput.WATER_KEY.getDefaultKey().getName() + " (expect key.keyboard.u)"));

		server.runCommand("nanoworld costs off");
		server.runCommand("kill @e[type=!player]");
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("clear @a");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		context.waitTicks(10);
	}
}
