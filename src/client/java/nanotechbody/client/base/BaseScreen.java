package nanotechbody.client.base;

import java.util.List;
import java.util.UUID;
import nanotechbody.Txt;
import nanotechbody.base.BasePayloads;
import nanotechbody.base.BaseScreenServer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * The Base screen (right-click a rod with an empty hand, or "Base" on the power wheel): the dome's switch, how it looks
 * inside, who its Nanite Beacons give their powers to, and who you've let in (and who's near to let in). Only its owner
 * changes things; friends can look.
 */
public final class BaseScreen extends Screen {
	private static final int WIDE = 260;
	private static final int MAX_LISTED = 5;
	private static final UUID NOBODY = new UUID(0L, 0L);
	private final BaseScreenServer.View view;
	private int infoTop;
	private int friendsTop;
	private int nearTop;
	/**
	 * 1.19.0: where the lists go and how many of each fit. On a screen too short for everything in one column (a
	 * laptop's, at a big GUI scale), the lists go in a second column beside the switches, and each shows what fits
	 * above Done (Done used to land on top of them).
	 */
	private int listX;
	private int listWide = WIDE;
	private int friendsShown;
	private int nearShown;

	private BaseScreen(final BaseScreenServer.View view) {
		super(view.head().mine() ? Txt.t("base.screen.yours", "Your base") : Txt.t("base.screen.whose", "%s's base", view.head().owner()));
		this.view = view;
	}

	public static void open(final BaseScreenServer.View view) {
		final Minecraft minecraft = Minecraft.getInstance();
		minecraft.gui.setScreen(new BaseScreen(view));
	}

	/** "Base" on the power wheel: the server opens it for the dome you're in, or your nearest. */
	public static void ask() {
		ClientPlayNetworking.send(new BasePayloads.Act(NOBODY, BaseScreenServer.OPEN, 0, NOBODY, ""));
	}

	private void send(final int action, final int value) {
		ClientPlayNetworking.send(new BasePayloads.Act(view.head().set(), action, value, NOBODY, ""));
	}

	private void send(final int action, final BaseScreenServer.Who who) {
		ClientPlayNetworking.send(new BasePayloads.Act(view.head().set(), action, 0, who.id(), who.name()));
	}

	/** The lines saying how big it is: as wide as the screen allows, up to a little more than the switches. */
	private int infoWide() {
		return Math.min(this.width - 16, WIDE + 60);
	}

	private static int listHigh(final int head, final int shown, final int all) {
		return head + (all == 0 ? 12 : shown * 20 + (all > shown ? 10 : 0)) + 6;
	}

	private static Component friendsHeading() {
		return Txt.t("base.screen.friends", "Let in (can build, open and use things inside)").withStyle(ChatFormatting.AQUA);
	}

	/** The friends' heading's height, on as many lines as the column needs. */
	private int friendsHead(final int wide) {
		return 12 + (this.font.split(friendsHeading(), wide).size() - 1) * (this.font.lineHeight + 1);
	}

