package nanotechbody.form;

import com.mojang.serialization.Codec;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import nanotechbody.item.NanoItems;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import org.jspecify.annotations.Nullable;

/**
 * An empty hand's right-click using what's inside your nanites (Inside.rightClick, picked on the Inside you page):
 * drawing the bow, charging and firing the crossbow, raising the shield, holding the spear out for a charge, throwing
 * the trident (it always comes back, straight into you: see HandUseServer). The
 * grapple is the default, and what it falls back to when the chosen thing isn't inside. And its left-click with a spear
 * inside (Inside.leftClick): a jab with the spear (its reach, through everything in a line, its Lunge), or the blade as
 * before.
 *
 * The hand uses a copy of the thing inside, with the nanites' better enchantments on top (the ones it takes, and
 * Infinity), marked with where it came from: the game uses it the way it uses one in hand (the bow's draw, the shot,
 * the shield's block), and when the use ends, the wear (and a crossbow's load) goes back to the real one inside (see
 * HandUseServer). While a use starts, the main hand counts as holding the copy (see stand), so the game's own use of
 * it runs as it would for one in hand.
 */
public final class NanoUse {
	private NanoUse() {
	}

	public static final int GRAPPLE = 0;
	public static final int BOW = 1;
	public static final int CROSSBOW = 2;
	public static final int SHIELD = 3;
	public static final int SPEAR = 4;
	/** The trident: thrown, it always comes back into you (see HandUseServer); with Riptide, the game's launch. */
	public static final int TRIDENT = 5;
	/** In the order the Inside you page shows them. */
	public static final int[] CHOICES = {GRAPPLE, BOW, CROSSBOW, SHIELD, SPEAR, TRIDENT};

	/** The left-click with a spear inside: a jab with it (the default: "the blade becomes a spear"), or the blade. */
	public static final int LEFT_SPEAR = 0;
	public static final int LEFT_BLADE = 1;

