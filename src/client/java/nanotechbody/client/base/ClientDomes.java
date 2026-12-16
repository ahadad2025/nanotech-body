package nanotechbody.client.base;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import nanotechbody.Txt;
import nanotechbody.base.BaseClientHooks;
import nanotechbody.base.BasePayloads;
import nanotechbody.base.Dome;
import nanotechbody.base.Domes;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * This game's copy of the domes in its world (sent by the server whenever they change): what's drawn, what the game
 * works out itself the same way as the server (pistons, say), and which ones its player is let into.
 */
public final class ClientDomes {
	private ClientDomes() {
	}

	/** Every rod set as sent (with its rods, standing or not). */
	static volatile List<BasePayloads.SetView> sets = List.of();

	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(BasePayloads.Sync.TYPE, (payload, context) -> receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(BasePayloads.Ripple.TYPE, (payload, context) -> DomeLook.ripple(payload.at(), payload.kind()));
		ClientPlayNetworking.registerGlobalReceiver(BasePayloads.Formed.TYPE, (payload, context) -> DomeLook.formed(payload.set(), payload.up()));
		ClientPlayNetworking.registerGlobalReceiver(BasePayloads.Screen.TYPE, (payload, context) -> BaseScreen.open(payload.view()));
		ClientPlayNetworking.registerGlobalReceiver(nanotechbody.base.NaniteBeacons.Screen.TYPE, (payload, context) -> NaniteBeaconScreen.open(payload));
		BaseClientHooks.toldHook = (player, dome) -> {
			// (the server says it too, but nothing reaches it when the game refuses a click itself)
			Minecraft.getInstance().gui.hud.setOverlayMessage(Txt.t("base.not_yours", "This is %s's base: they can let you in at one of its rods",
				dome.ownerName).withStyle(ChatFormatting.AQUA), false);
		};
	}

	private static void receive(final BasePayloads.Sync sync) {
		final List<Dome> each = new ArrayList<>();
		for (BasePayloads.SetView set : sync.sets()) {
			final Dome dome = set.dome();
			if (dome != null) {
				each.add(dome);
			}
		}
		// (1.16.1) one owner's touching domes are one dome, worked out here the way the world does
		final List<Dome> all = Dome.merged(each);
		final List<Dome> on = new ArrayList<>();
		for (Dome dome : all) {
			if (dome.on) {
				on.add(dome);
			}
		}
		sets = List.copyOf(sync.sets());
		Domes.clientDomes = List.copyOf(all);
		Domes.clientGuarding = List.copyOf(on);
		Domes.clientTrusted = Set.copyOf(sync.trusted());
		Domes.clientRodsNotMine = Set.copyOf(new HashSet<BlockPos>(sync.notMine()));
		Domes.clientBeacons = Set.copyOf(new HashSet<BlockPos>(sync.beacons()));
	}

	public static void clear() {
		sets = List.of();
		Domes.clientDomes = List.of();
		Domes.clientGuarding = List.of();
		Domes.clientTrusted = Set.of();
		Domes.clientRodsNotMine = Set.of();
		Domes.clientBeacons = Set.of();
		DomeLook.clear();
	}

	public static List<Dome> domes() {
		return Domes.clientDomes;
	}

	/** The dome switched on that holds this spot (the camera, say). */
	public static @Nullable Dome guardAt(final Vec3 at) {
		for (Dome dome : Domes.clientGuarding) {
			if (dome.contains(at)) {
				return dome;
			}
		}
		return null;
	}

	public static @Nullable Dome byId(final UUID id) {
		for (Dome dome : Domes.clientDomes) {
			if (dome.has(id)) {
				return dome;
			}
		}
		return null;
	}

	/** Does this game's player have a rod set down in this world (for "Base" on the power wheel)? */
	public static boolean ownsOne() {
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) {
			return false;
		}
		for (BasePayloads.SetView set : sets) {
			if (set.owner().equals(minecraft.player.getUUID())) {
				return true;
			}
		}
		return false;
	}
}
