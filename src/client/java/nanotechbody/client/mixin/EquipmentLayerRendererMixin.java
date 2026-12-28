package nanotechbody.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import nanotechbody.client.NanoLook;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.client.cloud.Layer;
import nanotechbody.client.cloud.PlayerFrame;
import nanotechbody.client.look.NaniteArmor;
import nanotechbody.client.look.SuitLook.Pose;
import nanotechbody.client.look.TileTextures;
import nanotechbody.client.look.TileTextures.Tiles;
import nanotechbody.client.voxel.SuitFit;
import nanotechbody.client.voxel.VoxelLevels;
import nanotechbody.client.voxel.VoxelSubmit;
import nanotechbody.form.Looks;
import nanotechbody.form.SuitColors;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Armor on a player becomes cubes too, colored by the armor's own texture
 * (gold helmet = gold cubes, like the TikTok). Armor trims sit on top as slightly
 * bigger cubes; the extra shine pass for trimmed armor is skipped.
 * While the player is in a form, armor pieces are handed to the cube cloud instead.
 */
@Mixin(EquipmentLayerRenderer.class)
public abstract class EquipmentLayerRendererMixin {
	private static final float TRIM_SIZE = 1.06F;
	private static final float LIGHTS_SIZE = 1.03F;
	private static final String RENDER_LAYERS =
		"renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)I";
	private static final String SUBMIT_MODEL =
		"Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V";

	@WrapOperation(method = RENDER_LAYERS, at = @At(value = "INVOKE", target = SUBMIT_MODEL, ordinal = 0))
	private void nanotech$cubeArmor(final OrderedSubmitNodeCollector collector, final Model model, final Object state, final PoseStack poseStack, final RenderType renderType, final int light, final int overlay, final int color, @Nullable final UvMapping uvMapping, final int outlineColor, final Operation<Void> original, @Local(ordinal = 1) final Identifier layerTexture, @Local(argsOnly = true) final SubmitNodeCollector all) {
		VoxelSubmit.lights = all.order(8);
		handle(collector, model, state, poseStack, renderType, light, overlay, color, uvMapping, outlineColor, original, layerTexture);
		VoxelSubmit.lights = null;
	}

	/** The trim on top, and the trim's shine pass. */
	@WrapOperation(method = RENDER_LAYERS, at = {
		@At(value = "INVOKE", target = SUBMIT_MODEL, ordinal = 1),
		@At(value = "INVOKE", target = SUBMIT_MODEL, ordinal = 2)
	})
	private void nanotech$cubeTrim(
		final OrderedSubmitNodeCollector collector,
		final Model model,
		final Object state,
		final PoseStack poseStack,
		final RenderType renderType,
		final int light,
		final int overlay,
		final int color,
		final @Nullable UvMapping uvMapping,
		final int outlineColor,
		final Operation<Void> original
	) {
		handle(collector, model, state, poseStack, renderType, light, overlay, color, uvMapping, outlineColor, original, null);
	}

