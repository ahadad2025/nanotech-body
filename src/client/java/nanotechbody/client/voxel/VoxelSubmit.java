package nanotechbody.client.voxel;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.client.look.BodyGlow;
import nanotechbody.client.look.Glow;
import nanotechbody.client.look.SoftLight;
import nanotechbody.client.look.ThrustLook.Pose;
import nanotechbody.client.look.TileTextures;
import nanotechbody.client.look.TileTextures.Tiles;
import nanotechbody.client.look.ToolLook;
import nanotechbody.client.voxel.VoxelLevels.Detail;
import nanotechbody.client.voxel.VoxelRenderer.Tool;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.world.entity.HumanoidArm;
import org.jspecify.annotations.Nullable;

/**
 * Stands in for SubmitNodeCollector.submitModel(...): instead of queueing a solid model,
 * it queues our cube geometry. Like vanilla, the model is posed right before it is drawn
 * (drawing happens later in the frame, after every entity has been queued).
 */
public final class VoxelSubmit {
	private VoxelSubmit() {
	}

	private static final int FULL_BRIGHT = 15728880;
	public static final int LIGHTS = 8;
	public static @Nullable OrderedSubmitNodeCollector lights;

	/**
	 * @param tiles the tiled copy of the texture {@code drawType} uses, if it uses one (null: a plain texture)
	 * @param glow the body's light this frame ({@link BodyGlow#NONE} for none)
	 * @param cores whether this layer has the glowing cores (the skin does; armor sits over it)
	 * @param detail how the body is cut into cubes this frame ({@link VoxelLevels#detail})
	 */
	public static void submitModel(
		final OrderedSubmitNodeCollector collector,
		final Model model,
		final Object state,
		final PoseStack poseStack,
		final RenderType vanillaType,
		final RenderType drawType,
		final int light,
		final int overlay,
		final int color,
		final @Nullable UvMapping uvMapping,
		final int outlineColor,
		final float time,
		final float sizeMultiplier,
		final TileTextures.@Nullable Tiles tiles,
		final BodyGlow glow,
		final boolean cores,
		final VoxelLevels.Detail detail
	) {
		submitModel(collector, model, state, poseStack, vanillaType, drawType, light, overlay, color, uvMapping, outlineColor, time, sizeMultiplier, tiles,
			glow, cores, detail, null);
	}

	/** @param sweep a skin change running down the body: this pass draws only its side of the line (null: the whole body) */
	public static void submitModel(
		final OrderedSubmitNodeCollector collector,
		final Model model,
		final Object state,
		final PoseStack poseStack,
		final RenderType vanillaType,
		final RenderType drawType,
		final int light,
		final int overlay,
		final int color,
		final @Nullable UvMapping uvMapping,
		final int outlineColor,
		final float time,
		final float sizeMultiplier,
		final TileTextures.@Nullable Tiles tiles,
		final BodyGlow glow,
		final boolean cores,
		final VoxelLevels.Detail detail,
		final @Nullable MimicSweep sweep
	) {
		submitModel(collector, model, state, poseStack, vanillaType, drawType, light, overlay, color, uvMapping, outlineColor, time, sizeMultiplier, tiles,
			glow, cores, detail, sweep, 1.0F, 0.0F, 1.0F);
	}

