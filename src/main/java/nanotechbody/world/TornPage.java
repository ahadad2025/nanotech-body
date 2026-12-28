package nanotechbody.world;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * Four pages torn out of the Field notes, one in each place of the trail (1.33.0): the mended portal (1), the burnt camp
 * (2), a stronghold with nanites in its walls (3), the last camp (4). Reading the last one is the advancement "The End of
 * the Trail".
 */
public final class TornPage {
	private TornPage() {
	}

	public static final int LAST = 4;
	private static final String MARK = "nanotechbody_torn_page";

	/** A copy of that page. */
	public static ItemStack book(final int page) {
		final ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Torn page"), "?", 0,
			List.of(Filterable.passThrough(Component.translatable("nanotechbody.torn_page.page" + page))), true));
		// (its name in the reader's own language: a book's own title can't be translated)
		book.set(DataComponents.CUSTOM_NAME, Component.translatable("nanotechbody.torn_page.title").withStyle(style -> style.withItalic(false)));
		final CompoundTag mark = new CompoundTag();
		mark.putInt(MARK, page);
		book.set(DataComponents.CUSTOM_DATA, CustomData.of(mark));
		return book;
	}

	/** Which page this is; 0 if it isn't one. */
	public static int page(final ItemStack stack) {
		final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return stack.is(Items.WRITTEN_BOOK) && data != null ? data.copyTag().getIntOr(MARK, 0) : 0;
	}

	/** Someone opened a book, in the hand or on a lectern. */
	static void opened(final ServerPlayer player, final ItemStack stack) {
		if (page(stack) == LAST) {
			nanotechbody.server.Advance.award(player, "end_of_the_trail");
		}
	}
}
