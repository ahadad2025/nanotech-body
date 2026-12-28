package nanotechbody.client.bloom;

import nanotechbody.NanotechBody;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;

/**
 * (1.24.0) The Bloom's mobs as blocky models, the game's own way: boxes on a pixel texture. Made by tools/v124/mobs.py
 * together with their textures (textures/entity/bloom), so don't edit the boxes here by hand. (Two things are by hand: the
 * Bloomback's saddle, 1.26.0, with tools/v126/textures_126c.py for its texture; and the Storm Sentry's aura, 1.27.0.)
 */
@SuppressWarnings("unused")
public final class BloomModels {
	private BloomModels() {
	}

	public static final ModelLayerLocation TUMBLER = layer("tumbler");
	public static final ModelLayerLocation GLIMMER = layer("glimmer");
	public static final ModelLayerLocation SHARDLING = layer("shardling");
	public static final ModelLayerLocation SENTRY = layer("sentry");
	public static final ModelLayerLocation BLOOMBACK = layer("bloomback");
	public static final ModelLayerLocation LURKER = layer("lurker");
	/** (1.27.0) A Storm Sentry's crackling aura: the Sentry's boxes, a little bigger (by hand, not by mobs.py). */
	public static final ModelLayerLocation SENTRY_STORM = layer("sentry_storm");
	public static final ModelLayerLocation CINDER = layer("cinder");
	public static final ModelLayerLocation ECHO = layer("echo");
	public static final String[] ECHO_PARTS = new String[]{"head", "body", "right_arm", "left_arm", "right_leg", "left_leg"};
	static final float[][] ECHO_PIVOTS = new float[][]{
		{0.0F, 0.0F, 0.0F}, {0.0F, 0.0F, 0.0F}, {-5.0F, 2.0F, 0.0F}, {5.0F, 2.0F, 0.0F}, {-1.9F, 12.0F, 0.0F}, {1.9F, 12.0F, 0.0F}
	};
	static final float[][][] ECHO_CUBES = new float[][][]{
		{
				{-2.0F, -2.0F, -2.0F},
				{2.0F, -2.0F, -2.0F},
				{-2.0F, -2.0F, 2.0F},
				{2.0F, -2.0F, 2.0F},
				{-2.0F, -6.0F, -2.0F},
				{2.0F, -6.0F, -2.0F},
				{-2.0F, -6.0F, 2.0F},
				{2.0F, -6.0F, 2.0F}
		},
		{{-2.0F, 2.0F, 0.0F}, {2.0F, 2.0F, 0.0F}, {-2.0F, 6.0F, 0.0F}, {2.0F, 6.0F, 0.0F}, {-2.0F, 10.0F, 0.0F}, {2.0F, 10.0F, 0.0F}},
		{{-1.0F, 0.0F, 0.0F}, {-1.0F, 4.0F, 0.0F}, {-1.0F, 8.0F, 0.0F}},
		{{1.0F, 0.0F, 0.0F}, {1.0F, 4.0F, 0.0F}, {1.0F, 8.0F, 0.0F}},
		{{0.0F, 2.0F, 0.0F}, {0.0F, 6.0F, 0.0F}, {0.0F, 10.0F, 0.0F}},
		{{0.0F, 2.0F, 0.0F}, {0.0F, 6.0F, 0.0F}, {0.0F, 10.0F, 0.0F}}
	};
	private static final float[][] ECHO_LIGHT = new float[][]{
		{0.0F, -4.0F, 0.0F, 6.0F, 6.0F, 6.0F, 0.0F, 8.0F},
		{0.0F, 6.0F, 0.0F, 6.0F, 10.0F, 2.0F, 24.0F, 8.0F},
		{-1.0F, 4.0F, 0.0F, 2.0F, 10.0F, 2.0F, 40.0F, 8.0F},
		{1.0F, 4.0F, 0.0F, 2.0F, 10.0F, 2.0F, 40.0F, 8.0F},
		{0.0F, 6.0F, 0.0F, 2.0F, 10.0F, 2.0F, 40.0F, 8.0F},
		{0.0F, 6.0F, 0.0F, 2.0F, 10.0F, 2.0F, 40.0F, 8.0F}
	};
	static final float[][] ECHO_BITS = new float[][]{
		{7.5F, -6.0F, 2.0F}, {8.5F, 1.0F, 1.5F}, {7.0F, 7.0F, 2.0F}, {8.0F, 13.0F, 1.5F}, {6.5F, 18.0F, 2.0F}, {9.0F, -10.0F, 1.5F}
	};

