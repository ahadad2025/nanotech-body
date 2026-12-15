package nanotechbody.base;

import java.util.function.BiConsumer;
import net.minecraft.world.entity.player.Player;

/** What the game's own side does for the dome code that runs on both sides (set by client.base.ClientDomes). */
public final class BaseClientHooks {
	private BaseClientHooks() {
	}

	/** Tell this game's player a dome refused them (they're not let in). */
	public static volatile BiConsumer<Player, Dome> toldHook = (player, dome) -> {
	};

	static void told(final Player player, final Dome dome) {
		toldHook.accept(player, dome);
	}
}
