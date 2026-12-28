package nanotechbody;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure.GenerationContext;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import org.jspecify.annotations.Nullable;

/** The few things this game version (26.4) names its own way; the 26.3 build has its own copy of this file. */
public final class Versions {
	private Versions() {
	}

	/** The sound of hitting this block (digging at it), if it has one. */
	public static @Nullable SoundEvent hitSound(final ServerLevel level, final BlockState state) {
		return state.getSounds(level).hitSound().map(Holder::value).orElse(null);
	}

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

	public static void tell(final ServerLevel level, final BlockPos pos, final Block by, final BlockPos from) {
		level.neighborChanged(pos, by, null);
	}

	public static boolean waterBottle(final Projectile projectile) {
		return projectile instanceof AbstractThrownPotion;
	}

	public static Versions.@Nullable Smelted smelted(final ServerLevel level, final ItemStack stack) {
		return smelted(level, stack, RecipeType.SMELTING);
	}

	public static Versions.@Nullable Smelted smelted(final ServerLevel level, final ItemStack stack, final RecipeType<? extends AbstractCookingRecipe> type) {
		SingleRecipeInput input = new SingleRecipeInput(stack);
		Optional<? extends RecipeHolder<? extends AbstractCookingRecipe>> recipe = level.recipeAccess().getRecipeFor(type, input, level);
		if (recipe.isEmpty()) {
			return null;
		}

		ItemStack made = recipe.get().value().assemble(input);
		return made.isEmpty() ? null : new Versions.Smelted(made, recipe.get().value().experience());
	}

	public static Properties asFuel(final Properties properties, final int ticks) {
		return properties.cookingFuel(ContextIntProviders.COOKING_TIME_COAL);
	}

	public static void burns(final Item item, final int ticks) {
	}

	public static int floorBelow(final GenerationContext context, final int x, final int z, final int from, final int room) {
		NoiseColumn column = context.chunkGenerator().getBaseColumn(x, z, context.heightAccessor(), context.randomState());
		int free = 0;

		for (int y = from; y > 5; y--) {
			// (from 26.4 on, a column has no block at all where the ground is solid)
			if (column.isEmpty(y)) {
				free++;
			} else {
				if (free >= room && column.isSolid(y)) {
					return y + 1;
				}

				free = 0;
			}
		}

		return -1;
	}

	/** Bars you can see (and a swarm can fly) between; not a pane of glass. */
	public static boolean bars(final BlockState state) {
		return state.is(net.minecraft.tags.BlockTags.BARS);
	}

	/** Opens the portal this empty block is in, if its frame is whole. */
	public static boolean openGate(final ServerLevel level, final BlockPos in, final net.minecraft.core.Direction.Axis axis) {
		return net.minecraft.world.level.portal.PortalShape.findEmptyPortalShape(level, in, axis).map(shape -> {
			shape.createPortalBlocks(level);
			return true;
		}).orElse(false);
	}

	/** How far this creature is with its swing (0 to 1), or less than 0 if it isn't swinging. */
	public static float swinging(final LivingEntity who) {
		return who.isSwinging() ? who.getSwingAnimation(1.0F) : -1.0F;
	}

	public static void swing(final LivingEntity who) {
		who.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
	}

	public record Smelted(ItemStack result, float experience) {
	}

	/** Does this version have the Frostbite (its ice balls and freezing touch are cold too: see ChillRules)? */
	public static final boolean FROSTBITE = true;
}
