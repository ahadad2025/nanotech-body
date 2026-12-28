package nanotechbody.burnt;

import nanotechbody.Versions;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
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
import net.minecraft.world.phys.Vec3;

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

	public static ItemStack smelt(final ServerPlayer player, final ServerLevel level, final ItemStack stack, final Vec3 at) {
		if (!stack.isEmpty() && on(player)) {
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
