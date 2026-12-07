package nanotechbody.client.look;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.NanotechBody;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.DecoyRules;
import nanotechbody.form.KineticRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.NanoTools;
import nanotechbody.form.SizeRules;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;

/**
 * Control hints: while you're in a form, a short list in the top-left corner of what your keys do in it right now,
 * powers that work on top of it included (dig with an empty hand on a wall, send a decoy from the glider, and so on),
 * the way superhero mods show a suit's keys. Only powers that are switched on are listed, with your own key bindings.
 * In your own body it only shows something worth knowing: a decoy out, a charge ready, a giant or tiny you.
 * Switched off with "Control hints" on the powers screen (or /nano hints off).
 */
public final class ControlHints {
	private ControlHints() {
	}

	private static final int TITLE = 0xFF7FE8FF;
	private static final int KEY = 0xFFFFFFFF;
	private static final int TEXT = 0xFFB8C4CC;

	/** One line: what to press, and what it does. */
	private record Line(String keys, String does) {
	}

	public static void register() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "control_hints"),
			ControlHints::draw);
	}

	private static String key(final KeyMapping mapping) {
		return mapping.getTranslatedKeyMessage().getString();
	}

	/** How to start a power: its gesture if that's on, else its own key if one is set (null: no way right now). */
	private static String starter(final int gesture, final String gestureKeys, final KeyMapping own) {
		if (NanoSettings.gesture(gesture)) {
			return gestureKeys;
		}
		return own.isUnbound() ? null : key(own);
	}

	/** The title and lines for this player right now (no lines: nothing to show). */
	static List<Line> lines(final LocalPlayer player, final NanoState state, final Options keys, final StringBuilder title) {
		final List<Line> lines = new ArrayList<>();
		final String jump = key(keys.keyJump);
		final String crouch = key(keys.keyShift);
		final boolean tools = NanoTools.on(player);
		final boolean decoy = state.feature(NanoFeatures.DECOY) && DecoyRules.sendsFrom(state.form()) || DecoyRules.out(player);
		// growing works where there's room around you and your keys are free: gliding, on thrusters, rolling (not on a wall:
		// a bigger you won't fit against it); tiny needs crouch held too, which is only free while gliding
		final boolean grow = state.feature(NanoFeatures.SIZE)
			&& (state.form() == NanoForm.GLIDER || state.form() == NanoForm.THRUST || state.form() == NanoForm.BALL);
		final boolean landing = state.feature(NanoFeatures.LANDING);
		final boolean blast = state.feature(NanoFeatures.KINETIC) && KineticRules.releasesFrom(state.form())
			&& NanoAttachments.charge(player) >= KineticRules.MIN_RELEASE;
		switch (state.form()) {
			case CLIMB -> {
				title.append("Wall climber");
				lines.add(new Line("Move keys", "climb"));
				lines.add(new Line(jump, "leap off"));
				lines.add(new Line(crouch, "let go"));
				if (state.feature(NanoFeatures.CHAMELEON)) {
					lines.add(new Line("Hold still", "blend into the wall"));
				}
				if (tools) {
					lines.add(new Line("Empty hand", "dig"));
				}
			}
			case GLIDER -> {
				title.append("Glider");
				lines.add(new Line("Look down / up", "dive / float"));
				if (state.feature(NanoFeatures.THRUST)) {
					final String start = starter(nanotechbody.form.Gestures.THRUST, jump, NanoInput.THRUST_KEY);
					if (start != null) {
						lines.add(new Line(start, nanotechbody.form.EnergyRules.affords(player, nanotechbody.form.EnergyRules.THRUST_START)
							? "thrusters" : "thrusters (not enough energy)"));
					}
				}
				if (landing) {
					lines.add(new Line("Hold " + crouch + " as you land", "superhero landing"));
				}
				if (state.feature(NanoFeatures.CLIMB) && NanoSettings.gesture(nanotechbody.form.Gestures.CLIMB)) {
					lines.add(new Line("Fly into a wall holding " + key(keys.keyUp), "grab it"));
				}
			}
			case THRUST -> {
				title.append("Thrusters");
				lines.add(new Line(jump + " / " + crouch, "up / down"));
				lines.add(new Line(key(keys.keySprint), "boost"));
				lines.add(new Line(jump + " twice", "thrusters off"));
				if (landing) {
					lines.add(new Line("Hold " + crouch + " as you land", "superhero landing"));
				}
				if (tools) {
					lines.add(new Line("Empty hand", "dig"));
				}
			}
			case BALL -> {
				title.append("Ball");
				lines.add(new Line("Hold " + jump, "bounce higher"));
				lines.add(new Line("Hold " + crouch, "brake"));
				lines.add(new Line("Tap " + crouch, "stand up"));
				if (state.feature(NanoFeatures.KINETIC) && NanoAttachments.charge(player) >= KineticRules.MIN_RELEASE) {
					lines.add(new Line("Roll into something", "kinetic blast"));
				}
			}
			case SWARM -> {
				title.append("Scout swarm");
				lines.add(new Line(jump + " / " + crouch, "up / down"));
				lines.add(new Line(crouch + " + " + jump, "pull back together"));
			}
			case BLOCK -> {
				title.append("Block disguise");
				lines.add(new Line("Tap " + crouch, "lock to the block grid"));
				lines.add(new Line("Double-tap " + crouch, "change back"));
			}
			case SQUEEZE -> {
				title.append("Squeeze");
				lines.add(new Line("Let go of " + crouch, "stand up (with room)"));
				if (tools) {
					lines.add(new Line("Empty hand", "dig on ahead"));
				}
			}
			case BOAT -> {
				title.append("Boat");
				lines.add(new Line(jump, "get out and swim"));
				lines.add(new Line(crouch, "dive under and swim"));
			}
			case MOB -> {
				title.append("Mob copy");
				lines.add(new Line("Double-tap " + crouch + " looking away", "change back"));
				if (tools) {
					lines.add(new Line("Empty hand", "dig"));
				}
			}
			case WALL -> {
				title.append("Shield wall");
				if (!NanoInput.WALL_KEY.isUnbound()) {
					lines.add(new Line("Let go of " + key(NanoInput.WALL_KEY), "pull it back in"));
				}
			}
			case BRIDGE -> {
				title.append("Bridge");
				lines.add(new Line("Walk across", "it pulls in behind you"));
			}
			case GRAPPLE -> {
				title.append("Grapple arm");
				lines.add(new Line(jump + " or " + crouch, "let go"));
			}
			default -> {
				// your own body: only what's worth knowing right now
			}
		}
		if (blast) {
			final String start = starter(nanotechbody.form.Gestures.BLAST, crouch + " + punch", NanoInput.BLAST_KEY);
			if (start != null) {
				lines.add(new Line(start, "kinetic blast"));
			}
		}
		final boolean own = state.form() == NanoForm.HUMAN;
		if (!NanoInput.DECOY_KEY.isUnbound()) {
			if (DecoyRules.out(player)) {
				lines.add(new Line(key(NanoInput.DECOY_KEY), "call your decoy back"));
			} else if (decoy && !own) {
				lines.add(new Line(key(NanoInput.DECOY_KEY), "send out a decoy"));
			}
		}
		if (!NanoInput.SIZE_KEY.isUnbound()) {
			if (SizeRules.size(player) != SizeRules.NORMAL) {
				lines.add(new Line(key(NanoInput.SIZE_KEY), "back to your own size"));
			} else if (grow) {
				lines.add(new Line(key(NanoInput.SIZE_KEY), state.form() == NanoForm.GLIDER
					? "giant (" + crouch + " + " + key(NanoInput.SIZE_KEY) + ": tiny)" : "giant"));
			}
		}
		// nanite-ed blocks or water: carrying some, or looking at your own (first, and named, in your own body)
		final nanotechbody.client.seed.SeedClient.Hint seeds = nanotechbody.client.seed.SeedClient.hint(Minecraft.getInstance());
		if (seeds != null) {
			final List<Line> seedLines = new ArrayList<>();
			for (String[] line : seeds.lines()) {
				seedLines.add(new Line(line[0], line[1]));
			}
			if (own) {
				lines.addAll(0, seedLines);
				title.append(seeds.title());
			} else {
				lines.addAll(seedLines);
			}
		}
		// an enchanted book in hand with something the suit can take: the suit key soaks it in
		Line book = null;
		if (state.absorbed() && !NanoInput.SUIT_KEY.isUnbound()) {
			final net.minecraft.world.item.ItemStack held = nanotechbody.server.SuitEnchanting.isBook(player.getMainHandItem()) ? player.getMainHandItem()
				: nanotechbody.server.SuitEnchanting.isBook(player.getOffhandItem()) ? player.getOffhandItem() : null;
			if (held != null && nanotechbody.form.SuitEnchants.merge(nanotechbody.form.SuitEnchants.of(player),
				held.getOrDefault(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS,
					net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY)).any()) {
				book = new Line(key(NanoInput.SUIT_KEY), "soak this book into your suit");
			}
		}
		if (own && !lines.isEmpty() && seeds == null) {
			title.append(SizeRules.size(player) != SizeRules.NORMAL ? SizeRules.name(SizeRules.size(player))
				: DecoyRules.out(player) ? "Decoy out" : "Charged up");
		}
		if (book != null) {
			if (title.isEmpty()) {
				title.append("Enchanted book");
			}
			lines.add(0, book);
		}
		if (own && lines.isEmpty() && !NanoSettings.wheelUsed && !NanoInput.WHEEL_KEY.isUnbound()) {
			// new to the powers: where to find them all (until the wheel's been opened once)
			title.append("Nanotech Body");
			lines.add(new Line(key(NanoInput.MENU_KEY), "your powers, and how to use them"));
		}
		if (!lines.isEmpty() && !NanoInput.WHEEL_KEY.isUnbound()) {
			lines.add(new Line("Hold " + key(NanoInput.WHEEL_KEY), "power wheel"));
		}
		return lines;
	}

	/** The hint box as text, for the tests: "title: keys does; keys does" (empty: none). */
	public static String describe(final LocalPlayer player) {
		final StringBuilder title = new StringBuilder();
		final List<Line> lines = lines(player, NanoAttachments.get(player), Minecraft.getInstance().options, title);
		final StringBuilder text = new StringBuilder(title).append(':');
		for (Line line : lines) {
			text.append(' ').append(line.keys()).append(' ').append(line.does()).append(';');
		}
		return lines.isEmpty() ? "nothing" : text.toString();
	}

	private static void draw(final GuiGraphicsExtractor graphics, final DeltaTracker delta) {
		final Minecraft minecraft = Minecraft.getInstance();
		final LocalPlayer player = minecraft.player;
		// (the whole HUD, this included, is left out when it's hidden with F1)
		// (nor while the power wheel is open: it shows everything itself)
		if (player == null || !NanoSettings.hints || !NanoInput.worldHasMod() || minecraft.debugEntries.isOverlayVisible()
			|| minecraft.gui.screen() instanceof nanotechbody.client.PowerWheel) {
			return;
		}
		final NanoState state = NanoAttachments.get(player);
		if (!state.absorbed() || !state.feature(NanoFeatures.MASTER)) {
			return;
		}
		final StringBuilder title = new StringBuilder();
		final List<Line> lines = lines(player, state, minecraft.options, title);
		if (lines.isEmpty()) {
			return;
		}
		final Font font = minecraft.font;
		int width = font.width(title.toString());
		for (Line line : lines) {
			width = Math.max(width, font.width(line.keys() + "  " + line.does()));
		}
		final int x = 6;
		// (below the suit's visor corner when you're suited up)
		final int y = state.suited() ? 30 : 6;
		final int height = 11 + lines.size() * 10;
		graphics.fill(x - 3, y - 3, x + width + 3, y + height, 0x70000000);
		graphics.text(font, title.toString(), x, y, TITLE, true);
		int row = y + 12;
		for (Line line : lines) {
			graphics.text(font, line.keys(), x, row, KEY, true);
			graphics.text(font, line.does(), x + font.width(line.keys() + "  "), row, TEXT, true);
			row += 10;
		}
	}
}
