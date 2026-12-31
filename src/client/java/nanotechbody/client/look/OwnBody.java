package nanotechbody.client.look;

import java.lang.reflect.Proxy;
import nanotechbody.client.NanoLook;
import nanotechbody.form.NanoAttachments;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * (1.33.3) Next to First-person Model: that mod shows your own body while you look out of your own eyes. As a ball, a block or a swarm your body is all
 * round your eyes, and you saw it from the inside. It asks other mods first whether it should: not in such a shape, nor while the cubes come back.
 */
public final class OwnBody {
	/** How long the cubes take to be a body again, in ticks. */
	private static final int SETTLE = 14;
	private static int until;

	private OwnBody() {
	}

	/** (By name: that mod needn't be there, and nothing happens if it asks in another way one day.) */
	public static void init() {
		try {
			final Class<?> asks = Class.forName("dev.tr7zw.firstperson.api.ActivationHandler");
			final Object answer = Proxy.newProxyInstance(asks.getClassLoader(), new Class<?>[] {asks}, (self, method, given) -> switch (method.getName()) {
				case "preventFirstperson" -> inTheWay();
				case "equals" -> self == given[0];
				case "hashCode" -> System.identityHashCode(self);
				case "toString" -> "Nanotech Body";
				default -> null;
			});
			Class.forName("dev.tr7zw.firstperson.api.FirstPersonAPI").getMethod("registerPlayerHandler", Object.class).invoke(null, answer);
		} catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
			// it isn't there
		}
	}

	/** @return whether your body is all round your eyes just now */
	private static boolean inTheWay() {
		final Player player = Minecraft.getInstance().player;
		if (player == null || !NanoLook.cubes(player)) {
			return false;
		}
		switch (NanoAttachments.get(player).form()) {
			case BLOCK, BOAT, SQUEEZE, BALL, SWARM, SAY, MOB:
				until = player.tickCount + SETTLE;
				return true;
			default:
				return player.tickCount < until && until - player.tickCount <= SETTLE;
		}
	}
}
