package nanotechbody.client;

import nanotechbody.NanotechBody;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.resources.Identifier;

/** This game's view of your own Nanotech Body advancements (1.11.0): what you've earned so far. */
public final class NanoAdvancements {
	private NanoAdvancements() {
	}

	/** Have you done that one (as far as this game has heard from the world)? */
	public static boolean done(final String name) {
		final var connection = Minecraft.getInstance().getConnection();
		if (connection == null) {
			return false;
		}
		final ClientAdvancements advancements = connection.getAdvancements();
		final AdvancementHolder holder = advancements.get(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanotech/" + name));
		final AdvancementProgress progress = holder == null ? null : advancements.progress().get(holder);
		return progress != null && progress.isDone();
	}
}
