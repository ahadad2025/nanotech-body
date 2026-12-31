package nanotechbody.server;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import nanotechbody.Txt;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoUse;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * (1.33.3) Something new inside you: how you use it, in the chat (it stays readable there), once for each kind until the
 * game's started again. Before, a trident went in and nothing said that your right-click has to be set to it first.
 */
public final class InsideHow {
	private static final Map<UUID, Set<InsideKind>> TOLD = new HashMap<>();

	private InsideHow() {
	}

	static void tell(final ServerPlayer player, final InsideKind kind, final ItemStack thing) {
		final Component how = how(player, kind, thing);
		if (how != null && TOLD.computeIfAbsent(player.getUUID(), id -> EnumSet.noneOf(InsideKind.class)).add(kind)) {
			player.sendSystemMessage(how);
		}
	}

	private static Component how(final ServerPlayer player, final InsideKind kind, final ItemStack thing) {
		final Component name = thing.getHoverName();
		final Component crouch = Component.keybind("key.sneak");
		return switch (kind) {
			case BOW, CROSSBOW, SHIELD, SPEAR, TRIDENT -> NanoUse.kind(NanoUse.choice(player)) == kind ? null
				: Txt.t("inside.how.right_click", "To use your %s, put it on your right-click: hold %s and press %s with an empty hand, then pick \u201c%s\u201d.",
					name, crouch, Component.keybind("key.nanotechbody.suit"), now(NanoUse.choice(player)));
			case MACE -> Txt.t("inside.how.mace", "Hold %s as you land from high up, and your %s comes down with you.", crouch, name);
			case ELYTRA -> Txt.t("inside.how.elytra", "Your glider flies on your %s now: faster, and %s boosts you.", name, Component.keybind("key.sprint"));
			case SHULKER_BOX -> Txt.t("inside.how.pocket", "It's a pocket now. Its button is in your inventory.");
			case LIGHTNING_ROD -> Txt.t("inside.how.lightning", "In a thunderstorm, out under the sky, lightning strikes you instead now, and overcharges you.");
			case PICKAXE, AXE, SHOVEL, HOE, SHEARS, SWORD -> Txt.t("inside.how.tool", "Your empty hand turns into it by itself when you need it.");
			default -> null; // (the Heat Coil says it on itself, and the Stray Memory's told when it goes in)
		};
	}

	/** What the right-click's tile on the Inside you page says right now. */
	private static Component now(final int choice) {
		return switch (choice) {
			case NanoUse.BOW -> Txt.t("wheel.inside.right_click.bow", "Right-click: bow");
			case NanoUse.CROSSBOW -> Txt.t("wheel.inside.right_click.crossbow", "Right-click: crossbow");
			case NanoUse.SHIELD -> Txt.t("wheel.inside.right_click.shield", "Right-click: shield");
			case NanoUse.SPEAR -> Txt.t("wheel.inside.right_click.spear", "Right-click: spear charge");
			case NanoUse.TRIDENT -> Txt.t("wheel.inside.right_click.trident", "Right-click: trident");
			default -> Txt.t("wheel.inside.right_click.grapple", "Right-click: grapple");
		};
	}
}