	/**
	 * @param press     (1.17.0) how much of a puffed-out box's grow its cubes keep: 1 as the game shapes it; armor worn in the
	 *                  suit less, so it lies close over you (see VoxelRenderer.press)
	 * @param fillAtRest how much of its slot each cube fills (0: the look setting's size; near 1: closed up into plates)
	 * @param fillBlend  how far from the look setting's size to fillAtRest (0 to 1: the cubes close up smoothly)
	 */
	public static void submitModel(final OrderedSubmitNodeCollector collector, final Model model, final Object state, final PoseStack poseStack, final RenderType vanillaType, final RenderType drawType, final int light, final int overlay, final int color, @Nullable final UvMapping uvMapping, final int outlineColor, final float time, final float sizeMultiplier, @Nullable final Tiles tiles, final BodyGlow glow, final boolean cores, final Detail detail, @Nullable final MimicSweep sweep, final float press, final float fillAtRest, final float fillBlend) {
		OrderedSubmitNodeCollector over = lights != null ? lights : collector;
		float halfU = tiles != null ? tiles.halfU() : 0.0F;
		float halfV = tiles != null ? tiles.halfV() : 0.0F;
		Tool tool = tool(model, state);
		SuitRenderer.Frame suit = vanillaType.isOutline() ? null : SuitRenderer.frame(model, state, detail.texture(), cores);
		Set<ModelPart> nozzles = nozzles(model, state);
		if (!vanillaType.isOutline()) {
			collector.submitCustomGeometry(poseStack, drawType, (pose, buffer) -> {
				model.setupAnim(state);
				VoxelStretch.begin(model, state);
				SuitRenderer.begin(suit, pose);
				VoxelRenderer.nozzles = nozzles;
				if (sweep != null) {
					sweep.place(pose);
				}

				MimicSweep.active = sweep;
				SlipView.active = SlipView.of(state, pose);
				VoxelRenderer.press = press;
				VoxelRenderer.fillAtRest = fillAtRest;
				VoxelRenderer.fillBlend = fillBlend;
				VoxelRenderer.renderModel(model.root(), pose, wrap(buffer, uvMapping), light, overlay, color, time, sizeMultiplier, halfU, halfV, detail, tool);
				VoxelRenderer.press = 1.0F;
				VoxelRenderer.fillAtRest = 0.0F;
				VoxelRenderer.fillBlend = 1.0F;
				SlipView.active = null;
				MimicSweep.active = null;
				VoxelRenderer.nozzles = null;
				SuitRenderer.end();
				VoxelStretch.end();
			});
			if (sweep != null && sweep.newSide) {
				collector.submitCustomGeometry(poseStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> {
					model.setupAnim(state);
					VoxelStretch.begin(model, state);
					MimicSweep.renderBand(model.root(), pose, buffer, sweep, detail);
					VoxelStretch.end();
				}));
			}

			if (suit != null && suit.armor) {
				if (NanoSettings.glow) {
					over.submitCustomGeometry(poseStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> {
						model.setupAnim(state);
						VoxelStretch.begin(model, state);
						VoxelRenderer.press = press;
						SuitRenderer.renderGlow(model.root(), pose, buffer, suit, detail, time);
						VoxelRenderer.press = 1.0F;
						VoxelStretch.end();
					}));
					halos(collector, poseStack, model, state, suit, detail, time, press);
				}
			} else if (suit != null) {
				Tiles plain = TileTextures.white(suit.plateTiles());
				collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(plain != null ? plain.id() : CloudDraw.WHITE), (pose, buffer) -> {
					model.setupAnim(state);
					VoxelStretch.begin(model, state);
					SuitRenderer.renderPlates(model.root(), pose, buffer, light, overlay, suit, detail, plain != null);
					VoxelStretch.end();
				});
				if (NanoSettings.glow) {
					over.submitCustomGeometry(poseStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> {
						model.setupAnim(state);
						VoxelStretch.begin(model, state);
						SuitRenderer.renderGlow(model.root(), pose, buffer, suit, detail, time);
						VoxelStretch.end();
					}));
					halos(collector, poseStack, model, state, suit, detail, time, 1.0F);
				}
			}

			if (glow.any()) {
				collector.submitCustomGeometry(poseStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> {
					model.setupAnim(state);
					VoxelStretch.begin(model, state);
					VoxelRenderer.renderGlow(model.root(), pose, buffer, glow, time, sizeMultiplier, cores, detail, tool);
					VoxelStretch.end();
				}));
			}
		}

		if (outlineColor != 0) {
			RenderType outlineType = vanillaType.isOutline() ? vanillaType : drawType.outline().orElse(null);
			if (outlineType != null) {
				collector.submitCustomGeometry(
					poseStack,
					outlineType,
					(pose, buffer) -> {
						model.setupAnim(state);
						VoxelStretch.begin(model, state);
						VoxelRenderer.renderModel(
							model.root(),
							pose,
							wrap(buffer, uvMapping),
							15728880,
							OverlayTexture.NO_OVERLAY,
							outlineColor,
							time,
							sizeMultiplier,
							halfU,
							halfV,
							detail,
							tool
						);
						VoxelStretch.end();
					}
				);
			}
		}
	}

	/** On thrusters: the limbs (and anything worn over them) whose palms and soles open up into nozzles; null when not flying. */
	private static java.util.@Nullable Set<net.minecraft.client.model.geom.ModelPart> nozzles(final Model model, final Object state) {
		if (!(state instanceof FabricRenderState data) || !(model instanceof HumanoidModel<?> humanoid)) {
			return null;
		}
		final nanotechbody.client.look.ThrustLook.Pose thrust = data.getData(CloudRegistry.THRUST);
		if (thrust == null || thrust.lit() < 0.3F) {
			return null;
		}
		final java.util.Set<net.minecraft.client.model.geom.ModelPart> parts = new java.util.HashSet<>(java.util.List.of(
			humanoid.rightArm, humanoid.leftArm, humanoid.rightLeg, humanoid.leftLeg));
		if (model instanceof PlayerModel player) {
			parts.addAll(java.util.List.of(player.rightSleeve, player.leftSleeve, player.rightPants, player.leftPants));
		}
		return parts;
	}

	/** The nano-tool hand to draw for this model, if the player has one out (the skin builds it; armor tucks its forearm away). */
	private static VoxelRenderer.@Nullable Tool tool(final Model model, final Object state) {
		if (!(state instanceof FabricRenderState data) || !(model instanceof HumanoidModel<?> humanoid)) {
			return null;
		}
		final ToolLook.Pose pose = data.getData(CloudRegistry.TOOL);
		if (pose == null || !pose.any()) {
			return null;
		}
		return new VoxelRenderer.Tool(humanoid.getArm(pose.left() ? HumanoidArm.LEFT : HumanoidArm.RIGHT), pose, model instanceof PlayerModel, false);
	}

	private static VertexConsumer wrap(final VertexConsumer buffer, final @Nullable UvMapping uvMapping) {
		return uvMapping != null ? uvMapping.wrap(buffer) : buffer;
	}

	/** A steady clock in ticks (20 per second) for things that have no entity age, like the first-person arm. */
	public static float clockTicks() {
		return (float) ((System.nanoTime() % 3_600_000_000_000L) / 50_000_000.0);
	}

	/**
	 * (1.18.0) The soft glow round the suit's steady lights (see Glow.halo): in the see-through beacon beam's kind of buffer,
	 * which lays its light over what's there without hiding anything behind it.
	 */
	private static void halos(final OrderedSubmitNodeCollector collector, final PoseStack poseStack, final Model model, final Object state,
		final SuitRenderer.Frame suit, final VoxelLevels.Detail detail, final float time, final float press) {
		collector.submitCustomGeometry(poseStack, nanotechbody.client.look.Glow.haloType(), (pose, buffer) -> {
			model.setupAnim(state);
			VoxelStretch.begin(model, state);
			VoxelRenderer.press = press;
			SuitRenderer.halos = true;
			SuitRenderer.renderGlow(model.root(), pose, buffer, suit, detail, time);
			SuitRenderer.halos = false;
			VoxelRenderer.press = 1.0F;
			VoxelStretch.end();
		});
	}
}
