package nanotechbody.server;

import com.mojang.datafixers.util.Pair;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoUse;
import nanotechbody.item.NanoItems;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ChargedProjectiles;

/**
 * The world's side of an empty hand using what's inside (see NanoUse): the bow drawn, the crossbow charged or fired, the
 * shield raised, the spear held out for a charge (or jabbed with), with a copy of the thing inside; when the use ends,
 * what it did to the copy (its wear, a crossbow's load) goes back to the real one. Things inside never wear out: the
 * last use waits to be mended.
 */
public final class HandUseServer {
	private HandUseServer() {
	}

	/**
	 * Each player's use going on now: its number (so the player's game knows which one ended), and the copy's mark (kept
	 * here too: a copy worn out in use is gone, mark and all).
	 */
	private record Use(int seq, NanoUse.Mark mark) {
	}

	private static final Map<UUID, Use> USES = new HashMap<>();
	/** Each player's thrown trident (a hand's copy) on its way, until it's back in them. */
	private static final Map<UUID, net.minecraft.world.entity.projectile.arrow.ThrownTrident> THROWN = new HashMap<>();

	/** Is one of this player's uses of a hand's copy going on? */
	public static boolean using(final ServerPlayer player) {
		return USES.containsKey(player.getUUID());
	}

	/** The empty hand's right-click, with the choice the player's game saw, numbered by it. */
	public static void use(final ServerPlayer player, final int choice, final int seq) {
		final InsideKind kind = NanoUse.kind(choice);
		if (kind == null || player.isUsingItem() || !NanoUse.can(player) || NanoUse.choice(player) != choice) {
			stopped(player, seq);
			return;
		}
		if (kind == InsideKind.TRIDENT && recall(player)) {
			stopped(player, seq); // it was out: it comes straight back instead
			return;
		}
		final ItemStack real = Inside.of(player).get(kind);
		if (!NanoUse.usable(real) || player.getCooldowns().isOnCooldown(real)) {
			stopped(player, seq);
			return;
		}
		final ItemStack copy = NanoUse.copyFor(player, kind, real);
		final InteractionResult result = NanoUse.with(player, copy, () -> copy.use(player.level(), player, InteractionHand.MAIN_HAND));
		if (player.isUsingItem() && player.getUseItem() == copy) {
			USES.put(player.getUUID(), new Use(seq, copy.get(NanoItems.IN_USE))); // drawing, charging, blocking: the rest when it ends (see finished)
			return;
		}
		// a one-off (a loaded crossbow fired), or nothing (no arrows): what it did goes back now
		finished(player, copy);
		stopped(player, seq);
		if (result instanceof InteractionResult.Success success && success.swingSource() == InteractionResult.SwingSource.SERVER_ONLY) {
			player.swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, true);
		}
	}

	/**
	 * A use of a hand's copy has ended (or a one-off is done): what it did goes on the real one inside (see wearBack);
	 * others see the hand empty again; the player's game is told.
	 */
	public static void finished(final ServerPlayer player, final ItemStack copy) {
		final Use use = USES.remove(player.getUUID());
		final NanoUse.Mark mark = copy.has(NanoItems.IN_USE) ? copy.get(NanoItems.IN_USE) : use != null ? use.mark() : null;
		if (mark == null) {
			return;
		}
		if (use != null) {
			stopped(player, use.seq());
		}
		wearBack(player, copy, mark);
		// others saw the copy in the hand while it was in use: the hand as it really is
		player.level().getChunkSource().sendToTrackingPlayers(player,
			new ClientboundSetEquipmentPacket(player.getId(), List.of(Pair.of(EquipmentSlot.MAINHAND, player.getMainHandItem().copy()))));
	}

	/**
	 * What a hand's copy (marked so when it was made: worn out, it's gone, mark and all) went through goes on the real one
	 * inside: its wear (never past the last use: worn down to it, it waits there to be mended), and a crossbow's load.
	 */
	public static void wearBack(final ServerPlayer player, final ItemStack copy, final NanoUse.Mark mark) {
		final InsideKind kind = InsideKind.byOrdinal(mark.kind());
		if (kind == InsideKind.TRIDENT && copy.isEmpty()) {
			return; // thrown (a trident is never used up): its wear comes back with it (see cameBack)
		}
		final ItemStack real = kind == null ? ItemStack.EMPTY : Inside.of(player).get(kind);
		if (real.isEmpty() || !copy.isEmpty() && !real.is(copy.getItem())) {
			return;
		}
		if (real.isDamageableItem()) {
			final int damage = real.getDamageValue() + (copy.isEmpty() ? real.getMaxDamage() : copy.getDamageValue() - mark.startDamage());
			if (damage >= real.getMaxDamage() - 1 && real.getDamageValue() < real.getMaxDamage() - 1) {
				player.sendOverlayMessage(nanotechbody.Txt.t("inside.last_use", "Your %s is down to its last use: your nanites keep it from breaking. Mend it to use it again.",
					real.getHoverName()).withStyle(net.minecraft.ChatFormatting.YELLOW));
			}
			real.setDamageValue(Math.max(0, Math.min(real.getMaxDamage() - 1, damage)));
		}
		if (kind == InsideKind.CROSSBOW && !copy.isEmpty()) {
			final ChargedProjectiles loaded = copy.get(DataComponents.CHARGED_PROJECTILES);
			real.set(DataComponents.CHARGED_PROJECTILES, loaded != null ? loaded : ChargedProjectiles.EMPTY);
		}
		InsideServer.touched(player);
	}

	/** Tell the player's game that this use is over (or never began). */
	public static void stopped(final ServerPlayer player, final int seq) {
		if (ServerPlayNetworking.canSend(player, NanoPayloads.HandUseStop.TYPE)) {
			ServerPlayNetworking.send(player, new NanoPayloads.HandUseStop(seq));
		}
	}

	/** Gone (logged out): forget their use (and their trident on its way: it can't come back now, and just goes). */
	public static void forget(final ServerPlayer player) {
		USES.remove(player.getUUID());
		final net.minecraft.world.entity.projectile.arrow.ThrownTrident out = THROWN.remove(player.getUUID());
		if (out != null && !out.isRemoved()) {
			out.discard();
		}
		tridentOut(player, -1);
	}

	// ------------------------------------------------------------------ the trident thrown

	/** A hand's copy of the trident inside was thrown (see mixin.ThrownTridentCopyMixin). */
	public static void thrown(final ServerPlayer player, final net.minecraft.world.entity.projectile.arrow.ThrownTrident trident) {
		final net.minecraft.world.entity.projectile.arrow.ThrownTrident before = THROWN.put(player.getUUID(), trident);
		if (before != null && before != trident && !before.isRemoved()) {
			before.discard(); // (only one out at a time)
		}
		tridentOut(player, trident.getId());
	}

	/**
	 * The player's trident on its way is called back: it turns round at once and streams back into them. False if none
	 * is out (one left in another world, or gone, is let go: a new one can be thrown).
	 */
	public static boolean recall(final ServerPlayer player) {
		final net.minecraft.world.entity.projectile.arrow.ThrownTrident out = THROWN.get(player.getUUID());
		if (out == null) {
			return false;
		}
		if (out.isRemoved() || out.level() != player.level()) {
			THROWN.remove(player.getUUID());
			if (!out.isRemoved()) {
				out.discard();
			}
			tridentOut(player, -1);
			return false;
		}
		((nanotechbody.server.TridentRecall) out).nanotech$recall();
		return true;
	}

	/**
	 * A thrown copy came back to its owner (they touched it on its way back, or where it lay): it goes back into them, not
	 * into the inventory, and its wear goes on the trident inside (see wearBack). Nobody else can pick one up.
	 */
	public static void cameBack(final ServerPlayer player, final net.minecraft.world.entity.projectile.arrow.ThrownTrident trident) {
		if (THROWN.get(player.getUUID()) == trident) {
			THROWN.remove(player.getUUID());
			tridentOut(player, -1);
		}
		final ItemStack stack = trident.getPickupItemStackOrigin();
		final NanoUse.Mark mark = stack.get(NanoItems.IN_USE);
		if (mark != null) {
			wearBack(player, stack, mark);
		}
	}

	/** Tell the player's game where their trident is (its entity's number; -1: back in them), see NanoInput.tridentOut. */
	private static void tridentOut(final ServerPlayer player, final int entityId) {
		if (ServerPlayNetworking.canSend(player, NanoPayloads.HandUseStop.TYPE)) {
			ServerPlayNetworking.send(player, new NanoPayloads.HandUseStop(entityId < 0 ? -1 : -2 - entityId));
		}
	}
}