	/** On a hand's copy: which kind it's of, and its wear when the use started (so only what the use added goes back). */
	public record Mark(int kind, int startDamage) {
		public static final Codec<Mark> CODEC = Codec.INT.listOf().xmap(list -> new Mark(list.get(0), list.get(1)), mark -> java.util.List.of(mark.kind, mark.startDamage));
		public static final StreamCodec<io.netty.buffer.ByteBuf, Mark> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Mark::kind,
			ByteBufCodecs.VAR_INT, Mark::startDamage, Mark::new);
	}

	/** What kind of thing a choice uses (null: the grapple). */
	public static @Nullable InsideKind kind(final int choice) {
		return switch (choice) {
			case BOW -> InsideKind.BOW;
			case CROSSBOW -> InsideKind.CROSSBOW;
			case SHIELD -> InsideKind.SHIELD;
			case SPEAR -> InsideKind.SPEAR;
			case TRIDENT -> InsideKind.TRIDENT;
			default -> null;
		};
	}

	/** Can this still be used? (Things inside are never used up: one at its last use waits to be mended.) */
	public static boolean usable(final ItemStack real) {
		return !real.isEmpty() && !(real.isDamageableItem() && real.nextDamageWillBreak());
	}

	/**
	 * The spear an empty hand's left-click jabs with right now: the one inside, when the left-click is set to it, the
	 * hand is a nano tool (the nanites in you, the tools switched on, a shape with hands, the hand empty) and the spear
	 * isn't at its last use. EMPTY: the blade, as without a spear.
	 */
	public static ItemStack jabSpear(final Player player) {
		final Inside inside = Inside.of(player);
		final ItemStack spear = inside.get(InsideKind.SPEAR);
		return inside.leftClick() == LEFT_SPEAR && usable(spear) && NanoTools.active(player) ? spear : ItemStack.EMPTY;
	}

	/** The choice that works right now: the one picked, if its thing is inside; the grapple otherwise. */
	public static int choice(final Player player) {
		final Inside inside = Inside.of(player);
		final InsideKind kind = kind(inside.rightClick());
		return kind != null && !inside.get(kind).isEmpty() ? inside.rightClick() : GRAPPLE;
	}

	/** Can an empty hand use what's inside right now? (nanites in you, a shape that keeps its hands, the main hand empty) */
	public static boolean can(final Player player) {
		final NanoState state = NanoAttachments.get(player);
		return state.absorbed() && !player.isSpectator() && NanoTools.handsFree(state.form()) && player.getMainHandItem().isEmpty();
	}

	/** Is this a hand's copy of something inside (not a real item)? */
	public static boolean isHands(final ItemStack stack) {
		return !stack.isEmpty() && stack.has(NanoItems.IN_USE);
	}

	/**
	 * A copy of the thing inside for the hand to use: with the nanites' better enchantments that it takes on top (and
	 * Infinity, which works on a crossbow as well), where they clash the one switched on winning, as everywhere.
	 */
	public static ItemStack copyFor(final Player player, final InsideKind kind, final ItemStack real) {
		final ItemStack copy = real.copy();
		final ItemEnchantments.Mutable extra = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
		for (SuitEnchants.Part part : new SuitEnchants.Part[] {SuitEnchants.Part.BLAST, SuitEnchants.Part.HANDS}) {
			for (Object2IntMap.Entry<Holder<Enchantment>> entry : SuitEnchants.active(player, part).entrySet()) {
				final Holder<Enchantment> enchantment = entry.getKey();
				if (enchantment.value().canEnchant(real) || enchantment.is(Enchantments.INFINITY) && kind != InsideKind.SHIELD) {
					extra.set(enchantment, Math.max(extra.getLevel(enchantment), entry.getIntValue()));
				}
			}
		}
		final ItemEnchantments more = extra.toImmutable();
		if (!more.isEmpty()) {
			copy.set(DataComponents.ENCHANTMENTS, SuitEnchants.onTop(SuitEnchants.of(real), more));
		}
		copy.set(NanoItems.IN_USE, new Mark(kind.ordinal(), real.getDamageValue()));
		return copy;
	}

	/**
	 * Is the hand's use of this copy still good? The main hand still empty, the nanites still in you with hands, and the
	 * thing it's a copy of still inside. (Another player's, as seen on this player's own screen, always is: their game
	 * keeps track of it.)
	 */
	public static boolean stillGood(final LivingEntity entity, final ItemStack copy) {
		if (!(entity instanceof Player player)) {
			return false;
		}
		if (player.level().isClientSide() && !player.isLocalPlayer()) {
			return true;
		}
		final Mark mark = copy.get(NanoItems.IN_USE);
		if (mark == null || copy.isEmpty() || !can(player)) {
			return false;
		}
		final InsideKind kind = InsideKind.byOrdinal(mark.kind());
		return kind != null && ItemStack.isSameItem(Inside.of(player).get(kind), copy);
	}

	/**
	 * What a main hand shows (for drawing it): the hand's copy while it's in use (the hand really being empty), or what's
	 * really there.
	 */
	public static ItemStack shownInHand(final LivingEntity entity, final ItemStack really) {
		return really.isEmpty() && entity.isUsingItem() && isHands(entity.getUseItem()) ? entity.getUseItem() : really;
	}

	// ------------------------------------------------------------------ the stand-in

	private record Stand(LivingEntity entity, ItemStack stack) {
	}

	private static final ThreadLocal<Stand> STAND = new ThreadLocal<>();
	/** How many stand-ins are up (on any thread): almost always none, so the main hand's look-up stays a quick check. */
	private static final AtomicInteger UP = new AtomicInteger();

	/** While this runs, this entity's main hand counts as holding the stack (so the game's own use of it works). */
	public static <T> T with(final LivingEntity entity, final ItemStack stack, final Supplier<T> run) {
		final Stand before = STAND.get();
		STAND.set(new Stand(entity, stack));
		UP.incrementAndGet();
		try {
			return run.get();
		} finally {
			UP.decrementAndGet();
			if (before != null) {
				STAND.set(before);
			} else {
				STAND.remove();
			}
		}
	}

	/** What this entity's hand holds right now if a stand-in is up for it (null: look in the hand as usual). */
	public static @Nullable ItemStack stand(final LivingEntity entity, final InteractionHand hand) {
		if (UP.get() == 0 || hand != InteractionHand.MAIN_HAND) {
			return null;
		}
		final Stand stand = STAND.get();
		return stand != null && stand.entity() == entity ? stand.stack() : null;
	}
}