	private static ModelLayerLocation layer(final String name) {
		return new ModelLayerLocation(Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, name), "main");
	}

	public static void init() {
		ModelLayerRegistry.registerModelLayer(TUMBLER, BloomModels::tumbler);
		ModelLayerRegistry.registerModelLayer(GLIMMER, BloomModels::glimmer);
		ModelLayerRegistry.registerModelLayer(SHARDLING, BloomModels::shardling);
		ModelLayerRegistry.registerModelLayer(SENTRY, BloomModels::sentry);
		ModelLayerRegistry.registerModelLayer(BLOOMBACK, BloomModels::bloomback);
		ModelLayerRegistry.registerModelLayer(LURKER, BloomModels::lurker);
		ModelLayerRegistry.registerModelLayer(SENTRY_STORM, BloomModels::sentryStorm);
		ModelLayerRegistry.registerModelLayer(CINDER, BloomModels::cinder);
		ModelLayerRegistry.registerModelLayer(ECHO, BloomModels::echo);
	}

	public static LayerDefinition cinder() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition base = root.addOrReplaceChild(
			"base", CubeListBuilder.create().texOffs(0, 0).addBox(-7.0F, -6.0F, -7.0F, 14.0F, 6.0F, 14.0F), PartPose.offset(0.0F, 24.0F, 0.0F)
		);
		base.addOrReplaceChild("left", CubeListBuilder.create().texOffs(0, 20).addBox(-7.0F, -6.0F, -7.0F, 7.0F, 6.0F, 14.0F), PartPose.offset(7.0F, -6.0F, 0.0F));
		base.addOrReplaceChild(
			"right", CubeListBuilder.create().texOffs(0, 20).mirror().addBox(0.0F, -6.0F, -7.0F, 7.0F, 6.0F, 14.0F), PartPose.offset(-7.0F, -6.0F, 0.0F)
		);
		base.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 40).addBox(-4.0F, -4.0F, -4.0F, 8.0F, 8.0F, 8.0F), PartPose.offset(0.0F, -6.0F, 0.0F));

		for (int i = 0; i < 4; i++) {
			root.addOrReplaceChild(
				"leg" + i,
				CubeListBuilder.create().texOffs(32, 40).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 4.0F, 3.0F),
				PartPose.offset(i % 2 == 0 ? -4.5F : 4.5F, 20.0F, i < 2 ? -4.5F : 4.5F)
			);
		}

		return LayerDefinition.create(mesh, 64, 64);
	}

	public static LayerDefinition echo() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		int n = 0;

		for (int i = 0; i < ECHO_PARTS.length; i++) {
			PartDefinition part = root.addOrReplaceChild(
				ECHO_PARTS[i], CubeListBuilder.create(), PartPose.offset(ECHO_PIVOTS[i][0], ECHO_PIVOTS[i][1], ECHO_PIVOTS[i][2])
			);

			for (int k = 0; k < ECHO_CUBES[i].length; k++) {
				float[] at = ECHO_CUBES[i][k];
				part.addOrReplaceChild(
					"c" + k,
					CubeListBuilder.create().texOffs(16 * (n++ * 7 % 4), 0).addBox(-2.0F, -2.0F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(-0.24F)),
					PartPose.offset(at[0], at[1], at[2])
				);
			}

			float[] light = ECHO_LIGHT[i];
			part.addOrReplaceChild(
				"light",
				CubeListBuilder.create()
					.texOffs((int)light[6], (int)light[7])
					.addBox(light[0] - light[3] / 2.0F, light[1] - light[4] / 2.0F, light[2] - light[5] / 2.0F, light[3], light[4], light[5]),
				PartPose.ZERO
			);
		}

		for (int k = 0; k < ECHO_BITS.length; k++) {
			float half = ECHO_BITS[k][2] / 2.0F;
			root.addOrReplaceChild(
				"bit" + k, CubeListBuilder.create().texOffs(48, 8).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 2.0F, 2.0F, new CubeDeformation(half - 1.0F)), PartPose.ZERO
			);
		}

		return LayerDefinition.create(mesh, 64, 32);
	}

	/** A texture of theirs. */
	public static Identifier texture(final String name) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "textures/entity/bloom/" + name + ".png");
	}

	/** tumbler: its boxes (made with its texture by tools/v124/mobs.py). */
	public static LayerDefinition tumbler() {
		final MeshDefinition mesh = new MeshDefinition();
		final PartDefinition root = mesh.getRoot();
		final PartDefinition frame = root.addOrReplaceChild("frame", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -6.0F, -6.0F, 12.0F, 12.0F, 12.0F), PartPose.offset(0.0F, 18.0F, 0.0F));
		final PartDefinition core = root.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 24).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F), PartPose.offset(0.0F, 18.0F, 0.0F));
		return LayerDefinition.create(mesh, 64, 48);
	}

	/** glimmer: its boxes (made with its texture by tools/v124/mobs.py). */
	public static LayerDefinition glimmer() {
		final MeshDefinition mesh = new MeshDefinition();
		final PartDefinition root = mesh.getRoot();
		final PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.5F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.offset(0.0F, 21.5F, 0.0F));
		final PartDefinition wing_left = body.addOrReplaceChild("wing_left", CubeListBuilder.create().texOffs(0, 8).addBox(0.0F, 0.0F, -1.0F, 3.0F, 0.0F, 2.0F), PartPose.offset(0.5F, -1.5F, 0.0F));
		final PartDefinition wing_right = body.addOrReplaceChild("wing_right", CubeListBuilder.create().texOffs(12, 8).addBox(-3.0F, 0.0F, -1.0F, 3.0F, 0.0F, 2.0F), PartPose.offset(-0.5F, -1.5F, 0.0F));
		final PartDefinition motes = root.addOrReplaceChild("motes", CubeListBuilder.create().texOffs(16, 0).addBox(2.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F).texOffs(16, 4).addBox(-3.5F, 0.5F, -0.5F, 1.0F, 1.0F, 1.0F), PartPose.offset(0.0F, 21.5F, 0.0F));
		return LayerDefinition.create(mesh, 32, 16);
	}

	/** shardling: its boxes (made with its texture by tools/v124/mobs.py). */
	public static LayerDefinition shardling() {
		final MeshDefinition mesh = new MeshDefinition();
		final PartDefinition root = mesh.getRoot();
		final PartDefinition core = root.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -3.0F, 6.0F, 6.0F, 6.0F), PartPose.offset(0.0F, 17.6F, 0.0F));
		final PartDefinition shard0 = core.addOrReplaceChild("shard0", CubeListBuilder.create().texOffs(0, 12).addBox(-1.0F, -1.0F, -10.0F, 2.0F, 2.0F, 7.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition shard1 = core.addOrReplaceChild("shard1", CubeListBuilder.create().texOffs(0, 12).addBox(-1.0F, -1.0F, -10.0F, 2.0F, 2.0F, 7.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition shard2 = core.addOrReplaceChild("shard2", CubeListBuilder.create().texOffs(0, 12).addBox(-1.0F, -1.0F, -10.0F, 2.0F, 2.0F, 7.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition shard3 = core.addOrReplaceChild("shard3", CubeListBuilder.create().texOffs(0, 12).addBox(-1.0F, -1.0F, -10.0F, 2.0F, 2.0F, 7.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition shard4 = core.addOrReplaceChild("shard4", CubeListBuilder.create().texOffs(0, 12).addBox(-1.0F, -1.0F, -10.0F, 2.0F, 2.0F, 7.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition shard5 = core.addOrReplaceChild("shard5", CubeListBuilder.create().texOffs(0, 12).addBox(-1.0F, -1.0F, -10.0F, 2.0F, 2.0F, 7.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition shard6 = core.addOrReplaceChild("shard6", CubeListBuilder.create().texOffs(0, 12).addBox(-1.0F, -1.0F, -10.0F, 2.0F, 2.0F, 7.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition shard7 = core.addOrReplaceChild("shard7", CubeListBuilder.create().texOffs(0, 12).addBox(-1.0F, -1.0F, -10.0F, 2.0F, 2.0F, 7.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		return LayerDefinition.create(mesh, 64, 32);
	}

	/** sentry: its boxes (made with its texture by tools/v124/mobs.py). */
	public static LayerDefinition sentry() {
		final MeshDefinition mesh = new MeshDefinition();
		final PartDefinition root = mesh.getRoot();
		final PartDefinition column = root.addOrReplaceChild("column", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -7.0F, -3.0F, 6.0F, 14.0F, 6.0F), PartPose.offset(0.0F, 15.2F, 0.0F));
		final PartDefinition plate0 = root.addOrReplaceChild("plate0", CubeListBuilder.create().texOffs(0, 20).addBox(-6.0F, -1.5F, -6.0F, 12.0F, 3.0F, 12.0F), PartPose.offset(0.0F, 10.7F, 0.0F));
		final PartDefinition plate1 = root.addOrReplaceChild("plate1", CubeListBuilder.create().texOffs(0, 20).addBox(-6.0F, -1.5F, -6.0F, 12.0F, 3.0F, 12.0F), PartPose.offset(0.0F, 15.2F, 0.0F));
		final PartDefinition plate2 = root.addOrReplaceChild("plate2", CubeListBuilder.create().texOffs(0, 20).addBox(-6.0F, -1.5F, -6.0F, 12.0F, 3.0F, 12.0F), PartPose.offset(0.0F, 19.7F, 0.0F));
		final PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 15.2F, 0.0F));
		final PartDefinition lens = head.addOrReplaceChild("lens", CubeListBuilder.create().texOffs(0, 36).addBox(-2.0F, -2.0F, -6.0F, 4.0F, 4.0F, 3.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		return LayerDefinition.create(mesh, 64, 64);
	}

	/** (1.27.0) sentry_storm: the Sentry's boxes puffed out by 1 for its storm aura (by hand). */
	public static LayerDefinition sentryStorm() {
		final MeshDefinition mesh = new MeshDefinition();
		final net.minecraft.client.model.geom.builders.CubeDeformation puff = new net.minecraft.client.model.geom.builders.CubeDeformation(1.0F);
		final PartDefinition root = mesh.getRoot();
		final PartDefinition column = root.addOrReplaceChild("column", CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -7.0F, -3.0F, 6.0F, 14.0F, 6.0F, puff), PartPose.offset(0.0F, 15.2F, 0.0F));
		final PartDefinition plate0 = root.addOrReplaceChild("plate0", CubeListBuilder.create().texOffs(0, 20).addBox(-6.0F, -1.5F, -6.0F, 12.0F, 3.0F, 12.0F, puff), PartPose.offset(0.0F, 10.7F, 0.0F));
		final PartDefinition plate1 = root.addOrReplaceChild("plate1", CubeListBuilder.create().texOffs(0, 20).addBox(-6.0F, -1.5F, -6.0F, 12.0F, 3.0F, 12.0F, puff), PartPose.offset(0.0F, 15.2F, 0.0F));
		final PartDefinition plate2 = root.addOrReplaceChild("plate2", CubeListBuilder.create().texOffs(0, 20).addBox(-6.0F, -1.5F, -6.0F, 12.0F, 3.0F, 12.0F, puff), PartPose.offset(0.0F, 19.7F, 0.0F));
		final PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 15.2F, 0.0F));
		final PartDefinition lens = head.addOrReplaceChild("lens", CubeListBuilder.create().texOffs(0, 36).addBox(-2.0F, -2.0F, -6.0F, 4.0F, 4.0F, 3.0F, puff), PartPose.offset(0.0F, 0.0F, 0.0F));
		return LayerDefinition.create(mesh, 64, 64);
	}

	/** bloomback: its boxes (made with its texture by tools/v124/mobs.py). */
	public static LayerDefinition bloomback() {
		final MeshDefinition mesh = new MeshDefinition();
		final PartDefinition root = mesh.getRoot();
		final PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-6.0F, -4.5F, -8.0F, 12.0F, 9.0F, 16.0F), PartPose.offset(0.0F, 14.0F, 0.0F));
		final PartDefinition moss = body.addOrReplaceChild("moss", CubeListBuilder.create().texOffs(0, 40).addBox(-5.5F, -6.5F, -7.0F, 11.0F, 2.0F, 14.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition bloom0 = body.addOrReplaceChild("bloom0", CubeListBuilder.create().texOffs(56, 0).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F).texOffs(50, 40).addBox(-1.5F, -6.0F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.offset(-3.0F, -5.5F, -4.0F));
		final PartDefinition bloom1 = body.addOrReplaceChild("bloom1", CubeListBuilder.create().texOffs(56, 0).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F).texOffs(50, 40).addBox(-1.5F, -6.0F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.offset(2.5F, -5.5F, -1.0F));
		final PartDefinition bloom2 = body.addOrReplaceChild("bloom2", CubeListBuilder.create().texOffs(56, 0).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F).texOffs(50, 40).addBox(-1.5F, -6.0F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.offset(-2.0F, -5.5F, 3.0F));
		final PartDefinition bloom3 = body.addOrReplaceChild("bloom3", CubeListBuilder.create().texOffs(56, 0).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F).texOffs(50, 40).addBox(-1.5F, -6.0F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.offset(3.0F, -5.5F, 5.0F));
		final PartDefinition bloom4 = body.addOrReplaceChild("bloom4", CubeListBuilder.create().texOffs(56, 0).addBox(-0.5F, -3.0F, -0.5F, 1.0F, 3.0F, 1.0F).texOffs(50, 40).addBox(-1.5F, -6.0F, -1.5F, 3.0F, 3.0F, 3.0F), PartPose.offset(0.0F, -5.5F, -6.5F));
		final PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 25).addBox(-4.0F, -4.0F, -7.0F, 8.0F, 8.0F, 7.0F).texOffs(30, 25).addBox(-3.0F, 0.5F, -9.0F, 6.0F, 3.0F, 2.0F), PartPose.offset(0.0F, 12.0F, -8.0F));
		final PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(30, 30).addBox(-1.0F, 0.0F, 0.0F, 2.0F, 2.0F, 3.0F), PartPose.offset(0.0F, -2.0F, 8.0F));
		// (1.26.0) its saddle: a seat on the moss, cantle and pommel, flaps down its sides (shown only when it's saddled)
		body.addOrReplaceChild("saddle", CubeListBuilder.create().texOffs(0, 56).addBox(-6.0F, -7.5F, -3.0F, 12.0F, 1.0F, 6.0F)
			.texOffs(36, 56).addBox(-3.0F, -9.5F, 2.0F, 6.0F, 2.0F, 1.0F).texOffs(36, 59).addBox(-1.0F, -9.5F, -3.0F, 2.0F, 2.0F, 1.0F)
			.texOffs(50, 46).addBox(-7.0F, -7.5F, -2.0F, 1.0F, 5.0F, 4.0F).texOffs(50, 46).mirror().addBox(6.0F, -7.5F, -2.0F, 1.0F, 5.0F, 4.0F),
			PartPose.ZERO);
		final PartDefinition leg_front_right = root.addOrReplaceChild("leg_front_right", CubeListBuilder.create().texOffs(46, 25).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F), PartPose.offset(-3.5F, 18.0F, -5.5F));
		final PartDefinition leg_front_left = root.addOrReplaceChild("leg_front_left", CubeListBuilder.create().texOffs(46, 25).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F), PartPose.offset(3.5F, 18.0F, -5.5F));
		final PartDefinition leg_back_right = root.addOrReplaceChild("leg_back_right", CubeListBuilder.create().texOffs(46, 25).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F), PartPose.offset(-3.5F, 18.0F, 5.5F));
		final PartDefinition leg_back_left = root.addOrReplaceChild("leg_back_left", CubeListBuilder.create().texOffs(46, 25).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 6.0F, 4.0F), PartPose.offset(3.5F, 18.0F, 5.5F));
		return LayerDefinition.create(mesh, 64, 64);
	}

	/** lurker: its boxes (made with its texture by tools/v124/mobs.py). */
	public static LayerDefinition lurker() {
		final MeshDefinition mesh = new MeshDefinition();
		final PartDefinition root = mesh.getRoot();
		final PartDefinition base = root.addOrReplaceChild("base", CubeListBuilder.create().texOffs(0, 0).addBox(-8.0F, -8.0F, -8.0F, 16.0F, 8.0F, 16.0F), PartPose.offset(0.0F, 24.0F, 0.0F));
		final PartDefinition lid = base.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(0, 24).addBox(-8.0F, -8.0F, -16.0F, 16.0F, 8.0F, 16.0F), PartPose.offset(0.0F, -8.0F, 8.0F));
		final PartDefinition teeth_top = lid.addOrReplaceChild("teeth_top", CubeListBuilder.create().texOffs(0, 48).addBox(-7.0F, 0.0F, -15.5F, 14.0F, 2.0F, 1.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition teeth_bottom = base.addOrReplaceChild("teeth_bottom", CubeListBuilder.create().texOffs(0, 48).addBox(-7.0F, -10.0F, -7.5F, 14.0F, 2.0F, 1.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition eyes = base.addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(30, 48).addBox(-5.0F, -11.0F, 4.0F, 10.0F, 2.0F, 1.0F), PartPose.offset(0.0F, 0.0F, 0.0F));
		final PartDefinition leg_front_right = root.addOrReplaceChild("leg_front_right", CubeListBuilder.create().texOffs(52, 48).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F), PartPose.offset(-5.5F, 18.0F, -5.5F));
		final PartDefinition leg_front_left = root.addOrReplaceChild("leg_front_left", CubeListBuilder.create().texOffs(52, 48).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F), PartPose.offset(5.5F, 18.0F, -5.5F));
		final PartDefinition leg_back_right = root.addOrReplaceChild("leg_back_right", CubeListBuilder.create().texOffs(52, 48).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F), PartPose.offset(-5.5F, 18.0F, 5.5F));
		final PartDefinition leg_back_left = root.addOrReplaceChild("leg_back_left", CubeListBuilder.create().texOffs(52, 48).addBox(-1.5F, 0.0F, -1.5F, 3.0F, 6.0F, 3.0F), PartPose.offset(5.5F, 18.0F, 5.5F));
		return LayerDefinition.create(mesh, 64, 64);
	}
}
