package nanotechbody.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import nanotechbody.client.NanoLook;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.cloud.BlockDisguise;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.client.cloud.CubeCloud;
import nanotechbody.client.cloud.Layer;
import nanotechbody.client.cloud.PlayerFrame;
import nanotechbody.client.look.BodyGlow;
import nanotechbody.client.look.MimicLook.Sweep;
import nanotechbody.client.look.MobLook;
import nanotechbody.client.look.MobLook.Drawn;
import nanotechbody.client.look.NaniteArmor;
import nanotechbody.client.look.TileTextures;
import nanotechbody.client.look.TileTextures.Tiles;
import nanotechbody.client.voxel.MimicSweep;
import nanotechbody.client.voxel.VoxelLevels;
import nanotechbody.client.voxel.VoxelSubmit;
import nanotechbody.form.NanoForm;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Swaps the player's solid body for nanite cubes. Everything else the renderer does
 * (held items, name tag, shadow, cape, elytra) still runs as normal, except while the
 * player is in a form: then only the cubes (body + armor) are drawn.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
	private static final String SUBMIT =
		"submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V";

	/**
	 * A mob copy with the cube look switched off: there's no change to show, so the mob is simply drawn in the
	 * player's place (and the player isn't).
	 */
	@Inject(method = SUBMIT, at = @At("HEAD"), cancellable = true)
	private void nanotech$plainMobCopy(
		final LivingEntityRenderState state, final PoseStack poseStack, final SubmitNodeCollector collector,
		final CameraRenderState camera, final CallbackInfo ci
	) {
		if (!NanoSettings.enabled && state instanceof AvatarRenderState avatar) {
			final nanotechbody.client.look.MobLook.Drawn mob = ((FabricRenderState) avatar).getData(CloudRegistry.MOB);
			if (mob != null) {
				nanotechbody.client.look.MobLook.submit(mob, poseStack.last(), avatar.isCrouching ? 2.0F / 16.0F * avatar.scale : 0.0F,
					avatar.outlineColor, collector, camera);
				ci.cancel();
			}
		}
	}

	/** Start of a player's turn in the drawing queue: remember where they stand. */
	@Inject(method = SUBMIT, at = @At("HEAD"))
	private void nanotech$beginPlayer(
		final LivingEntityRenderState state, final PoseStack poseStack, final SubmitNodeCollector collector,
		final CameraRenderState camera, final CallbackInfo ci
	) {
		if (NanoSettings.enabled && state instanceof AvatarRenderState avatar) {
			VoxelLevels.camera(camera.projectionMatrix.m11());
			CloudRegistry.begin(avatar, poseStack.last().copy());
		}
	}

	@WrapOperation(
		method = SUBMIT,
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V"
		)
	)
	private void nanotech$drawBodyAsCubes(final SubmitNodeCollector collector, final Model model, final Object state, final PoseStack poseStack, final RenderType renderType, final int light, final int overlay, final int color, @Nullable final UvMapping uvMapping, final int outlineColor, final Operation<Void> original) {
		PlayerFrame frame = state instanceof AvatarRenderState avatar && model instanceof PlayerModel ? CloudRegistry.open(avatar.id) : null;
		if (frame != null && frame.cubes) {
			AvatarRenderState avatar = (AvatarRenderState)state;
			Identifier texture = ((LivingEntityRenderer) (Object) this).getTextureLocation((LivingEntityRenderState)state);
			Tiles tiles = avatar.isInvisible ? null : TileTextures.of(texture, frame.skinTiles());
			RenderType drawType = avatar.isInvisible ? renderType : RenderTypes.entityCutout(tiles != null ? tiles.id() : texture);
			if (frame.cloudMode) {
				frame.addLayer(
					new Layer(model, state, drawType, light, overlay, color, uvMapping, 1.0F, poseStack.last().copy(), collector, outlineColor, texture, tiles, 1.0F)
				);
				if (frame.vanillaToo) {
					original.call(collector, model, state, poseStack, renderType, light, overlay, color, uvMapping, outlineColor);
				}
			} else {
				Sweep sweep = avatar.getData(CloudRegistry.MIMIC);
				if (sweep != null && !avatar.isInvisible && uvMapping == null) {
					VoxelSubmit.submitModel(
						collector,
						model,
						state,
						poseStack,
						renderType,
						drawType,
						light,
						overlay,
						color,
						uvMapping,
						outlineColor,
						avatar.ageInTicks,
						NanoLook.spread(avatar.scale),
						tiles,
						frame.glow,
						true,
						VoxelLevels.detail(texture, avatar.distanceToCameraSq),
						new MimicSweep(sweep, true)
					);
					Tiles oldTiles = TileTextures.of(sweep.from(), frame.skinTiles());
					VoxelSubmit.submitModel(
						collector,
						model,
						state,
						poseStack,
						renderType,
						RenderTypes.entityCutout(oldTiles != null ? oldTiles.id() : sweep.from()),
						light,
						overlay,
						color,
						uvMapping,
						0,
						avatar.ageInTicks,
						NanoLook.spread(avatar.scale),
						oldTiles,
						BodyGlow.NONE,
						true,
						VoxelLevels.detail(sweep.from(), avatar.distanceToCameraSq),
						new MimicSweep(sweep, false)
					);
				} else {
					VoxelSubmit.lights = collector.order(8);
					VoxelSubmit.submitModel(
						collector,
						model,
						state,
						poseStack,
						renderType,
						drawType,
						light,
						overlay,
						color,
						uvMapping,
						outlineColor,
						avatar.ageInTicks,
						NanoLook.spread(avatar.scale),
						tiles,
						frame.glow,
						true,
						VoxelLevels.detail(uvMapping == null ? texture : null, avatar.distanceToCameraSq)
					);
					VoxelSubmit.lights = null;
				}
			}
		} else {
			original.call(collector, model, state, poseStack, renderType, light, overlay, color, uvMapping, outlineColor);
		}
	}

	/** In a form (or falling apart), held items, capes, wings, heads and arrows would float in mid-air: skip everything but armor (real or nanite). */
	@SuppressWarnings("rawtypes")
	@WrapOperation(
		method = SUBMIT,
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/layers/RenderLayer;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/EntityRenderState;FF)V"
		)
	)
	private void nanotech$onlyArmorInForms(
		final RenderLayer layer,
		final PoseStack poseStack,
		final SubmitNodeCollector collector,
		final int light,
		final EntityRenderState state,
		final float yRot,
		final float xRot,
		final Operation<Void> original
	) {
		if (state instanceof AvatarRenderState avatar && !(layer instanceof HumanoidArmorLayer) && !(layer instanceof nanotechbody.client.look.NaniteArmor)) {
			final PlayerFrame frame = CloudRegistry.open(avatar.id);
			if (frame != null && frame.hideExtras) {
				return;
			}
		}
		original.call(layer, poseStack, collector, light, state, yRot, xRot);
	}

	/**
	 * No round shadow under a block disguise (a dead giveaway) or under a body that has fallen
	 * apart into cubes. Shadows are worked out after everything else, so this hooks their size.
	 */
	@ModifyReturnValue(method = "getShadowRadius(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)F", at = @At("RETURN"))
	private float nanotech$noShadow(final float original, @Local(argsOnly = true) final LivingEntityRenderState state) {
		if (NanoSettings.enabled && state instanceof AvatarRenderState avatar && Boolean.TRUE.equals(((FabricRenderState) avatar).getData(CloudRegistry.CUBES))
			&& (avatar.deathTime > 0.0F || CloudRegistry.nanoStateOf(avatar).form() == NanoForm.BLOCK
				|| CloudRegistry.nanoStateOf(avatar).form() == NanoForm.SWARM
				|| CloudRegistry.nanoStateOf(avatar).form() == NanoForm.WALL
				|| CloudRegistry.nanoStateOf(avatar).form() == NanoForm.BRIDGE
				|| CloudRegistry.nanoStateOf(avatar).form() == NanoForm.SAY
				|| CloudRegistry.nanoStateOf(avatar).form() == NanoForm.MOB
				|| CloudRegistry.nanoStateOf(avatar).blending())) {
			return 0.0F;
		}
		return original;
	}

	/** End of the player's turn: move the cloud on and queue it. */
	@Inject(method = SUBMIT, at = @At("TAIL"))
	private void nanotech$endPlayer(
		final LivingEntityRenderState state, final PoseStack poseStack, final SubmitNodeCollector collector,
		final CameraRenderState camera, final CallbackInfo ci
	) {
		if (!(state instanceof AvatarRenderState avatar)) {
			return;
		}
		final PlayerFrame frame = CloudRegistry.open(avatar.id);
		if (frame == null) {
			return;
		}
		frame.open = false;
		if (!frame.cloudMode) {
			frame.seen();
			return;
		}
		final CubeCloud cloud = frame.update();
		if (cloud != null) {
			final net.minecraft.world.level.block.state.BlockState block = frame.nano.block();
			final nanotechbody.client.look.MobLook.Drawn mob = ((FabricRenderState) avatar).getData(CloudRegistry.MOB);
			if (frame.nano.form() == NanoForm.MOB && mob != null && frame.nano.mob().isPresent() && cloud.settledAs(frame.nano.mob().get())
				&& !frame.dying) {
				// a finished mob copy: the real mob, nothing to give it away (it has its own shadow, and its own hurt flash)
				nanotechbody.client.look.MobLook.submit(mob, frame.rootPose, frame.crouchDrop, avatar.outlineColor, collector, camera);
			} else if (frame.nano.form() == NanoForm.BLOCK && cloud.settledAs(block) && !frame.invisible && !frame.dying) {
				// a finished block disguise: the real block, nothing to give it away
				int light = avatar.lightCoords;
				int outline = 0;
				for (int i = 0; i < frame.layers.size(); i++) {
					outline = outline != 0 ? outline : frame.layers.get(i).outlineColor;
				}
				nanotechbody.client.cloud.BlockDisguise.submit(frame, block, collector, light, outline);
			} else {
				CloudDraw.submit(frame, cloud, collector, camera);
			}
		}
	}
}
