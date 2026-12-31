package nanotechbody.item;

import nanotechbody.Txt;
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
 * becomes nanite cubes, with every power that comes with it. Taking them out again (the power wheel, the powers
 * screen or /nano expel) gives this same item back, with what the suit has by then (takenOut).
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
				serverPlayer.sendOverlayMessage(Txt.t("nanites_item.your_nanites_are_already_part", "Your nanites are already part of you"));
			}
			return InteractionResult.FAIL;
		}
		if (player instanceof ServerPlayer serverPlayer) {
			NanoServer.setForm(serverPlayer, state.withAbsorbed(true));
			// the first time in this world: the big moment (and the first-steps checklist after it); later, a short one
			final boolean first = !nanotechbody.server.Advance.done(serverPlayer, "part_of_you");
			nanotechbody.server.Advance.award(serverPlayer, "part_of_you");
			if (net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(serverPlayer, nanotechbody.net.NanoPayloads.TakeIn.TYPE)) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(serverPlayer, new nanotechbody.net.NanoPayloads.TakeIn(first));
			}
			final ItemStack stack = player.getItemInHand(hand);
			// what's enchanted onto them goes into the suit, a kinetic charge they were holding goes back into you, and
			// the item itself is kept as it was, for when you take them out again
			nanotechbody.server.SuitEnchanting.absorbed(serverPlayer, stack);
			final int chilled = takenIn(serverPlayer, stack);
			// what they carry (taken out with "Keep items with nanites" on, or with no room) goes back inside you
			nanotechbody.server.InsideServer.absorbed(serverPlayer, stack);
			stack.consume(1, player);
			level.playSound(null, player.getX(), player.getY(), player.getZ(), NanoSounds.ABSORB, SoundSource.PLAYERS, 1.0F, 1.0F);
			serverPlayer.sendOverlayMessage(chilled > 0
				? Txt.t("nanites_item.part_of_you_chilled", "The nanites are part of you now, still chilled for a moment")
				: Txt.t("nanites_item.the_nanites_are_part_of", "The nanites are part of you now"));
			// (the key shows as whatever the player has it bound to)
			serverPlayer.sendSystemMessage(Txt.t("nanites_item.welcome", "Hold %s for the power wheel: everything you can do right now, around your crosshair. Press %s (or Nanotech Body on the"
				+ " pause menu) to see your powers, how to use each one, and switch them on or off. /nano help lists them in chat.",
				Component.keybind("key.nanotechbody.wheel"), Component.keybind("key.nanotechbody.menu"))
				.withStyle(ChatFormatting.AQUA));
			serverPlayer.sendSystemMessage(Txt.t("nanites_item.out_again", "Want them out again? The power wheel has \u201c%s\u201d.",
				Txt.t("wheel.take_out", "Take nanites out")).withStyle(ChatFormatting.AQUA)); // (1.33.3)
			if (nanotechbody.form.EnergyRules.fair(serverPlayer)) {
				serverPlayer.sendSystemMessage(Txt.t("nanites_item.energy_tip", "In survival your powers run on nanite energy (the bar over your hunger): it refills when you stop and stand on something, and slowly while you glide.").withStyle(ChatFormatting.AQUA));
			}
		}
		return InteractionResult.SUCCESS;
	}

	/**
	 * Absorbing: the item is kept (less what goes into you: the enchantments, the charge, a chill), its charge goes into
	 * you, and nanites that haven't thawed yet carry on thawing in you, at the usual speed, from wherever they got to.
	 * Returns how long that chill is (ticks; 0 for none).
	 */
	private static int takenIn(final ServerPlayer player, final ItemStack stack) {
		final long now = player.level().getServer().overworld().getGameTime();
		final int cold = NaniteChill.count(stack, now, NaniteChill.HAND); // (it's in your hand)
		final ItemStack kept = stack.copyWithCount(1);
		kept.remove(net.minecraft.core.component.DataComponents.ENCHANTMENTS);
		kept.remove(NanoItems.SUIT_OFF);
		kept.remove(NanoItems.CHILL);
		nanotechbody.server.InsideServer.carry(kept, java.util.List.of()); // (what they carry goes back inside you)
		final Integer charge = kept.remove(NanoItems.KINETIC_CHARGE);
		// (1.14.0: the upgrades fed to them come back with them; nanites never fed bring none)
		final Integer upgrades = kept.remove(NanoItems.UPGRADES);
		if (upgrades != null && upgrades != 0) {
			player.setAttached(NanoAttachments.UPGRADES, upgrades);
		} else {
			player.removeAttached(NanoAttachments.UPGRADES);
		}
		player.setAttached(NanoAttachments.ABSORBED_NANITES, kept);
		if (charge != null && charge > 0) {
			NanoAttachments.setCharge(player, Math.max(NanoAttachments.charge(player), charge));
		}
		if (cold <= 0) {
			return 0;
		}
		final int ticks = NaniteChill.bodyTicks(cold);
		nanotechbody.server.ChillServer.fromNanites(player, ticks);
		return NanoAttachments.get(player).chilled() ? ticks : 0;
	}

	/** Destroyed (burnt, blown up, fallen in the void) while carrying things: they spill out, as a shulker box's would. */
	@Override
	public void onDestroyed(final net.minecraft.world.entity.item.ItemEntity entity) {
		final java.util.List<ItemStack> carried = nanotechbody.server.InsideServer.carried(entity.getItem());
		if (!carried.isEmpty()) {
			entity.getItem().remove(NanoItems.CARRIED);
			net.minecraft.world.item.ItemUtils.onContainerDestroyed(entity, carried.stream());
		}
	}

	/** Carrying things that wear: one bar for all of them together (how much wear they have left between them). */
	@Override
	public boolean isBarVisible(final ItemStack stack) {
		return nanotechbody.form.Inside.wears(nanotechbody.server.InsideServer.carried(stack));
	}

	@Override
	public int getBarWidth(final ItemStack stack) {
		return Math.round(13.0F * nanotechbody.form.Inside.left(nanotechbody.server.InsideServer.carried(stack)));
	}

	@Override
	public int getBarColor(final ItemStack stack) {
		return net.minecraft.util.Mth.hsvToRgb(nanotechbody.form.Inside.left(nanotechbody.server.InsideServer.carried(stack)) / 3.0F, 1.0F, 1.0F);
	}

	/**
	 * Taking your nanites out: the Nanites item you absorbed (a new one if they went in some other way), carrying the
	 * suit's enchantments (which ones are off too, see SuitEnchanting.expelled) and the kinetic charge you were holding.
	 */
	public static ItemStack takenOut(final ServerPlayer player, final int chilled) {
		final ItemStack kept = player.removeAttached(NanoAttachments.ABSORBED_NANITES);
		final ItemStack nanites = kept != null && kept.is(NanoItems.NANITES) ? kept.copyWithCount(1) : new ItemStack(NanoItems.NANITES);
		nanotechbody.server.SuitEnchanting.expelled(player, nanites);
		// (1.14.0: the upgrades belong to the nanites: they go with them)
		final Integer upgrades = player.removeAttached(NanoAttachments.UPGRADES);
		nanites.remove(NanoItems.UPGRADES);
		if (upgrades != null && upgrades != 0) {
			nanites.set(NanoItems.UPGRADES, upgrades);
		}
		final int charge = NanoAttachments.charge(player);
		nanites.remove(NanoItems.KINETIC_CHARGE);
		if (charge > 0) {
			nanites.set(NanoItems.KINETIC_CHARGE, charge);
			NanoAttachments.setCharge(player, 0);
		}
		nanites.remove(NanoItems.CHILL);
		if (chilled > 0) {
			// taken out chilled: they keep thawing from where they'd got to, far more slowly out of you (see NaniteChill)
			NaniteChill.chill(nanites, player.level().getServer().overworld().getGameTime(), chilled);
		}
		return nanites;
	}
}
