package nanotechbody.test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Nanotech Body with Skin Deep in the same game (NANOTECH_ONLY=skindeep, run with run-compat.sh and the Skin Deep jar).
 * Skin Deep isn't on the build's classpath, so everything of it is reached by name. Without it, the part only says so.
 */
@SuppressWarnings("UnstableApiUsage")
final class SkinDeepParts {
	private SkinDeepParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -12000;

	static boolean present() {
		return FabricLoader.getInstance().isModLoaded("skindeep");
	}

	/**
	 * The two mods together: keys apart, Skin Deep's swarm drawn instead of our cubes (and its picture of the body taken
	 * without them), one body at a time both ways, its big powers waiting for nanites (but not in creative, or with
	 * /nanoworld skindeep open), and what the player is told.
	 */
	static void full(final ClientGameTestContext context, final TestServerContext server) {
		System.out.println("[nanotech-test] skindeep: loaded " + present());
		if (!present()) {
			return;
		}
		keyClashes(context);
		// the Nanites item says what it does for Skin Deep too
		final java.util.List<String> tip = context.computeOnClient(client -> new net.minecraft.world.item.ItemStack(nanotechbody.item.NanoItems.NANITES)
			.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(client.level), client.player, net.minecraft.world.item.TooltipFlag.NORMAL)
			.stream().map(net.minecraft.network.chat.Component::getString).toList());
		System.out.println("[nanotech-test] skindeep: the Nanites tooltip: " + tip);
		check("the Nanites tooltip mentions Skin Deep", tip.stream().anyMatch(line -> line.contains("Skin Deep")));
		context.runOnClient(client -> System.out.println("[nanotech-test] skindeep: our moved keys: scan "
			+ nanotechbody.client.NanoInput.SCAN_KEY.saveString() + ", size " + nanotechbody.client.NanoInput.SIZE_KEY.saveString()
			+ ", emote " + nanotechbody.client.NanoInput.EMOTE_KEY.saveString() + ", decoy " + nanotechbody.client.NanoInput.DECOY_KEY.saveString()));
		// a key of ours saved on its old letter (from before Skin Deep was installed) moves on joining, and the player is told
		final boolean moved = context.computeOnClient(client -> {
			nanotechbody.client.NanoInput.SCAN_KEY.setKey(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.v"));
			KeyMapping.resetMapping();
			nanotechbody.client.SkinDeepLook.settleKeys(client);
			return nanotechbody.client.NanoInput.SCAN_KEY.saveString().equals("key.keyboard.k");
		});
		check("a saved old letter moves off Skin Deep's", moved);
		// Skin Deep's own skill tree (powers bought with levels) off, so what it allows is down to its rules and our gate
		server.runCommand("skindeep skilltree false");
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("fill " + (X - 10) + " " + (GROUND - 3) + " -10 " + (X + 10) + " " + (GROUND - 1) + " 14 minecraft:grass_block");
		server.runCommand("fill " + (X - 10) + " " + GROUND + " -10 " + (X + 10) + " " + (GROUND + 8) + " 14 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set noon");
		server.runCommand("gamemode survival @a");
		home(context, server);
		context.waitTicks(20);

		// what Skin Deep allows, by nanites, creative and the world's setting
		check("with nanites, everything", abilities(server).contains("MOB") && abilities(server).contains("BOAT"));
		absorbed(server, false);
		context.waitTicks(15);
		final String without = abilities(server);
		System.out.println("[nanotech-test] skindeep: without nanites: " + without);
		check("without nanites, the basics", without.contains("SWARM") && without.contains("CUBE") && without.contains("SQUEEZE") && without.contains("FALLS"));
		check("without nanites, no big powers", !without.contains("MOB") && !without.contains("BOAT") && !without.contains("WINGS")
			&& !without.contains("TRANSFER") && !without.contains("BLOCK") && !without.contains("CARRY") && !without.contains("CLIMB"));
		server.runCommand("gamemode creative @a");
		context.waitTicks(15);
		check("creative, everything", abilities(server).contains("MOB"));
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld skindeep open");
		context.waitTicks(15);
		check("world set open, everything", abilities(server).contains("MOB"));
		server.runCommand("nanoworld skindeep locked");
		context.waitTicks(15);
		check("world set locked again, the basics only", !abilities(server).contains("MOB"));
		server.runCommand("nanoworld");

		// no nanites: Skin Deep's swarm on its own (a basic), then a big power asked for (become a block), and what's said
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		toggleTo(context, server, true);
		context.waitTicks(30);
		log(context, server, "no nanites, swarm on");
		ActionScreenshots.snap(context, "sd-a-no-nanites-swarm");
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:oak_planks");
		context.waitTicks(4);
		final KeyMapping disguise = (KeyMapping) staticField("fr.skindeep.client.KeyBindings", "DISGUISE");
		if (disguise != null) {
			context.getInput().pressKey(disguise);
		}
		context.waitTicks(6);
		final String told = overlay(context);
		System.out.println("[nanotech-test] skindeep: asked for a block without nanites, told: " + told);
		check("told it needs nanites", told.contains("needs nanites"));
		ActionScreenshots.snap(context, "sd-b-needs-nanites");
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
		toggleTo(context, server, false);
		context.waitTicks(30);

		// nanites back: the nanite body
		absorbed(server, true);
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		context.waitTicks(30);
		ActionScreenshots.snap(context, "sd-c-nanite-body");

		// Skin Deep's swarm on: its swarm drawn, our cubes not; filmed coming apart
		toggle(context);
		for (int frame = 0; frame < 12; frame++) {
			context.waitTicks(3);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "sd-d-swarm-in-%02d", frame));
		}
		context.waitTicks(10);
		log(context, server, "nanites, swarm on");
		check("Skin Deep's swarm is on", swarmOn(server));
		check("our cubes step aside", !context.computeOnClient(client -> nanotechbody.client.NanoLook.cubes(client.player)));
		check("Skin Deep is drawing the body", context.computeOnClient(client -> Boolean.TRUE.equals(
			callStatic("fr.skindeep.client.form.Forms", "hidesModel", new Class<?>[] {Player.class}, client.player))));
		ActionScreenshots.snap(context, "sd-e-swarm");
		// running in the swarm, the camera following
		FixedCamera.active = false;
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 90 0", X + 6.5, GROUND, 0.5));
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyUp);
		context.getInput().holdKey(options -> options.keySprint);
		for (int frame = 0; frame < 8; frame++) {
			context.waitTicks(3);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "sd-f-swarm-run-%02d", frame));
		}
		context.getInput().releaseKey(options -> options.keySprint);
		context.getInput().releaseKey(options -> options.keyUp);
		home(context, server);
		context.waitTicks(20);

		// while the swarm is on, our forms wait (asked for by the world, and by a key)
		ActionScreenshots.setFormEverywhere(server, NanoForm.BALL);
		context.waitTicks(10);
		check("our ball waits while the swarm is on", server.computeOnServer(s ->
			NanoAttachments.get(s.getPlayerList().getPlayers().get(0)).form() == NanoForm.HUMAN));
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		context.getInput().pressKey(nanotechbody.client.NanoInput.SCAN_KEY);
		context.waitTicks(4);
		final String waitTold = overlay(context);
		System.out.println("[nanotech-test] skindeep: our key pressed in the swarm, told: " + waitTold);
		check("told our powers wait", waitTold.contains("wait"));
		ActionScreenshots.snap(context, "sd-g-our-key-in-swarm");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));

		// first person in the swarm
		FixedCamera.active = false;
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(10);
		ActionScreenshots.snap(context, "sd-h-first-person-swarm");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		home(context, server);

		// swarm off: the nanite body back
		toggleTo(context, server, false);
		for (int frame = 0; frame < 8; frame++) {
			context.waitTicks(4);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "sd-i-swarm-out-%02d", frame));
		}
		check("our cubes are back", context.computeOnClient(client -> nanotechbody.client.NanoLook.cubes(client.player)));

		// in one of our forms, Skin Deep's swarm waits
		ActionScreenshots.setFormEverywhere(server, NanoForm.BALL);
		context.waitTicks(20);
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		check("in our ball, Skin Deep doesn't allow the swarm", !abilities(server).contains("SWARM"));
		toggle(context);
		context.waitTicks(6);
		final String formTold = overlay(context);
		System.out.println("[nanotech-test] skindeep: Skin Deep's key pressed in our ball, told: " + formTold);
		check("the swarm stayed off", !swarmOn(server));
		check("told the swarm waits", formTold.contains("normal shape"));
		ActionScreenshots.snap(context, "sd-j-swarm-key-in-ball");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		context.waitTicks(20);
		check("back in our normal shape, the swarm is allowed again", abilities(server).contains("SWARM"));

		// Skin Deep's forms with nanites: the cube (crouch in the swarm), then becoming a block
		toggleTo(context, server, true);
		context.waitTicks(30);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(30);
		ActionScreenshots.snap(context, "sd-k-cube");
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(30);
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:oak_planks");
		context.waitTicks(4);
		if (disguise != null) {
			context.getInput().pressKey(disguise);
		}
		context.waitTicks(40);
		log(context, server, "nanites, asked to become a block");
		ActionScreenshots.snap(context, "sd-l-block");
		if (disguise != null) {
			context.getInput().pressKey(disguise);
		}
		context.waitTicks(30);
		server.runCommand("item replace entity @p weapon.mainhand with minecraft:air");
		toggleTo(context, server, false);
		context.waitTicks(30);
		log(context, server, "the end");
		FixedCamera.active = false;
		ActionScreenshots.playerCamera(context);
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
	}

	/**
	 * More of Skin Deep's forms with nanites (NANOTECH_ONLY=skindeep2): a mob form (a sheep), its boat on water, and a
	 * fall in the swarm (its wings; our glider's gesture must not start). Checked for: nothing of ours drawn or started.
	 */
	static void forms(final ClientGameTestContext context, final TestServerContext server) {
		System.out.println("[nanotech-test] skindeep2: loaded " + present());
		if (!present()) {
			return;
		}
		server.runCommand("skindeep skilltree false");
		server.runCommand("gamemode survival @a");
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		absorbed(server, true);
		server.runCommand("fill " + (X - 10) + " " + (GROUND - 3) + " -10 " + (X + 10) + " " + (GROUND - 1) + " 14 minecraft:grass_block");
		server.runCommand("fill " + (X - 10) + " " + GROUND + " -10 " + (X + 10) + " " + (GROUND + 30) + " 14 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set noon");
		home(context, server);
		context.waitTicks(30);

		// a mob form: a sheep (asked for the way Skin Deep's own forms screen does)
		toggleTo(context, server, true);
		context.waitTicks(30);
		context.runOnClient(client -> callStatic("fr.skindeep.client.power.LocalPower", "requestForm",
			new Class<?>[] {net.minecraft.client.player.LocalPlayer.class, net.minecraft.world.entity.EntityType.class},
			client.player, net.minecraft.world.entity.EntityTypes.SHEEP));
		context.waitTicks(80);
		log(context, server, "a sheep");
		check("as its sheep, our cubes stay out", !context.computeOnClient(client -> nanotechbody.client.NanoLook.cubes(client.player)));
		check("as its sheep, our form is still the normal one", server.computeOnServer(s ->
			NanoAttachments.get(s.getPlayerList().getPlayers().get(0)).form() == NanoForm.HUMAN));
		ActionScreenshots.snap(context, "sd2-a-sheep");
		context.runOnClient(client -> callStatic("fr.skindeep.client.power.LocalPower", "requestForm",
			new Class<?>[] {net.minecraft.client.player.LocalPlayer.class, net.minecraft.world.entity.EntityType.class},
			client.player, null));
		context.waitTicks(60);
		toggleTo(context, server, false);
		context.waitTicks(40);
		ActionScreenshots.snap(context, "sd2-b-back");

		// its boat: crouch in water
		server.runCommand("fill " + (X - 6) + " " + (GROUND - 2) + " -6 " + (X + 6) + " " + (GROUND - 1) + " 6 minecraft:water");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 180 0", X + 0.5, GROUND - 1, 0.5));
		context.waitTicks(20);
		FixedCamera.active = false;
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse); // crouch + use in water: Skin Deep's boat
		context.waitTicks(20);
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(40);
		log(context, server, "crouched in water");
		check("its boat started", server.computeOnServer(s -> {
			final Object state = callStatic("fr.skindeep.power.PowerHitbox", "stateOf", new Class<?>[] {Player.class}, s.getPlayerList().getPlayers().get(0));
			return state != null && Boolean.TRUE.equals(call(state, "boat"));
		}));
		ActionScreenshots.snap(context, "sd2-c-boat");
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "sd2-d-boat-moving");
		context.getInput().releaseKey(options -> options.keyUp);
		check("in its boat, our form is still the normal one", server.computeOnServer(s ->
			NanoAttachments.get(s.getPlayerList().getPlayers().get(0)).form() == NanoForm.HUMAN));
		toggleTo(context, server, false);
		context.waitTicks(30);
		server.runCommand("fill " + (X - 6) + " " + (GROUND - 2) + " -6 " + (X + 6) + " " + (GROUND - 1) + " 6 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");

		// a fall in the swarm: our glider's gesture (jump while falling) must not start
		home(context, server);
		context.waitTicks(10);
		toggleTo(context, server, true);
		context.waitTicks(30);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 180 20", X + 0.5, GROUND + 22, 0.5));
		FixedCamera.active = false;
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		boolean glided = false;
		for (int frame = 0; frame < 16; frame++) {
			if (frame == 4) {
				context.getInput().pressKey(options -> options.keyJump);
			}
			context.waitTicks(2);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "sd2-e-fall-%02d", frame));
			glided |= server.computeOnServer(s -> NanoAttachments.get(s.getPlayerList().getPlayers().get(0)).form() == NanoForm.GLIDER);
		}
		context.waitTicks(40);
		check("falling in the swarm, our glider didn't start", !glided);
		log(context, server, "after the fall");
		toggleTo(context, server, false);
		context.waitTicks(30);
		FixedCamera.active = false;
		ActionScreenshots.playerCamera(context);
	}

	private static void home(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 180 0", X + 0.5, GROUND, 0.5));
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		FixedCamera.set(X + 0.5 + 1.6, GROUND + 1.5, 0.5 - 4.2, -20.0F, 10.0F);
	}

	private static void absorbed(final TestServerContext server, final boolean on) {
		server.runOnServer(s -> s.getPlayerList().getPlayers().forEach(player ->
			nanotechbody.server.NanoServer.setForm(player, NanoAttachments.get(player).withAbsorbed(on))));
	}

	/** What Skin Deep lets the player use now, as it lists it. */
	private static String abilities(final TestServerContext server) {
		return server.computeOnServer(s -> String.valueOf(callStatic("fr.skindeep.server.PlayerAbilities", "get", new Class<?>[] {Player.class},
			s.getPlayerList().getPlayers().get(0))));
	}

	private static String overlay(final ClientGameTestContext context) {
		return context.computeOnClient(client -> {
			final net.minecraft.network.chat.Component message = ((nanotechbody.client.mixin.HudAccessor) client.gui.hud).nanotech$getOverlayMessage();
			return message == null ? "" : message.getString();
		});
	}

	private static void check(final String what, final boolean ok) {
		System.out.println("[nanotech-test] skindeep: CHECK " + (ok ? "ok" : "FAIL") + ": " + what);
	}

	/** Every key bound to the same key as another, where one of them is Skin Deep's or ours. */
	static void keyClashes(final ClientGameTestContext context) {
		context.runOnClient(client -> {
			final Map<String, List<KeyMapping>> byKey = new HashMap<>();
			for (KeyMapping mapping : client.options.keyMappings) {
				if (!mapping.isUnbound()) {
					byKey.computeIfAbsent(mapping.saveString(), k -> new ArrayList<>()).add(mapping);
				}
			}
			for (Map.Entry<String, List<KeyMapping>> entry : byKey.entrySet()) {
				final List<KeyMapping> on = entry.getValue();
				final boolean ours = on.stream().anyMatch(m -> m.getName().startsWith("key.skindeep") || m.getName().startsWith("key.nanotechbody"));
				if (on.size() > 1 && ours) {
					final StringBuilder names = new StringBuilder();
					for (KeyMapping m : on) {
						names.append(names.isEmpty() ? "" : ", ").append(m.getName());
					}
					System.out.println("[nanotech-test] skindeep: key clash on " + entry.getKey() + ": " + names);
				}
			}
			final StringBuilder all = new StringBuilder();
			for (KeyMapping mapping : client.options.keyMappings) {
				if (!mapping.isUnbound() && mapping.saveString().startsWith("key.keyboard.") && !mapping.getName().startsWith("key.debug")) {
					all.append(all.isEmpty() ? "" : ", ").append(mapping.saveString().substring(13)).append("=").append(mapping.getName());
				}
			}
			System.out.println("[nanotech-test] skindeep: every key: " + all);
			for (KeyMapping mapping : client.options.keyMappings) {
				if (mapping.getName().startsWith("key.skindeep")) {
					System.out.println("[nanotech-test] skindeep: key " + mapping.getName() + " = " + mapping.saveString()
						+ " (" + mapping.getTranslatedKeyMessage().getString() + ")");
				}
			}
		});
	}

	/** Presses Skin Deep's swarm key (the one it binds, whatever key that is). */
	static void toggle(final ClientGameTestContext context) {
		final KeyMapping key = (KeyMapping) staticField("fr.skindeep.client.KeyBindings", "TOGGLE_FORM");
		if (key == null) {
			System.out.println("[nanotech-test] skindeep: no toggle key found");
			return;
		}
		context.getInput().pressKey(key);
	}

	/** Presses the swarm key until Skin Deep's swarm is on (or off), a few tries at most. */
	static void toggleTo(final ClientGameTestContext context, final TestServerContext server, final boolean on) {
		for (int i = 0; i < 3 && swarmOn(server) != on; i++) {
			toggle(context);
			context.waitTicks(30);
		}
	}

	static boolean swarmOn(final TestServerContext server) {
		return server.computeOnServer(s -> {
			final ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			final Object state = callStatic("fr.skindeep.power.PowerHitbox", "stateOf", new Class<?>[] {Player.class}, player);
			return state != null && Boolean.TRUE.equals(call(state, "swarm"));
		});
	}

	static void log(final ClientGameTestContext context, final TestServerContext server, final String when) {
		final String serverSide = server.computeOnServer(s -> {
			final ServerPlayer player = s.getPlayerList().getPlayers().get(0);
			final NanoState ours = NanoAttachments.get(player);
			return "server: ours " + ours.form() + (ours.absorbed() ? " (absorbed)" : " (no nanites)")
				+ ", Skin Deep " + callStatic("fr.skindeep.power.PowerHitbox", "stateOf", new Class<?>[] {Player.class}, player)
				+ ", its abilities " + callStatic("fr.skindeep.server.PlayerAbilities", "get", new Class<?>[] {Player.class}, player);
		});
		final String clientSide = context.computeOnClient(client -> {
			final Player player = client.player;
			return "client: ours " + NanoAttachments.get(player).form()
				+ ", Skin Deep state " + callStatic("fr.skindeep.client.form.Forms", "stateOf", new Class<?>[] {Player.class}, player)
				+ ", hides the model " + callStatic("fr.skindeep.client.form.Forms", "hidesModel", new Class<?>[] {Player.class}, player);
		});
		System.out.println("[nanotech-test] skindeep: " + when + ": " + serverSide);
		System.out.println("[nanotech-test] skindeep: " + when + ": " + clientSide);
	}

	static Object staticField(final String className, final String name) {
		try {
			final Field field = Class.forName(className).getField(name);
			return field.get(null);
		} catch (ReflectiveOperationException | LinkageError e) {
			System.out.println("[nanotech-test] skindeep: no " + className + "." + name + ": " + e);
			return null;
		}
	}

	static Object callStatic(final String className, final String name, final Class<?>[] types, final Object... args) {
		try {
			final Method method = Class.forName(className).getMethod(name, types);
			return method.invoke(null, args);
		} catch (ReflectiveOperationException | LinkageError e) {
			return "(no " + className.substring(className.lastIndexOf('.') + 1) + "." + name + ": " + e.getClass().getSimpleName() + ")";
		}
	}

	static Object call(final Object target, final String name) {
		try {
			return target.getClass().getMethod(name).invoke(target);
		} catch (ReflectiveOperationException | LinkageError e) {
			return null;
		}
	}
}
