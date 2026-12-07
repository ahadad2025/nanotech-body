package nanotechbody.gadget;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * A Nanite Tag: put it on a pet (or any creature) and you see it through walls for good, wherever it wanders (only you).
 * Crouch and right-click it with an empty hand to take the tag back.
 */
public class NaniteTagItem extends Item {
	public NaniteTagItem(final Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult interactLivingEntity(final ItemStack stack, final Player player, final LivingEntity target, final InteractionHand hand) {
		if (target instanceof Player) {
			player.sendOverlayMessage(Component.literal("Tags are for creatures (a Tracker Dart works on players)"));
			return InteractionResult.FAIL;
		}
		if (Trackers.until(target, player.getUUID()) == Trackers.FOREVER) {
			player.sendOverlayMessage(Component.literal("Your tag's already on it"));
			return InteractionResult.FAIL;
		}
		if (player.level() instanceof ServerLevel level) {
			Trackers.tag(level, target, player, Trackers.FOREVER);
			stack.consume(1, player);
			player.sendOverlayMessage(Component.literal("Tagged: you'll see this ").append(target.getName()).append(" through walls"));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder,
		final TooltipFlag flag) {
		builder.accept(Component.literal("Put it on a pet (or any creature): you").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.literal("see it through walls for good (only you).").withStyle(ChatFormatting.GRAY));
		builder.accept(Component.literal("Crouch and right-click it with an empty").withStyle(ChatFormatting.DARK_GRAY));
		builder.accept(Component.literal("hand to take the tag back.").withStyle(ChatFormatting.DARK_GRAY));
	}
}
