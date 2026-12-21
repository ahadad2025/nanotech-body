package nanotechbody.client.look;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.Txt;
import nanotechbody.client.NanoInput;
import nanotechbody.client.PowerWheel;
import nanotechbody.form.Markers;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.MarkerServer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Markers on your side (1.12.0, see form.Markers): the power marks the block you're looking at (you name it, or leave it
 * "Marker 3"), or takes back the marker that's already there; and your markers show where they are while a scan's
 * lights last and while the power wheel is open.
 */
public final class MarkerLook {
	private MarkerLook() {
	}

	private static final int COLOR = 0xFF9FF0FF;

	/** The block a marker would go in: the one you're looking at, up to Markers.REACH away (null: none). */
	public static @Nullable BlockPos aim(final LocalPlayer player) {
		final HitResult hit = player.pick(Markers.REACH, 1.0F, false);
		return hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK ? block.getBlockPos() : null;
	}

	/** Is there one of your markers in this block? */
	public static boolean marked(final LocalPlayer player, final BlockPos pos) {
		for (Markers.Marker marker : Markers.of(player)) {
			if (marker.at(player.level().dimension(), pos)) {
				return true;
			}
		}
		return false;
	}

	/** Why the power can't be used right now (null: it can). */
	public static @Nullable String whyNot(final LocalPlayer player) {
		final BlockPos pos = aim(player);
		if (pos == null) {
			return Txt.s("marker.why_not.look", "Look at a block up to %s blocks away", (int) Markers.REACH);
		}
		if (!marked(player, pos) && Markers.of(player).size() >= Markers.MOST) {
			return Txt.s("marker.why_not.all_out", "All %s markers are out: take one back first", Markers.MOST);
		}
		return null;
	}

