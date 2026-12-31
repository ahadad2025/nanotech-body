package nanotechbody.burnt;

import java.util.List;
import nanotechbody.Versions;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.SuitEnchants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class HeatHand {
	public static final float COST = 3.0F;

	private HeatHand() {
	}

	public static boolean has(final Player player) {
		return NanoAttachments.get(player).absorbed() && !Inside.of(player).get(InsideKind.HEAT).isEmpty();
	}

	public static boolean on(final Player player) {
		return has(player) && NanoAttachments.get(player).feature(4398046511104L);
	}

	/** What's dropping right now is Silk Touch's doing, and already what the coil would make (stone, deepslate): it isn't smelted again. */
	private static boolean done;

	/** (The block is dug: the coil is back at work.) */
	public static void forget() {
		done = false;
	}

	/**
	 * Silk Touch and the coil together, on the same hand: the tool a block's drops are worked out with. The coil goes first:
	 * what it can smelt comes out as if you had dug it without Silk Touch, so an ore gives all it has, and so does what the
	 * furnace would only get out of its ore again (coal, diamonds, redstone). Stone and deepslate drop themselves, which is
	 * just what the coil would make of their cobble, for free. And what it can't do anything with (glass, grass, ice, a nether
	 * gold ore's nuggets) is Silk Touch's as always. Without the energy to smelt, too.
	 */
	public static ItemStack first(final ServerPlayer player, final ServerLevel level, final BlockPos pos, final BlockState state,
		final @Nullable BlockEntity blockEntity, final ItemStack tool, final @Nullable ItemStack copied) {
		done = false;
		if (!on(player) || !SuitEnchants.silky(tool) || EnergyRules.fair(player) && NanoAttachments.energy(player) < COST) {
			return tool;
		}
		final ItemStack plain = SuitEnchants.onHand(player, copied, false);
		final List<ItemStack> loose = Block.getDrops(state, level, pos, blockEntity, player, plain);
		final List<ItemStack> kept = Block.getDrops(state, level, pos, blockEntity, player, tool);
		boolean smelts = false;
		for (ItemStack one : loose) {
			final Versions.Smelted made = Versions.smelted(level, one);
			if (made != null) {
				smelts = true;
				for (ItemStack itself : kept) {
					if (itself.is(made.result().getItem())) {
						done = true;
						return tool;
					}
				}
			}
		}
		if (smelts) {
			return plain;
		}
		for (ItemStack itself : kept) {
			final Versions.Smelted made = Versions.smelted(level, itself);
			if (made != null) {
				for (ItemStack one : loose) {
					if (one.is(made.result().getItem())) {
						return plain;
					}
				}
			}
		}
		return tool;
	}

	public static ItemStack smelt(final ServerPlayer player, final ServerLevel level, final ItemStack stack, final Vec3 at) {
		if (!done && !stack.isEmpty() && on(player)) {
			Versions.Smelted one = Versions.smelted(level, stack);
			if (one == null) {
				return stack;
			}

			int many = stack.getCount();
			if (EnergyRules.fair(player)) {
				many = (int)Math.min(many, NanoAttachments.energy(player) / 3.0F);
				if (many <= 0) {
					return stack;
				}

				NanoAttachments.setEnergy(player, NanoAttachments.energy(player) - many * 3.0F);
			}

			int made = many * one.result().getCount();
			ItemStack out = one.result().copyWithCount(Math.min(made, one.result().getMaxStackSize()));
			if (many < stack.getCount()) {
				Block.popResource(level, BlockPos.containing(at), stack.copyWithCount(stack.getCount() - many));
			}

			float xp = one.experience() * many;
			int whole = Mth.floor(xp) + (level.getRandom().nextFloat() < Mth.frac(xp) ? 1 : 0);
			if (whole > 0) {
				ExperienceOrb.award(level, at, whole);
			}

			level.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 6, 0.22, 0.22, 0.22, 0.01);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.PLAYERS, 0.7F, 1.3F);
			return out;
		} else {
			return stack;
		}
	}
}
