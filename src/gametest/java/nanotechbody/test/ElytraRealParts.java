package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.client.look.ControlHints;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Flying with an elytra and boosting, the way a player does it (1.16.0, NANOTECH_ONLY=elytrareal): real presses of the
 * jump key, the sprint key and the right mouse button, each held a few ticks the way a finger does (a tap shorter than a
 * tick never reaches the game's own jump), nothing sent behind the game's back. Before 1.16.0 the nanite glider only
 * opened once you'd already fallen more than a block, jumping twice with an elytra inside lit the thrusters instead of
 * opening it, and the boost only came from an empty hand's right-click: this is the check for all of that.
 */
final class ElytraRealParts {
	private ElytraRealParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -46800;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] elytrareal: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static String hints(final Minecraft client) {
		final StringBuilder text = new StringBuilder();
		for (String[] line : ControlHints.current(client.player)) {
			text.append(text.isEmpty() ? "" : "; ").append(line[0]).append(": ").append(line[1]);
		}
		return "[" + text + "]";
	}

	private static String state(final ClientGameTestContext context, final TestServerContext server) {
		final String[] out = new String[1];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			out[0] = String.format(Locale.ROOT, "form %s, gliding %b", NanoAttachments.get(p).form(), p.isFallFlying());
		});
		return out[0];
	}

	/** Back on the ground in your own shape, nothing held, nothing inside, nothing flying about. */
	private static void reset(final ClientGameTestContext context, final TestServerContext server) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.stopFallFlying();
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN));
			Inside.set(p, Inside.EMPTY);
			NanoAttachments.setEnergy(p, 100.0F);
		});
		server.runCommand("clear @a");
		server.runCommand("kill @e[type=firework_rocket]");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND));
		context.waitTicks(15);
	}

	private static void elytraInside(final TestServerContext server) {
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY.with(InsideKind.ELYTRA, new ItemStack(Items.ELYTRA))));
	}

	/** What the world has on you: energy, rockets in hand, and rockets pushing you. */
	private static float[] counts(final TestServerContext server) {
		final float[] out = new float[3];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			out[0] = NanoAttachments.energy(p);
			out[1] = p.getMainHandItem().is(Items.FIREWORK_ROCKET) ? p.getMainHandItem().getCount() : 0;
			final List<FireworkRocketEntity> rockets = s.overworld().getEntitiesOfClass(FireworkRocketEntity.class, p.getBoundingBox().inflate(6.0));
			out[2] = rockets.size();
		});
		return out;
	}

	/** One press of a key, held as long as a finger holds it, then what it did (energy, rockets in hand, rockets pushing). */
	private static void boostWith(final ClientGameTestContext context, final TestServerContext server, final String what, final String key) {
		final float[] before = counts(server);
		if (key.equals("sprint")) {
			context.getInput().holdKeyFor(options -> options.keySprint, 3);
		} else {
			context.getInput().holdKeyFor(options -> options.keyUse, 3);
		}
		context.waitTicks(1);
		final float[] after = counts(server);
		final boolean nanite = after[0] < before[0] - 5.0F;
		final boolean rocket = after[1] < before[1];
		log(String.format(Locale.ROOT, "%s: a press of %s: %s (energy %.0f -> %.0f, rockets in hand %.0f -> %.0f, rockets pushing %.0f); %s", what, key,
			nanite ? "the nanites' boost" : rocket ? "a rocket from your hand" : "no boost", before[0], after[0], before[1], after[1], after[2],
			state(context, server)));
		context.waitTicks(25); // (the push runs its course, and the energy starts filling again)
		server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 100.0F));
	}

	/** Up high, falling a moment (as off a cliff), then a single press of jump: does it open? */
	private static void openFromAFall(final ClientGameTestContext context, final TestServerContext server, final String what, final int fallTicks) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 10", CX, GROUND + 90));
		context.waitTicks(fallTicks);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(5);
		log(what + ": falling " + fallTicks + " ticks, then a press of jump: " + state(context, server));
		context.runOnClient(client -> log(what + ":   the corner says " + hints(client)));
	}

	/** On the edge of a ledge 30 up, facing out: jump off it, and a second press after a few ticks (quick: the thrusters' double jump). */
	private static void jumpTwice(final ClientGameTestContext context, final TestServerContext server, final String what, final int gap) {
		server.runCommand("fill " + (X - 2) + " " + (GROUND + 30) + " -2 " + (X + 2) + " " + (GROUND + 30) + " 2 minecraft:stone");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 2.6 0 10", CX, GROUND + 31));
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(gap);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(6);
		log(what + ": jump off the edge, and again " + gap + " ticks later: " + state(context, server));
		server.runCommand("fill " + (X - 2) + " " + (GROUND + 30) + " -2 " + (X + 2) + " " + (GROUND + 30) + " 2 minecraft:air");
	}

	/** Walking off the ledge (no jump from it), then one press of jump over the drop. */
	private static void walkOff(final ClientGameTestContext context, final TestServerContext server, final String what) {
		server.runCommand("fill " + (X - 2) + " " + (GROUND + 30) + " -2 " + (X + 2) + " " + (GROUND + 30) + " 2 minecraft:stone");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 2.2 0 10", CX, GROUND + 31));
		context.waitTicks(10);
		context.getInput().holdKeyFor(options -> options.keyUp, 8);
		context.waitTicks(2);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(6);
		log(what + ": walked off a ledge, then one press of jump: " + state(context, server));
		server.runCommand("fill " + (X - 2) + " " + (GROUND + 30) + " -2 " + (X + 2) + " " + (GROUND + 30) + " 2 minecraft:air");
	}

	static void elytraReal(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 8) + " " + GROUND + " -8 " + (X + 8) + " " + (GROUND + 4) + " 8 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:resistance 900 4 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL));
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});

		// 1. an elytra worn, rockets in hand (the game's own way, as it always was)
		reset(context, server);
		server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:firework_rocket 16");
		openFromAFall(context, server, "an elytra worn, rockets in hand", 6);
		boostWith(context, server, "an elytra worn, rockets in hand", "right-click");

		// 2. an elytra inside, the hand empty: a short fall is enough now; sprint and the right-click both boost
		reset(context, server);
		elytraInside(server);
		openFromAFall(context, server, "an elytra inside, empty hand", 6);
		ActionScreenshots.snap(context, "elytrareal-inside-open");
		boostWith(context, server, "an elytra inside, empty hand", "sprint");
		boostWith(context, server, "an elytra inside, empty hand", "right-click");

		// 3. an elytra inside, rockets in hand: sprint is the nanites' boost; the right-click fires a rocket from your hand
		reset(context, server);
		elytraInside(server);
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:firework_rocket 16");
		openFromAFall(context, server, "an elytra inside, rockets in hand", 6);
		boostWith(context, server, "an elytra inside, rockets in hand", "sprint");
		boostWith(context, server, "an elytra inside, rockets in hand", "right-click");

		// 4. an elytra inside, a block in hand: sprint still boosts
		reset(context, server);
		elytraInside(server);
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:cobblestone 16");
		openFromAFall(context, server, "an elytra inside, a block in hand", 6);
		boostWith(context, server, "an elytra inside, a block in hand", "sprint");

		// 5. no elytra, rockets in hand: the nanite glider opens from a short fall; rockets push it
		reset(context, server);
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:firework_rocket 16");
		openFromAFall(context, server, "no elytra, rockets in hand", 6);
		boostWith(context, server, "no elytra, rockets in hand", "right-click");

		// 6. no elytra, empty hand: the glider, and one press of sprint does nothing (twice is the steady glide)
		reset(context, server);
		openFromAFall(context, server, "no elytra, empty hand", 6);
		boostWith(context, server, "no elytra, empty hand", "sprint");
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(6);
		log("no elytra, empty hand: then jump while gliding: " + state(context, server));

		// 7. jumping twice off an edge: with an elytra inside it opens (the elytra way); without, a quick second press lights the
		// thrusters and a slow one opens the glider
		reset(context, server);
		elytraInside(server);
		jumpTwice(context, server, "an elytra inside", 4);
		reset(context, server);
		jumpTwice(context, server, "no elytra", 4);
		reset(context, server);
		jumpTwice(context, server, "no elytra, a slow second press", 14);

		// 8. walking off a ledge, one press of jump: the glider, not the thrusters
		reset(context, server);
		walkOff(context, server, "no elytra");
		reset(context, server);
		elytraInside(server);
		walkOff(context, server, "an elytra inside");

		// 9. on flat ground with an elytra inside, jumping twice opens it for a moment (as a worn one does) and you land
		reset(context, server);
		elytraInside(server);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(3);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(30);
		log("an elytra inside, two jumps on flat ground, then a moment: " + state(context, server));

		// 10. from a disguise with an elytra inside: a block can open it (two jumps), a mob copy can't glide, so its two
		// jumps still light the thrusters
		reset(context, server);
		elytraInside(server);
		server.runCommand("setblock " + X + " " + GROUND + " 3 minecraft:oak_planks");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 20", CX, GROUND));
		context.waitTicks(10);
		context.getInput().holdKeyFor(nanotechbody.client.NanoInput.COPY_KEY, 3);
		context.waitTicks(30);
		server.runCommand("setblock " + X + " " + GROUND + " 3 minecraft:air");
		log("an elytra inside, M at a block: " + state(context, server));
		jumpTwice(context, server, "an elytra inside, as a block", 4);
		reset(context, server);
		elytraInside(server);
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:cow %.1f %d 2.5 {NoAI:1b}", CX, GROUND));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 20", CX, GROUND));
		context.waitTicks(10);
		context.getInput().holdKeyFor(nanotechbody.client.NanoInput.COPY_KEY, 3);
		context.waitTicks(30);
		server.runCommand("kill @e[type=cow]");
		log("an elytra inside, M at a cow: " + state(context, server));
		jumpTwice(context, server, "an elytra inside, as a cow", 4);

		// 11. (1.16.1) an elytra you wear: the nanites boost it too (sprint, or the empty hand's right-click), and the corner
		// says so
		reset(context, server);
		server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 10", CX, GROUND + 90));
		context.waitTicks(8);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.waitTicks(10);
		log("an elytra worn, a jump while falling: " + state(context, server));
		context.runOnClient(client -> log("  the corner says " + hints(client)));
		boostWith(context, server, "an elytra worn", "sprint");
		boostWith(context, server, "an elytra worn", "right-click");
		server.runCommand("item replace entity @a armor.chest with minecraft:air");

		// 12. (1.16.1) creative: the game's own flying switched off up in the air, with an elytra worn or inside, opens it
		for (int round = 0; round < 3; round++) {
			reset(context, server);
			server.runCommand("gamemode creative @a");
			if (round == 0) {
				server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
			} else if (round == 1) {
				elytraInside(server);
			}
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 10", CX, GROUND + 40));
			context.waitTicks(10);
			server.runOnServer(s -> {
				player(s).getAbilities().flying = true;
				player(s).onUpdateAbilities();
			});
			context.waitTicks(20);
			context.runOnClient(client -> log("  creative, flying before the two jumps: " + client.player.getAbilities().flying + " (expect true)"));
			context.getInput().holdKeyFor(options -> options.keyJump, 2);
			context.waitTicks(2);
			context.getInput().holdKeyFor(options -> options.keyJump, 2);
			context.waitTicks(10);
			final String what = round == 0 ? "an elytra worn" : round == 1 ? "an elytra inside" : "no elytra";
			final boolean expect = round < 2;
			context.runOnClient(client -> log("creative, " + what + ", flying switched off up high: flying " + client.player.getAbilities().flying
				+ ", gliding " + client.player.isFallFlying() + " (expect " + expect + ")"));
			server.runCommand("item replace entity @a armor.chest with minecraft:air");
			server.runCommand("gamemode survival @a");
		}

		reset(context, server);
		server.runCommand("nanoworld costs off");
		log("done");
	}
}
