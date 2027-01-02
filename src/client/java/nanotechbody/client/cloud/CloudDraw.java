package nanotechbody.client.cloud;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import nanotechbody.NanotechBody;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.look.SoftLight;
import nanotechbody.client.look.TileTextures;
import nanotechbody.form.NanoForm;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Queues a player's cube cloud for drawing: one pass per texture, plus one for form colors. */
public final class CloudDraw {
	private CloudDraw() {
	}

	/** A plain white picture; cubes drawn with it show exactly the color they're given. */
	public static final Identifier WHITE = Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "textures/misc/white.png");
	private static final int FULL_BRIGHT = 15728880;

	/** Blend colors worked out again per frame (besides any cube that has none yet): the rest catch up over a few frames. */
	private static final int BLEND_BUDGET = 260;

	/** (1.34.0) On a wall or under a ceiling, with something right behind you, the third-person camera ends up in your own body: closer than this (blocks), it sees past you. */
	private static final double SQUEEZED = 0.9;

	private static boolean squeezed(final PlayerFrame frame) {
		final net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
		if (frame.gui || !frame.climb.active() || minecraft.player == null || minecraft.player.getId() != frame.entityId || minecraft.options.getCameraType().isFirstPerson()) {
			return false;
		}
		return minecraft.gameRenderer.mainCamera().position().distanceToSqr(frame.worldX, frame.worldY + minecraft.player.getEyeHeight(), frame.worldZ) < SQUEEZED * SQUEEZED;
	}

	public static void submit(final PlayerFrame frame, final CubeCloud cloud, final SubmitNodeCollector collector,
		final net.minecraft.client.renderer.state.level.@Nullable CameraRenderState camera) {
		if (squeezed(frame)) {
			return;
		}
		final PoseStack rootStack = new PoseStack();
		rootStack.last().set(frame.rootPose);
		final float ticks = frame.ageTicks;
		// the chameleon (out in the world only: the inventory figure shows you as you are)
		final boolean blendHere = cloud.anyBlended() && camera != null && !frame.gui;
		final nanotechbody.client.look.ChameleonLook.View view = blendHere ? nanotechbody.client.look.ChameleonLook.View.of(camera) : null;
		if (view != null) {
			cloud.refreshBlend(frame.rootPose, view, BLEND_BUDGET);
			nanotechbody.client.look.BlendTiles.upload();
		}
		if (Boolean.getBoolean("nanotech.debug")) {
			final org.joml.Matrix4f m = frame.rootPose.pose();
			NanotechBody.LOG.info("[nanotech-debug] age={} layers={} root=({},{},{}) scale={} yaw={} pitch={} {}",
				String.format("%.2f", ticks), frame.layers.size(),
				String.format("%.2f", m.m30()), String.format("%.2f", m.m31()), String.format("%.2f", m.m32()),
				String.format("%.3f", m.getScale(new org.joml.Vector3f()).x), String.format("%.1f", frame.bodyYaw), String.format("%.1f", frame.pitch),
				cloud.describe());
		}

		int light = FULL_BRIGHT;
		int overlay = OverlayTexture.NO_OVERLAY;
		// chilled (see ChillRules): the cubes go a frosty blue
		final float frost = nanotechbody.client.look.ChillLook.frost(frame.nano, frame.entityId);
		// no red hurt tint on a body that has burst apart (the cubes dim instead, see CubeCloud)
		final boolean noTint = frame.dying;
		int outlineColor = 0;
		for (int i = 0; i < frame.layers.size(); i++) {
			final Layer layer = frame.layers.get(i);
			if (i == 0) {
				light = layer.light;
				overlay = noTint ? OverlayTexture.NO_OVERLAY : layer.overlay;
			}
			if (outlineColor == 0) {
				outlineColor = layer.outlineColor;
			}
			if (layer.isTrim()) {
				continue;
			}
			final int index = i;
			final float halfU = layer.tiles != null ? layer.tiles.halfU() : 0.0F;
			final float halfV = layer.tiles != null ? layer.tiles.halfV() : 0.0F;
			final int layerOverlay = noTint ? OverlayTexture.NO_OVERLAY : nanotechbody.client.look.ChillLook.frostOverlay(layer.overlay, frost);
			final int layerColor = nanotechbody.client.look.ChillLook.frosted(layer.color, frost);
			layer.collector.submitCustomGeometry(rootStack, layer.drawType, (pose, buffer) ->
				cloud.drawLayer(index, pose, wrap(buffer, layer.uvMapping), layer.light, layerOverlay, layerColor, ticks, halfU, halfV, blendHere));
		}

		if (cloud.anyPlates()) {
			// (1.33.0) the suit's mask, gauntlets and lines of light, in their own colors
			final int plateLight = light;
			final int plateOverlay = nanotechbody.client.look.ChillLook.frostOverlay(overlay, frost);
			final TileTextures.Tiles plain = TileTextures.white(frame.plateTiles());
			collector.submitCustomGeometry(rootStack, RenderTypes.entityCutout(plain != null ? plain.id() : WHITE), (pose, buffer) ->
				cloud.drawPlates(pose, buffer, plateLight, plateOverlay, ticks, plain != null, blendHere));
		}

		if (cloud.anyFormColors()) {
			final int formLight = light;
			final int formOverlay = overlay;
			final TileTextures.Tiles plain = frame.nano.form() == NanoForm.BLOCK ? null : TileTextures.white(frame.skinTiles());
			collector.submitCustomGeometry(rootStack, RenderTypes.entityCutout(plain != null ? plain.id() : WHITE), (pose, buffer) ->
				cloud.drawFormColors(pose, buffer, formLight, formOverlay, ticks, plain != null));
		}

		if (cloud.anyMotes() && !frame.invisible) {
			final int moteLight = light;
			collector.submitCustomGeometry(rootStack, RenderTypes.entityCutout(WHITE), (pose, buffer) ->
				cloud.drawMotes(pose, buffer, moteLight, OverlayTexture.NO_OVERLAY));
		}

		if (NanoSettings.glow && !frame.invisible) {
			collector.submitCustomGeometry(rootStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> {
				cloud.drawGlow(pose, buffer, ticks, blendHere, frame.kinetic);
				cloud.drawLamps(pose, buffer, ticks, blendHere, false);
			}));
			if (cloud.anyLamps()) {
				collector.submitCustomGeometry(rootStack, nanotechbody.client.look.Glow.haloType(), (pose, buffer) ->
					cloud.drawLamps(pose, buffer, ticks, blendHere, true));
			}
		}

		if (view != null) {
			collector.submitCustomGeometry(rootStack, RenderTypes.entityCutout(nanotechbody.client.look.BlendTiles.ID), (pose, buffer) ->
				cloud.drawBlend(pose, buffer, OverlayTexture.NO_OVERLAY, view));
		}

		if (outlineColor != 0) {
			final RenderType outline = RenderTypes.entityCutout(WHITE).outline().orElse(null);
			if (outline != null) {
				final int color = outlineColor;
				collector.submitCustomGeometry(rootStack, outline, (pose, buffer) ->
					cloud.drawEveryCube(pose, buffer, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color, ticks));
			}
		}
	}

	private static VertexConsumer wrap(final VertexConsumer buffer, final @Nullable UvMapping uvMapping) {
		return uvMapping != null ? uvMapping.wrap(buffer) : buffer;
	}
}
