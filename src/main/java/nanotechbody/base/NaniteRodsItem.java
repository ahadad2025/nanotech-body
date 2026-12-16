package nanotechbody.base;

import java.util.function.Consumer;
import nanotechbody.Txt;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/**
 * Nanite Base Protection: 4 rods in one item. Put them down around what you want to keep safe; when the 4th goes down,
 * a dome forms over everything between them. The item goes down a rod at a time (4, 3, 2, 1 left); a single rod (what a
 * broken one drops) is a Nanite Rod, and only joins its own set.
 */
public class NaniteRodsItem extends BlockItem {
	public NaniteRodsItem(final Block block, final Item.Properties properties) {
		super(block, properties);
	}

	@Override
	public Component getName(final ItemStack stack) {
		return BaseItems.rods(stack) == 1 ? Txt.t("item.nanite_rod", "Nanite Rod") : super.getName(stack);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display,
		final Consumer<Component> builder, final TooltipFlag flag) {
		final int rods = BaseItems.rods(stack);
		if (BaseItems.set(stack) == null) {
			builder.accept(Txt.t("base.tooltip.new", "4 rods: put them down around what you want to keep safe,").withStyle(ChatFormatting.GRAY));
			builder.accept(Txt.t("base.tooltip.new2", "and a dome forms over everything between them").withStyle(ChatFormatting.GRAY));
		} else if (rods == 1) {
			builder.accept(Txt.t("base.tooltip.single", "A rod of a set: it only joins its own set again").withStyle(ChatFormatting.GRAY));
		} else {
			builder.accept(Txt.t("base.tooltip.left", "%s rods left of a set you've started", rods).withStyle(ChatFormatting.GRAY));
		}
	}

	@Override
	public InteractionResult place(final BlockPlaceContext context) {
		final Player player = context.getPlayer();
		if (player == null) {
			return InteractionResult.FAIL;
		}
		final ItemStack stack = context.getItemInHand();
		final int left = BaseItems.rods(stack);
		if (context.getLevel().isClientSide()) {
			// (1.16.1) your own game doesn't guess: only the world knows whether this rod may go down. Guessing, a rod the world
			// turned down (too far, too near someone's base) vanished from your hand until the inventory was looked at again.
			// The world puts the rod down and hands you what's left; your game just shows it.
			return InteractionResult.SUCCESS;
		}
		if (context.getLevel() instanceof ServerLevel server) {
			final Component why = Rods.whyNot(server, player, stack, context.getClickedPos());
			if (why != null) {
				player.sendOverlayMessage(why.copy().withStyle(ChatFormatting.RED));
				return InteractionResult.FAIL;
			}
		}
		final ItemStack before = stack.copy();
		final InteractionResult result = super.place(context);
		if (!result.consumesAction() || !context.getLevel().getBlockState(context.getClickedPos()).is(getBlock())) {
			return result;
		}
		// one rod went down: the item holds one fewer (super.place took the whole item, as a block does)
		if (left > 1) {
			final ItemStack rest = before.copyWithCount(1);
			rest.set(BaseItems.RODS, left - 1);
			if (context.getLevel() instanceof ServerLevel server) {
				rest.set(BaseItems.ROD_SET, Rods.placed(server, player, context.getClickedPos(), before));
			}
			player.setItemInHand(context.getHand(), rest);
		} else {
			if (context.getLevel() instanceof ServerLevel server) {
				Rods.placed(server, player, context.getClickedPos(), before);
			}
			player.setItemInHand(context.getHand(), ItemStack.EMPTY);
		}
		return result;
	}
}
