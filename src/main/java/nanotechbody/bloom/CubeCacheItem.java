package nanotechbody.bloom;

import java.util.function.Consumer;
import nanotechbody.Txt;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** The Cube Cache as an item (1.26.0): what it's for, in its tooltip (and so in the handbook's gadgets). */
public class CubeCacheItem extends BlockItem {
	public CubeCacheItem(final Block block, final Properties properties) {
		super(block, properties);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder,
		final TooltipFlag flag) {
		final String[] english = {"A home for tamed Tumblers.",
			"Crouch + right-click it empty-handed",
			"to call yours within 16 blocks;",
			"they bring it what lies within 24.",
			"A redstone signal calls them all home."
		};
		for (int i = 0; i < english.length; i++) {
			builder.accept(Txt.t("cube_cache.tooltip." + (i + 1), english[i]).withStyle(ChatFormatting.GRAY));
		}
	}
}
