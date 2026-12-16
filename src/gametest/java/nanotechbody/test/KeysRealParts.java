package nanotechbody.test;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import nanotechbody.client.ControlsMove;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.look.ControlHints;
import nanotechbody.client.mixin.HudAccessor;
import nanotechbody.form.Gestures;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 1.16.0's controls, pressed for real (NANOTECH_ONLY=keysreal): one key for each main power as a new player has them (B
 * the ball, Y the scout swarm, M copying what you look at), each pressed again to go back; the two-key moves off to begin
 * with (sprint + crouch, crouch + jump, double-tap crouch do nothing); a power's key with the power switched off says so;
 * the corner shows the keys; and older settings moving over once (the emote off B, the new keys on, the combos off, one
 * note in chat).
 */
final class KeysRealParts {
	private KeysRealParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -47200;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] keysreal: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void bind(final KeyMapping key, final int code) {
		key.setKey(code < 0 ? InputConstants.UNKNOWN : InputConstants.Type.KEYBOARD.getOrCreate(code));
		KeyMapping.resetMapping();
	}

	private static String form(final TestServerContext server) {
		final String[] out = new String[1];
		server.runOnServer(s -> {
			final var state = NanoAttachments.get(player(s));
			out[0] = state.form() + state.mob().map(mob -> " (" + mob.type() + ")").orElse("");
		});
		return out[0];
	}

	private static String hints(final Minecraft client) {
		final StringBuilder text = new StringBuilder();
		for (String[] line : ControlHints.current(client.player)) {
			text.append(text.isEmpty() ? "" : "; ").append(line[0]).append(": ").append(line[1]);
		}
		return "[" + text + "]";
	}

	private static String keyName(final KeyMapping key) {
		return key.isUnbound() ? "not set" : key.getTranslatedKeyMessage().getString();
	}

	/** A key pressed the way a finger does (held a few ticks), then a moment. */
	private static void press(final ClientGameTestContext context, final KeyMapping key) {
		context.getInput().holdKeyFor(key, 3);
		context.waitTicks(10);
	}

	private static void back(final ClientGameTestContext context, final TestServerContext server) {
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN));
		});
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND));
		context.waitTicks(15);
	}

	static void keysReal(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 8) + " " + GROUND + " -8 " + (X + 8) + " " + (GROUND + 5) + " 12 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL));
		});
		// 1.16.0's controls as they come (the other parts turn every gesture on, and an earlier part may have moved keys)
		context.runOnClient(client -> {
			NanoSettings.gestures = Gestures.DEFAULTS;
			NanoInput.sendGestures();
			// (every one of the mod's keys back as it comes first: other parts bind the thrusters to M, say)
			for (KeyMapping key : client.options.keyMappings) {
				if (key.getName().startsWith("key.nanotechbody.")) {
					key.setKey(key.getDefaultKey());
				}
			}
			KeyMapping.resetMapping();
			bind(NanoInput.BALL_KEY, InputConstants.KEY_B);
			bind(NanoInput.SWARM_KEY, InputConstants.KEY_Y);
			bind(NanoInput.COPY_KEY, InputConstants.KEY_M);
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		context.waitTicks(5);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "keys: ball %s, swarm %s, copy %s, emote %s; gestures on: %s (1.16.0's: %s)",
			keyName(NanoInput.BALL_KEY), keyName(NanoInput.SWARM_KEY), keyName(NanoInput.COPY_KEY), keyName(NanoInput.EMOTE_KEY),
			Integer.toBinaryString(NanoSettings.gestures), Integer.toBinaryString(Gestures.DEFAULTS))));

		// B: the ball; B again: standing
		press(context, NanoInput.BALL_KEY);
		log("B: " + form(server));
		press(context, NanoInput.BALL_KEY);
		log("B again: " + form(server));
		back(context, server);

		// Y: the scout swarm (the corner shows Y to pull back together); Y again: back
		press(context, NanoInput.SWARM_KEY);
		log("Y: " + form(server));
		context.runOnClient(client -> log("  as the swarm, the corner says " + hints(client)));
		ActionScreenshots.snap(context, "keysreal-swarm");
		press(context, NanoInput.SWARM_KEY);
		log("Y again: " + form(server));
		back(context, server);

		// M at a cow: a copy of it; M looking away: back
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:cow %.1f %d 4.5 {NoAI:1b}", CX, GROUND));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 15", CX, GROUND));
		context.waitTicks(10);
		press(context, NanoInput.COPY_KEY);
		log("M at a cow: " + form(server));
		context.runOnClient(client -> log("  as the cow, the corner says " + hints(client)));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 180 -60", CX, GROUND));
		context.waitTicks(10);
		press(context, NanoInput.COPY_KEY);
		log("M looking away: " + form(server));
		server.runCommand("kill @e[type=cow]");
		back(context, server);

		// M at a block: a block disguise (the corner shows M to change back); M again: back
		server.runCommand("setblock " + X + " " + GROUND + " 3 minecraft:oak_planks");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 35", CX, GROUND));
		context.waitTicks(10);
		press(context, NanoInput.COPY_KEY);
		log("M at a block: " + form(server));
		context.runOnClient(client -> log("  as the block, the corner says " + hints(client)));
		ActionScreenshots.snap(context, "keysreal-block");
		press(context, NanoInput.COPY_KEY);
		log("M again: " + form(server));
		back(context, server);

		// the two-key moves, off to begin with: nothing happens
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		context.waitTicks(12);
		context.getInput().holdKeyFor(options -> options.keyShift, 3);
		context.getInput().releaseKey(options -> options.keySprint);
		context.getInput().releaseKey(options -> options.keyUp);
		context.waitTicks(10);
		log("sprint, then crouch: " + form(server));
		back(context, server);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(3);
		context.getInput().holdKeyFor(options -> options.keyJump, 3);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(10);
		log("crouch + jump: " + form(server));
		back(context, server);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 35", CX, GROUND));
		context.waitTicks(10);
		context.getInput().holdKeyFor(options -> options.keyShift, 2);
		context.waitTicks(2);
		context.getInput().holdKeyFor(options -> options.keyShift, 2);
		context.waitTicks(15);
		log("double-tap crouch at a block: " + form(server));
		server.runCommand("setblock " + X + " " + GROUND + " 3 minecraft:air");
		back(context, server);

		// a power's key with the power switched off: it says so
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withFeatures(NanoFeatures.ALL & ~NanoFeatures.BALL));
		});
		context.waitTicks(5);
		context.runOnClient(client -> client.gui.hud.setOverlayMessage(Component.literal("-"), false));
		press(context, NanoInput.BALL_KEY);
		final String offForm = form(server);
		context.runOnClient(client -> {
			final Component shown = ((HudAccessor) client.gui.hud).nanotech$getOverlayMessage();
			log("B with the ball switched off: " + offForm + "; it says: " + (shown == null ? "nothing" : shown.getString()));
		});
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withFeatures(NanoFeatures.ALL));
		});
		context.waitTicks(5);

		// holding something the nanites can take: the power wheel has Take it in (and Say it again, the emote having no key)
		server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_pickaxe");
		context.waitTicks(5);
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.openWheel(client);
		});
		context.waitTicks(10);
		ActionScreenshots.snap(context, "keysreal-wheel-take-in");
		context.runOnClient(client -> client.gui.setScreen(null));
		server.runCommand("clear @a");
		context.waitTicks(5);

		// older settings moving over: a settings file from before 1.16.0 (every gesture on), the keys as 1.15.0 had them,
		// then joining (ControlsMove.join) and the note in chat
		final Path file = FabricLoader.getInstance().getConfigDir().resolve("nanotechbody-client.json");
		final String[] kept = new String[1];
		context.runOnClient(client -> {
			try {
				kept[0] = Files.exists(file) ? Files.readString(file) : null;
				Files.writeString(file, "{\"gestures\": " + Gestures.ALL + ", \"gesturesKnown\": " + Gestures.ALL + ", \"labels\": true, \"hints\": true}");
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
			NanoSettings.load();
			log(String.format(Locale.ROOT, "an older settings file read: gestures %s (1.16.0's %s), combos moved %b, controls %d",
				Integer.toBinaryString(NanoSettings.gestures), Integer.toBinaryString(Gestures.DEFAULTS), NanoSettings.combosMoved, NanoSettings.controls));
			bind(NanoInput.EMOTE_KEY, InputConstants.KEY_B);
			bind(NanoInput.BALL_KEY, -1);
			bind(NanoInput.SWARM_KEY, -1);
			bind(NanoInput.COPY_KEY, -1);
			ControlsMove.join(client);
			log(String.format(Locale.ROOT, "moved over: ball %s, swarm %s, copy %s, emote %s; controls %d", keyName(NanoInput.BALL_KEY),
				keyName(NanoInput.SWARM_KEY), keyName(NanoInput.COPY_KEY), keyName(NanoInput.EMOTE_KEY), NanoSettings.controls));
		});
		context.waitTicks(10);
		context.runOnClient(client -> log("the note in chat shown: " + NanoSettings.shown(NanoSettings.Once.CONTROLS)));
		ActionScreenshots.snap(context, "keysreal-note");
		// and joining again: nothing more moves, nothing more is said
		context.runOnClient(client -> {
			bind(NanoInput.BALL_KEY, InputConstants.KEY_U);
			ControlsMove.join(client);
			log("joining again: ball " + keyName(NanoInput.BALL_KEY) + " (left as set)");
		});

		// put everything back as the other parts have it
		context.runOnClient(client -> {
			try {
				if (kept[0] == null) {
					Files.deleteIfExists(file);
				} else {
					Files.writeString(file, kept[0]);
				}
			} catch (java.io.IOException e) {
				throw new RuntimeException(e);
			}
			NanoSettings.load();
			NanoSettings.gestures = Gestures.ALL;
			NanoInput.sendGestures();
			bind(NanoInput.BALL_KEY, InputConstants.KEY_B);
			bind(NanoInput.SWARM_KEY, InputConstants.KEY_Y);
			bind(NanoInput.COPY_KEY, InputConstants.KEY_M);
			bind(NanoInput.EMOTE_KEY, InputConstants.KEY_0);
		});
		back(context, server);
		log("done");
	}
}
