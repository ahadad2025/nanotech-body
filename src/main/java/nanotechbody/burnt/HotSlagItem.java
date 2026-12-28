package nanotechbody.burnt;

import java.util.function.Consumer;
import nanotechbody.Txt;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

public class HotSlagItem extends Item {
	public static final int BURNS = 1600;

	public HotSlagItem(final Properties properties) {
		super(properties);
	}

	static void fling(final Level level, final Player player) {
		Slag slag = new Slag(Burnt.SLAG, level);
		slag.setOwner(player);
		slag.setPos(player.getX(), player.getEyeY() - 0.1, player.getZ());
		slag.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.2F, 1.0F);
		level.addFreshEntity(slag);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		level.playSound(
			null,
			player.getX(),
			player.getY(),
			player.getZ(),
			SoundEvents.SNOWBALL_THROW,
			SoundSource.NEUTRAL,
			0.5F,
			0.35F / (level.getRandom().nextFloat() * 0.4F + 0.8F)
		);
		if (!level.isClientSide()) {
			fling(level, player);
		}

		player.awardStat(Stats.ITEM_USED.get(this));
		stack.consume(1, player);
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(final ItemStack stack, final TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder, final TooltipFlag flag) {
		builder.accept(Txt.t("hot_slag.tooltip.1", "Throw it: it sticks and burns.", new Object[0]).withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("hot_slag.tooltip.2", "Or burn it: as good as coal in a furnace.", new Object[0]).withStyle(ChatFormatting.GRAY));
	}
}
