package nanotechbody.lost;

import java.util.List;
import java.util.UUID;
import nanotechbody.NanoSounds;
import nanotechbody.server.Advance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

public class SignalCoreBlockEntity extends BlockEntity {
	public static final int GOES = 64;
	public static final int WAKES = 14;
	public static final int BUILDS = 240;
	public static final int STANDS = 400;
	public static final int FALLS = 120;
	public static final int RESTS = 60;
	public static final int QUIET = 12000;
	private int kind;
	private int stage;
	private int at;
	private boolean near;
	private long quietTill;
	private @Nullable UUID echo;

	public SignalCoreBlockEntity(final BlockPos pos, final BlockState state) {
		super(Lost.SIGNAL_CORE_ENTITY, pos, state);
	}

	static void serverTick(final Level world, final BlockPos pos, final BlockState state, final SignalCoreBlockEntity core) {
		if (world instanceof ServerLevel level) {
			if (level.getGameTime() % 10L == 0L) {
				core.near = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 64.0, false) != null;
				core.watch(level);
			}

			if (core.near) {
				core.build(level);
			}
		}
	}

	private void build(final ServerLevel level) {
		List<BlockPos> plan = PaleHouse.plan(this.kind);
		int many = plan.size();
		this.at++;
		switch (this.stage) {
			case 0:
				for (int k = many * (this.at - 1) / 240; k < many * this.at / 240; k++) {
					this.put(level, this.worldPosition.offset(plan.get(k)), k);
				}

				this.next(240);
				break;
			case 1:
				this.next(400);
				break;
			case 2:
				for (int k = many * (this.at - 1) / 120; k < many * this.at / 120; k++) {
					int row = many - 1 - k;
					int other = Math.max(0, row - (row * 7 + 3) % 12);
					this.drop(level, this.worldPosition.offset(plan.get(other)));
					this.drop(level, this.worldPosition.offset(plan.get(row)));
				}

				if (this.at >= 120) {
					for (BlockPos place : plan) {
						this.drop(level, this.worldPosition.offset(place));
					}
				}

				this.next(120);
				break;
			default:
				this.next(60);
				if (this.stage == 0) {
					this.kind = (this.kind + 1) % 3;
				}
		}

		if (this.at % 40 == 0) {
			this.setChanged();
		}
	}

	private void next(final int after) {
		if (this.at >= after) {
			this.at = 0;
			this.stage = (this.stage + 1) % 4;
			this.setChanged();
		}
	}

	private void put(final ServerLevel level, final BlockPos place, final int k) {
		if (level.getBlockState(place).isAir()
			&& level.getEntitiesOfClass(LivingEntity.class, new AABB(place), one -> !one.isSpectator() && !(one instanceof Echo)).isEmpty()) {
			level.setBlock(place, Lost.PALE_CUBE.defaultBlockState(), 2);
			if (k % 3 == 0) {
				level.playSound(null, place, NanoSounds.PALE_SET, SoundSource.BLOCKS, 0.3F, 0.8F + level.getRandom().nextFloat() * 0.5F);
			}
		}
	}

	private void drop(final ServerLevel level, final BlockPos place) {
		BlockState there = level.getBlockState(place);
		if (there.is(Lost.PALE_CUBE)) {
			level.removeBlock(place, false);
			level.sendParticles(
				new BlockParticleOption(ParticleTypes.FALLING_DUST, there), place.getX() + 0.5, place.getY() + 0.4, place.getZ() + 0.5, 3, 0.3, 0.3, 0.3, 0.0
			);
			if (level.getRandom().nextInt(5) == 0) {
				level.playSound(null, place, NanoSounds.PALE_FALL, SoundSource.BLOCKS, 0.35F, 0.7F + level.getRandom().nextFloat() * 0.5F);
			}
		}
	}

	public int stage() {
		return this.stage;
	}

	public int kind() {
		return this.kind;
	}

	public void go(final int which, final int where) {
		this.kind = which;
		this.stage = where;
		this.at = 0;
	}

	private static boolean fair(final ServerPlayer player) {
		return player.isAlive() && !player.isCreative() && !player.isSpectator();
	}

	private void watch(final ServerLevel level) {
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.blockPosition().closerThan(this.worldPosition, 24.0)) {
				Advance.award(player, "nobody_home");
			}
		}

		if (this.near && level.getDifficulty() != Difficulty.PEACEFUL && level.getGameTime() >= this.quietTill) {
			if (this.echo != null) {
				if (level.getEntity(this.echo) instanceof Echo one && one.isAlive()) {
					return;
				}

				this.echo = null;
			}

			for (ServerPlayer player : level.players()) {
				double dx = player.getX() - this.worldPosition.getX() - 0.5;
				double dz = player.getZ() - this.worldPosition.getZ() - 0.5;
				if (fair(player) && dx * dx + dz * dz < 196.0 && Math.abs(player.getY() - this.worldPosition.getY()) < 10.0) {
					Echo one = Echo.rise(level, this.worldPosition, player);
					this.echo = one == null ? null : one.getUUID();
					return;
				}
			}
		}
	}

	void beaten(final ServerLevel level) {
		this.echo = null;
		this.quietTill = level.getGameTime() + 12000L;
		this.setChanged();
		// (1.33.1: the Swarm Compass of whoever was there looks for the next one)
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(this.worldPosition)) < 48.0 * 48.0) {
				nanotechbody.gadget.SwarmSense.pass(player, level, this.worldPosition);
			}
		}
	}

	void left(final ServerLevel level) {
		this.echo = null;
		this.quietTill = level.getGameTime() + 100L;
	}

	public void callAgain() {
		this.quietTill = 0L;
	}

	public long quietTill() {
		return this.quietTill;
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("Kind", this.kind);
		output.putInt("Stage", this.stage);
		output.putInt("At", this.at);
		output.putLong("QuietTill", this.quietTill);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.kind = input.getIntOr("Kind", 0);
		this.stage = Math.floorMod(input.getIntOr("Stage", 0), 4);
		this.at = input.getIntOr("At", 0);
		this.quietTill = input.getLongOr("QuietTill", 0L);
	}
}
