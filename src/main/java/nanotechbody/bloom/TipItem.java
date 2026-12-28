package nanotechbody.bloom;

import java.util.function.Consumer;
import nanotechbody.Txt;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

public class TipItem extends BlockItem {
	private final String key;
	private final String[] english;

	public TipItem(final Block block, final Properties properties, final String key, final String... english) {
		super(block, properties);
		this.key = key;
		this.english = english;
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder, final TooltipFlag flag) {
		for (int i = 0; i < this.english.length; i++) {
			builder.accept(Txt.t(this.key + ".tooltip." + (i + 1), this.english[i], new Object[0]).withStyle(ChatFormatting.GRAY));
		}
	}
}
