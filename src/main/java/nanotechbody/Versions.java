package nanotechbody;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** The few things this game version (26.3) names its own way; the 26.4 build has its own copy of this file. */
public final class Versions {
	private Versions() {
	}

	/** The sound of hitting this block (digging at it), if it has one. */
	public static @Nullable SoundEvent hitSound(final ServerLevel level, final BlockState state) {
		return state.getSoundType().getHitSound();
	}

	/** An item's properties, made a spawn egg for this kind of creature. */
	/** What a spawn egg hatches (the game moved where it says between versions). */
	public static net.minecraft.world.entity.@Nullable EntityType<?> eggType(final net.minecraft.world.item.ItemStack stack) {
		return net.minecraft.world.item.SpawnEggItem.getType(stack);
	}

	public static net.minecraft.world.item.Item.Properties spawnEgg(final net.minecraft.world.item.Item.Properties properties,
		final net.minecraft.world.entity.EntityType<?> type) {
		return properties.spawnEgg(type);
	}

	/** Is this a cold thing thrown (a snowball: 26.3 has no Frostbite and no ice balls)? */
	public static boolean coldProjectile(final net.minecraft.world.entity.projectile.Projectile projectile) {
		return projectile.getType() == net.minecraft.world.entity.EntityTypes.SNOWBALL;
	}

	/** Is this creature freezing (26.3 has no freezing touch: never)? */
	public static boolean freezing(final net.minecraft.world.entity.LivingEntity entity) {
		return false;
	}

	/** Does this version have the Frostbite (its ice balls and freezing touch are cold too: see ChillRules)? */
	public static final boolean FROSTBITE = false;
}
