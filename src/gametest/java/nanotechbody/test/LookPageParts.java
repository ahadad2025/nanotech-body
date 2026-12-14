package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.LookScreen;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoLook;
import nanotechbody.client.NanoSettings;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Look page (NANOTECH_ONLY=lookpage, 1.8.0): the nanites' four shapes, the suit's four styles, the mask's three
 * ways, armor worn in its own colors or the suit's, night vision switched off and on, what the world hears of each pick,
 * the game's accessibility settings, and the page itself with its turning preview.
 */
final class LookPageParts {
	private LookPageParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -30800;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] look: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** Picks a look the way the page does, then waits for the world to hear it. */
	private static void pick(final ClientGameTestContext context, final int packed) {
		context.runOnClient(client -> {
			NanoSettings.looks = Looks.clean(packed);
			NanoInput.sendLooks();
		});
		context.waitTicks(6);
	}

	private static void heard(final ClientGameTestContext context, final TestServerContext server, final String what) {
		final int sent = context.computeOnClient(client -> Looks.clean(NanoSettings.looks));
		server.runOnServer(s -> log(String.format(Locale.ROOT, "%s: sent %d, the world has %d (expect the same)", what, sent,
			Looks.of(player(s)))));
		final int seen = context.computeOnClient(client -> Looks.of(client.player));
		log(String.format(Locale.ROOT, "%s: this game sees %d (expect %d)", what, seen, sent));
	}

	private static void front(final ClientGameTestContext context) {
		FixedCamera.set(CX + 0.6, GROUND + 1.05, 0.5 + 2.3, 165.4F, 2.4F);
		context.runOnClient(client -> {
			client.player.setYBodyRot(0.0F);
			client.player.yBodyRotO = 0.0F;
			client.player.setYHeadRot(0.0F);
			client.player.yHeadRotO = 0.0F;
			client.player.setYRot(0.0F);
			client.player.setXRot(0.0F);
		});
		context.waitTicks(3);
	}

	private static void face(final ClientGameTestContext context) {
		FixedCamera.set(CX + 0.35, GROUND + 1.62, 0.5 + 1.15, 163.0F, 0.0F);
		context.waitTicks(3);
	}

	private static void arm(final ClientGameTestContext context) {
		FixedCamera.set(CX + 0.62, GROUND + 1.25, 0.5 + 0.95, 147.0F, 4.0F);
		context.waitTicks(3);
	}

	private static boolean suited(final ClientGameTestContext context) {
		return context.computeOnClient(client -> NanoAttachments.get(client.player).suited());
	}

	private static void suit(final ClientGameTestContext context, final boolean on) {
		if (suited(context) != on) {
			context.getInput().pressKey(NanoInput.SUIT_KEY);
		}
		context.waitTicks(50);
		log("suited " + suited(context) + " (expect " + on + ")");
	}

	static void looks(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 6) + " " + GROUND + " -6 " + (X + 6) + " " + (GROUND + 6) + " 6 minecraft:air");
		server.runCommand("fill " + (X - 6) + " " + (GROUND - 1) + " -6 " + (X + 6) + " " + (GROUND - 1) + " 6 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set noon");
		server.runCommand("clear @a");
		server.runCommand("effect clear @a");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			Inside.set(p, Inside.EMPTY.with(InsideKind.SWORD, new ItemStack(Items.DIAMOND_SWORD))
				.with(InsideKind.PICKAXE, new ItemStack(Items.IRON_PICKAXE)));
		});
		context.runOnClient(client -> {
			NanoSettings.setSuitColors(0, 0);
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		pick(context, 0);
		heard(context, server, "the usual look");

		// 1. the nanites' shapes, close up on the arm and chest (no suit: the skin's own cubes)
		suit(context, false);
		front(context);
		final String[] shapes = {"cubes", "rounded", "tiles", "beads"};
		for (int shape = 0; shape < Looks.SHAPES; shape++) {
			pick(context, Looks.withShape(0, shape));
			heard(context, server, "shape " + shapes[shape]);
			arm(context);
			ActionScreenshots.snap(context, "look-shape-" + shapes[shape]);
			front(context);
			ActionScreenshots.snap(context, "look-shape-" + shapes[shape] + "-whole");
		}
		pick(context, 0);

		// 2. the suit's styles, with a diamond chestplate on (taken in: it shows in its own colors, then the suit's)
		server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
		suit(context, true);
		server.runOnServer(s -> log("suited: night vision " + (player(s).getEffect(MobEffects.NIGHT_VISION) != null) + " (expect true)"));
		final String[] styles = {"sleek", "heavy", "scales", "symbiote"};
		for (int style = 0; style < Looks.STYLES; style++) {
			pick(context, Looks.withStyle(0, style));
			heard(context, server, "style " + styles[style]);
			front(context);
			ActionScreenshots.snap(context, "look-style-" + styles[style]);
			face(context);
			ActionScreenshots.snap(context, "look-style-" + styles[style] + "-face");
		}

		// 3. the mask: hidden (your face, the hat layer too, no helmet), then just the eye slits (and a symbiote's)
		final String[] masks = {"shown", "hidden", "eyes"};
		for (int mask = 0; mask < Looks.MASKS; mask++) {
			pick(context, Looks.withMask(0, mask));
			heard(context, server, "mask " + masks[mask]);
			face(context);
			ActionScreenshots.snap(context, "look-mask-" + masks[mask]);
		}
		pick(context, Looks.withMask(Looks.withStyle(0, Looks.SYMBIOTE), Looks.MASK_EYES));
		face(context);
		ActionScreenshots.snap(context, "look-mask-eyes-symbiote");
		server.runOnServer(s -> log("mask hidden or eyes only: the mask still works, air " + player(s).getAirSupply() + "/" + player(s).getMaxAirSupply()));

		// 4. armor worn in the suit's colors (red plates), against its own
		context.runOnClient(client -> NanoSettings.setSuitColors(15, 5));
		pick(context, 0);
		front(context);
		ActionScreenshots.snap(context, "look-armor-own");
		pick(context, Looks.withSuitColoredArmor(0, true));
		heard(context, server, "armor in the suit's colors");
		front(context);
		ActionScreenshots.snap(context, "look-armor-suit");
		pick(context, Looks.withStyle(Looks.withSuitColoredArmor(0, true), Looks.HEAVY));
		front(context);
		ActionScreenshots.snap(context, "look-armor-suit-heavy");
		context.runOnClient(client -> NanoSettings.setSuitColors(0, 0));

		// 5. night vision off (the suit's own goes, and stays gone), then on again
		pick(context, Looks.withNightVision(0, false));
		heard(context, server, "night vision off");
		context.waitTicks(30);
		server.runOnServer(s -> log("night vision off: has night vision " + (player(s).getEffect(MobEffects.NIGHT_VISION) != null) + " (expect false)"));
		server.runCommand("effect give @a minecraft:night_vision 60 0");
		context.waitTicks(30);
		server.runOnServer(s -> log("night vision off, a potion drunk: has night vision " + (player(s).getEffect(MobEffects.NIGHT_VISION) != null)
			+ " (expect true: a potion's stays)"));
		server.runCommand("effect clear @a minecraft:night_vision");
		pick(context, 0);
		context.waitTicks(30);
		server.runOnServer(s -> log("night vision on again: has night vision " + (player(s).getEffect(MobEffects.NIGHT_VISION) != null) + " (expect true)"));

		// 6. the game's accessibility settings
		context.runOnClient(client -> {
			client.options.glintSpeed().set(0.0);
			client.options.glintStrength().set(0.0);
			client.options.hideLightningFlash().set(true);
			log(String.format(Locale.ROOT, "accessibility down: glint speed %.2f, strength %.2f, calm %s (expect 0.00, 0.00, true)",
				NanoLook.glintSpeed(), NanoLook.glintStrength(), NanoLook.calm()));
			client.options.glintSpeed().set(0.5);
			client.options.glintStrength().set(0.75);
			client.options.hideLightningFlash().set(false);
			log(String.format(Locale.ROOT, "accessibility as usual: glint speed %.2f, strength %.2f, calm %s (expect 1.00, 1.00, false)",
				NanoLook.glintSpeed(), NanoLook.glintStrength(), NanoLook.calm()));
		});

		// 7. the page itself: the choices, and the preview turning (a symbiote with heavy... no: scales, tiles, eye slits)
		FixedCamera.active = false;
		pick(context, Looks.withShape(Looks.withMask(Looks.withStyle(0, Looks.SCALES), Looks.MASK_EYES), Looks.TILES));
		context.runOnClient(client -> client.gui.setScreen(new LookScreen(null)));
		context.waitTicks(10);
		ActionScreenshots.snap(context, "look-page");
		context.waitTicks(40);
		ActionScreenshots.snap(context, "look-page-turned");
		pick(context, Looks.withStyle(0, Looks.SYMBIOTE));
		context.waitTicks(30);
		ActionScreenshots.snap(context, "look-page-symbiote");
		context.runOnClient(client -> log("the page is open: " + (client.gui.screen() instanceof LookScreen) + " (expect true)"));
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(5);

		// back to the usual
		pick(context, 0);
		suit(context, false);
		server.runCommand("clear @a");
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		log("done");
	}
}