	@Override
	protected void init() {
		final BaseScreenServer.Head head = view.head();
		final boolean mine = head.mine();
		int y = Math.max(8, this.height / 2 - 130);
		this.infoTop = y + 16;
		// (below the lines saying how big it is, however many they take in this language)
		y = this.infoTop + this.font.split(info(head), this.infoWide()).size() * (this.font.lineHeight + 1) + 8;
		final int switches = (head.formed() ? 1 : 0) + 2 + (head.audience() >= 0 ? 1 : 0);
		final int bottom = this.height - 32; // (Done's top, less a gap)
		final int friendsAll = view.friends().size();
		final int nearAll = view.near().size();
		final int oneColumn = y + switches * 24 + 6 + listHigh(this.friendsHead(WIDE), Math.min(MAX_LISTED, friendsAll), friendsAll)
			+ listHigh(12, Math.min(MAX_LISTED, nearAll), nearAll);
		final boolean twoColumns = oneColumn > bottom && this.width >= 2 * 140 + 30;
		final int wide = twoColumns ? Math.min(WIDE, (this.width - 30) / 2) : WIDE;
		final int x = twoColumns ? this.width / 2 - wide - 5 : (this.width - WIDE) / 2;
		this.listX = twoColumns ? this.width / 2 + 5 : x;
		this.listWide = wide;
		final int listsTop = twoColumns ? y : y + switches * 24 + 6;
		// how many names fit in each list above Done: the near ones get at least a row, the rest go to the friends
		final int heading = this.friendsHead(wide);
		final int rows = Math.max(2, (bottom - listsTop - heading - 12 - 2 * 6 - 10) / 20);
		this.nearShown = Math.min(Math.min(MAX_LISTED, nearAll), Math.max(1, rows - Math.min(MAX_LISTED, friendsAll)));
		this.friendsShown = Math.min(Math.min(MAX_LISTED, friendsAll), Math.max(1, rows - this.nearShown));
		if (head.formed()) {
			final CycleButton<Boolean> dome = CycleButton.onOffBuilder(head.on())
				.withTooltip(on -> Tooltip.create(on ? Txt.t("base.screen.on", "On: keeps hostile mobs and other players' changes out")
					: Txt.t("base.screen.off", "Off: a plain area for now")))
				.create(x, y, wide, 20, Txt.t("base.screen.dome", "Dome"), (button, value) -> send(BaseScreenServer.SWITCH, value ? 1 : 0));
			dome.active = mine;
			this.addRenderableWidget(dome);
			y += 24;
		}
		final CycleButton<Integer> sky = CycleButton.<Integer>builder(value -> switch (value) {
			case 1 -> Txt.t("base.screen.sky.day", "Always day");
			case 2 -> Txt.t("base.screen.sky.sunset", "Sunset");
			default -> Txt.t("base.screen.sky.real", "The real sky");
		}, head.sky())
			.withValues(List.of(0, 1, 2))
			.withTooltip(value -> Tooltip.create(Txt.t("base.screen.sky.about",
				"How the sky looks from inside the dome. Only how it looks: the time of day outside doesn't change.")))
			.create(x, y, wide, 20, Txt.t("base.screen.sky", "Sky inside"), (button, value) -> send(BaseScreenServer.SKY, value));
		sky.active = mine;
		this.addRenderableWidget(sky);
		y += 24;
		final CycleButton<Integer> bright = CycleButton.<Integer>builder(value -> switch (value) {
			case 0 -> Txt.t("base.screen.bright.0", "Not at all");
			case 1 -> Txt.t("base.screen.bright.1", "A little");
			case 3 -> Txt.t("base.screen.bright.3", "A lot");
			case 4 -> Txt.t("base.screen.bright.4", "Like daylight");
			default -> Txt.t("base.screen.bright.2", "Some");
		}, head.bright())
			.withValues(List.of(0, 1, 2, 3, 4))
			.withTooltip(value -> Tooltip.create(Txt.t("base.screen.bright.about",
				"How lit up everything inside the dome looks to everyone in it (only the look: mobs can't spawn inside anyway).")))
			.create(x, y, wide, 20, Txt.t("base.screen.bright", "Lit up inside"), (button, value) -> send(BaseScreenServer.BRIGHT, value));
		bright.active = mine;
		this.addRenderableWidget(bright);
		y += 24;
		if (head.audience() >= 0) {
			final CycleButton<Integer> audience = CycleButton.<Integer>builder(value -> switch (value) {
				case 0 -> Txt.t("base.screen.audience.0", "Only you");
				case 1 -> Txt.t("base.screen.audience.1", "You and your friends");
				default -> Txt.t("base.screen.audience.2", "Everyone");
			}, head.audience())
				.withValues(List.of(0, 1, 2))
				.create(x, y, wide, 20, Txt.t("base.screen.audience", "Nanite Beacon powers"), (button, value) -> send(BaseScreenServer.AUDIENCE, value));
			audience.active = mine;
			this.addRenderableWidget(audience);
			y += 24;
		}
		y = listsTop;
		this.friendsTop = y;
		y += heading;
		for (int i = 0; i < this.friendsShown; i++) {
			final BaseScreenServer.Who friend = view.friends().get(i);
			final Button out = Button.builder(Txt.t("base.screen.take_out", "Take out"), button -> send(BaseScreenServer.TAKE_OUT, friend))
				.bounds(this.listX + this.listWide - 80, y, 80, 18).build();
			out.active = mine;
			this.addRenderableWidget(out);
			y += 20;
		}
		y += friendsAll == 0 ? 12 : friendsAll > this.friendsShown ? 10 : 0;
		y += 6;
		this.nearTop = y;
		y += 12;
		for (int i = 0; i < this.nearShown; i++) {
			final BaseScreenServer.Who near = view.near().get(i);
			final Button in = Button.builder(Txt.t("base.screen.let_in", "Let in"), button -> send(BaseScreenServer.LET_IN, near))
				.bounds(this.listX + this.listWide - 80, y, 80, 18).build();
			in.active = mine;
			this.addRenderableWidget(in);
			y += 20;
		}
		y += nearAll == 0 ? 12 : nearAll > this.nearShown ? 10 : 0;
		this.addRenderableWidget(Button.builder(net.minecraft.network.chat.CommonComponents.GUI_DONE, button -> this.onClose())
			.bounds(this.width / 2 - 50, Math.min(this.height - 26, Math.max(y, twoColumns ? listsTop + switches * 24 : y) + 10), 100, 20).build());
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		final BaseScreenServer.Head head = view.head();
		final int cx = this.width / 2;
		final int x = this.listX;
		graphics.centeredText(this.font, this.title.copy().withStyle(ChatFormatting.BOLD), cx, this.infoTop - 16, 0xFF7FE8FF);
		int y = this.infoTop;
		for (net.minecraft.util.FormattedCharSequence line : this.font.split(info(head), this.infoWide())) {
			graphics.centeredText(this.font, line, cx, y, 0xFFC0C8D0);
			y += this.font.lineHeight + 1;
		}
		// (the friends' heading on as many lines as the column needs)
		int row = this.friendsTop;
		for (net.minecraft.util.FormattedCharSequence line : this.font.split(friendsHeading(), this.listWide)) {
			graphics.text(this.font, line, x, row, 0xFF7FE8FF);
			row += this.font.lineHeight + 1;
		}
		row = this.friendsTop + this.friendsHead(this.listWide);
		if (view.friends().isEmpty()) {
			graphics.text(this.font, Txt.t("base.screen.no_friends", "Nobody yet"), x + 8, row + 2, 0xFF909090);
		}
		for (int i = 0; i < this.friendsShown; i++) {
			graphics.text(this.font, this.fit(view.friends().get(i).name()), x + 8, row + 5, 0xFFFFFFFF);
			row += 20;
		}
		if (view.friends().size() > this.friendsShown) {
			graphics.text(this.font, Txt.t("base.screen.more", "and %s more", view.friends().size() - this.friendsShown), x + 8, row, 0xFF909090);
		}
		graphics.text(this.font, Txt.t("base.screen.near", "Near you now").withStyle(ChatFormatting.AQUA), x, this.nearTop, 0xFF7FE8FF);
		row = this.nearTop + 12;
		if (view.near().isEmpty()) {
			graphics.text(this.font, Txt.t("base.screen.nobody_near", "Nobody else within 64 blocks"), x + 8, row + 2, 0xFF909090);
		}
		for (int i = 0; i < this.nearShown; i++) {
			graphics.text(this.font, this.fit(view.near().get(i).name()), x + 8, row + 5, 0xFFFFFFFF);
			row += 20;
		}
		if (view.near().size() > this.nearShown) {
			graphics.text(this.font, Txt.t("base.screen.more", "and %s more", view.near().size() - this.nearShown), x + 8, row, 0xFF909090);
		}
	}

	/** A name cut short to the room left of its button, if it's longer. */
	private String fit(final String name) {
		final int room = this.listWide - 80 - 12;
		return this.font.width(name) <= room ? name : this.font.plainSubstrByWidth(name, room - this.font.width("..")) + "..";
	}

	/** How many of its rods are down, how big it is and how many Nanite Beacons raise it (or what's still to do). */
	private static Component info(final BaseScreenServer.Head head) {
		if (!head.formed()) {
			return Txt.t("base.screen.info_unformed", "%s of 4 rods down: put the rest around what you want to keep safe, and the dome forms",
				head.rodsDown());
		}
		final net.minecraft.network.chat.MutableComponent info = Txt.t("base.screen.info", "%s of 4 rods down · %s blocks across · %s high",
			head.rodsDown(), head.size(), head.height());
		if (head.beacons() > 0) {
			info.append(Txt.t("base.screen.info_beacons", " · %s Nanite Beacons near (+%s high)", head.beacons(), head.beacons() * 25));
		}
		return info;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
