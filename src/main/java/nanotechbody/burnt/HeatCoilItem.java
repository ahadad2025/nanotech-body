package nanotechbody.burnt;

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

public class HeatCoilItem extends Item {
	public HeatCoilItem(final Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder, final TooltipFlag flag) {
		builder.accept(Txt.t("heat_coil.tooltip.1", "Take it into your nanites, and what", new Object[0]).withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("heat_coil.tooltip.2", "your bare hand digs comes out smelted.", new Object[0]).withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("heat_coil.tooltip.3", "On and off: the power wheel, Inside you.", new Object[0]).withStyle(ChatFormatting.GRAY));
	}
}
