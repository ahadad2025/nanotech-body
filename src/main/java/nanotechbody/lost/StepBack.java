package nanotechbody.lost;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import nanotechbody.NanoSounds;
import nanotechbody.Txt;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.server.Advance;
import nanotechbody.server.NanoServer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class StepBack {
	public static final float COST = 30.0F;
	public static final int REST = 160;
	static final int PALE = 15001844;
	private static final Map<UUID, Long> LAST = new HashMap<>();

	private StepBack() {
	}

	public static boolean has(final Player player) {
		return NanoAttachments.get(player).absorbed() && !Inside.of(player).get(InsideKind.ECHO).isEmpty();
	}

	public static void use(final ServerPlayer player) {
		if (has(player)
			&& player.isAlive()
			&& !player.isSpectator()
			&& player.level() instanceof ServerLevel level
			&& NanoAttachments.get(player).feature(8796093022208L)) {
			long now = level.getGameTime();
			Long last = LAST.get(player.getUUID());
			if (last != null && now >= last && now - last < 160L) {
				player.sendOverlayMessage(Txt.t("step_back.wait", "Your nanites need %s more seconds", new Object[]{(int)Math.ceil((160L - (now - last)) / 20.0)}));
			} else if (!player.isPassenger() && !player.isSleeping()) {
				Steps.Step to = null;
				boolean any = false;

				for (int k = 80; k >= 40 && to == null; k -= 2) {
					Steps.Step step = Steps.ago(player.getUUID(), k);
					any |= step != null;
					if (step != null
						&& step.world() == level.dimension()
						&& level.noCollision(player, player.getBoundingBox().move(step.at().subtract(player.position())))) {
						to = step;
					}
				}

				if (to == null) {
					player.sendOverlayMessage(
						any
							? Txt.t("step_back.blocked", "Something is standing where you were", new Object[0])
							: Txt.t("step_back.nothing", "There's no four seconds ago yet", new Object[0])
					);
				} else if (NanoServer.spend(player, 30.0F)) {
					LAST.put(player.getUUID(), now);
					Vec3 from = player.position();
					Vec3 at = to.at();
					trail(level, from, at);
					level.playSound(null, from.x, from.y, from.z, NanoSounds.STEP_BACK, SoundSource.PLAYERS, 0.7F, 0.9F);
					player.teleportTo(level, at.x, at.y, at.z, net.minecraft.world.entity.Relative.ROTATION, 0.0F, 0.0F, true); // (where you look stays yours)
					player.setDeltaMovement(Vec3.ZERO);
					player.resetFallDistance();
					level.playSound(null, at.x, at.y, at.z, NanoSounds.STEP_BACK, SoundSource.PLAYERS, 0.9F, 1.15F);
					Advance.award(player, "let_me_try_that_again");
				}
			} else {
				player.sendOverlayMessage(Txt.t("step_back.not_now", "You can't step back from here", new Object[0]));
			}
		}
	}

	private static void trail(final ServerLevel level, final Vec3 from, final Vec3 to) {
		DustParticleOptions dust = new DustParticleOptions(15001844, 1.0F);
		level.sendParticles(dust, from.x, from.y + 0.95, from.z, 40, 0.18, 0.45, 0.18, 0.0);
		level.sendParticles(dust, to.x, to.y + 0.95, to.z, 24, 0.22, 0.5, 0.22, 0.0);
		double far = from.distanceTo(to);
		int many = (int)Math.min(60.0, far * 3.0);

		for (int k = 1; k < many; k++) {
			Vec3 on = from.lerp(to, (double)k / many);
			level.sendParticles(dust, on.x, on.y + 0.9, on.z, 1, 0.06, 0.06, 0.06, 0.0);
		}
	}

	static void forget(final UUID player) {
		LAST.remove(player);
	}
}
