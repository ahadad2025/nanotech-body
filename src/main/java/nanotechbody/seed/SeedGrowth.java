package nanotechbody.seed;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.NanoSounds;
import nanotechbody.NanotechBody;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Seed Nanites on a crop (1.15.0, design 39): on one that's still growing (wheat, carrots, potatoes, beetroot, melon and
 * pumpkin stems, sweet berries, saplings), it grows a stage at once, and the patch around it (the 3 by 3) grows a stage
 * over the next 10 seconds, each plant with a cyan shimmer through its leaves. One Seed Nanite for the lot. A fully grown
 * crop is seeded the way any block is. Like the other gadgets, it works without nanites in you. (Bone meal stays the
 * cheap way: this costs copper, iron and redstone, so it's a treat.)
 */
public final class SeedGrowth {
	private SeedGrowth() {
	}

	/** How long the patch around takes to come along (ticks). */
	public static final int PATCH_TICKS = 200;

	/** A plant in the patch, waiting for its turn. */
	private record Pending(ResourceKey<Level> dimension, BlockPos pos, long at) {
	}

	private static final List<Pending> PENDING = new ArrayList<>();

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(SeedGrowth::tick);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> PENDING.clear());
	}

	/** Is this a plant that's still growing, the kind Seed Nanites can bring on? */
	public static boolean growing(final BlockState state) {
		final Block block = state.getBlock();
		if (block instanceof CropBlock crop) {
			return !crop.isMaxAge(state);
		}
		if (block instanceof StemBlock) {
			return state.getValue(StemBlock.AGE) < StemBlock.MAX_AGE;
		}
		if (block instanceof SweetBerryBushBlock) {
			return state.getValue(SweetBerryBushBlock.AGE) < SweetBerryBushBlock.MAX_AGE;
		}
		return block instanceof SaplingBlock;
	}

	/** A Seed Nanite used on a growing plant: it grows a stage now, the patch around it over the next 10 seconds. */
	public static InteractionResult use(final ServerPlayer player, final BlockPos pos, final ItemStack stack) {
		final ServerLevel level = player.level();
		if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, Direction.UP, stack)) {
			return InteractionResult.FAIL;
		}
		final BlockState state = level.getBlockState(pos);
		if (!growing(state)) {
			return InteractionResult.PASS;
		}
		grow(level, pos, state, level.getRandom());
		level.playSound(null, pos, NanoSounds.ABSORB_SMALL, SoundSource.BLOCKS, 0.4F, 0.9F + level.getRandom().nextFloat() * 0.2F);
		int patch = 0;
		final long now = level.getGameTime();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				final BlockPos near = pos.offset(dx, 0, dz);
				if ((dx != 0 || dz != 0) && growing(level.getBlockState(near)) && level.mayInteract(player, near)) {
					PENDING.add(new Pending(level.dimension(), near.immutable(), now + 10 + level.getRandom().nextInt(PATCH_TICKS - 10)));
					patch++;
				}
			}
		}
		stack.consume(1, player);
		NanotechBody.event("[nanotech] {} grew {} at {} with seed nanites ({} more around it)", player.getName().getString(),
			state.getBlock().getName().getString(), pos.toShortString(), patch);
		return InteractionResult.SUCCESS;
	}

	/** One stage on (a sapling: its next step toward a tree), with the shimmer. */
	private static void grow(final ServerLevel level, final BlockPos pos, final BlockState state, final RandomSource random) {
		final Block block = state.getBlock();
		if (block instanceof CropBlock crop) {
			level.setBlock(pos, crop.getStateForAge(Math.min(crop.getMaxAge(), crop.getAge(state) + 1)), Block.UPDATE_CLIENTS);
		} else if (block instanceof StemBlock) {
			level.setBlock(pos, state.setValue(StemBlock.AGE, Math.min(StemBlock.MAX_AGE, state.getValue(StemBlock.AGE) + 1)), Block.UPDATE_CLIENTS);
		} else if (block instanceof SweetBerryBushBlock) {
			level.setBlock(pos, state.setValue(SweetBerryBushBlock.AGE, Math.min(SweetBerryBushBlock.MAX_AGE, state.getValue(SweetBerryBushBlock.AGE) + 1)),
				Block.UPDATE_CLIENTS);
		} else if (block instanceof SaplingBlock sapling) {
			sapling.advanceTree(level, pos, state, random);
		}
		SeedServer.effect(level, pos, SeedPayloads.Effect.GROWN, Block.getId(state));
	}

	private static void tick(final MinecraftServer server) {
		if (PENDING.isEmpty()) {
			return;
		}
		for (int i = PENDING.size() - 1; i >= 0; i--) {
			final Pending pending = PENDING.get(i);
			final ServerLevel level = server.getLevel(pending.dimension());
			if (level == null) {
				PENDING.remove(i);
				continue;
			}
			if (level.getGameTime() < pending.at()) {
				continue;
			}
			PENDING.remove(i);
			if (!level.isLoaded(pending.pos())) {
				continue;
			}
			final BlockState state = level.getBlockState(pending.pos());
			if (growing(state)) {
				grow(level, pending.pos(), state, level.getRandom());
				level.playSound(null, pending.pos(), NanoSounds.ABSORB_SMALL, SoundSource.BLOCKS, 0.2F, 0.9F + level.getRandom().nextFloat() * 0.2F);
			}
		}
	}

	/** (For tests) how many plants in patches are still waiting. */
	public static int waiting() {
		return PENDING.size();
	}

}
