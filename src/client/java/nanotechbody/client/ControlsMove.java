package nanotechbody.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * 1.16.0, one press for each power: the main powers have their own keys now (B the ball, Y the scout swarm, M copying
 * what you look at), the emote gives up B (it's on the power wheel), and the two-key moves are off to begin with.
 * Settings from before move over once, the first time a world is joined: each key still where it always was goes to its
 * new one (never onto a key something else already has: that one stays unset, and Controls has it), and the combos go off
 * if they'd never been touched (see NanoSettings.load). Anything set by hand stays as it was. Then one line in chat says
 * what moved. A new player has the new keys already, and nothing to say.
 */
public final class ControlsMove {
	private ControlsMove() {
	}

	/** Something moved: say so in chat, once there's a world with the mod (and once ever). */
	private static boolean toTell;

	/** Joining a world (the game's own keys are read by then): moves what's due, once. */
	public static void join(final Minecraft minecraft) {
		if (NanoSettings.controls >= NanoSettings.CONTROLS) {
			return;
		}
		boolean moved = NanoSettings.combosMoved;
		// (the emote leaves B first, for the ball)
		moved |= move(minecraft, NanoInput.EMOTE_KEY, InputConstants.KEY_B, -1);
		moved |= move(minecraft, NanoInput.BALL_KEY, -1, InputConstants.KEY_B);
		moved |= move(minecraft, NanoInput.SWARM_KEY, -1, InputConstants.KEY_Y);
		moved |= move(minecraft, NanoInput.COPY_KEY, -1, InputConstants.KEY_M);
		if (moved) {
			KeyMapping.resetMapping();
			minecraft.options.save();
		}
		NanoSettings.controls = NanoSettings.CONTROLS;
		NanoSettings.save();
		NanoInput.sendGestures();
		toTell = moved && !NanoSettings.shown(NanoSettings.Once.CONTROLS);
	}

	/** One key, from its old default (-1: not set) to its new one (-1: not set), if it's still on the old one. True if it moved. */
	private static boolean move(final Minecraft minecraft, final KeyMapping key, final int was, final int now) {
		final boolean there = was < 0 ? key.isUnbound() : key.matches(InputConstants.Type.KEYBOARD.getOrCreate(was));
		if (!there) {
			return false;
		}
		final InputConstants.Key to = now < 0 ? InputConstants.UNKNOWN : InputConstants.Type.KEYBOARD.getOrCreate(now);
		if (now >= 0) {
			for (KeyMapping other : minecraft.options.keyMappings) {
				// (the game's own F3 combinations, F3 + B and so on, and spectator-only keys don't really share: see KeyClash)
				if (other != key && !other.isUnbound() && other.matches(to) && other.getCategory() != KeyMapping.Category.DEBUG
					&& other.getCategory() != KeyMapping.Category.SPECTATOR) {
					return false; // (something else has that key already: this one stays unset, for Controls)
				}
			}
		}
		key.setKey(to);
		return true;
	}

	/** Every tick: the note, once there's a world with the mod to say it in. */
	public static void tell(final Minecraft minecraft) {
		if (!toTell || minecraft.player == null || minecraft.gui.screen() != null) {
			return;
		}
		toTell = false;
		NanoSettings.markShown(NanoSettings.Once.CONTROLS);
		final List<String> keys = new ArrayList<>();
		add(keys, NanoInput.BALL_KEY, Txt.s("controls_move.ball", "ball"));
		add(keys, NanoInput.SWARM_KEY, Txt.s("controls_move.swarm", "scout swarm"));
		add(keys, NanoInput.COPY_KEY, Txt.s("controls_move.copy", "copy what you look at"));
		minecraft.gui.hud.getChat().addClientSystemMessage(Txt.t("controls_move.title", "Nanotech Body 1.16: one press for each power.")
			.withStyle(ChatFormatting.AQUA));
		if (!keys.isEmpty()) {
			minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal("  " + Txt.s("controls_move.keys", "New keys: %s.", String.join(", ", keys)))
				.withStyle(ChatFormatting.GRAY));
		}
		minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal("  " + Txt.s("controls_move.rest",
			"Hold %s for everything else. Double-tap crouch, crouch + jump and sprint + crouch are off now: switch them back on with %s.",
			NanoInput.WHEEL_KEY.getTranslatedKeyMessage().getString(), NanoInput.MENU_KEY.getTranslatedKeyMessage().getString()))
			.withStyle(ChatFormatting.GRAY));
	}

	private static void add(final List<String> keys, final KeyMapping key, final String does) {
		if (!key.isUnbound()) {
			keys.add(Txt.s("controls_move.key", "%s %s", key.getTranslatedKeyMessage().getString(), does));
		}
	}
}
