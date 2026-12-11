package nanotechbody;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** The few things this game version (26.4) names its own way; the 26.3 build has its own copy of this file. */
public final class Versions {
	private Versions() {
	}

	/** The sound of hitting this block (digging at it), if it has one. */
	public static @Nullable SoundEvent hitSound(final ServerLevel level, final BlockState state) {
		return state.getSounds(level).hitSound().map(Holder::value).orElse(null);
	}

	/** An item's properties, made a spawn egg for this kind of creature. */
	/** What a spawn egg hatches (the game moved where it says between versions). */
	public static net.minecraft.world.entity.@Nullable EntityType<?> eggType(final net.minecraft.world.item.ItemStack stack) {
		return net.minecraft.world.item.component.TypedEntityData.getType(stack);
	}

	public static net.minecraft.world.item.Item.Properties spawnEgg(final net.minecraft.world.item.Item.Properties properties,
		final net.minecraft.world.entity.EntityType<?> type) {
		return properties.spawns(type);
	}

	/** Is this a cold thing thrown (a snowball, or a Frostbite's ice ball)? */
	public static boolean coldProjectile(final net.minecraft.world.entity.projectile.Projectile projectile) {
		return projectile.getType() == net.minecraft.world.entity.EntityTypes.SNOWBALL || projectile.getType() == net.minecraft.world.entity.EntityTypes.ICE_BALL;
	}

	/** Is this creature freezing (a Frostbite's touch)? */
	public static boolean freezing(final net.minecraft.world.entity.LivingEntity entity) {
		return entity.hasEffect(net.minecraft.world.effect.MobEffects.FREEZING);
	}

	/** Does this version have the Frostbite (its ice balls and freezing touch are cold too: see ChillRules)? */
	public static final boolean FROSTBITE = true;
}
