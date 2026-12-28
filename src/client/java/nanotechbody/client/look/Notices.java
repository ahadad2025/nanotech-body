package nanotechbody.client.look;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.NanoAttachments;
import nanotechbody.item.NanoItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Items;

/**
 * One-time notes in the corner box (1.9.0): each new thing teaches itself once, then gets out of the way. The first Seed
 * Nanites you pick up say what they're for, the first copper you get (with no nanites in you) says what it makes, and the
 * first scan shows its colour key. Holding the Nanites item says what right-click does. A note shows in the place of the
 * control hints for a few seconds (and not at all with the hints switched off).
 */
public final class Notices {
	private Notices() {
	}

	/** A piece of a line, in its own color. */
	public record Piece(String text, int color) {
	}

	private static final int KEY = 0xFFFFFFFF;
	private static final int TEXT = 0xFFB8C4CC;

	private static String title = "";
	private static List<Piece[]> lines = List.of();
	/** When the note showing goes away (System.currentTimeMillis), or 0 for none. */
	private static long until;

	/** Shows a note for this many seconds. */
	public static void show(final String noteTitle, final List<Piece[]> noteLines, final float seconds) {
		title = noteTitle;
		lines = List.copyOf(noteLines);
		until = System.currentTimeMillis() + (long) (seconds * 1000.0F);
	}

	/** The note showing now: its title first, then its lines (null if none). */
	static Notice current(final Minecraft minecraft) {
		if (until != 0L && System.currentTimeMillis() < until) {
			return new Notice(title, lines);
		}
		until = 0L;
		final LocalPlayer player = minecraft.player;
		if (player != null && (player.getMainHandItem().is(NanoItems.NANITES) || player.getOffhandItem().is(NanoItems.NANITES))
			&& !NanoAttachments.get(player).absorbed()) {
			// holding the Nanites item with none in you: how to take them in (design 10)
			final List<Piece[]> how = new ArrayList<>();
			how.add(new Piece[] {new Piece(minecraft.options.keyUse.getTranslatedKeyMessage().getString() + "  ", KEY),
				new Piece(Txt.s("notice.nanites.right_click", "take the nanites in"), TEXT)});
			how.add(new Piece[] {new Piece(Txt.s("notice.nanites.after", "Then hold %s for the power wheel", NanoInput.WHEEL_KEY.getTranslatedKeyMessage().getString()),
				TEXT)});
			return new Notice(Txt.s("notice.nanites.title", "Nanites"), how);
		}
		return null;
	}

	record Notice(String title, List<Piece[]> lines) {
	}

