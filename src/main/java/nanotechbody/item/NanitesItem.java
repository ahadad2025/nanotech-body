package nanotechbody.item;

import nanotechbody.NanoSounds;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoState;
import nanotechbody.server.NanoServer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A handful of nanites. Right-click once to absorb them: they flow into you and your body
 * becomes nanite cubes, with every power that comes with it. (/nano expel gives them back.)
 */
public class NanitesItem extends Item {
	public NanitesItem(final Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		final NanoState state = NanoAttachments.get(player);
		if (state.absorbed()) {
			if (player instanceof ServerPlayer serverPlayer) {
				serverPlayer.sendOverlayMessage(Component.literal("Your nanites are already part of you"));
			}
			return InteractionResult.FAIL;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			NanoServer.setForm(serverPlayer, state.withAbsorbed(true));
			final ItemStack stack = player.getItemInHand(hand);
			// what's enchanted onto them goes into the suit
			nanotechbody.server.SuitEnchanting.absorbed(serverPlayer, stack);
			stack.consume(1, player);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.ABSORB, SoundSource.PLAYERS, 1.0F, 1.0F);
			serverPlayer.sendOverlayMessage(Component.literal("The nanites are part of you now"));
			// (the key shows as whatever the player has it bound to)
			serverPlayer.sendSystemMessage(Component.literal("Hold ").append(Component.keybind("key.nanotechbody.wheel"))
				.append(" for the power wheel: everything you can do right now, around your crosshair. Press ")
				.append(Component.keybind("key.nanotechbody.menu"))
				.append(" (or Nanotech Body on the pause menu) to see your powers, how to use each one, and switch them on or off."
					+ " /nano help lists them in chat.")
				.withStyle(ChatFormatting.AQUA));
			if (nanotechbody.form.EnergyRules.fair(serverPlayer)) {
				serverPlayer.sendSystemMessage(Component.literal("In survival your powers run on nanite energy (the bar over your hunger):"
					+ " it refills when you stop and stand on something.").withStyle(ChatFormatting.AQUA));
			}
		}
		return InteractionResult.SUCCESS;
	}
}
