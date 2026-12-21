package nanotechbody.bloom;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/**
 * The researcher's Bloom notes (1.19.5), on the lectern of a Bloom Heart: the same researcher whose Field notes lie in
 * the abandoned camps, on what became of the nanites that got away (three short pages, in the reader's own language).
 */
public final class BloomNotes {
	private BloomNotes() {
	}

	/**
	 * The pages in order (1.25.0: page 4, on the Bloombacks and the Lurkers, goes before the heart's; 1.27.0: pages 5 and
	 * 6, on storms and on riding the Lattice, after it; 1.29.0: pages 7 and 8, on the Hive and on cold, before the heart's).
	 */
	private static final int[] ORDER = {1, 2, 4, 5, 6, 7, 8, 3};
	public static final int PAGES = ORDER.length;

	public static ItemStack book() {
		final ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		final List<Filterable<Component>> pages = new ArrayList<>();
		for (int page : ORDER) {
			pages.add(Filterable.passThrough(Component.translatable("nanotechbody.bloom_notes.page" + page)));
		}
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Bloom notes"), "?", 0, pages, true));
		book.set(DataComponents.CUSTOM_NAME, Component.translatable("nanotechbody.bloom_notes.title").withStyle(style -> style.withItalic(false)));
		return book;
	}
}
