package nanotechbody.test;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.scores.PlayerTeam;

/**
 * (1.30.0) A stand-in player that's on whatever scoreboard team its name is on, as a real player is (Fabric's stand-in
 * says it's on none, so it can't stand in for a teammate).
 */
final class TeamedStandIn extends FakePlayer {
	TeamedStandIn(final ServerLevel level, final GameProfile profile) {
		super(level, profile);
	}

	@Override
	public PlayerTeam getTeam() {
		return this.level().getScoreboard().getPlayersTeam(this.getScoreboardName());
	}
}
