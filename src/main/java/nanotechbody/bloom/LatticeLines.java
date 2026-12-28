package nanotechbody.bloom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2LongMap.Entry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import nanotechbody.NanoSounds;
import nanotechbody.Versions;
import nanotechbody.form.NanoAttachments;
import nanotechbody.seed.SeedServer;
import nanotechbody.world.Gateways;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import org.jspecify.annotations.Nullable;

public final class LatticeLines {
	public static final int MOST = 256;
	private static final int AFTER = 2;
	private static final int MOST_WORK = 512;
	private static final int LEAST_PUNCH = 200;
	private static final Direction[] SIDES = Direction.values();
	public static final AttachmentType<LatticeLines.Charges> CHARGES = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath("nanotechbody", "lattice_charges"),
		builder -> builder.initializer(LatticeLines.Charges::new).persistent(LatticeLines.Charges.CODEC)
	);
	private static final Map<Level, LatticeLines.Here> HERE = new WeakHashMap<>();

	private LatticeLines() {
	}

	public static void init() {
	}

	private static LatticeLines.Here here(final ServerLevel level) {
		return HERE.computeIfAbsent(level, l -> new LatticeLines.Here());
	}

	private static boolean lattice(final BlockState state) {
		return state.getBlock() instanceof LatticeBlock;
	}

	public static List<BlockPos> line(final Level level, final BlockPos from) {
		List<BlockPos> line = new ArrayList<>();
		if (!lattice(level.getBlockState(from))) {
			return line;
		}

		LongOpenHashSet seen = new LongOpenHashSet();
		seen.add(from.asLong());
		line.add(from.immutable());

		for (int k = 0; k < line.size() && line.size() < 256; k++) {
			BlockPos at = line.get(k);
			LatticeColor color = level.getBlockState(at).getValue(LatticeBlock.COLOR);

			for (Direction side : SIDES) {
				BlockPos next = at.relative(side);
				if (level.isLoaded(next)) {
					BlockState there = level.getBlockState(next);
					if (lattice(there)) {
						if (there.getValue(LatticeBlock.COLOR) != color) {
							continue;
						}
					} else {
						next = level instanceof ServerLevel server ? LatticeStrand.over(server, next, side) : null;
						if (next == null || !level.isLoaded(next) || !lattice(level.getBlockState(next))) {
							continue;
						}
					}

					if (seen.add(next.asLong())) {
						line.add(next);
						if (line.size() >= 256) {
							break;
						}
					}
				}
			}
		}

		return line;
	}

	public static void stir(final ServerLevel level, final BlockPos pos) {
		LatticeLines.Here here = here(level);
		if (here.busy != null && here.busy.contains(pos.asLong())) {
			here.again = true;
		} else {
			here.stirred.add(pos.asLong());
		}
	}

	static void gone(final ServerLevel level, final BlockPos pos, final BlockState was) {
		LatticeLines.Charges charges = (LatticeLines.Charges)level.getAttached(CHARGES);
		if (charges != null && charges.until.containsKey(pos.asLong())) {
			charges.until.remove(pos.asLong());
			level.setAttached(CHARGES, charges);
		}

		for (Direction side : SIDES) {
			stir(level, pos.relative(side));
		}
	}

	static void update(final ServerLevel level, final BlockPos from) {
		LatticeLines.Here here = here(level);
		List<BlockPos> line = line(level, from);
		if (!line.isEmpty() && here.busy == null) {
			long time = level.getGameTime();
			LongOpenHashSet in = new LongOpenHashSet(line.size() * 2);
			int[] before = new int[line.size()];
			int now = 0;
			boolean full = false;

			for (int k = 0; k < before.length; k++) {
				BlockPos p = line.get(k);
				BlockState state = level.getBlockState(p);
				before[k] = state.getValue(LatticeBlock.POWER);
				in.add(p.asLong());
				here.stirred.remove(p.asLong());
				full |= state.getValue(LatticeBlock.CHARGED) || here.held.get(p.asLong()) > time;
				if (here.touched.get(p.asLong()) <= time) {
					now = Math.max(now, state.getValue(LatticeBlock.POWER));
				}
			}

			here.busy = in;
			int power = now;
			here.again = false;

			try {
				for (int look = 0; look < 4; look++) {
					here.again = false;
					power = full ? 15 : comesIn(level, here, line, in, now, time);
					List<BlockPos> changed = give(level, here, line, power, time);
					if (changed.isEmpty()) {
						break;
					}

					changed.forEach(p -> tellDust(level, p));
					if (!here.again) {
						break;
					}

					now = power;
				}

				here.again = false;

				for (int k = 0; k < before.length; k++) {
					BlockState state = level.getBlockState(line.get(k));
					if (lattice(state) && state.getValue(LatticeBlock.POWER) != before[k]) {
						level.updateNeighborsAt(line.get(k), Bloom.LATTICE);
					}
				}
			} finally {
				here.busy = null;
			}

			if (here.again) {
				here.again = false;
				stir(level, line.get(0));
			}

			LatticeStrand.look(level, line);
			SeedServer.byLattice(level, line, power > 0);
			Gateways.line(level, from, line, before);
		}
	}

	private static void tellDust(final ServerLevel level, final BlockPos pos) {
		for (Direction side : SIDES) {
			BlockPos at = pos.relative(side);
			if (level.getBlockState(at).is(Blocks.REDSTONE_WIRE)) {
				Versions.tell(level, at, Bloom.LATTICE, pos);
			}
		}
	}

	private static List<BlockPos> give(final ServerLevel level, final LatticeLines.Here here, final List<BlockPos> line, final int power, final long time) {
		List<BlockPos> changed = new ArrayList<>();

		for (BlockPos p : line) {
			BlockState state = level.getBlockState(p);
			int want = here.touched.get(p.asLong()) > time ? 15 : power;
			if (lattice(state) && state.getValue(LatticeBlock.POWER) != want) {
				level.setBlock(p, state.setValue(LatticeBlock.POWER, want), 2);
				changed.add(p);
			}
		}

		return changed;
	}

	private static int comesIn(final ServerLevel level, final LatticeLines.Here here, final List<BlockPos> line, final LongOpenHashSet in, final int now, final long time) {
		int most = 0;

		for (BlockPos p : line) {
			boolean stoodOn = here.touched.get(p.asLong()) > time;

			for (Direction side : SIDES) {
				BlockPos n = p.relative(side);
				if (!in.contains(n.asLong()) && level.isLoaded(n)) {
					most = Math.max(most, from(level, n, side, stoodOn ? 15 : now));
					if (most >= 15) {
						return 15;
					}
				}
			}
		}

		return most;
	}

	static int from(final ServerLevel level, final BlockPos n, final Direction side, final int now) {
		BlockState state = level.getBlockState(n);
		if (!state.isAir() && !lattice(state)) {
			int gives = dust(state, state.getSignal(level, n, side), now);
			if (gives < 15 && state.isRedstoneConductor(level, n)) {
				int most = gives;

				for (Direction to : SIDES) {
					BlockPos into = n.relative(to);
					BlockState other = level.getBlockState(into);
					most = Math.max(most, dust(other, other.getDirectSignal(level, into, to), now));
				}

				return most;
			} else {
				return gives;
			}
		} else {
			return 0;
		}
	}

	private static int dust(final BlockState state, final int gives, final int now) {
		return !state.is(Blocks.REDSTONE_WIRE) ? gives : (gives > now ? gives - 1 : 0);
	}

	public static void charge(final ServerLevel level, final BlockPos pos, final int ticks) {
		BlockState state = level.getBlockState(pos);
		if (lattice(state)) {
			LatticeLines.Charges charges = (LatticeLines.Charges)level.getAttachedOrCreate(CHARGES);
			long until = level.getGameTime() + ticks;
			if (charges.until.get(pos.asLong()) < until) {
				charges.until.put(pos.asLong(), until);
				level.setAttached(CHARGES, charges);
			}

			if (!state.getValue(LatticeBlock.CHARGED)) {
				level.setBlock(pos, state.setValue(LatticeBlock.CHARGED, true), 3);
			}

			stir(level, pos);
		}
	}

	public static void hold(final ServerLevel level, final BlockPos pos, final int ticks) {
		LatticeLines.Here here = here(level);
		boolean was = here.held.get(pos.asLong()) > level.getGameTime();
		here.held.put(pos.asLong(), level.getGameTime() + ticks);
		if (!was) {
			stir(level, pos);
		}
	}

	public static boolean punched(final ServerPlayer player, final float power) {
		BlockPos at = lookedAt(player);
		if (at == null) {
			return false;
		}

		ServerLevel level = player.level();
		int ticks = Math.max(200, Math.round(1200.0F * power));

		for (BlockPos p : line(level, at)) {
			charge(level, p, ticks + level.getRandom().nextInt(20));
		}

		level.playSound(null, at, NanoSounds.LATTICE_CHARGE, SoundSource.BLOCKS, 0.8F + 0.8F * power, 1.15F);
		return true;
	}

	public static @Nullable BlockPos lookedAt(final Player player) {
		HitResult hit = player.pick(player.blockInteractionRange(), 1.0F, false);
		return hit instanceof BlockHitResult block && hit.getType() == Type.BLOCK && lattice(player.level().getBlockState(block.getBlockPos()))
			? block.getBlockPos()
			: null;
	}

	static boolean dye(final ServerLevel level, final BlockPos pos, final BlockState state, final LatticeColor color) {
		if (state.getValue(LatticeBlock.COLOR) != color) {
			paint(level, pos, color);
			return true;
		}

		LongOpenHashSet done = new LongOpenHashSet();
		List<BlockPos> all = new ArrayList<>();

		for (BlockPos p : line(level, pos)) {
			for (Direction side : SIDES) {
				BlockPos n = p.relative(side);
				if (lattice(level.getBlockState(n)) && level.getBlockState(n).getValue(LatticeBlock.COLOR) != color && !done.contains(n.asLong())) {
					for (BlockPos q : line(level, n)) {
						if (done.add(q.asLong()) && all.size() < 256) {
							all.add(q);
						}
					}
				}
			}
		}

		all.forEach(px -> paint(level, px, color));
		return !all.isEmpty();
	}

	private static void paint(final ServerLevel level, final BlockPos pos, final LatticeColor color) {
		level.setBlock(pos, level.getBlockState(pos).setValue(LatticeBlock.COLOR, color), 2);
		stir(level, pos);

		for (Direction side : SIDES) {
			stir(level, pos.relative(side));
		}
	}

	public static void under(final ServerPlayer player) {
		if (!player.isSpectator() && NanoAttachments.get(player).absorbed()) {
			ServerLevel level = player.level();
			if (player.onGround()) {
				touch(level, BlockPos.containing(player.getX(), player.getY() - 0.05, player.getZ()));
			}

			AABB box = player.getBoundingBox().deflate(0.02);

			for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
				touch(level, p);
			}
		}
	}

	private static void touch(final ServerLevel level, final BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (lattice(state)) {
			here(level).touched.put(pos.asLong(), level.getGameTime() + 2L + 1L);
			if (state.getValue(LatticeBlock.POWER) != 15) {
				BlockPos at = pos.immutable();
				level.setBlock(at, state.setValue(LatticeBlock.POWER, 15), 2);
				level.updateNeighborsAt(at, Bloom.LATTICE);
			}
		}
	}

	public static void tick(final ServerLevel level) {
		long time = level.getGameTime();
		LatticeLines.Here here = HERE.get(level);
		if (here != null) {
			over(level, here.touched, time);
			over(level, here.held, time);

			for (int k = 0; !here.stirred.isEmpty(); k++) {
				BlockPos at = BlockPos.of(here.stirred.removeFirstLong());
				if (k < 512 && level.isLoaded(at)) {
					update(level, at);
				} else if (k >= 512) {
					here.stirred.clear();
				}
			}
		}

		if (time % 20L == 0L) {
			LatticeLines.Charges charges = (LatticeLines.Charges)level.getAttached(CHARGES);
			if (charges != null && !charges.until.isEmpty()) {
				boolean any = false;

				for (long pos : charges.until.keySet().toLongArray()) {
					BlockPos at = BlockPos.of(pos);
					if (charges.until.get(pos) <= time && level.isLoaded(at)) {
						charges.until.remove(pos);
						any = true;
						BlockState state = level.getBlockState(at);
						if (lattice(state) && state.getValue(LatticeBlock.CHARGED)) {
							level.setBlock(at, state.setValue(LatticeBlock.CHARGED, false), 3);
							stir(level, at);
							if (level.getRandom().nextInt(6) == 0) {
								level.playSound(null, at, NanoSounds.LATTICE_FADE, SoundSource.BLOCKS, 0.5F, 0.9F + level.getRandom().nextFloat() * 0.2F);
							}
						}
					}
				}

				if (any) {
					level.setAttached(CHARGES, charges);
				}
			}
		}
	}

	private static void over(final ServerLevel level, final Long2LongOpenHashMap until, final long time) {
		if (!until.isEmpty()) {
			for (long pos : until.keySet().toLongArray()) {
				if (until.get(pos) <= time) {
					until.remove(pos);
					BlockPos at = BlockPos.of(pos);
					BlockState state = level.isLoaded(at) ? level.getBlockState(at) : Blocks.AIR.defaultBlockState();
					if (lattice(state)) {
						update(level, at);
					}
				}
			}
		}
	}

	public static void loaded(final ServerLevel level, final LevelChunk chunk) {
		LevelChunkSection[] sections = chunk.getSections();

		for (int k = 0; k < sections.length; k++) {
			if (!sections[k].hasOnlyAir() && sections[k].maybeHas(s -> carries(s) || s.getBlock() instanceof LightningRodBlock)) {
				int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(k));

				for (BlockPos p : BlockPos.betweenClosed(
					chunk.getPos().getMinBlockX(), bottom, chunk.getPos().getMinBlockZ(), chunk.getPos().getMaxBlockX(), bottom + 15, chunk.getPos().getMaxBlockZ()
				)) {
					BlockState state = chunk.getBlockState(p);
					if (state.getBlock() instanceof LightningRodBlock) {
						stirLater(level, p.relative(state.getValue(BlockStateProperties.FACING).getOpposite()));
					} else if (carries(state)) {
						stirLater(level, p.immutable());
						if (state.getValue(LatticeBlock.CHARGED)) {
							LatticeLines.Charges charges = (LatticeLines.Charges)level.getAttachedOrCreate(CHARGES);
							charges.until.putIfAbsent(p.asLong(), level.getGameTime() + 40L);
						}
					}
				}
			}
		}
	}

	private static void stirLater(final ServerLevel level, final BlockPos pos) {
		if (level.isLoaded(pos) && lattice(level.getBlockState(pos))) {
			stir(level, pos);
		}
	}

	private static boolean carries(final BlockState state) {
		return lattice(state) && (state.getValue(LatticeBlock.POWER) > 0 || state.getValue(LatticeBlock.CHARGED));
	}

	public static final class Charges {
		static final Codec<LatticeLines.Charges> CODEC = LatticeLines.Charges.One.CODEC.listOf().xmap(LatticeLines.Charges::of, LatticeLines.Charges::all);
		final Long2LongOpenHashMap until = new Long2LongOpenHashMap();

		private static LatticeLines.Charges of(final List<LatticeLines.Charges.One> all) {
			LatticeLines.Charges charges = new LatticeLines.Charges();
			all.forEach(one -> charges.until.put(one.pos(), one.until()));
			return charges;
		}

		private List<LatticeLines.Charges.One> all() {
			List<LatticeLines.Charges.One> out = new ArrayList<>(this.until.size());

			for (Entry one : this.until.long2LongEntrySet()) {
				out.add(new LatticeLines.Charges.One(one.getLongKey(), one.getLongValue()));
			}

			return out;
		}

		private record One(long pos, long until) {
			static final Codec<LatticeLines.Charges.One> CODEC = RecordCodecBuilder.create(
				i -> i.group(
						Codec.LONG.fieldOf("pos").forGetter(LatticeLines.Charges.One::pos), Codec.LONG.fieldOf("until").forGetter(LatticeLines.Charges.One::until)
					)
					.apply(i, LatticeLines.Charges.One::new)
			);
		}
	}

	private static final class Here {
		final Long2LongOpenHashMap touched = new Long2LongOpenHashMap();
		final Long2LongOpenHashMap held = new Long2LongOpenHashMap();
		@Nullable LongOpenHashSet busy;
		boolean again;
		final LongLinkedOpenHashSet stirred = new LongLinkedOpenHashSet();
	}
}
