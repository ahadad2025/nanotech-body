package nanotechbody.item;

import java.util.List;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ContainerComponent;

/**
 * Nanites taken out while they're chilled keep thawing, just far more slowly out of you. A chill is one thawing
 * progress: in you it goes at the usual speed (a whole chill, from a snowball, in two and a half seconds); out of you
 * the same whole chill would take three day-night cycles, counted at a speed set by where the Nanites item is. Out in
 * the world (a chest, the ground, anywhere outside your inventory) at the timer's own speed: three cycles, an hour of
 * play. In a bundle or a shulker box in your inventory, 1.2 times as fast (two and a half cycles); loose in your
 * inventory, twice as fast (a cycle and a half); in either hand, six times as fast (half a cycle). Taken out partly
 * thawed, they carry on from there; put back in before they're done, they carry on at the usual speed from wherever
 * they got to. So taking them out never gets rid of a chill.
 *
 * The timer is kept on the item (what's left, and when that was counted). The items in players' inventories are counted
 * every second; anywhere else nothing counts them, and the time they spent there is counted at the world's speed the next
 * time someone has them.
 */
public final class NaniteChill {
	private NaniteChill() {
	}

	/** One day-night cycle (ticks). */
	public static final int CYCLE = 24000;
	/** The whole timer, at the world's speed. */
	public static final int FULL = 3 * CYCLE;
	public static final float WORLD = 1.0F;
	public static final float BOX = 1.2F;
	public static final float INVENTORY = 2.0F;
	public static final float HAND = 6.0F;
	/** How often the timers in players' inventories are counted (ticks). */
	public static final int EVERY = 20;

	/** A whole chill in you (ticks): the first one in a while, from a snowball. */
	public static final int BODY_FULL = nanotechbody.form.ChillRules.CHAIN[0];

	/** What's left of the timer (ticks at the world's speed), and the game time it was counted at. */
	public record Chill(int left, long at) {
		public static final com.mojang.serialization.Codec<Chill> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
			com.mojang.serialization.Codec.INT.fieldOf("left").forGetter(Chill::left),
			com.mojang.serialization.Codec.LONG.fieldOf("at").forGetter(Chill::at)).apply(i, Chill::new));
		public static final net.minecraft.network.codec.StreamCodec<io.netty.buffer.ByteBuf, Chill> STREAM_CODEC =
			net.minecraft.network.codec.StreamCodec.composite(
				net.minecraft.network.codec.ByteBufCodecs.VAR_INT, Chill::left,
				net.minecraft.network.codec.ByteBufCodecs.VAR_LONG, Chill::at,
				Chill::new);
	}

	/** Taken out with this much of a chill left in you (ticks): the same share of the timer is left on the item. */
	public static void chill(final ItemStack nanites, final long now, final int bodyTicks) {
		final double share = Math.min(1.0, bodyTicks / (double) BODY_FULL);
		nanites.set(NanoItems.CHILL, new Chill(Math.max(1, (int) Math.ceil(share * FULL)), now));
	}

	/** Taken back in with this much of the item's timer left: the same share of a chill in you (ticks, at least 1). */
	public static int bodyTicks(final int left) {
		return Math.max(1, (int) Math.ceil(left / (double) FULL * BODY_FULL));
	}

	/**
	 * Counts one item's timer up to now: the last stretch at the speed of where it is now (it's been there since the last
	 * count), any time before that at the world's speed (it was somewhere out in the world). Returns what's left: 0 when
	 * it has thawed (and the timer is gone, so it stacks with any other Nanites again).
	 */
	public static int count(final ItemStack stack, final long now, final float speed) {
		final Chill chill = stack.get(NanoItems.CHILL);
		if (chill == null) {
			return 0;
		}
		final long gap = Math.max(0L, now - chill.at());
		final long here = Math.min(gap, EVERY);
		final long used = Math.round(here * (double) speed + (gap - here) * (double) WORLD);
		final int left = (int) Math.max(0L, chill.left() - used);
		if (left <= 0) {
			stack.remove(NanoItems.CHILL);
			return 0;
		}
		if (left != chill.left() || now != chill.at()) {
			stack.set(NanoItems.CHILL, new Chill(left, now));
		}
		return left;
	}

	/** How long what's left takes at this speed (ticks). */
	public static int ticksAt(final int left, final float speed) {
		return (int) Math.ceil(left / (double) speed);
	}

	/** Every second, for each player: the chilled nanites they have thaw (in a hand, loose, or in a bundle or a box). */
	public static void tick(final ServerPlayer player) {
		final long now = player.level().getServer().overworld().getGameTime();
		final Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			final ItemStack stack = inventory.getItem(slot);
			if (!stack.isEmpty()) {
				one(stack, now, slot == inventory.getSelectedSlot() || slot == Inventory.SLOT_OFFHAND ? HAND : INVENTORY);
			}
		}
		final ItemStack carried = player.containerMenu.getCarried();
		if (!carried.isEmpty()) {
			one(carried, now, INVENTORY);
		}
	}

	private static void one(final ItemStack stack, final long now, final float speed) {
		if (stack.has(NanoItems.CHILL)) {
			count(stack, now, speed);
			return;
		}
		inside(stack, DataComponents.BUNDLE_CONTENTS, now);
		inside(stack, DataComponents.CONTAINER, now);
	}

	/** Chilled nanites in a bundle or a shulker box (one level down): they thaw at the box's speed. */
	private static <T extends ContainerComponent<T>> void inside(final ItemStack box, final DataComponentType<T> type, final long now) {
		final T contents = box.get(type);
		if (contents == null) {
			return;
		}
		final List<ItemStack> items = contents.itemCopies().toList();
		boolean any = false;
		for (ItemStack item : items) {
			if (item.has(NanoItems.CHILL)) {
				count(item, now, BOX);
				any = true;
			}
		}
		if (any) {
			box.set(type, contents.copyWithContents(items.stream()));
		}
	}
}