	/** The checks for one-time notes, every tick (with or without nanites in you). */
	public static void tick(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || !NanoSettings.hints || !NanoInput.worldHasMod()) {
			return;
		}
		if (!NanoSettings.shown(NanoSettings.Once.SEED_NANITES) && player.getInventory().contains(stack -> stack.is(NanoItems.SEED_NANITES))) {
			// the first Seed Nanites you ever pick up (design 3)
			NanoSettings.markShown(NanoSettings.Once.SEED_NANITES);
			show(Txt.s("notice.seed.title", "Seed Nanites"), List.of(
				new Piece[] {new Piece(Txt.s("notice.seed.craft", "Craft more: a copper ingot, iron nuggets and redstone."), TEXT)},
				new Piece[] {new Piece(Txt.s("notice.seed.what", "Press %s to see what they make.", NanoInput.MENU_KEY.getTranslatedKeyMessage().getString()), KEY)}),
				10.0F);
		} else if (!NanoSettings.shown(NanoSettings.Once.COPPER) && !NanoAttachments.get(player).absorbed()
			&& player.getInventory().contains(stack -> stack.is(Items.COPPER_INGOT) || stack.is(Items.RAW_COPPER))) {
			// the first copper (mined or smelted), with no nanites in you (design 2)
			NanoSettings.markShown(NanoSettings.Once.COPPER);
			show(Txt.s("notice.copper.title", "Copper"), List.of(
				new Piece[] {new Piece(Txt.s("notice.copper.makes", "Copper, iron nuggets and redstone make Seed Nanites."), TEXT)},
				new Piece[] {new Piece(Txt.s("notice.copper.what", "Press %s to see what they're for.", NanoInput.MENU_KEY.getTranslatedKeyMessage().getString()), KEY)}),
				8.0F);
		}
	}

	/** The first drop ever drawn in to you (1.12.0): what's happening, and where to switch it off. */
	public static void pulled() {
		if (NanoSettings.shown(NanoSettings.Once.PULL) || !NanoSettings.hints) {
			return;
		}
		NanoSettings.markShown(NanoSettings.Once.PULL);
		show(Txt.s("notice.pull.title", "Drops come to you"), List.of(
			new Piece[] {new Piece(Txt.s("notice.pull.what", "Drops within 3 blocks that you can see come to you along a thread."), TEXT)},
			new Piece[] {new Piece(Txt.s("notice.pull.off", "Switch it off on the powers screen (%s).", NanoInput.MENU_KEY.getTranslatedKeyMessage().getString()), KEY)}),
			8.0F);
	}

	/** You dug an ore or a tree's log with the bare nanite hand, standing (1.12.0): crouching would have taken the rest. Once. */
	public static void veinHint() {
		if (NanoSettings.shown(NanoSettings.Once.VEIN) || !NanoSettings.hints) {
			return;
		}
		NanoSettings.markShown(NanoSettings.Once.VEIN);
		show(Txt.s("notice.vein.title", "Take the whole vein"), List.of(
			new Piece[] {new Piece(Txt.s("notice.vein.crouch", "Crouch while you dig an ore or a tree's log with your bare hand:"), TEXT)},
			new Piece[] {new Piece(Txt.s("notice.vein.rest", "the touching ones come out too."), TEXT)}),
			8.0F);
	}

	/** The lava shell came up (1.13.0): "Your nanites took the heat"; the first time, what it is and the wait too. */
	public static void lavaShell() {
		final Piece[] heat = {new Piece(Txt.s("lava_shell.took_the_heat", "Your nanites took the heat"), HEAT)};
		if (NanoSettings.shown(NanoSettings.Once.LAVA_SHELL) || !NanoSettings.hints) {
			show(Txt.s("notice.lava_shell.title", "Lava shell"), List.<Piece[]>of(heat), 3.0F);
			return;
		}
		NanoSettings.markShown(NanoSettings.Once.LAVA_SHELL);
		show(Txt.s("notice.lava_shell.title", "Lava shell"), List.of(heat,
			new Piece[] {new Piece(Txt.s("notice.lava_shell.what", "Up to 2 seconds of no burning, and it pushes you out."), TEXT)},
			new Piece[] {new Piece(Txt.s("notice.lava_shell.wait", "Then it needs 30 seconds before it can come back."), TEXT)}),
			8.0F);
	}

	/** The lava shell ran out of energy and cracked (1.13.0). */
	public static void lavaShellCracked() {
		show(Txt.s("notice.lava_shell.title", "Lava shell"), List.<Piece[]>of(new Piece[] {
			new Piece(Txt.s("lava_shell.cracked", "Your shell cracked: out of energy"), CRACKED)}), 3.0F);
	}

	/** The lava shell's notes: the heat taken, and a crack. */
	private static final int HEAT = 0xFFFFA050;
	private static final int CRACKED = 0xFFFF6A5A;

	/** After your first scan ever: what its colours mean, for 10 seconds (design 16). */
	public static void scanned() {
		if (NanoSettings.shown(NanoSettings.Once.SCAN_KEY) || !NanoSettings.hints) {
			return;
		}
		NanoSettings.markShown(NanoSettings.Once.SCAN_KEY);
		show(Txt.s("notice.scan.title", "The scan's colors", new Object[0]), scanKey(), 10.0F);
	}

	/** The scan's colour key, line by line. */
	public static List<Piece[]> scanKey() {
		return List.of(
			new Piece[] {new Piece(Txt.s("notice.scan.red", "Red") + " ", 0xFFFF4040), new Piece(Txt.s("notice.scan.monsters", "monsters") + "   ", TEXT),
				new Piece(Txt.s("notice.scan.green", "Green") + " ", 0xFF50FF70), new Piece(Txt.s("notice.scan.creatures", "other creatures") + "   ", TEXT),
				new Piece(Txt.s("notice.scan.gold", "Gold") + " ", 0xFFFFD040), new Piece(Txt.s("notice.scan.players", "players"), TEXT)},
			new Piece[] {new Piece(Txt.s("notice.scan.cyan", "Cyan") + " ", 0xFF40E8FF), new Piece(Txt.s("notice.scan.nanite_mobs",
				"nanite mobs (some drop Seed Nanites)"), TEXT)},
			new Piece[] {new Piece(Txt.s("notice.scan.boxes", "Boxes, by ore:") + " ", TEXT),
				new Piece(Txt.s("notice.scan.diamond", "diamond") + " ", 0xFF5CF2E8), new Piece(Txt.s("notice.scan.iron", "iron") + " ", 0xFFE8C8A8),
				new Piece(Txt.s("notice.scan.gold_ore", "gold") + " ", 0xFFFFD43C), new Piece(Txt.s("notice.scan.redstone", "redstone") + " ", 0xFFFF3030),
				new Piece(Txt.s("notice.scan.lapis", "lapis"), 0xFF6080FF)},
			new Piece[] {new Piece(Txt.s("notice.scan.emerald", "emerald") + " ", 0xFF3BE36A), new Piece(Txt.s("notice.scan.coal", "coal") + " ", 0xFF8A8A8A),
				new Piece(Txt.s("notice.scan.copper", "copper") + " ", 0xFFE8803C), new Piece(Txt.s("notice.scan.quartz", "quartz") + " ", 0xFFF4F0E8),
				new Piece(Txt.s("notice.scan.debris", "ancient debris"), 0xFFB0603C)},
			new Piece[] {new Piece(Txt.s("notice.scan.lava", "Orange") + " ", 0xFFFF7A1A), new Piece(Txt.s("notice.scan.lava_what", "lava") + "   ", TEXT),
				new Piece(Txt.s("notice.scan.water", "Blue") + " ", 0xFF5AA0FF), new Piece(Txt.s("notice.scan.water_what", "water underground"), TEXT)},
			new Piece[] {new Piece(Txt.s("notice.scan.look", "Look straight at a box to see what's in it."), TEXT)});
	}

	/** The note showing now as text, for the tests ("title: line; line"), or "nothing". */
	public static String describe(final Minecraft minecraft) {
		final Notice notice = current(minecraft);
		if (notice == null) {
			return "nothing";
		}
		final StringBuilder text = new StringBuilder(notice.title()).append(':');
		for (Piece[] line : notice.lines()) {
			text.append(' ');
			for (Piece piece : line) {
				text.append(piece.text());
			}
			text.append(';');
		}
		return text.toString();
	}
}
