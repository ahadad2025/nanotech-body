package nanotechbody.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * What your nanites have taken in (hold crouch and press the suit key with it in your hand): one of each kind (see
 * InsideKind), kept with your nanites. The hand's tools and blade use what's inside (and what you carry, whichever is
 * better for the job), and it wears as it's used, never its last use. Worn armor counts as taken in too, but stays
 * worn (see worn).
 *
 * Taking the nanites out, what's inside comes out into your inventory, or stays with them on the Nanites item when
 * "Keep items with nanites" is on (keep). Dying, it drops where you died (unless the world keeps inventories).
 *
 * @param items      one per kind, in InsideKind's order (EMPTY where there's none)
 * @param keep       "Keep items with nanites": taken out, the nanites carry what's inside instead of handing it back
 * @param rightClick what an empty hand's right-click does (0: the grapple, the rest: see NanoUse)
 * @param leftClick  what an empty hand's left-click does with a spear inside (0: jabs with it, 1: swings the blade; see NanoUse)
 */
public record Inside(List<ItemStack> items, boolean keep, int rightClick, int leftClick) {
	public static final Inside EMPTY = new Inside(blank(), false, 0, 0);

	private static List<ItemStack> blank() {
		final List<ItemStack> list = new ArrayList<>(InsideKind.COUNT);
		for (int i = 0; i < InsideKind.COUNT; i++) {
			list.add(ItemStack.EMPTY);
		}
		return List.copyOf(list);
	}

