package nanotechbody.client.cloud;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;

/**
 * A finished block disguise, drawn as the real block (the way a minecart draws the block it carries): the
 * same model, textures and shading as the blocks around it, so there's nothing to give it away.
 */
public final class BlockDisguise {
	private BlockDisguise() {
	}

	private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();
	private static @Nullable BlockModelResolver resolver;
	private static final int SHUT = Math.round(51.0F);

	public static void submit(final PlayerFrame frame, final BlockState block, final SubmitNodeCollector collector, final int light, final int outlineColor) {
		PoseStack poseStack = new PoseStack();
		poseStack.last().set(frame.rootPose);
		poseStack.translate(-0.5F, 0.0F, -0.5F);
		ClientLevel level = Minecraft.getInstance().level;
		if (level != null && !frame.gui && block.getRenderShape() == RenderShape.MODEL) {
			BlockPos pos = BlockPos.containing(frame.worldX, frame.worldY + 0.01, frame.worldZ);
			collector.submitMovingBlock(poseStack, new BlockDisguise.Standing(level, pos, block), outlineColor);
			foot(poseStack, level, pos, block, collector, light);
		} else {
			if (resolver == null) {
				resolver = new BlockModelResolver(Minecraft.getInstance().getModelManager());
			}

			BlockModelRenderState model = new BlockModelRenderState();
			resolver.update(model, block, CONTEXT);
			if (!model.isEmpty()) {
				model.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, outlineColor);
			}
		}
	}

	private static void foot(final PoseStack poseStack, final ClientLevel level, final BlockPos pos, final BlockState block, final SubmitNodeCollector collector, final int light) {
		if (!(block.getShadeBrightness(level, pos) >= 1.0F)) {
			int cells = 0;

			for (int k = 0; k < 9; k++) {
				BlockPos at = pos.offset(k % 3 - 1, 0, k / 3 - 1);
				if (k != 4
					&& level.getBlockState(at).getShadeBrightness(level, at) >= 1.0F
					&& level.getBlockState(at.below()).isCollisionShapeFullBlock(level, at.below())) {
					cells |= 1 << k;
				}
			}

			if (cells != 0) {
				int open = cells;
				collector.submitCustomGeometry(
					poseStack,
					RenderTypes.entityShadow(CloudDraw.WHITE),
					(pose, buffer) -> {
						for (int k = 0; k < 9; k++) {
							if ((open & 1 << k) != 0) {
								int x = k % 3 - 1;
								int z = k / 3 - 1;
								int first = x != z && x * z != 0 ? 1 : 0;

								for (int c = 0; c < 4; c++) {
									int turn = (c + first) % 4;
									int px = x + (turn != 2 && turn != 3 ? 0 : 1);
									int pz = z + (turn != 1 && turn != 2 ? 0 : 1);
									boolean near = (px == 0 || px == 1) && (pz == 0 || pz == 1);
									buffer.addVertex(pose, px, 0.0025F, pz)
										.setColor(near ? SHUT << 24 : 0)
										.setUv(0.5F, 0.5F)
										.setOverlay(OverlayTexture.NO_OVERLAY)
										.setLight(light)
										.setNormal(pose, 0.0F, 1.0F, 0.0F);
								}
							}
						}
					}
				);
			}
		}
	}

	private static final class Standing extends MovingBlockRenderState {
		private final ClientLevel level;

		private Standing(ClientLevel level, BlockPos pos, BlockState block) {
			this.level = level;
			this.randomSeedPos = pos;
			this.blockPos = pos;
			this.blockState = block;
			this.biome = level.getBiome(pos);
			this.cardinalLighting = level.cardinalLighting();
			this.lightEngine = level.getLightEngine();
		}

		@Override
		public BlockState getBlockState(BlockPos pos) {
			return pos.equals(this.blockPos) ? this.blockState : this.level.getBlockState(pos);
		}

		@Override
		public FluidState getFluidState(BlockPos pos) {
			return this.getBlockState(pos).getFluidState();
		}

		@Override
		public int getBlockTint(BlockPos pos, ColorResolver color) {
			return this.level.getBlockTint(pos, color);
		}
	}
}
