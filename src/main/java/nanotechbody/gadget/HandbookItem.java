package nanotechbody.gadget;

import java.util.function.Consumer;
import nanotechbody.Txt;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * The Nanotech Handbook (1.11.0, design 7): a book plus Seed Nanites. Right-click to read it: every gadget and power,
 * filled in as you find them (what you haven't found yet is "???", with a hint where to look). It's your game's to show
 * (see the client's HandbookScreen); a normal item otherwise, so you can hand one to a friend.
 */
public class HandbookItem extends Item {
	/** Opens the book on the game (set by the client; does nothing on a server). */
	public static Consumer<Player> openHook = player -> {
	};

	public HandbookItem(final Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (level.isClientSide()) {
			openHook.accept(player);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder,
		final TooltipFlag flag) {
		builder.accept(Txt.t("handbook_item.read", "Right-click to read: every gadget and power,").withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("handbook_item.filled_in", "filled in as you find them.").withStyle(ChatFormatting.GRAY));
	}
}
