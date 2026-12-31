package nanotechbody.client.look;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import nanotechbody.client.NanoInput;
import nanotechbody.client.NanoSettings;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;

/**
 * The first-steps checklist (1.11.0, design 9): the first time your nanites go in, the corner box lists the five things
 * that sell the mod (a scan, thrusters, a glide, a superhero landing, the power wheel), each ticked with a soft click as
 * you do it. All five: "You're ready", for a few seconds, and never again. Kept with this game's settings; the hints
 * switch hides it, like every hint.
 */
public final class FirstSteps {
	private FirstSteps() {
	}

	public static final int SCAN = 1;
	public static final int THRUST = 2;
	public static final int GLIDE = 4;
	public static final int LANDING = 8;
	public static final int WHEEL = 16;
	public static final int ALL = SCAN | THRUST | GLIDE | LANDING | WHEEL;
	/** Started by the first take-in in a world (players who had nanites before 1.11.0 never get it). */
	public static final int STARTED = 64;
	/** All done: shown "You're ready", then never again. */
	public static final int FINISHED = 128;
	/** How long "You're ready" stays (ms). */
	private static final long READY_FOR = 8000L;
	private static long finishedAt = -1L;

	/** The first take-in's big moment has ended (see BigMoment): the checklist slides in, unless it's been done before. */
	public static void start() {
		if ((NanoSettings.firstSteps & (STARTED | FINISHED)) == 0) {
			set(NanoSettings.firstSteps | STARTED);
		}
	}

	/** Every tick: being on thrusters or the glider ticks those two. */
	public static void tick(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null) {
			return;
		}
		final NanoState state = NanoAttachments.get(player);
		if (state.form() == NanoForm.THRUST) {
			done(THRUST);
		} else if (state.form() == NanoForm.GLIDER) {
			done(GLIDE);
		}
	}

	/** One of the five done (only counts while the checklist is up). */
	public static void done(final int step) {
		final int now = NanoSettings.firstSteps;
		if ((now & STARTED) == 0 || (now & FINISHED) != 0 || (now & step) != 0) {
			return;
		}
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player != null) {
			minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.25F, 1.6F);
		}
		int next = now | step;
		if ((next & ALL) == ALL) {
			next |= FINISHED;
			finishedAt = System.currentTimeMillis();
			if (minecraft.player != null) {
				minecraft.player.playSound(SoundEvents.PLAYER_LEVELUP, 0.35F, 1.4F);
			}
			if (ClientPlayNetworking.canSend(NanoPayloads.Action.TYPE)) {
				ClientPlayNetworking.send(new NanoPayloads.Action(NanoPayloads.Action.FIRST_STEPS_DONE)); // ("Up and away")
			}
		}
		set(next);
	}

	private static void set(final int value) {
		NanoSettings.firstSteps = value;
		NanoSettings.save();
	}

	/** Is it showing (started and not finished, or "You're ready" still up)? */
	public static boolean showing() {
		final int now = NanoSettings.firstSteps;
		return (now & STARTED) != 0 && ((now & FINISHED) == 0 || finishedAt >= 0L && System.currentTimeMillis() - finishedAt < READY_FOR);
	}

	/** (1.33.3) Rows no wider than the list of controls: [its mark (none on a line's second row), the words, the line's mark]. */
	private static List<String[]> inRows(final Font font, final List<String[]> lines, final int room) {
		final List<String[]> rows = new ArrayList<>();
		for (String[] line : lines) {
			String mark = line[0];
			String row = "";
			for (String word : line[1].split(" ")) {
				if (!row.isEmpty() && font.width(line[0] + row + " " + word) > room) {
					rows.add(new String[] {mark, row, line[0]});
					mark = "";
					row = "";
				}
				row = row.isEmpty() ? word : row + " " + word;
			}
			rows.add(new String[] {mark, row, line[0]});
		}
		return rows;
	}

	/** Draws the checklist's box with its top at y; returns how tall it was (0: not showing). */
	public static int draw(final GuiGraphicsExtractor graphics, final Font font, final int y) {
		if (!showing()) {
			return 0;
		}
		final Minecraft minecraft = Minecraft.getInstance();
		final int now = NanoSettings.firstSteps;
		final String title = Txt.s("first_steps.title", "First steps");
		final List<String[]> lines = new ArrayList<>();
		if ((now & FINISHED) != 0) {
			lines.add(new String[] {"", Txt.s("first_steps.ready", "You're ready. Press %s any time for the rest.", key(NanoInput.MENU_KEY))});
		} else {
			final String jump = minecraft.options.keyJump.getTranslatedKeyMessage().getString();
			final String crouch = minecraft.options.keyShift.getTranslatedKeyMessage().getString();
			lines.add(step(now, SCAN, NanoInput.SCAN_KEY.isUnbound() ? Txt.s("first_steps.scan_wheel", "Scan: on the power wheel (hold %s)", key(NanoInput.WHEEL_KEY))
				: Txt.s("first_steps.scan", "Scan: press %s", key(NanoInput.SCAN_KEY))));
			lines.add(step(now, THRUST, Txt.s("first_steps.thrust", "Thrusters: %s twice in the air", jump)));
			lines.add(step(now, GLIDE, Txt.s("first_steps.glide", "Glide: %s in the air, up high", jump)));
			lines.add(step(now, LANDING, Txt.s("first_steps.landing", "Superhero landing: hold %s as you land", crouch)));
			lines.add(step(now, WHEEL, Txt.s("first_steps.wheel", "Power wheel: hold %s", key(NanoInput.WHEEL_KEY))));
			if (!NanoSettings.simpleControls) {
				lines.add(new String[] {"", Txt.s("first_steps.trackpad", "On a trackpad? Try Simple controls (press %s)", key(NanoInput.MENU_KEY))});
			}
		}
		final List<String[]> rows = inRows(font, lines, ControlHints.room(graphics.guiWidth()));
		int width = font.width(title);
		for (String[] line : rows) {
			width = Math.max(width, font.width(line[2] + line[1]) + 2);
		}
		final int x = Corner.x(graphics.guiWidth(), width);
		final int height = 11 + rows.size() * 10;
		graphics.fill(x - 3, y - 3, x + width + 3, y + height, 0x58000000);
		graphics.text(font, title, x, y, 0xFFFFE27A, true);
		int row = y + 12;
		for (String[] line : rows) {
			if (!line[0].isEmpty()) {
				graphics.text(font, line[0], x, row, line[2].equals("✔ ") ? 0xFF7FE87F : 0xFF909090, true);
			}
			graphics.text(font, line[1], x + font.width(line[2]), row, line[2].equals("✔ ") ? 0xFF9FB0A0 : 0xFFFFFFFF, true);
			row += 10;
		}
		return height + 3;
	}

	private static String[] step(final int now, final int step, final String text) {
		return new String[] {(now & step) != 0 ? "✔ " : "□ ", text};
	}

	private static String key(final net.minecraft.client.KeyMapping mapping) {
		return NanoInput.keyName(mapping);
	}
}
