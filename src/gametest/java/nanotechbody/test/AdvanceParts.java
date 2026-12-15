package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.look.FirstSteps;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.SuitColors;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.Advance;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.block.Blocks;

/**
 * 1.11.0 (NANOTECH_ONLY=advance): the Nanotech Body advancements tab, the first take-in's big moment and the first-steps
 * checklist after it, the challenges (each where it happens), the suit lights they earn (and the world refusing them
 * before), the Handbook, and nanite mobs in cyan on the scan.
 */
final class AdvanceParts {
	private AdvanceParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -42400;

	private static void log(final String text) {
		System.out.println("[nanotech-test] advance: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void done(final TestServerContext server, final String name, final String what) {
		server.runOnServer(s -> log(what + ": " + name + " " + Advance.done(player(s), name)));
	}

	static void advance(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 16) + " " + GROUND + " -16 " + (X + 16) + " " + (GROUND + 60) + " 16 minecraft:air");
		server.runCommand("fill " + (X - 16) + " " + (GROUND - 3) + " -16 " + (X + 16) + " " + (GROUND - 1) + " 16 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs off");
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:resistance 900 4 true");
		server.runCommand("advancement revoke @a everything");
		context.runOnClient(client -> {
			NanoSettings.firstSteps = 0; // (as on a fresh install)
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true); // (the big moment and the checklist are on the HUD)
		});
		context.waitTicks(10);

		// 1. the tab opens with copper
		done(server, "root", "before any copper");
		server.runCommand("give @a minecraft:raw_copper");
		context.waitTicks(10);
		done(server, "root", "holding raw copper (expect true)");
		server.runCommand("clear @a");

		// 2. the first take-in: the big moment, then the checklist
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withAbsorbed(false)));
		context.waitTicks(5);
		server.runCommand("item replace entity @a weapon.mainhand with nanotechbody:nanites");
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(45);
		ActionScreenshots.snap(context, "advance-1-big-moment");
		context.waitTicks(40);
		done(server, "part_of_you", "took the nanites in (expect true)");
		context.runOnClient(client -> log("  the checklist started: " + ((NanoSettings.firstSteps & FirstSteps.STARTED) != 0) + " (expect true)"));
		ActionScreenshots.snap(context, "advance-2-first-steps");

		// 3. the first steps: scan, the wheel, thrusters, a glide, a superhero landing
		context.getInput().pressKey(NanoInput.SCAN_KEY);
		context.waitTicks(10);
		context.runOnClient(client -> nanotechbody.client.PowerWheel.open(client, client.player));
		context.waitTicks(10);
		context.runOnClient(client -> client.gui.setScreen(null));
		ActionScreenshots.setFormEverywhere(server, NanoForm.THRUST);
		context.waitTicks(5);
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		// (the glider only stays a glider while really gliding: open it in mid-air the way its key does, then fold it)
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND + 10, 0.5));
		context.waitTicks(3);
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.GLIDE)));
		context.waitTicks(8);
		context.runOnClient(client -> log("  gliding: " + NanoAttachments.get(client.player).form() + " (expect GLIDER)"));
		server.runOnServer(s -> {
			final net.minecraft.server.level.ServerPlayer glider = player(s);
			glider.stopFallFlying();
			NanoServer.setForm(glider, NanoAttachments.get(glider).withForm(NanoForm.HUMAN));
		});
		context.waitTicks(40);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND + 12, 0.5));
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(50);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(10);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "  first steps: scan %b, thrusters %b, glide %b, landing %b, wheel %b, finished %b (expect all true)",
			(NanoSettings.firstSteps & FirstSteps.SCAN) != 0, (NanoSettings.firstSteps & FirstSteps.THRUST) != 0, (NanoSettings.firstSteps & FirstSteps.GLIDE) != 0,
			(NanoSettings.firstSteps & FirstSteps.LANDING) != 0, (NanoSettings.firstSteps & FirstSteps.WHEEL) != 0, (NanoSettings.firstSteps & FirstSteps.FINISHED) != 0)));
		ActionScreenshots.snap(context, "advance-3-ready");
		done(server, "up_and_away", "the checklist done (expect true)");

		// 4. the challenges, each where it happens
		// Moo: copy a cow
		final int[] cow = {0};
		server.runOnServer(s -> {
			final Cow animal = EntityTypes.COW.create(s.overworld(), EntitySpawnReason.COMMAND);
			animal.snapTo(X + 2.5, GROUND, 2.5, 0.0F, 0.0F);
			s.overworld().addFreshEntity(animal);
			cow[0] = animal.getId();
		});
		context.waitTicks(10);
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.CopyMob(cow[0])));
		context.waitTicks(10);
		done(server, "moo", "copied a cow (expect true)");
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("kill @e[type=cow]");
		// Full charge: a blast at full charge
		// (a blast needs something in reach: two zombies in front; the blast's own key needs no crouch)
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND, 0.5));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:zombie %.1f %d %.1f {NoAI:1b}", X + 0.5, GROUND, 3.5));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:zombie %.1f %d %.1f {NoAI:1b}", X + 1.5, GROUND, 3.5));
		server.runOnServer(s -> NanoAttachments.setCharge(player(s), nanotechbody.form.KineticRules.MAX));
		context.waitTicks(5);
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.KINETIC_KEY)));
		context.waitTicks(10);
		done(server, "full_charge", "a blast at full charge (expect true)");
		server.runCommand("kill @e[type=zombie]");
		server.runCommand("kill @e[type=item]");
		// Hold the line: 20 damage stopped by one wall
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.WALL)));
		context.waitTicks(10);
		final Zombie[] hitter = {null};
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			hitter[0] = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
			hitter[0].snapTo(X + 0.5, GROUND, 3.5, 180.0F, 0.0F);
			level.addFreshEntity(hitter[0]);
			log("  in the wall: " + NanoAttachments.get(player(s)).form());
		});
		for (int i = 0; i < 3; i++) {
			server.runOnServer(s -> player(s).hurtServer(s.overworld(), s.overworld().damageSources().mobAttack(hitter[0]), 8.0F));
			context.waitTicks(12); // (past the hurt cooldown)
		}
		done(server, "hold_the_line", "24 damage on one wall (expect true)");
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.UNWALL)));
		server.runCommand("kill @e[type=zombie]");
		context.waitTicks(10);
		// Three-point landing: a superhero landing from 55 blocks
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 0", X + 0.5, GROUND + 55, 0.5));
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(100);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(10);
		done(server, "three_point_landing", "a superhero landing from 55 blocks (expect true)");
		// Just a block: a zombie walks by a block disguise
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).asBlock(Blocks.STONE.defaultBlockState(), true)));
		server.runCommand("summon minecraft:zombie " + (X + 2) + " " + GROUND + " 0");
		context.waitTicks(30);
		done(server, "just_a_block", "a zombie 2 blocks from a stone disguise (expect true)");
		server.runCommand("kill @e[type=zombie]");
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		// Night watch: five zombies at night near a bell, then dawn
		final BlockPos bell = new BlockPos(X + 6, GROUND, -6);
		server.runCommand("setblock " + bell.getX() + " " + bell.getY() + " " + bell.getZ() + " minecraft:bell[attachment=floor,facing=north]");
		context.waitTicks(40);
		server.runCommand("time set 18000");
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int i = 0; i < 5; i++) {
				final Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
				zombie.snapTo(X + 8.5 + i, GROUND, -3.5, 0.0F, 0.0F);
				level.addFreshEntity(zombie);
				zombie.hurtServer(level, level.damageSources().playerAttack(player(s)), 200.0F);
			}
			nanotechbody.base.VillageDefence.dawnForTest(s);
		});
		done(server, "night_watch", "five zombies at night by a bell, then dawn (expect true)");
		server.runCommand("time set 6000");
		server.runCommand("kill @e[type=item]");

		// 5. the suit lights they earn
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.SuitColorPick(SuitColors.pack(0, SuitColors.SILVER))));
		context.waitTicks(5);
		server.runOnServer(s -> log("silver lights asked for (Three-point landing done): lights " + SuitColors.lights(SuitColors.of(player(s)))
			+ " (expect " + SuitColors.SILVER + ")"));
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.SuitColorPick(SuitColors.pack(0, SuitColors.RAINBOW))));
		context.waitTicks(5);
		server.runOnServer(s -> log("the rainbow asked for, not earned yet: lights " + SuitColors.lights(SuitColors.of(player(s))) + " (expect 0)"));
		server.runOnServer(s -> {
			for (String name : Advance.CHALLENGES) {
				Advance.challenge(player(s), name);
			}
		});
		done(server, "all_of_it", "every challenge done (expect true)");
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.SuitColorPick(SuitColors.pack(0, SuitColors.RAINBOW))));
		context.waitTicks(5);
		server.runOnServer(s -> log("the rainbow asked for again: lights " + SuitColors.lights(SuitColors.of(player(s))) + " (expect " + SuitColors.RAINBOW + ")"));
		context.runOnClient(client -> ClientPlayNetworking.send(new NanoPayloads.SuitColorPick(0)));

		// 6. the Handbook
		server.runCommand("item replace entity @a weapon.mainhand with nanotechbody:handbook");
		server.runCommand("item replace entity @a hotbar.1 with nanotechbody:glow_nanites");
		context.waitTicks(50); // (carried long enough to count as found)
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		context.runOnClient(client -> log("the Handbook: screen " + (client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName())
			+ " (expect HandbookScreen); Glow Nanites found " + NanoSettings.found("glow_nanites", false) + " (expect true)"));
		ActionScreenshots.snap(context, "advance-4-handbook");
		context.runOnClient(client -> client.gui.setScreen(null));
		server.runCommand("clear @a");

		// 7. a nanite mob on the scan: cyan
		final int[] pig = {0};
		server.runOnServer(s -> {
			final net.minecraft.world.entity.animal.pig.Pig animal = EntityTypes.PIG.create(s.overworld(), EntitySpawnReason.COMMAND);
			animal.snapTo(X + 3.5, GROUND, 4.5, 0.0F, 0.0F);
			animal.setAttached(nanotechbody.mob.NaniteMobs.NANITE, true);
			s.overworld().addFreshEntity(animal);
			pig[0] = animal.getId();
		});
		context.waitTicks(10);
		context.runOnClient(client -> {
			final net.minecraft.world.entity.Entity seen = client.level.getEntity(pig[0]);
			log(String.format(Locale.ROOT, "a nanite pig on the scan: %06X (expect 40E8FF)", seen == null ? -1 : nanotechbody.client.look.ScanPulse.color(seen)));
		});
		server.runCommand("kill @e[type=pig]");
	}
}