	private static void handle(
		final OrderedSubmitNodeCollector collector,
		final Model model,
		final Object state,
		final PoseStack poseStack,
		final RenderType renderType,
		final int light,
		final int overlay,
		final int color,
		final @Nullable UvMapping uvMapping,
		final int outlineColor,
		final Operation<Void> original,
		final @Nullable Identifier texture
	) {
		final PlayerFrame frame = state instanceof AvatarRenderState avatar ? CloudRegistry.open(avatar.id) : null;
		if (frame == null || !frame.cubes) {
			original.call(collector, model, state, poseStack, renderType, light, overlay, color, uvMapping, outlineColor);
			return;
		}
		final AvatarRenderState avatar = (AvatarRenderState) state;
		final boolean inForm = frame.cloudMode;
		if (!inForm && !NanoSettings.cubeArmor) {
			original.call(collector, model, state, poseStack, renderType, light, overlay, color, uvMapping, outlineColor);
			return;
		}
		if (renderType == RenderTypes.trimmedArmorGlint()) {
			return;
		}
		// a nanite suit's lights sit a hair proud of its plates, so their cubes cover the plates' ones at the same spot
		final float size = uvMapping != null ? TRIM_SIZE : nanotechbody.client.look.NaniteArmor.isLights(texture) ? LIGHTS_SIZE : 1.0F;
		// Plain armor gets the machined look too (trims and enchantment shine stay as they are), cut to the nanites' shape.
		// The suit's own pieces are shaded in its style; armor worn in the suit's colors (see Looks) turns gray and is painted
		// the suit's plate color, styled like the suit.
		final boolean tiled = texture != null && !avatar.isInvisible && renderType == RenderTypes.armorCutoutNoCull(texture);
		final boolean nanite = nanotechbody.client.look.NaniteArmor.isNanite(texture);
		final int shape = nanotechbody.form.Looks.shape(frame.looks);
		final int style = nanotechbody.form.Looks.style(frame.looks);
		final boolean suitColored = tiled && !nanite && nanotechbody.form.Looks.suitColoredArmor(frame.looks);
		// (1.17.0) in the suit, armor lies close over you, shaped by the suit's style, instead of puffing out round the
		// shoulders and head; once the suit has formed, its cubes can close up into plates (see SuitFit, Looks.plates)
		final nanotechbody.client.look.SuitLook.Pose suited = avatar instanceof net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState data
			? data.getData(nanotechbody.client.cloud.CloudRegistry.SUIT) : null;
		final boolean inSuit = !inForm && suited != null && suited.on();
		final float press = inSuit ? nanotechbody.client.voxel.SuitFit.press(style) : 1.0F;
		// (1.19.0: only if they've picked smooth plates in Your look; the usual is the suit's cubes again, which were liked better)
		final float fill = inSuit && nanotechbody.form.Looks.plates(frame.looks) ? nanotechbody.client.voxel.SuitFit.fill(style) : 0.0F;
		// (they close up over the half second after the ripple has run, smoothly, and halfway through show as one surface)
		final float settle = inSuit ? Math.clamp((suited.seconds() - nanotechbody.client.look.SuitLook.CHANGE_TIME) / 0.5F, 0.0F, 1.0F) : 0.0F;
		final float closeUp = settle * settle * (3.0F - 2.0F * settle);
		final int shaded = nanite
			? TileTextures.variant(shape, nanotechbody.client.look.NaniteArmor.isLights(texture) ? nanotechbody.form.Looks.SLEEK : style, false)
			: TileTextures.variant(shape, suitColored ? style : nanotechbody.form.Looks.SLEEK, suitColored);
		final int variant = fill > 0.0F && closeUp >= 0.5F ? TileTextures.plate(shaded) : shaded;
		final TileTextures.Tiles tiles = tiled ? TileTextures.of(texture, variant) : null;
		final RenderType drawType = tiles != null ? RenderTypes.armorCutoutNoCull(tiles.id()) : renderType;
		final int paint = suitColored && tiles != null
			? 0xFF000000 | nanotechbody.form.SuitColors.platePaint(frame.suitColors, style) : color;
		if (inForm) {
			frame.addLayer(new Layer(
				model, state, drawType, light, overlay, paint, uvMapping, size, poseStack.last().copy(), collector, outlineColor, texture, tiles,
				suited != null && suited.on() ? nanotechbody.client.voxel.SuitFit.press(style) : 1.0F
			));
			if (frame.vanillaToo) {
				original.call(collector, model, state, poseStack, renderType, light, overlay, color, uvMapping, outlineColor);
			}
			return;
		}
		VoxelSubmit.submitModel(
			collector, model, state, poseStack, renderType, drawType, light, overlay, paint, uvMapping, outlineColor, avatar.ageInTicks,
			size * nanotechbody.client.NanoLook.spread(avatar.scale),
			tiles, frame.glow, false, VoxelLevels.detail(uvMapping == null ? texture : null, avatar.distanceToCameraSq), null, press, fill, closeUp
		);
	}
}
