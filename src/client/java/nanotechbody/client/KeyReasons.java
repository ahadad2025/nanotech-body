package nanotechbody.client;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import nanotechbody.Txt;
import nanotechbody.client.mixin.HudAccessor;
import nanotechbody.form.DecoyRules;
import nanotechbody.form.FormSwitch;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.SizeRules;
import nanotechbody.form.WorldPowers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * (1.33.3) None of the mod's keys does nothing without a word. If nothing has come of a press a moment later, you're told why, in
 * the power wheel's own words. (With your nanites out the keys keep quiet: that's plain Minecraft, and they may be another mod's.)
 */
final class KeyReasons {
	private KeyReasons() {
	}

	/** So long a press has to show something (ticks): there and back again on a slow server. */
	private static final int WAIT = 8;

	private record Asked(int at, NanoState was, int size, boolean decoy, @Nullable Component said, int saidFor, String why) {
	}

	private static @Nullable Asked asked;

	/** A key pressed for the power the wheel knows by this id. */
	static void ask(final LocalPlayer player, final NanoState state, final int tick, final String id, final long bit, final String name) {
		if (!state.absorbed()) {
			return;
		}
		String why = off(state, bit, name);
		boolean known = false;
		if (why == null) {
			for (PowerWheel.Slot slot : PowerWheel.slotsFor(player)) {
				if (id.equals(slot.id())) {
					known = true;
					why = slot.whyNot();
					break;
				}
			}
		}
		if (why == null && !known && state.form() != NanoForm.HUMAN) {
			why = Txt.s("wheel.sentry.why_not", "Go back to your own body first");
		}
		because(player, state, tick, why);
	}

	/** The copy key: what you look at decides which copy it would be. */
	static void copy(final LocalPlayer player, final NanoState state, final int tick) {
		if (!state.absorbed() || state.form() == NanoForm.BLOCK || state.form() == NanoForm.MOB) {
			return;
		}
		final Entity target = NanoInput.copyTarget(player);
		final long bit = target instanceof Player ? NanoFeatures.MIMIC : target != null ? NanoFeatures.MOB_COPY : NanoFeatures.BLOCK;
		String why = off(state, bit, Txt.s("wheel.copy", "Copy"));
		if (why == null && !FormSwitch.copyKey(state.form())) {
			why = PowerWheel.switchWhyNot(state.form(), NanoForm.MOB);
		}
		because(player, state, tick, why != null ? why : target != null && state.form() != NanoForm.HUMAN ? Txt.s("wheel.sentry.why_not", "Go back to your own body first")
			: Txt.s("wheel.copy.why_not", "Look at a mob, a player or a block"));
	}

	/** Switched off, by you or by the world? (Null if not. Chilled says so itself: see NanoInput.cold.) */
	private static @Nullable String off(final NanoState state, final long bit, final String name) {
		if (state.feature(bit) || state.chilled() && state.switchedOn(bit)) {
			return null;
		}
		return !WorldPowers.allows(bit) ? Txt.s("label.power_not_here", "%s isn't allowed in this world", name)
			: Txt.s("label.power_off", "%s is switched off (switch it on with %s)", name, NanoInput.keyName(NanoInput.MENU_KEY));
	}

	/** If nothing comes of the key just pressed, this is why (null: no idea, so nothing's said). */
	static void because(final LocalPlayer player, final NanoState state, final int tick, final @Nullable String why) {
		if (why != null && state.absorbed()) {
			final HudAccessor hud = hud();
			asked = new Asked(tick, state, SizeRules.size(player), DecoyRules.out(player), hud.nanotech$getOverlayMessage(), hud.nanotech$getOverlayMessageTime(), why);
		}
	}

	static void tick(final LocalPlayer player, final NanoState state, final int tick) {
		final Asked ask = asked;
		if (ask == null || tick - ask.at < WAIT && tick >= ask.at) {
			return;
		}
		asked = null;
		final HudAccessor hud = hud();
		final boolean said = !Objects.equals(hud.nanotech$getOverlayMessage(), ask.said) && hud.nanotech$getOverlayMessageTime() > 0
			|| hud.nanotech$getOverlayMessageTime() > ask.saidFor;
		if (tick >= ask.at && !said && state.equals(ask.was) && SizeRules.size(player) == ask.size && DecoyRules.out(player) == ask.decoy && Minecraft.getInstance().gui.screen() == null) {
			NanoInput.label(ask.why);
		}
	}

	/** A right-click with one of the mod's items that came to nothing: what it's for, in the first words of its own tooltip. */
	static void item(final int tick) {
		final LocalPlayer player = Minecraft.getInstance().player;
		final ItemStack stack = player == null ? ItemStack.EMPTY : player.getMainHandItem();
		if (stack.isEmpty() || player.getCooldowns().isOnCooldown(stack) || stack.getItem() instanceof BlockItem || !BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("nanotechbody")) {
			return;
		}
		final StringBuilder all = new StringBuilder();
		for (final Component line : Screen.getTooltipFromItem(Minecraft.getInstance(), stack)) {
			if (line.getContents() instanceof TranslatableContents words && words.getKey().startsWith("nanotechbody.") && !words.getKey().equals("nanotechbody.stray_memory.tooltip.1")) {
				// (Chinese goes on without a space)
				all.append(all.length() == 0 || all.charAt(all.length() - 1) > 0x2E80 ? "" : " ").append(line.getString());
			}
		}
		final String text = firstWords(all.toString());
		if (!text.isEmpty()) {
			// (only if the item itself says nothing: see tick)
			final HudAccessor hud = hud();
			asked = new Asked(tick, NanoAttachments.get(player), SizeRules.size(player), DecoyRules.out(player), hud.nanotech$getOverlayMessage(), hud.nanotech$getOverlayMessageTime(), text);
		}
	}

	/** The first sentence, and of a long one no more than fits over the hotbar, up to a colon, a bracket or else a comma. */
	static String firstWords(final String all) {
		String text = all.trim();
		final Matcher end = SENTENCE.matcher(text);
		if (end.find()) {
			text = text.substring(0, end.start());
		}
		for (final Pattern breaks : text.length() > LONGEST ? new Pattern[] {BREAKS, COMMAS} : new Pattern[0]) {
			final Matcher one = breaks.matcher(text);
			int cut = -1;
			while (one.find() && one.start() <= LONGEST) {
				cut = one.start() >= 12 ? one.start() : cut;
			}
			if (cut > 0) {
				text = text.substring(0, cut);
				break;
			}
		}
		return text.replaceAll("[.。]$", "");
	}

	private static final int LONGEST = 78;
	private static final Pattern SENTENCE = Pattern.compile("(?<=[.!?])\\s|(?<=[。！？])(?=.)");
	private static final Pattern BREAKS = Pattern.compile(": |：| \\(|（|; |；");
	private static final Pattern COMMAS = Pattern.compile(", |，");

	private static HudAccessor hud() {
		return (HudAccessor) Minecraft.getInstance().gui.hud;
	}
}
