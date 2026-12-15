package nanotechbody.client.base;

import java.util.List;
import nanotechbody.Txt;
import nanotechbody.base.NaniteBeacons;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * A Nanite Beacon's screen: its six powers, each paid for once (an ingot from your inventory), given all at once; and,
 * near its maker's dome, who gets them.
 */
public final class NaniteBeaconScreen extends Screen {
	private static final int WIDE = 280;
	private final NaniteBeacons.Screen view;
	private int top;

	private NaniteBeaconScreen(final NaniteBeacons.Screen view) {
		super(Txt.t("beacon.screen.title", "Nanite Beacon"));
		this.view = view;
	}

	static void open(final NaniteBeacons.Screen view) {
		Minecraft.getInstance().gui.setScreen(new NaniteBeaconScreen(view));
	}

	@Override
	protected void init() {
		final int x = (this.width - WIDE) / 2;
		this.top = Math.max(8, this.height / 2 - 110);
		int y = this.top + 34;
		for (int i = 0; i < NaniteBeacons.POWERS.size(); i++) {
			final int power = i;
			final boolean paid = (view.powers() & (1 << i)) != 0;
			final boolean big = view.levels() >= NaniteBeacons.NEEDS[i];
			final Component label = paid ? Txt.t("beacon.screen.on", "On")
				: big ? Txt.t("beacon.screen.pay", "Pay an ingot")
				: Txt.t("beacon.screen.needs", "Needs %s levels", NaniteBeacons.NEEDS[i]);
			final Button button = Button.builder(label, b -> ClientPlayNetworking.send(new NaniteBeacons.Act(view.pos(), NaniteBeacons.PAY, power)))
				.bounds(x + WIDE - 100, y, 100, 20).build();
			button.active = view.mine() && !paid && big;
			this.addRenderableWidget(button);
			y += 24;
		}
		if (view.nearDome()) {
			final CycleButton<Integer> audience = CycleButton.<Integer>builder(value -> switch (value) {
				case 0 -> Txt.t("base.screen.audience.0", "Only you");
				case 1 -> Txt.t("base.screen.audience.1", "You and your friends");
				default -> Txt.t("base.screen.audience.2", "Everyone");
			}, view.audience())
				.withValues(List.of(0, 1, 2))
				.create(x, y + 4, WIDE, 20, Txt.t("beacon.screen.who", "Who gets them"),
					(b, value) -> ClientPlayNetworking.send(new NaniteBeacons.Act(view.pos(), NaniteBeacons.AUDIENCE, value)));
			audience.active = view.mine();
			this.addRenderableWidget(audience);
			y += 28;
		}
		this.addRenderableWidget(Button.builder(net.minecraft.network.chat.CommonComponents.GUI_DONE, b -> this.onClose())
			.bounds(x + WIDE / 2 - 50, y + 8, 100, 20).build());
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
		super.extractRenderState(graphics, mouseX, mouseY, partial);
		final int x = (this.width - WIDE) / 2;
		final int cx = this.width / 2;
		graphics.centeredText(this.font, this.title.copy().withStyle(ChatFormatting.BOLD), cx, this.top, 0xFF7FE8FF);
		final Component info = view.levels() <= 0
			? Txt.t("beacon.screen.no_pyramid", "Made by %s. It needs a pyramid under it, as a beacon does.", view.owner())
			: Txt.t("beacon.screen.info", "Made by %s · %s-level pyramid · reaches %s blocks · powers at level %s", view.owner(), view.levels(),
				view.levels() * 10 + 20, view.levels() >= 4 ? "II" : "I");
		graphics.centeredText(this.font, info, cx, this.top + 14, 0xFFC0C8D0);
		int y = this.top + 34;
		for (int i = 0; i < NaniteBeacons.POWERS.size(); i++) {
			graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(NaniteBeacons.POWERS.get(i)), x, y + 1, 18, 18);
			graphics.text(this.font, NaniteBeacons.POWERS.get(i).value().getDisplayName(), x + 24, y + 6,
				(view.powers() & (1 << i)) != 0 ? 0xFF7FE8FF : 0xFFFFFFFF);
			y += 24;
		}
		if (view.nearDome()) {
			y += 32;
		}
		if (!view.mine()) {
			graphics.centeredText(this.font, Txt.t("beacon.screen.not_yours", "Only its maker and their friends can change it"), cx, y + 34, 0xFF909090);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
