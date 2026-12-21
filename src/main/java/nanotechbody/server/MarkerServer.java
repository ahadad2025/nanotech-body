package nanotechbody.server;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import nanotechbody.form.Markers;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Markers, in the world (1.12.0, see form.Markers): putting one in a block you're looking at, taking one back, and noticing
 * when a marked block is gone (dug, blown up, burnt): its nanites come home, and you're told.
 */
public final class MarkerServer {
	private MarkerServer() {
	}

	/** What a MarkerEdit asks for. */
	public static final int ADD = 0;
	public static final int REMOVE = 1;
	public static final int RENAME = 2;

	private static final DustParticleOptions CUBES = new DustParticleOptions(0x9FF0FF, 0.6F);

	public static void init() {
		PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
			if (level instanceof ServerLevel serverLevel) {
				gone(serverLevel, pos);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(MarkerServer::tick);
	}

	public static void edit(final ServerPlayer player, final NanoPayloads.MarkerEdit edit) {
		final List<Markers.Marker> markers = new ArrayList<>(Markers.of(player));
		final ServerLevel level = player.level();
		final BlockPos pos = edit.pos();
		final int at = find(markers, level, pos);
		switch (edit.act()) {
			case ADD -> {
				if (!NanoAttachments.get(player).feature(NanoFeatures.MARKER) || player.isSpectator() || at >= 0) {
					return;
				}
				if (markers.size() >= Markers.MOST) {
					player.sendOverlayMessage(Txt.t("marker.all_out", "All %s markers are out: take one back first", Markers.MOST));
					return;
				}
				if (player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > Markers.REACH + 2.0 || level.getBlockState(pos).isAir()
					|| !level.isLoaded(pos)) {
					return;
				}
				final String name = clean(edit.name(), markers.size() + 1);
				markers.add(new Markers.Marker(level.dimension(), pos.immutable(), name));
				player.setAttached(NanoAttachments.MARKERS, List.copyOf(markers));
				level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.6F);
				puff(level, pos, 10);
				player.sendOverlayMessage(Txt.t("marker.placed", "Marker \"%s\" placed (%s of %s)", name, markers.size(), Markers.MOST));
			}
			case REMOVE -> {
				final int index = at >= 0 ? at : byName(markers, edit.name());
				if (index < 0) {
					return;
				}
				final Markers.Marker gone = markers.remove(index);
				player.setAttached(NanoAttachments.MARKERS, List.copyOf(markers));
				player.sendOverlayMessage(Txt.t("marker.taken_back", "Marker \"%s\" taken back", gone.name()));
				NanoServer.notify(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6F, 1.4F);
			}
			case RENAME -> {
				if (at < 0) {
					return;
				}
				final Markers.Marker old = markers.get(at);
				markers.set(at, new Markers.Marker(old.dimension(), old.pos(), clean(edit.name(), at + 1)));
				player.setAttached(NanoAttachments.MARKERS, List.copyOf(markers));
			}
			default -> {
			}
		}
	}

	/** A name as given (trimmed, not too long), or "Marker 3". */
	private static String clean(final String name, final int number) {
		final String trimmed = name == null ? "" : name.strip();
		if (trimmed.isEmpty()) {
			return Txt.s("marker.numbered", "Marker %s", number);
		}
		return trimmed.length() > Markers.NAME ? trimmed.substring(0, Markers.NAME) : trimmed;
	}

	private static int find(final List<Markers.Marker> markers, final Level level, final BlockPos pos) {
		for (int i = 0; i < markers.size(); i++) {
			if (markers.get(i).at(level.dimension(), pos)) {
				return i;
			}
		}
		return -1;
	}

	/** (From the powers screen, a marker in another world: by its name.) */
	private static int byName(final List<Markers.Marker> markers, final String name) {
		for (int i = 0; i < markers.size(); i++) {
			if (markers.get(i).name().equals(name)) {
				return i;
			}
		}
		return -1;
	}

	/** A block was dug: anyone's marker in it comes home. */
	private static void gone(final ServerLevel level, final BlockPos pos) {
		for (ServerPlayer owner : level.getServer().getPlayerList().getPlayers()) {
			final List<Markers.Marker> markers = Markers.of(owner);
			final int at = find(markers, level, pos);
			if (at >= 0) {
				comeHome(owner, level, markers, at);
			}
		}
	}

	/** Every few seconds: markers whose block has gone some other way (blown up, burnt, washed away). */
	private static void tick(final MinecraftServer server) {
		if (server.getTickCount() % 40 != 0) {
			return;
		}
		for (ServerPlayer owner : server.getPlayerList().getPlayers()) {
			final List<Markers.Marker> markers = Markers.of(owner);
			for (int i = markers.size() - 1; i >= 0; i--) {
				final Markers.Marker marker = markers.get(i);
				final ServerLevel level = server.getLevel(marker.dimension());
				if (level != null && level.isLoaded(marker.pos()) && level.getBlockState(marker.pos()).isAir()) {
					comeHome(owner, level, markers, i);
					return; // (one at a time: the list has changed)
				}
			}
		}
	}

	private static void comeHome(final ServerPlayer owner, final ServerLevel level, final List<Markers.Marker> markers, final int at) {
		final List<Markers.Marker> left = new ArrayList<>(markers);
		final Markers.Marker gone = left.remove(at);
		owner.setAttached(NanoAttachments.MARKERS, List.copyOf(left));
		puff(level, gone.pos(), 16);
		owner.sendSystemMessage(Txt.t("marker.block_gone", "The block marked \"%s\" is gone: its nanites came home", gone.name()));
	}

	/**
	 * Sends this player the markers their teammates share (the same scoreboard team, each with Share markers on), in
	 * the world they're in and within Markers.SEEN, to show for this many seconds. Nothing on no team.
	 */
	public static void sendTeam(final ServerPlayer player, final int seconds) {
		final net.minecraft.world.scores.PlayerTeam team = player.getTeam();
		if (team == null || !net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(player, NanoPayloads.TeamMarkers.TYPE)) {
			return;
		}
		final List<String> owners = new ArrayList<>();
		final List<Markers.Marker> shared = new ArrayList<>();
		final List<Integer> colors = new ArrayList<>();
		for (ServerPlayer mate : player.level().getServer().getPlayerList().getPlayers()) {
			if (mate == player || mate.getTeam() != team || !NanoAttachments.get(mate).switchedOn(NanoFeatures.SHARE_MARKERS)) {
				continue;
			}
			for (Markers.Marker marker : Markers.of(mate)) {
				if (marker.dimension() == player.level().dimension()
					&& player.position().distanceToSqr(Vec3.atCenterOf(marker.pos())) <= Markers.SEEN * Markers.SEEN && shared.size() < 64) {
					owners.add(mate.getName().getString());
					shared.add(marker);
					colors.add(nanotechbody.form.SuitColors.lightColor(nanotechbody.form.SuitColors.lights(nanotechbody.form.SuitColors.of(mate))));
				}
			}
		}
		if (!shared.isEmpty()) {
			net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new NanoPayloads.TeamMarkers(owners, shared, seconds, colors));
		}
	}

	private static void puff(final ServerLevel level, final BlockPos pos, final int count) {
		level.sendParticles(CUBES, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, count, 0.35, 0.35, 0.35, 0.02);
	}
}
