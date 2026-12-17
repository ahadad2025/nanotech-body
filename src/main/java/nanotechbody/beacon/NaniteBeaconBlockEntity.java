package nanotechbody.beacon;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.NanoSounds;
import nanotechbody.base.NaniteBeacons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BeaconBeamBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BeaconBeamOwner;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * A Nanite Beacon's block entity (1.19.5). Like a beacon's, it follows its beam up through the world (stained glass
 * tints it) and counts its pyramid every 4 seconds, on the server and on each game (the games draw from it). What it
 * gives is kept in the world's data (see NaniteBeacons), so its signal still goes out while it's far away and not
 * loaded. It also remembers when it was made, so each game can show it coming together.
 */
public class NaniteBeaconBlockEntity extends BlockEntity implements BeaconBeamOwner {
	/**
	 * How long the change from a beacon takes (ticks); when the beacon comes apart into cubes, when they've clicked back
	 * together as the Nanite Beacon, and when its beam bursts up.
	 */
	public static final int FORM_TICKS = 80;
	public static final int BREAK_AT = 24;
	public static final int CLICK_AT = 64;
	public static final int IGNITE_AT = 66;
	/** How long a placed one takes to click together, and when it has. */
	public static final int PLACE_TICKS = 24;
	public static final int PLACE_CLICK_AT = 20;
	/** How it was made: from a beacon (the whole change) or placed from its item. */
	public static final int FROM_BEACON = 0;
	public static final int PLACED = 1;

	private List<BeaconBeamOwner.Section> beamSections = new ArrayList<>();
	private List<BeaconBeamOwner.Section> checkingBeamSections = new ArrayList<>();
	private int levels;
	/** Counted its pyramid yet (it does on its first tick, so one just made shows its beam without waiting)? */
	private boolean counted;
	private int lastCheckY;
	/** When it started forming (game time), and how; -1: formed long ago. */
	private long formStart = -1L;
	private int formKind;
	/** Who made it from a beacon (an entity id, for the stream of seeds from their hand; -1 none). */
	private int maker = -1;
	/** What it gave, as it was taken out of the world (for its item). */
	private BeaconPowers kept;

	public NaniteBeaconBlockEntity(final BlockPos pos, final BlockState state) {
		super(NanoBeacon.ENTITY, pos, state);
	}

	/** Starts the look of it forming, and tells the games. */
	public void startForming(final long now, final int kind, final int makerId) {
		this.formStart = now;
		this.formKind = kind;
		this.maker = makerId;
		this.setChanged();
		if (this.level != null) {
			this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
		}
	}

	public long formStart() {
		return this.formStart;
	}

	public int formKind() {
		return this.formKind;
	}

	public int maker() {
		return this.maker;
	}

	public int formTicks() {
		return this.formKind == PLACED ? PLACE_TICKS : FORM_TICKS;
	}

	/** Still coming together (no beam, no signal yet)? */
	public boolean forming(final long now) {
		return this.formStart >= 0L && now - this.formStart < this.formTicks() && now >= this.formStart;
	}

	public int levels() {
		return this.levels;
	}

	@Override
	public List<BeaconBeamOwner.Section> getBeamSections() {
		return this.levels == 0 ? List.of() : this.beamSections;
	}

