package nanotechbody.client;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * A tab drawn the way the game draws its own, the Create World screen's (1.19.0): a dark box, or, picked, an outline
 * open at the bottom with a line under its name, so it reads as part of what's under it. The powers screen's tabs and
 * the Handbook's chapters.
 */
public final class MenuTab extends AbstractButton {
	public static final int HIGH = 24;

	/** What shows inside a picked tab: the game's list background (it opens into a list), or what's already under it. */
	public enum Inside { LIST, NONE }

	private static final Identifier TAB = Identifier.withDefaultNamespace("widget/tab");
	private static final Identifier TAB_PICKED = Identifier.withDefaultNamespace("widget/tab_selected");
	private static final Identifier TAB_LIT = Identifier.withDefaultNamespace("widget/tab_highlighted");
	private static final Identifier TAB_PICKED_LIT = Identifier.withDefaultNamespace("widget/tab_selected_highlighted");
	private static final Identifier LIST = Identifier.withDefaultNamespace("textures/gui/menu_list_background.png");
	private static final Identifier LIST_IN_WORLD = Identifier.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");
	static final Identifier HEADER_LINE = Identifier.withDefaultNamespace("textures/gui/header_separator.png");
	static final Identifier HEADER_LINE_IN_WORLD = Identifier.withDefaultNamespace("textures/gui/inworld_header_separator.png");
	static final Identifier FOOTER_LINE = Identifier.withDefaultNamespace("textures/gui/footer_separator.png");
	static final Identifier FOOTER_LINE_IN_WORLD = Identifier.withDefaultNamespace("textures/gui/inworld_footer_separator.png");

	private final BooleanSupplier picked;
	private final Runnable press;
	private final Inside inside;

	public MenuTab(final Component name, final int width, final BooleanSupplier picked, final Runnable press, final Inside inside) {
		super(0, 0, width, HIGH, name);
		this.picked = picked;
		this.press = press;
		this.inside = inside;
	}

	public boolean picked() {
		return this.picked.getAsBoolean();
	}

	@Override
	public void onPress(final InputWithModifiers input) {
		this.press.run();
	}

	static void sprite(final GuiGraphicsExtractor graphics, final Identifier sprite, final int x, final int y, final int w, final int h) {
		graphics.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, sprite, x, y, w, h);
	}

	static void tile(final GuiGraphicsExtractor graphics, final Identifier texture, final int x, final int y, final float u, final float v, final int w,
		final int h, final int texW, final int texH) {
		if (w > 0 && h > 0) {
			graphics.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, w, h, texW, texH);
		}
	}

	/** The game's line under a header, from x to x + w, with a gap where a picked tab opens (none if there's no tab there). */
	static void headerLine(final GuiGraphicsExtractor graphics, final int x, final int y, final int w, final MenuTab picked) {
		final Identifier line = Minecraft.getInstance().level != null ? HEADER_LINE_IN_WORLD : HEADER_LINE;
		if (picked == null) {
			tile(graphics, line, x, y, 0.0F, 0.0F, w, 2, 32, 2);
			return;
		}
		final int left = Math.max(x, picked.getX() + 2);
		final int right = Math.min(x + w, picked.getRight() - 2);
		tile(graphics, line, x, y, 0.0F, 0.0F, left - x, 2, 32, 2);
		tile(graphics, line, right, y, (float) right, 0.0F, x + w - right, 2, 32, 2);
	}

	@Override
	protected void extractContents(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
		final boolean picked = this.picked();
		final boolean lit = this.isHoveredOrFocused();
		sprite(graphics, picked ? lit ? TAB_PICKED_LIT : TAB_PICKED : lit ? TAB_LIT : TAB, this.getX(), this.getY(), this.getWidth(), this.getHeight());
		final Font font = Minecraft.getInstance().font;
		final int color = this.active ? 0xFFFFFFFF : 0xFFA0A0A0;
		if (picked) {
			if (this.inside == Inside.LIST) {
				final var window = Minecraft.getInstance().getWindow();
				final int x0 = this.getX() + 2;
				final int y0 = this.getY() + 2;
				// (tiled the way the list tiles it, from its bottom right corner)
				tile(graphics, Minecraft.getInstance().level != null ? LIST_IN_WORLD : LIST, x0, y0, (float) (x0 + window.getGuiScaledWidth()),
					(float) (y0 + window.getGuiScaledHeight()), this.getWidth() - 4, this.getHeight() - 2, 32, 32);
			}
			final int under = Math.min(font.width(this.getMessage()), this.getWidth() - 4);
			final int left = this.getX() + (this.getWidth() - under) / 2;
			graphics.fill(left, this.getBottom() - 2, left + under, this.getBottom() - 1, color);
		}
		// (the name a little lower on the tabs not picked, as in the game's own; too long for its tab, it's cut short)
		Component name = this.getMessage();
		if (font.width(name) > this.getWidth() - 6) {
			name = Component.literal(font.plainSubstrByWidth(name.getString(), this.getWidth() - 6 - font.width("..")) + "..");
		}
		graphics.centeredText(font, name.getVisualOrderText(), this.getX() + this.getWidth() / 2, this.getY() + (picked ? 8 : 9), color);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, Component.translatable("gui.narrate.tab", this.getMessage()));
	}
}
