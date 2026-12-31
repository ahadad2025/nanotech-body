package nanotechbody.form;

import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.Lurker;
import nanotechbody.burnt.Burnt;
import nanotechbody.burnt.Cinder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/**
 * (1.33.3) A disguise is a perfect copy, so whatever says what you're pointing at has to be fooled by it, too: the suit's visor, the zoom, the sky
 * view, and other mods' boxes and maps (Jade, Xaero's radar: those leave out what's "invisible to" you, see DisguiseMixin). A scan still finds you.
 */
public final class Disguise {
	private Disguise() {
	}

	/** Is this somebody or something that isn't what it looks like to this viewer? (A spectator sees everything, and you know yourself.) */
	public static boolean fools(final Entity entity, final @Nullable Player viewer) {
		if (entity == viewer || viewer != null && viewer.isSpectator()) {
			return false;
		}
		if (Lurker.disguised(entity)) {
			return true;
		}
		if (!(entity instanceof Player player)) {
			return false;
		}
		final NanoState state = NanoAttachments.get(player);
		return state.form() == NanoForm.BLOCK || state.form() == NanoForm.MOB && state.mob().isPresent() || ChameleonRules.blending(player);
	}

	/** What it passes for: the block's name, or the creature's. Null: nothing at all (blended in, you see what's behind them). */
	public static @Nullable Component passesFor(final Entity entity) {
		if (Lurker.disguised(entity)) {
			return (entity instanceof Cinder ? Burnt.SLAG_LUMP : Bloom.BLOOM_MOSS).getName();
		}
		if (entity instanceof Player player) {
			final NanoState state = NanoAttachments.get(player);
			if (state.form() == NanoForm.BLOCK) {
				return state.block().getBlock().getName();
			}
			if (state.form() == NanoForm.MOB && state.mob().isPresent()) {
				return state.mob().get().name().orElse(state.mob().get().type().getDescription());
			}
		}
		return null;
	}

	/** The creature it passes for (null: none, or no disguise). */
	private static @Nullable EntityType<?> creature(final Entity entity) {
		return entity instanceof Player player && NanoAttachments.get(player).form() == NanoForm.MOB
			? NanoAttachments.get(player).mob().map(MobCopy::type).orElse(null) : null;
	}

	/** Does it pass for a creature (not a block)? */
	public static boolean asCreature(final Entity entity) {
		return creature(entity) != null;
	}

	/** ... for a monster? */
	public static boolean asMonster(final Entity entity) {
		final EntityType<?> type = creature(entity);
		return type != null && type.getCategory() == MobCategory.MONSTER;
	}

	/** The health of the creature it passes for: all of it, as theirs would give them away (0: not a creature). */
	@SuppressWarnings("unchecked")
	public static float healthFor(final Entity entity) {
		final EntityType<?> type = creature(entity);
		return type != null && DefaultAttributes.hasSupplier(type)
			? (float) DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type).getValue(Attributes.MAX_HEALTH) : 0.0F;
	}

	/** What to call it in front of this viewer. */
	public static Component name(final Entity entity, final @Nullable Player viewer) {
		final Component passes = fools(entity, viewer) ? passesFor(entity) : null;
		return passes != null ? passes : entity.getDisplayName();
	}
}
