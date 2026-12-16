package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.NanoForm;
import nanotechbody.mob.NaniteMobs;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/**
 * 1.19.0: when a nanite mob dies, a third of the time its nanites fly into another mob nearby (the nearest within 8
 * blocks that could take them: never someone's pet), which is a nanite mob from then on.
 */
final class NaniteJumpParts {
	private NaniteJumpParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -57600;
	private static final int Z = 0;

	private static void log(final String text) {
		System.out.println("[nanotech-test] nanitejump: " + text);
	}

	/** Puts a mob down with no mind of its own (so it stays put), plain or nanite, tagged so it can be found. */
	private static void mob(final TestServerContext server, final String type, final double x, final double z, final String tag, final boolean nanite) {
		server.runCommand(String.format(Locale.ROOT, "summon %s %.1f %d %.1f {NoAI:1b,Tags:[\"%s\",\"jumptest\"]}", type, X + x, GROUND, Z + z, tag));
		server.runOnServer(s -> {
			for (Entity e : s.overworld().getAllEntities()) {
				if (e instanceof Mob m && e.entityTags().contains(tag)) {
					NaniteMobs.set(m, nanite);
				}
			}
		});
	}

	private static String which(final TestServerContext server, final String... tags) {
		final StringBuilder out = new StringBuilder();
		server.runOnServer(s -> {
			for (String tag : tags) {
				for (Entity e : s.overworld().getAllEntities()) {
					if (e.entityTags().contains(tag)) {
						out.append(out.isEmpty() ? "" : ", ").append(tag).append(e.isAlive() ? (NaniteMobs.is(e) ? " nanite" : " plain") : " dead");
					}
				}
			}
		});
		return out.toString();
	}

	private static void clear(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("kill @e[tag=jumptest]");
		context.waitTicks(30);
	}

	static void naniteJump(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 180 25", X + 0.5, GROUND, Z + 9.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 24) + " " + GROUND + " " + (Z - 24) + " " + (X + 24) + " " + (GROUND + 12) + " " + (Z + 24) + " minecraft:air");
		server.runCommand("fill " + (X - 24) + " " + (GROUND - 3) + " " + (Z - 24) + " " + (X + 24) + " " + (GROUND - 1) + " " + (Z + 24) + " minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode creative @a");
		server.runCommand("time set noon");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, false);
		});
		final double usual = NaniteMobs.JUMP_CHANCE;
		log("the chance: " + String.format(Locale.ROOT, "%.3f", usual) + " (expect 0.333)");
		NaniteMobs.JUMP_CHANCE = 1.0;
		try {
			// 1. a nanite zombie dies with cows 3, 6 and 11 blocks off: the nearest takes its nanites
			mob(server, "minecraft:zombie", 0.5, 0.5, "dies", true);
			mob(server, "minecraft:cow", 3.5, 0.5, "cow3", false);
			mob(server, "minecraft:cow", -5.5, -3.5, "cow6", false);
			mob(server, "minecraft:cow", 0.5, -10.5, "cow11", false);
			context.waitTicks(10);
			server.runCommand("kill @e[tag=dies]");
			context.waitTicks(5);
			ActionScreenshots.snap(context, "nanitejump-on-the-way");
			context.waitTicks(25);
			ActionScreenshots.snap(context, "nanitejump-arrived");
			log("a nanite zombie died: " + which(server, "cow3", "cow6", "cow11") + " (expect cow3 nanite, cow6 plain, cow11 plain)");

			// 2. and on: that cow dies, the next nearest takes them (cow6, 9 blocks from it, is too far; nothing)
			server.runCommand("kill @e[tag=cow3]");
			context.waitTicks(30);
			log("the cow it went into died: " + which(server, "cow6", "cow11") + " (expect both plain: cow6 is 9.8 off, past 8)");
			clear(context, server);

			// 3. never into someone's pet: a tamed wolf right beside it, a sheep further off
			mob(server, "minecraft:zombie", 0.5, 0.5, "dies", true);
			server.runCommand(String.format(Locale.ROOT, "summon minecraft:wolf %.1f %d %.1f {NoAI:1b,Tags:[\"pet\",\"jumptest\"]}", X + 1.5, GROUND, Z + 0.5));
			server.runOnServer(s -> {
				final net.minecraft.server.level.ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
				for (Entity e : s.overworld().getAllEntities()) {
					if (e instanceof net.minecraft.world.entity.animal.wolf.Wolf wolf && e.entityTags().contains("pet")) {
						wolf.tame(p);
						NaniteMobs.set(wolf, false);
					}
				}
			});
			mob(server, "minecraft:sheep", -4.5, 0.5, "sheep", false);
			context.waitTicks(10);
			server.runCommand("kill @e[tag=dies]");
			context.waitTicks(30);
			log("a tamed wolf beside it: " + which(server, "pet", "sheep") + " (expect pet plain, sheep nanite)");
			clear(context, server);

			// 4. the chance not met: nothing happens
			NaniteMobs.JUMP_CHANCE = 0.0;
			mob(server, "minecraft:zombie", 0.5, 0.5, "dies", true);
			mob(server, "minecraft:pig", 2.5, 0.5, "pig", false);
			context.waitTicks(10);
			server.runCommand("kill @e[tag=dies]");
			context.waitTicks(30);
			log("the chance not met: " + which(server, "pig") + " (expect pig plain)");
			clear(context, server);

			// 5. the mob it was going into dies first: the nanites scatter (nothing else gets them)
			NaniteMobs.JUMP_CHANCE = 1.0;
			mob(server, "minecraft:zombie", 0.5, 0.5, "dies", true);
			mob(server, "minecraft:cow", 6.5, 0.5, "first", false);
			mob(server, "minecraft:cow", 0.5, 7.5, "second", false);
			context.waitTicks(10);
			server.runCommand("kill @e[tag=dies]");
			context.waitTicks(3);
			server.runCommand("kill @e[tag=first]");
			context.waitTicks(30);
			log("its mob died on the way: " + which(server, "second") + " (expect second plain)");
			clear(context, server);

			// 6. a third of the time: 60 nanite zombies dying, each with a chicken beside it
			NaniteMobs.JUMP_CHANCE = usual;
			for (int i = 0; i < 60; i++) {
				final int row = i / 10;
				final int col = i % 10;
				mob(server, "minecraft:zombie", -22.5 + col * 4.5, -22.5 + row * 7.0, "z" + i, true);
				mob(server, "minecraft:chicken", -21.5 + col * 4.5, -22.5 + row * 7.0, "c" + i, false);
			}
			context.waitTicks(10);
			server.runCommand("kill @e[type=zombie,tag=jumptest]");
			context.waitTicks(40);
			final int[] took = {0};
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				for (Entity e : level.getAllEntities()) {
					if (e instanceof net.minecraft.world.entity.animal.chicken.Chicken && e.entityTags().contains("jumptest") && NaniteMobs.is(e)) {
						took[0]++;
					}
				}
			});
			log("60 died, at the usual chance: " + took[0] + " chickens took their nanites (expect about 20: 11 to 29)");
			clear(context, server);
		} finally {
			NaniteMobs.JUMP_CHANCE = usual;
		}
	}
}