	/** One saved item and its kind (saved by name, so the kinds can be reordered later). */
	private record Entry(String kind, ItemStack item) {
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.STRING.fieldOf("kind").forGetter(Entry::kind),
			ItemStack.CODEC.fieldOf("item").forGetter(Entry::item)
		).apply(instance, Entry::new));
	}

	public static final Codec<Inside> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Entry.CODEC.listOf().optionalFieldOf("items", List.of()).forGetter(Inside::entries),
		Codec.BOOL.optionalFieldOf("keep", false).forGetter(Inside::keep),
		Codec.INT.optionalFieldOf("right_click", 0).forGetter(Inside::rightClick),
		Codec.INT.optionalFieldOf("left_click", 0).forGetter(Inside::leftClick)
	).apply(instance, Inside::fromEntries));

	/** To its owner: everything (what's inside, how worn, the switches). */
	public static final StreamCodec<RegistryFriendlyByteBuf, Inside> STREAM_CODEC = StreamCodec.composite(
		ItemStack.OPTIONAL_LIST_STREAM_CODEC, Inside::items,
		ByteBufCodecs.BOOL, Inside::keep,
		ByteBufCodecs.VAR_INT, Inside::rightClick,
		ByteBufCodecs.VAR_INT, Inside::leftClick,
		Inside::received);

	public Inside {
		items = List.copyOf(items);
		if (items.size() != InsideKind.COUNT) {
			throw new IllegalArgumentException("Inside holds " + InsideKind.COUNT + " kinds, not " + items.size());
		}
	}

	private static Inside received(final List<ItemStack> items, final boolean keep, final int rightClick, final int leftClick) {
		if (items.size() == InsideKind.COUNT) {
			return new Inside(items, keep, rightClick, leftClick);
		}
		final List<ItemStack> fixed = new ArrayList<>(blank());
		for (int i = 0; i < Math.min(items.size(), InsideKind.COUNT); i++) {
			fixed.set(i, items.get(i));
		}
		return new Inside(fixed, keep, rightClick, leftClick);
	}

	private List<Entry> entries() {
		final List<Entry> entries = new ArrayList<>();
		for (InsideKind kind : InsideKind.values()) {
			final ItemStack stack = this.items.get(kind.ordinal());
			if (!stack.isEmpty()) {
				entries.add(new Entry(kind.id, stack));
			}
		}
		return entries;
	}

	private static Inside fromEntries(final List<Entry> entries, final boolean keep, final int rightClick, final int leftClick) {
		final List<ItemStack> items = new ArrayList<>(blank());
		for (Entry entry : entries) {
			InsideKind kind = InsideKind.byId(entry.kind());
			if (kind == null) {
				kind = InsideKind.of(entry.item());
			}
			if (kind == null || !items.get(kind.ordinal()).isEmpty()) {
				nanotechbody.NanotechBody.LOG.warn("[nanotech] taken-in item of an unknown kind ({}): {}", entry.kind(), entry.item());
				continue;
			}
			items.set(kind.ordinal(), entry.item());
		}
		return new Inside(items, keep, rightClick, leftClick);
	}

	// ------------------------------------------------------------------ reading

	public static Inside of(final Player player) {
		final Inside inside = player.getAttached(NanoAttachments.INSIDE);
		return inside != null ? inside : EMPTY;
	}

	public static void set(final Player player, final Inside inside) {
		player.setAttached(NanoAttachments.INSIDE, inside);
		if (!player.level().isClientSide()) {
			// what everyone sees of it, sent on only when that changes (wear doesn't, mostly)
			final InsideLook look = inside.look(player);
			final InsideLook shown = player.getAttached(NanoAttachments.INSIDE_LOOK);
			if (shown == null || !look.sameAs(shown)) {
				player.setAttached(NanoAttachments.INSIDE_LOOK, look);
			}
		}
	}

	/**
	 * What shows of what's inside (see InsideLook): each thing as it looks, without what's in it, and what the empty hand
	 * does with them. Seen by everyone (NanoAttachments.INSIDE_LOOK).
	 */
	public InsideLook look(final Player player) {
		final List<ItemStack> look = new ArrayList<>(this.items.size());
		for (ItemStack stack : this.items) {
			look.add(stack.isEmpty() ? ItemStack.EMPTY : lookOf(stack, player));
		}
		return new InsideLook(look, this.rightClick, this.leftClick);
	}

	/**
	 * Only what shows: the item, its colors and patterns, its trim, its glint, its model, how worn it is; and, while it
	 * can still grow, how lucky it is right now (its shimmer runs faster when it's hot, slower when it's cold: 1.8.0).
	 */
	/** How a thing looks, for anyone (its looks only: see the other lookOf). */
	public static ItemStack lookOf(final ItemStack stack) {
		return lookOf(stack, null);
	}

	private static ItemStack lookOf(final ItemStack stack, final @org.jspecify.annotations.Nullable Player player) {
		final ItemStack look = new ItemStack(stack.getItem());
		keep(stack, look, net.minecraft.core.component.DataComponents.DYED_COLOR);
		keep(stack, look, net.minecraft.core.component.DataComponents.BANNER_PATTERNS);
		keep(stack, look, net.minecraft.core.component.DataComponents.BASE_COLOR);
		keep(stack, look, net.minecraft.core.component.DataComponents.TRIM);
		keep(stack, look, net.minecraft.core.component.DataComponents.ENCHANTMENTS);
		keep(stack, look, net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
		keep(stack, look, net.minecraft.core.component.DataComponents.ITEM_MODEL);
		keep(stack, look, net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
		keep(stack, look, net.minecraft.core.component.DataComponents.MAX_DAMAGE);
		if (stack.has(nanotechbody.item.NanoItems.UPGRADE_LUCK) && player instanceof net.minecraft.server.level.ServerPlayer
			&& !nanotechbody.server.InsideServer.growable(player, stack).isEmpty()) {
			keep(stack, look, nanotechbody.item.NanoItems.UPGRADE_LUCK);
		}
		// (worn out or not is what shows: an elytra at its last use doesn't fly)
		if (stack.isDamageableItem() && stack.nextDamageWillBreak()) {
			look.setDamageValue(look.getMaxDamage() - 1);
		}
		return look;
	}

	private static <T> void keep(final ItemStack from, final ItemStack to, final net.minecraft.core.component.DataComponentType<T> type) {
		final T value = from.get(type);
		if (value != null) {
			to.set(type, value);
		}
	}

	/** How what's inside this player looks (anyone's: sent to everyone), of this kind; EMPTY for nothing. */
	public static ItemStack looksOf(final Player player, final InsideKind kind) {
		return InsideLook.of(player).get(kind);
	}

	/** What's inside of this kind (EMPTY for nothing). */
	public ItemStack get(final InsideKind kind) {
		return this.items.get(kind.ordinal());
	}

	public boolean has(final InsideKind kind) {
		return !this.get(kind).isEmpty();
	}

	/** Nothing inside? */
	public boolean isEmpty() {
		for (ItemStack stack : this.items) {
			if (!stack.isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** How many things are inside. */
	public int count() {
		int count = 0;
		for (ItemStack stack : this.items) {
			if (!stack.isEmpty()) {
				count++;
			}
		}
		return count;
	}

	/** What's inside, in kind order, nothing empty. */
	public List<ItemStack> nonEmpty() {
		final List<ItemStack> list = new ArrayList<>();
		for (ItemStack stack : this.items) {
			if (!stack.isEmpty()) {
				list.add(stack);
			}
		}
		return list;
	}

	/** Is this very stack (not a copy) one of the things inside? */
	public boolean holds(final ItemStack stack) {
		if (stack.isEmpty()) {
			return false;
		}
		for (ItemStack mine : this.items) {
			if (mine == stack) {
				return true;
			}
		}
		return false;
	}

	/** The kind this very stack is kept as (null: it isn't inside). */
	public @Nullable InsideKind kindOf(final ItemStack stack) {
		for (InsideKind kind : InsideKind.values()) {
			if (!stack.isEmpty() && this.items.get(kind.ordinal()) == stack) {
				return kind;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ changing (each change is a new Inside, so it's saved and sent)

	/** With this in as that kind (EMPTY: nothing of that kind). */
	public Inside with(final InsideKind kind, final ItemStack stack) {
		final List<ItemStack> items = new ArrayList<>(this.items);
		items.set(kind.ordinal(), stack.isEmpty() ? ItemStack.EMPTY : stack);
		return new Inside(items, this.keep, this.rightClick, this.leftClick);
	}

	/** Nothing inside (the switches stay as they are). */
	public Inside emptied() {
		return new Inside(blank(), this.keep, this.rightClick, this.leftClick);
	}

	public Inside withKeep(final boolean value) {
		return new Inside(this.items, value, this.rightClick, this.leftClick);
	}

	public Inside withRightClick(final int value) {
		return new Inside(this.items, this.keep, value, this.leftClick);
	}

	public Inside withLeftClick(final int value) {
		return new Inside(this.items, this.keep, this.rightClick, value);
	}

	/**
	 * The same, every stack a fresh copy: after something inside changed where it lay (worn by digging, mended), so the
	 * change is saved and sent to its owner like any other.
	 */
	public Inside refreshed() {
		final List<ItemStack> items = new ArrayList<>(InsideKind.COUNT);
		for (ItemStack stack : this.items) {
			items.add(stack.isEmpty() ? ItemStack.EMPTY : stack.copy());
		}
		return new Inside(items, this.keep, this.rightClick, this.leftClick);
	}

	// ------------------------------------------------------------------ room to come out

	/** Empty slots in the main inventory (the hotbar and the 27 above it): where things coming out can go. */
	public static int freeSlots(final Player player) {
		int free = 0;
		final net.minecraft.world.entity.player.Inventory inventory = player.getInventory();
		for (int slot = 0; slot < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE; slot++) {
			if (inventory.getItem(slot).isEmpty()) {
				free++;
			}
		}
		return free;
	}

	/**
	 * Would taking the nanites out right now leave something inside without a place in the inventory (so the player is
	 * asked first)? The Nanites item needs a place too. The same answer on both sides.
	 */
	public static boolean wontFit(final Player player) {
		final Inside inside = of(player);
		return !inside.keep() && !inside.isEmpty() && inside.count() + 1 > freeSlots(player);
	}

	// ------------------------------------------------------------------ worn armor (it counts as taken in, but stays worn)

	/** The armor slots, top to bottom. */
	public static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	/** What you wear that counts as taken in (with nanites in you): what's in the armor slots, top to bottom. */
	public static List<ItemStack> worn(final Player player) {
		final List<ItemStack> worn = new ArrayList<>();
		if (!NanoAttachments.get(player).absorbed()) {
			return worn;
		}
		for (EquipmentSlot slot : ARMOR) {
			final ItemStack stack = player.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				worn.add(stack);
			}
		}
		return worn;
	}

	// ------------------------------------------------------------------ wear, all together

	/** Wear left on what's inside and what you wear (0 to 1), for the combined bar; 1 when none of it wears. */
	public static float left(final List<ItemStack> stacks) {
		long max = 0;
		long used = 0;
		for (ItemStack stack : stacks) {
			if (stack.isDamageableItem()) {
				max += stack.getMaxDamage();
				used += stack.getDamageValue();
			}
		}
		return max == 0 ? 1.0F : (float) (max - used) / max;
	}

	/** Does anything here wear (so there's a bar to show)? */
	public static boolean wears(final List<ItemStack> stacks) {
		for (ItemStack stack : stacks) {
			if (stack.isDamageableItem()) {
				return true;
			}
		}
		return false;
	}
}
