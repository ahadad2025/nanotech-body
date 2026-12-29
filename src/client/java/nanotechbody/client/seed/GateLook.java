package nanotechbody.client.seed;

import nanotechbody.NanoMath;
import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.seed.Grains.Set;
import nanotechbody.seed.SeedPayloads;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class GateLook {
	private static final float TIME = 0.32F;
	private static final float STEP = 0.035F;
	private static final float WAIT = 1.0F;
	/** How long its grains stay under a block that's back (seconds). */
	private static final float KEPT = 1.0F;
	/** The longest they wait for a block (seconds). */
	private static final float LATEST = 6.0F;
	private static final Long2ObjectOpenHashMap<GateLook.Piece> PIECES = new Long2ObjectOpenHashMap<>();

	private GateLook() {
	}

	private static double now() {
		return System.nanoTime() / 1.0E9;
	}

	static void gate(final SeedPayloads.Gate gate) {
		int cut = gate.spots().length <= 96 ? 4 : (gate.spots().length <= 256 ? 3 : 2);

		for (int k = 0; k < gate.spots().length; k++) {
			BlockPos pos = BlockPos.of(gate.spots()[k]);
			GateLook.Piece piece = new GateLook.Piece(pos);
			fill(piece, gate.states()[k], cut);
			BlockPos into = BlockPos.of(gate.into()[k]);
			piece.ix = into.getX() - pos.getX() + 0.5F;
			piece.iy = into.getY() - pos.getY() + 0.5F;
			piece.iz = into.getZ() - pos.getZ() + 0.5F;
			piece.delay = gate.steps()[k] * 0.035F;
			piece.open = gate.open();
			piece.since = now();
			PIECES.put(gate.spots()[k], piece);
		}
	}

	private static void fill(final GateLook.Piece piece, final int state, final int cut) {
		Set grains = Grains.of(Block.stateById(state), piece.pos);
		int[] count = new int[cut * cut * cut];
		int[][] sum = new int[count.length][3];

		for (int g = 0; g < grains.count(); g++) {
			int a = NanoMath.clamp((int)(grains.spots()[g * 3] * cut), 0, cut - 1);
			int h = NanoMath.clamp((int)(grains.spots()[g * 3 + 1] * cut), 0, cut - 1);
			int d = NanoMath.clamp((int)(grains.spots()[g * 3 + 2] * cut), 0, cut - 1);
			int i = (a * cut + h) * cut + d;
			int c = grains.colors()[g];
			count[i]++;
			sum[i][0] = sum[i][0] + (c >> 16 & 0xFF);
			sum[i][1] = sum[i][1] + (c >> 8 & 0xFF);
			sum[i][2] = sum[i][2] + (c & 0xFF);
		}

		int n = 0;

		for (int c : count) {
			n += c > 0 ? 1 : 0;
		}

		piece.half = 0.5F / cut;
		piece.spot = new float[n * 3];
		piece.color = new int[n];
		n = 0;

		for (int i = 0; i < count.length; i++) {
			if (count[i] > 0) {
				piece.spot[n * 3] = (i / cut / cut + 0.5F) / cut;
				piece.spot[n * 3 + 1] = (i / cut % cut + 0.5F) / cut;
				piece.spot[n * 3 + 2] = (i % cut + 0.5F) / cut;
				piece.color[n++] = 0xFF000000 | sum[i][0] / count[i] << 16 | sum[i][1] / count[i] << 8 | sum[i][2] / count[i];
			}
		}
	}

	static void clear() {
		PIECES.clear();
	}

	/** Whether a piece has had its time. */
	private static boolean over(final GateLook.Piece piece, final double now, final ClientLevel level) {
		double t = now - piece.since - piece.delay;
		if (piece.open) {
			return t > 0.48F;
		}
		BlockState state = level.getBlockState(piece.pos);
		boolean there = !state.isAir() && !(state.getBlock() instanceof LiquidBlock);
		if (there && piece.shut == 0.0) {
			piece.shut = now;
		}
		if (piece.shut != 0.0) {
			// (its block's back, but it takes the game a moment to draw it)
			return !there || now - piece.shut > KEPT;
		}
		// (a slow server's block comes late; one with somebody standing in its place waits for them)
		return t > 1.48F && (t > LATEST || !level.getEntities((Entity)null, new AABB(piece.pos)).isEmpty());
	}

	static void draw(final LevelSubmitContext context) {
		Minecraft minecraft = Minecraft.getInstance();
		ClientLevel level = minecraft.level;
		if (level != null && !PIECES.isEmpty()) {
			double now = now();
			List<GateLook.Piece> drawn = new ArrayList<>();

			for (GateLook.Piece piece : PIECES.values().toArray(new GateLook.Piece[0])) {
				if (over(piece, now, level)) {
					PIECES.remove(piece.pos.asLong());
				} else {
					drawn.add(piece);
				}
			}

			if (!drawn.isEmpty()) {
				Vec3 eye = minecraft.gameRenderer.mainCamera().position();
				PoseStack poseStack = context.poseStack();
				context.submitNodeCollector()
					.submitCustomGeometry(
						poseStack,
						RenderTypes.entityCutout(CloudDraw.WHITE),
						(pose, buffer) -> {
							CubeBatch batch = new CubeBatch(pose);

							for (GateLook.Piece piecex : drawn) {
								int light = MassSwarms.brightestAround(level, piecex.pos);
								float bx = (float)(piecex.pos.getX() - eye.x);
								float by = (float)(piecex.pos.getY() - eye.y);
								float bz = (float)(piecex.pos.getZ() - eye.z);
								float tx = (float)(now - piecex.since - piecex.delay);

								for (int k = 0; k < piecex.color.length; k++) {
									float x = piecex.spot[k * 3];
									float y = piecex.spot[k * 3 + 1];
									float z = piecex.spot[k * 3 + 2];
									float own = ((k * -1640531535 ^ (int)piecex.pos.asLong() * -2048144789) >>> 20) / 4096.0F;
									float gone = NanoMath.clamp((tx - own * 0.4F * 0.32F) / 0.32F, 0.0F, 1.0F);
									float u = piecex.open ? gone : 1.0F - gone;
									u = u * u * (1.7F - 0.7F * u);
									if (!(u >= 0.999F)) {
										float curl = Mth.sin(u * (float) Math.PI) * (own - 0.5F) * 0.7F;
										float shrink = (1.0F - 0.62F * Math.min(1.0F, u * 3.0F)) * Math.min(1.0F, (1.0F - u) * 6.0F);
										batch.cube(
											buffer,
											bx + Mth.lerp(u, x, piecex.ix) + curl,
											by + Mth.lerp(u, y, piecex.iy) + curl * 0.6F,
											bz + Mth.lerp(u, z, piecex.iz) - curl,
											piecex.half * shrink * (piecex.shut != 0.0 ? 0.98F : 1.0F),
											piecex.color[k],
											light,
											OverlayTexture.NO_OVERLAY,
											true
										);
									}
								}
							}
						}
					);
			}
		}
	}

	private static final class Piece {
		final BlockPos pos;
		float[] spot = new float[0];
		int[] color = new int[0];
		float half;
		float ix;
		float iy;
		float iz;
		float delay;
		boolean open;
		double since;
		/** When its block came back (0: not yet). */
		double shut;

		Piece(final BlockPos pos) {
			this.pos = pos;
		}
	}
}
