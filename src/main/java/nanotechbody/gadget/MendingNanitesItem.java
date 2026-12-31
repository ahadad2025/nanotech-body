package nanotechbody.gadget;

import nanotechbody.Txt;
import java.util.function.Consumer;
import nanotechbody.NanoSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A vial of Mending Nanites: hold it in one hand and something worn out in the other (a tool, a weapon, armor, an elytra,
 * a shield), and hold right-click: the nanites crawl over it and knit it back together. The vial runs dry as it goes.
 * With the other hand empty and nanites in you, it mends everything inside them and everything you wear at once, all
 * at the same pace (see InsideServer.mendAll): the same points per use either way.
 */
public class MendingNanitesItem extends Item {
	/** How much it mends each tick it's held (points of durability; the vial loses one use per tick). */
	public static final int POINTS = 5;
	/** Uses in a full vial: {@code USES * POINTS} points of mending, about one diamond tool's worth. */
	public static final int USES = 300;

	public MendingNanitesItem(final Properties properties) {
		super(properties);
	}

	/** Can these nanites mend that: something that wears out, and has? */
	public static boolean mendable(final ItemStack stack) {
		return !stack.isEmpty() && stack.isDamageableItem() && stack.isDamaged() && !(stack.getItem() instanceof MendingNanitesItem);
	}

	private static InteractionHand other(final InteractionHand hand) {
		return hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
	}

	/** The other hand empty, nanites in you, and something inside them (or worn) to mend: everything at once. */
	private static boolean mendsInside(final Player player, final InteractionHand hand) {
		return player.getItemInHand(other(hand)).isEmpty() && nanotechbody.form.NanoAttachments.get(player).absorbed()
			&& nanotechbody.server.InsideServer.anythingToMend(player);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		final ItemStack target = player.getItemInHand(other(hand));
		if (mendsInside(player, hand)) {
			player.startUsingItem(hand);
			return InteractionResult.CONSUME;
		}
		if (target.isEmpty() && nanotechbody.form.NanoAttachments.get(player).absorbed()) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Txt.t("mending.nothing_inside", "Nothing in your nanites or on you needs mending (or hold something in your other hand)"));
			}
			return InteractionResult.FAIL;
		}
		if (!mendable(target)) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage((target.isEmpty() ? Txt.t("mending.hold_something", "Hold something to mend in your other hand")
					: target.isDamageableItem() && !target.is(this) ? Txt.t("mending.not_worn", "That isn't worn") : Txt.t("mending.cant_mend", "Nanites can't mend that")));
			}
			return InteractionResult.FAIL;
		}
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(final ItemStack stack, final LivingEntity user) {
		return 72000;
	}

	@Override
	public ItemUseAnimation getUseAnimation(final ItemStack stack) {
		return ItemUseAnimation.BRUSH;
	}

	@Override
	public void onUseTick(final Level level, final LivingEntity entity, final ItemStack stack, final int ticksRemaining) {
		if (!(entity instanceof Player player) || !(level instanceof ServerLevel)) {
			return;
		}
		final InteractionHand hand = player.getUsedItemHand();
		final ItemStack target = player.getItemInHand(other(hand));
		final boolean all = target.isEmpty();
		if (all) {
			// everything inside your nanites and everything you wear, the most worn (for its size) first, point by point
			if (nanotechbody.server.InsideServer.mendAll(player, POINTS) == 0) {
				player.stopUsingItem();
				return;
			}
		} else if (!mendable(target)) {
			player.stopUsingItem();
			return;
		} else {
			target.setDamageValue(target.getDamageValue() - Math.min(target.getDamageValue(), POINTS));
		}
		final int age = this.getUseDuration(stack, entity) - ticksRemaining;
		if (age % 4 == 0) {
			level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), SoundEvents.AMETHYST_CLUSTER.stepSound().orElseThrow(), SoundSource.PLAYERS, 0.5F,
				1.6F + level.getRandom().nextFloat() * 0.3F);
		}
		if (all ? !nanotechbody.server.InsideServer.anythingToMend(player) : !target.isDamaged()) {
			// good as new
			level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.4F);
			level.playSound(null, player.getX(), player.getY() + 1.0, player.getZ(), NanoSounds.GATHER, SoundSource.PLAYERS, 0.4F, 1.5F);
			player.stopUsingItem();
			player.sendOverlayMessage(Txt.t("mending.done", "Good as new"));
			player.getCooldowns().addCooldown(stack, 20); // (the button's still down: not again at once, and then "That isn't worn")
		}
		if (!player.getAbilities().instabuild) {
			stack.hurtAndBreak(1, player, hand);
		}
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder,
		final TooltipFlag flag) {
		builder.accept(Txt.t("mending_nanites_item.hold_something_worn_in_your", "Hold something worn in your other hand").withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("mending_nanites_item.and_hold_right_click_the", "and hold right-click: the nanites knit it").withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("mending_nanites_item.back_together", "back together.").withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("mending_nanites_item.other_hand_empty", "Other hand empty: everything inside your").withStyle(ChatFormatting.DARK_AQUA));
		builder.accept(Txt.t("mending_nanites_item.everything_at_once", "nanites and everything you wear, at once.").withStyle(ChatFormatting.DARK_AQUA));
	}
}
