package nanotechbody.form;

import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What everyone sees of what's inside someone (1.8.0, see Inside.look): each thing as it looks (one per kind, in kind
 * order, EMPTY for none), without what's in it, and what their empty hand's clicks do with them (see NanoUse). Sent to
 * everyone who can see them (NanoAttachments.INSIDE_LOOK), so their body can show it: an elytra's wings, what's on their
 * back, the spear in their hand as they jab.
 */
public record InsideLook(List<ItemStack> items, int rightClick, int leftClick) {
	public static final InsideLook EMPTY = new InsideLook(List.of(), 0, 0);

	public static final StreamCodec<RegistryFriendlyByteBuf, InsideLook> STREAM_CODEC = StreamCodec.composite(
		ItemStack.OPTIONAL_LIST_STREAM_CODEC, InsideLook::items, ByteBufCodecs.VAR_INT, InsideLook::rightClick, ByteBufCodecs.VAR_INT,
		InsideLook::leftClick, InsideLook::new);

	public ItemStack get(final InsideKind kind) {
		return kind.ordinal() < this.items.size() ? this.items.get(kind.ordinal()) : ItemStack.EMPTY;
	}

	public boolean sameAs(final InsideLook other) {
		return this.rightClick == other.rightClick && this.leftClick == other.leftClick && ItemStack.listMatches(this.items, other.items);
	}

	public static InsideLook of(final Player player) {
		final InsideLook look = player.getAttached(NanoAttachments.INSIDE_LOOK);
		return look != null ? look : EMPTY;
	}

	/** Does this player's empty hand jab with a spear inside (as far as anyone can see)? */
	public static boolean jabsSpear(final Player player) {
		final InsideLook look = of(player);
		final ItemStack spear = look.get(InsideKind.SPEAR);
		return look.leftClick == NanoUse.LEFT_SPEAR && !spear.isEmpty() && !(spear.isDamageableItem() && spear.nextDamageWillBreak());
	}
}