	public static void tick(final Level level, final BlockPos pos, final BlockState state, final NaniteBeaconBlockEntity entity) {
		final int x = pos.getX();
		final int y = pos.getY();
		final int z = pos.getZ();
		BlockPos checkPos;
		if (entity.lastCheckY < y) {
			checkPos = pos;
			entity.checkingBeamSections = new ArrayList<>();
			entity.lastCheckY = checkPos.getY() - 1;
		} else {
			checkPos = new BlockPos(x, entity.lastCheckY + 1, z);
		}
		BeaconBeamOwner.Section last = entity.checkingBeamSections.isEmpty() ? null
			: entity.checkingBeamSections.get(entity.checkingBeamSections.size() - 1);
		final int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
		for (int i = 0; i < 10 && checkPos.getY() <= top; i++) {
			final BlockState above = level.getBlockState(checkPos);
			if (above.getBlock() instanceof BeaconBeamBlock beamBlock) {
				final int color = beamBlock instanceof NaniteBeaconBlock ? NaniteBeaconBlock.COLOR : beamBlock.getColor().getTextureDiffuseColor();
				if (entity.checkingBeamSections.size() <= 1) {
					last = new BeaconBeamOwner.Section(color);
					entity.checkingBeamSections.add(last);
				} else if (last != null) {
					if (color == last.getColor()) {
						last.increaseHeight();
					} else {
						last = new BeaconBeamOwner.Section(ARGB.average(last.getColor(), color));
						entity.checkingBeamSections.add(last);
					}
				}
			} else {
				if (last == null || above.getLightDampening() >= 15 && !above.is(Blocks.BEDROCK)) {
					entity.checkingBeamSections.clear();
					entity.lastCheckY = top;
					break;
				}
				last.increaseHeight();
			}
			checkPos = checkPos.above();
			entity.lastCheckY++;
		}
		final int before = entity.levels;
		final long now = level.getGameTime();
		if (!entity.counted) {
			entity.counted = true;
			entity.levels = pyramid(level, x, y, z);
		}
		if (now % 80L == 0L) {
			if (!entity.beamSections.isEmpty()) {
				entity.levels = pyramid(level, x, y, z);
			}
			if (level instanceof ServerLevel server) {
				NaniteBeacons.seen(server, pos, entity.levels);
				if (entity.levels > 0 && !entity.beamSections.isEmpty() && !entity.forming(now)) {
					play(level, pos, NanoSounds.BEACON_HUM, 0.6F, 1.0F);
				}
			}
		}
		if (entity.lastCheckY >= top) {
			entity.lastCheckY = level.getMinY() - 1;
			final boolean was = before > 0;
			entity.beamSections = entity.checkingBeamSections;
			if (!level.isClientSide() && !entity.forming(now)) {
				final boolean is = entity.levels > 0;
				if (!was && is) {
					play(level, pos, NanoSounds.BEACON_ON, 1.0F, 1.0F);
				} else if (was && !is) {
					play(level, pos, NanoSounds.BEACON_OFF, 1.0F, 1.0F);
				}
			}
		}
		// coming together: which model shows when, and the sounds, in time with the look on every game
		if (level instanceof ServerLevel && entity.formStart >= 0L) {
			final long into = now - entity.formStart;
			if (into == 0L) {
				play(level, pos, entity.formKind == PLACED ? NanoSounds.BEACON_PLACE : NanoSounds.BEACON_TRANSFORM, 1.0F, 1.0F);
			}
			if (entity.formKind == FROM_BEACON) {
				if (into == BREAK_AT) {
					stage(level, pos, NaniteBeaconBlock.CUBES);
				} else if (into == CLICK_AT) {
					stage(level, pos, NaniteBeaconBlock.FORMED);
				} else if (into == IGNITE_AT) {
					play(level, pos, NanoSounds.BEACON_IGNITE, 1.6F, 1.0F);
				}
			} else if (into == PLACE_CLICK_AT) {
				stage(level, pos, NaniteBeaconBlock.FORMED);
			}
		}
		// (one caught half-made, as by a reload: finished)
		if (level instanceof ServerLevel && now % 20L == 7L && !entity.forming(now)
			&& state.getValue(NaniteBeaconBlock.STAGE) != NaniteBeaconBlock.FORMED) {
			stage(level, pos, NaniteBeaconBlock.FORMED);
		}
	}

	private static void stage(final Level level, final BlockPos pos, final int stage) {
		final BlockState now = level.getBlockState(pos);
		if (now.getBlock() instanceof NaniteBeaconBlock && now.getValue(NaniteBeaconBlock.STAGE) != stage) {
			level.setBlock(pos, now.setValue(NaniteBeaconBlock.STAGE, stage), Block.UPDATE_CLIENTS);
		}
	}

	private static void play(final Level level, final BlockPos pos, final SoundEvent sound, final float volume, final float pitch) {
		level.playSound(null, pos, sound, SoundSource.BLOCKS, volume, pitch);
	}

	/** How many full layers of beacon base blocks are under it (0 to 4), as for a beacon. */
	public static int pyramid(final Level level, final int x, final int y, final int z) {
		int levels = 0;
		for (int step = 1; step <= 4; levels = step++) {
			final int ly = y - step;
			if (ly < level.getMinY()) {
				break;
			}
			boolean ok = true;
			for (int lx = x - step; lx <= x + step && ok; lx++) {
				for (int lz = z - step; lz <= z + step; lz++) {
					if (!level.getBlockState(new BlockPos(lx, ly, lz)).is(BlockTags.BEACON_BASE_BLOCKS)) {
						ok = false;
						break;
					}
				}
			}
			if (!ok) {
				break;
			}
		}
		return levels;
	}

	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level instanceof ServerLevel server) {
			// (kept for its item: the drops are made just after it's taken out of the world's data)
			this.kept = NaniteBeacons.given(server, pos);
			NaniteBeacons.gone(server, pos);
		}
	}

	/** Breaking it: its item keeps what was paid for (read from the world's data). */
	@Override
	protected void collectImplicitComponents(final DataComponentMap.Builder components) {
		super.collectImplicitComponents(components);
		if (this.level instanceof ServerLevel server) {
			final BeaconPowers given = this.kept != null ? this.kept : NaniteBeacons.given(server, this.worldPosition);
			if (!given.isEmpty()) {
				components.set(NanoBeacon.POWERS, given);
			}
		}
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.putLong("form_start", this.formStart);
		output.putInt("form_kind", this.formKind);
		output.putInt("maker", this.maker);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.formStart = input.getLongOr("form_start", -1L);
		this.formKind = input.getIntOr("form_kind", 0);
		this.maker = input.getIntOr("maker", -1);
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public CompoundTag getUpdateTag(final net.minecraft.core.HolderLookup.Provider registries) {
		return this.saveCustomOnly(registries);
	}
}
