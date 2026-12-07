package nanotechbody.gadget;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** Glow Nanites: put a patch of them on any face of a block (see GlowNanitesBlock). */
public class GlowNanitesItem extends BlockItem {
	public GlowNanitesItem(final Block block, final Properties properties) {
		super(block, properties);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder,
		final TooltipFlag flag) {
		builder.accept(Component.literal("A patch of glowing nanites for any wall,").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.literal("floor or ceiling: a cool white light, as").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.literal("bright as light gets, underwater too.").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.literal("Right-click one with an empty hand to dim it.").withStyle(ChatFormatting.DARK_GRAY));
	}
}