	/** The power: marks the block you're looking at (asking its name), or takes back the marker already in it. */
	public static void use(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || !NanoAttachments.get(player).feature(NanoFeatures.MARKER)) {
			return;
		}
		final String why = whyNot(player);
		if (why != null) {
			minecraft.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.literal(why), false);
			return;
		}
		final BlockPos pos = aim(player);
		if (pos == null) {
			return;
		}
		if (marked(player, pos)) {
			NanoInput.send(new NanoPayloads.MarkerEdit(MarkerServer.REMOVE, pos, ""));
			return;
		}
		minecraft.gui.setScreen(new NameScreen(pos, Markers.of(player).size() + 1));
	}

	/** Shows your markers in this world (within Markers.SEEN) for this long. */
	public static void show(final Minecraft minecraft, final float seconds) {
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null) {
			return;
		}
		final List<HorizonMarks.Mark> marks = new ArrayList<>();
		final ItemStack icon = new ItemStack(nanotechbody.item.NanoItems.SEED_NANITES);
		for (Markers.Marker marker : Markers.of(player)) {
			final Vec3 at = Vec3.atCenterOf(marker.pos());
			if (marker.dimension() == minecraft.level.dimension() && at.distanceToSqr(player.position()) <= Markers.SEEN * Markers.SEEN) {
				marks.add(new HorizonMarks.Mark(icon, marker.name(), at, marker.dimension(), COLOR));
			}
		}
		if (marks.isEmpty()) {
			HorizonMarks.hide("markers");
		} else {
			HorizonMarks.show("markers", marks, seconds);
		}
	}

	/** Ticks the power wheel has been open (to ask for teammates' shared markers now and then). */
	private static int wheelOpen;

	/** Every tick: while the power wheel is open, your markers show (and your teammates' shared ones); marked blocks shimmer. */
	public static void tick(final Minecraft minecraft) {
		final LocalPlayer player = minecraft.player;
		if (player == null || minecraft.level == null) {
			return;
		}
		if (minecraft.gui.screen() instanceof PowerWheel) {
			if (!Markers.of(player).isEmpty()) {
				show(minecraft, 0.4F);
			}
			if (wheelOpen++ % 20 == 0 && player.getTeam() != null) {
				NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.TEAM_MARKERS));
			}
		} else {
			wheelOpen = 0;
		}
		// a faint pattern of cyan dots on each marked block near you (a few of your cubes in it)
		for (Markers.Marker marker : Markers.of(player)) {
			final Vec3 center = Vec3.atCenterOf(marker.pos());
			if (marker.dimension() != minecraft.level.dimension() || center.distanceToSqr(player.position()) > 24.0 * 24.0) {
				continue;
			}
			for (net.minecraft.core.Direction face : net.minecraft.core.Direction.values()) {
				final Vec3 out = center.add(face.getStepX() * 0.505, face.getStepY() * 0.505, face.getStepZ() * 0.505);
				final Vec3 across = face.getAxis() == net.minecraft.core.Direction.Axis.Y ? new Vec3(0.22, 0.0, 0.0) : new Vec3(0.0, 0.22, 0.0);
				final Vec3 along = face.getAxis() == net.minecraft.core.Direction.Axis.X ? new Vec3(0.0, 0.0, 0.22)
					: face.getAxis() == net.minecraft.core.Direction.Axis.Z ? new Vec3(0.22, 0.0, 0.0) : new Vec3(0.0, 0.0, 0.22);
				final int color = 0xB09FF0FF;
				net.minecraft.gizmos.Gizmos.point(out, color, 3.0F);
				net.minecraft.gizmos.Gizmos.point(out.add(across), color, 2.0F);
				net.minecraft.gizmos.Gizmos.point(out.subtract(across), color, 2.0F);
				net.minecraft.gizmos.Gizmos.point(out.add(along), color, 2.0F);
				net.minecraft.gizmos.Gizmos.point(out.subtract(along), color, 2.0F);
			}
		}
	}

	/** Teammates' shared markers: shown, with whose each is, for as long as the world says. */
	public static void team(final NanoPayloads.TeamMarkers message) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.level == null) {
			return;
		}
		final List<HorizonMarks.Mark> marks = new ArrayList<>();
		final ItemStack icon = new ItemStack(nanotechbody.item.NanoItems.SEED_NANITES);
		for (int i = 0; i < message.markers().size() && i < message.owners().size(); i++) {
			final Markers.Marker marker = message.markers().get(i);
			// (1.30.0) in the owner's light color, if it's bright enough to read (black lights don't shine): otherwise gold
			final int rgb = i < message.colors().size() ? message.colors().get(i) & 0xFFFFFF : 0xFFD98A;
			final int bright = Math.max((rgb >> 16) & 0xFF, Math.max((rgb >> 8) & 0xFF, rgb & 0xFF));
			marks.add(new HorizonMarks.Mark(icon, message.owners().get(i) + ": " + marker.name(), Vec3.atCenterOf(marker.pos()), marker.dimension(),
				0xFF000000 | (bright >= 0x60 ? rgb : 0xFFD98A)));
		}
		HorizonMarks.show("team-markers", marks, message.seconds());
	}

	/** Naming a new marker: type a name (or leave it), Enter or Done puts it there. */
	private static final class NameScreen extends Screen {
		private final BlockPos pos;
		private final int number;
		private @Nullable EditBox box;

		NameScreen(final BlockPos pos, final int number) {
			super(Txt.t("marker.name_title", "Name this marker"));
			this.pos = pos;
			this.number = number;
		}

		@Override
		protected void init() {
			final int cx = this.width / 2;
			final int y = this.height / 2 - 20;
			this.box = new EditBox(this.font, cx - 100, y, 200, 20, this.title);
			this.box.setMaxLength(Markers.NAME);
			this.box.setValue(Txt.s("marker.numbered", "Marker %s", this.number));
			// (all of it picked: typing a name replaces it, Enter keeps it)
			this.box.moveCursorToEnd(false);
			this.box.setHighlightPos(0);
			this.addRenderableWidget(this.box);
			this.setInitialFocus(this.box);
			this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.done()).bounds(cx - 102, y + 28, 100, 20).build());
			this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).bounds(cx + 2, y + 28, 100, 20).build());
		}

		private void done() {
			NanoInput.send(new NanoPayloads.MarkerEdit(MarkerServer.ADD, this.pos, this.box != null ? this.box.getValue() : ""));
			this.onClose();
		}

		@Override
		public boolean keyPressed(final KeyEvent event) {
			if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN
				|| event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) {
				this.done();
				return true;
			}
			return super.keyPressed(event);
		}

		@Override
		public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partial) {
			super.extractRenderState(graphics, mouseX, mouseY, partial);
			graphics.centeredText(this.font, this.title.copy().withStyle(ChatFormatting.BOLD), this.width / 2, this.height / 2 - 40, COLOR);
		}

		@Override
		public boolean isPauseScreen() {
			return false;
		}
	}
}
