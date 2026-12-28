package nanotechbody.lost;

import java.util.function.Consumer;
import nanotechbody.Txt;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;

public class StrayMemoryItem extends Item {
	public StrayMemoryItem(final Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder, final TooltipFlag flag) {
		builder.accept(Txt.t("stray_memory.tooltip.1", "Four seconds of somebody.", new Object[0]).withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("stray_memory.tooltip.2", "Take it into your nanites, and you can step", new Object[0]).withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("stray_memory.tooltip.3", "back to where you were four seconds ago.", new Object[0]).withStyle(ChatFormatting.GRAY));
	}
}
