package nanotechbody.test;

import nanotechbody.client.PowerGuide;
import nanotechbody.client.look.ControlHints;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.level.ServerPlayer;

/**
 * Everything findable, written out for checking by eye (NANOTECH_ONLY=findall; 1.16.1): every key the mod adds, with
 * its name in Controls and what it's bound to; every power on the powers screen, with how to use it and what it says.
 */
final class FindAllParts {
	private FindAllParts() {
	}

	private static void log(final String text) {
		System.out.println("[nanotech-test] findall: " + text);
	}

	static void findAll(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL).withChill(0L));
		});
		context.waitTicks(10);
		context.runOnClient(client -> {
			for (KeyMapping key : client.options.keyMappings) {
				if (key.getName().startsWith("key.nanotechbody")) {
					log("KEY " + net.minecraft.network.chat.Component.translatable(key.getName()).getString() + " = " + key.getTranslatedKeyMessage().getString());
				}
			}
			for (PowerGuide.Power power : PowerGuide.powers()) {
				log("POWER " + power.name() + " | HOW: " + power.how() + " | " + power.more());
			}
			final StringBuilder here = new StringBuilder();
			for (String[] line : ControlHints.current(client.player)) {
				here.append(here.isEmpty() ? "" : "; ").append(line[0]).append(": ").append(line[1]);
			}
			log("CORNER standing " + here);
		});
	}
}
