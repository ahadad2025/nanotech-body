package nanotechbody.bloom;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jspecify.annotations.Nullable;

/**
 * (1.32.0) Whether someone placed one of the Bloom's glowing blocks, or it grew there (or came with the world): the block
 * remembers it, as the game's leaves do (their "persistent"). It looks and works the same either way; what it changes is
 * whether its light keeps monsters away in the Bloom (see BloomLight).
 */
public final class Placed {
	private Placed() {
	}

	public static final BooleanProperty PLACED = BooleanProperty.create("placed");

	/** For a block's getStateForPlacement: what it would be, marked as placed if a player's placing it. */
	static @Nullable BlockState by(final @Nullable BlockState state, final BlockPlaceContext context) {
		return state == null ? null : state.setValue(PLACED, context.getPlayer() != null);
	}

	/** Did someone place this (always no for a block that doesn't keep track)? */
	public static boolean is(final BlockState state) {
		return state.hasProperty(PLACED) && state.getValue(PLACED);
	}

	/** This block as someone sets it down (with Seed Nanites, say: a block lifted out of the world and put somewhere else). */
	public static BlockState set(final BlockState state) {
		return state.hasProperty(PLACED) ? state.setValue(PLACED, true) : state;
	}
}
