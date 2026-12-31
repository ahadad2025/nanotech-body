package nanotechbody.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

/**
 * Popular mods use many of the same letters (a voice chat mod, map mods, a shader mod). When one of Nanotech Body's
 * keys is also another mod's (or the game's) key, pressing it does both, which is confusing the first time it happens.
 * So the first world you join each time you start the game, any shared keys are listed in chat once, with a link to
 * change them, and (1.33.3) one that leaves them all to the others: every power is on the power wheel, too.
 */
public final class KeyClash {
	private KeyClash() {
	}

	private static boolean told;

	/** One of our keys, and what else is on it. */
	private record Shared(KeyMapping ours, List<KeyMapping> others) {
	}

	private static List<Shared> find(final Minecraft minecraft) {
		final List<Shared> found = new ArrayList<>();
		for (KeyMapping ours : NanoInput.ALL_KEYS) {
			if (ours.isUnbound()) {
				continue;
			}
			final List<KeyMapping> others = new ArrayList<>();
			for (KeyMapping other : minecraft.options.keyMappings) {
				if (other != ours && !other.isUnbound() && other.getCategory() != ours.getCategory() && ours.same(other) && !onlyElsewhere(other)) {
					others.add(other);
				}
			}
			if (!others.isEmpty()) {
				found.add(new Shared(ours, others));
			}
		}
		return found;
	}

	/** Keys that never count while you play: the game's own F3 combinations (F3 + B and so on), spectator-only ones, and (1.33.3) those that only work in menus (JEI's). */
	private static boolean onlyElsewhere(final KeyMapping other) {
		return other.getCategory().id().toString().contains("jei") || other.getCategory() == KeyMapping.Category.DEBUG || other.getCategory() == KeyMapping.Category.SPECTATOR;
	}

	/** Each of our keys that's also bound to something else, as "V: Scan pulse and Voice chat settings". */
	public static List<String> shared(final Minecraft minecraft) {
		final List<String> lines = new ArrayList<>();
		for (Shared one : find(minecraft)) {
			final List<String> names = new ArrayList<>();
			one.others().forEach(other -> names.add(Component.translatable(other.getName()).getString()));
			lines.add(Txt.s("key_clash.line", "%s: %s and %s", one.ours().getTranslatedKeyMessage().getString(),
				Component.translatable(one.ours().getName()).getString(), String.join(", ", names)));
		}
		return lines;
	}

	/** (1.33.3) Leaves the shared keys to the others. The wheel's own key stays, and so do the two that aren't on it: the powers screen's and the zoom's. */
	public static void free(final Minecraft minecraft) {
		final List<String> freed = new ArrayList<>();
		for (Shared one : find(minecraft)) {
			if (one.ours() != NanoInput.WHEEL_KEY && one.ours() != NanoInput.MENU_KEY && one.ours() != NanoInput.ZOOM_KEY) {
				freed.add(one.ours().getTranslatedKeyMessage().getString());
				one.ours().setKey(InputConstants.UNKNOWN);
			}
		}
		KeyMapping.resetMapping();
		minecraft.options.save();
		// (what's left is known: not said again at the next start)
		NanoSettings.clashesTold = which(shared(minecraft));
		NanoSettings.save();
		say(minecraft, (freed.isEmpty() ? Txt.t("key_clash.none", "None of your keys is shared any more")
			: Txt.t("key_clash.freed", "Done: %s only belong to your other mods now. Those powers are on the power wheel: hold %s", String.join(", ", freed),
				NanoInput.keyName(NanoInput.WHEEL_KEY))).withStyle(ChatFormatting.AQUA));
	}

	private static int which(final List<String> shared) {
		return String.join("\n", shared).hashCode();
	}

	private static void say(final Minecraft minecraft, final Component line) {
		minecraft.gui.hud.getChat().addClientSystemMessage(line);
	}

	private static MutableComponent link(final Component words, final String command, final Component tip) {
		return words.copy().withStyle(style -> style.withColor(ChatFormatting.YELLOW).withUnderlined(true).withClickEvent(new ClickEvent.RunCommand(command)).withHoverEvent(new HoverEvent.ShowText(tip)));
	}

	public static void check(final Minecraft minecraft) {
		if (told || minecraft.player == null) {
			return;
		}
		told = true;
		final List<String> shared = shared(minecraft);
		if (shared.isEmpty()) {
			return;
		}
		// (1.9.0: said once, not every time the game starts: again only if the shared keys change, say with a new mod. The
		// powers screen's "Keys for every power..." is there for changing them any time)
		if (NanoSettings.clashesTold == which(shared)) {
			return;
		}
		NanoSettings.clashesTold = which(shared);
		NanoSettings.save();
		tell(minecraft, shared);
	}

	/** The note in the chat. */
	public static void tell(final Minecraft minecraft, final List<String> shared) {
		say(minecraft, Txt.t("key_clash.title", "Nanotech Body: some keys are also used by something else, so pressing one does both:").withStyle(ChatFormatting.AQUA));
		for (String line : shared) {
			say(minecraft, Component.literal("  " + line).withStyle(ChatFormatting.GRAY));
		}
		say(minecraft, Component.empty()
			.append(link(Txt.t("key_clash.change_keys", "[Change keys]"), "/nano keys", Txt.t("key_clash.tip", "Opens Controls > Key Binds (Nanotech Body's keys are under their own heading)")))
			.append("  ")
			.append(link(Txt.t("key_clash.free", "[Leave these keys to the others]"), "/nano keys free",
				Txt.t("key_clash.free_tip", "Takes this mod's powers off the keys in this list. All of them are on the power wheel, too (hold %s)", NanoInput.keyName(NanoInput.WHEEL_KEY)))));
	}
}
