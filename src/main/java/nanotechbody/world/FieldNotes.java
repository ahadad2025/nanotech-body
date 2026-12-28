package nanotechbody.world;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.entity.LecternBlockEntity;

/**
 * The researcher's Field notes (1.14.0, design 35), on the lectern of every abandoned nanite camp: five short pages (in
 * the player's own language), the fourth sketching the Nanites recipe and the last one saying where they went. Reading
 * them, in the hand or on the lectern, is the advancement "Someone else's notes".
 */
public final class FieldNotes {
	private FieldNotes() {
	}

	public static final int PAGES = 5;
	private static final String MARK = "nanotechbody_field_notes";

	/** A copy of the notes. */
	public static ItemStack book() {
		final ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
		final List<Filterable<Component>> pages = new ArrayList<>();
		for (int page = 1; page <= PAGES; page++) {
			pages.add(Filterable.passThrough(Component.translatable("nanotechbody.field_notes.page" + page)));
		}
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Field notes"), "?", 0, pages, true));
		// (its name in the reader's own language: a book's own title can't be translated)
		book.set(DataComponents.CUSTOM_NAME, Component.translatable("nanotechbody.field_notes.title").withStyle(style -> style.withItalic(false)));
		final CompoundTag mark = new CompoundTag();
		mark.putBoolean(MARK, true);
		book.set(DataComponents.CUSTOM_DATA, CustomData.of(mark));
		return book;
	}

	/** Is this a copy of the notes? */
	public static boolean is(final ItemStack stack) {
		final CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return stack.is(Items.WRITTEN_BOOK) && data != null && data.copyTag().getBooleanOr(MARK, false);
	}

	/** Someone opened a book (ServerPlayer.openItemGui, or a lectern): the notes, read. */
	public static void opened(final ServerPlayer player, final ItemStack stack) {
		if (is(stack)) {
			nanotechbody.server.Advance.award(player, "someone_elses_notes");
		}
		TornPage.opened(player, stack);
	}

	static void init() {
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (player instanceof ServerPlayer server && level.getBlockEntity(hit.getBlockPos()) instanceof LecternBlockEntity lectern && lectern.hasBook()) {
				opened(server, lectern.getBook());
			}
			return InteractionResult.PASS;
		});
	}
}
