package nanotechbody.client.mixin;

import nanotechbody.NanoMath;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import nanotechbody.client.NanoLook;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.cloud.CloudDraw;
import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.client.cloud.PlayerFrame;
import nanotechbody.client.look.BodyGlow;
import nanotechbody.client.look.ClimbLook;
import nanotechbody.client.look.FlowLook;
import nanotechbody.client.look.GrabLook;
import nanotechbody.client.look.GrappleLook;
import nanotechbody.client.look.InsideOnBody;
import nanotechbody.client.look.KineticLook;
import nanotechbody.client.look.LandingLook;
import nanotechbody.client.look.LandingLook.Pose;
import nanotechbody.client.look.MimicLook;
import nanotechbody.client.look.MobLook;
import nanotechbody.client.look.NaniteCape;
import nanotechbody.client.look.NaniteCape.Drawn;
import nanotechbody.client.look.NaniteCompanion;
import nanotechbody.client.look.SoakLook;
import nanotechbody.client.look.SoftLight;
import nanotechbody.client.look.SuitLook;
import nanotechbody.client.look.TakeLook;
import nanotechbody.client.look.ThrustLook;
import nanotechbody.client.look.TileTextures;
import nanotechbody.client.look.TileTextures.Tiles;
import nanotechbody.client.look.ToolLook;
import nanotechbody.client.voxel.SuitRenderer;
import nanotechbody.client.voxel.VoxelLevels;
import nanotechbody.client.voxel.VoxelLevels.Detail;
import nanotechbody.client.voxel.VoxelRenderer;
import nanotechbody.client.voxel.VoxelRenderer.Tool;
import nanotechbody.client.voxel.VoxelSubmit;
import nanotechbody.client.water.HeldWaterRenderer;
import nanotechbody.client.world.FlowEvents;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.DecoyRules;
import nanotechbody.form.Looks;
import nanotechbody.form.MobCopy;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.form.NanoTools;
import nanotechbody.form.SuitColors;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.SuitEnchants.Part;
import nanotechbody.form.SuitRules;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your own arm in first person (as cubes, gone while in a form), and what other players see of your form. */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	/** A superhero landing: the whole body sinks as it drops onto one knee. */
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getRenderOffset(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)Lnet/minecraft/world/phys/Vec3;",
		at = @org.spongepowered.asm.mixin.injection.At("RETURN"))
	private net.minecraft.world.phys.Vec3 nanotech$landingSink(final net.minecraft.world.phys.Vec3 original, final AvatarRenderState state) {
		final nanotechbody.client.look.LandingLook.Pose landing = ((FabricRenderState) state).getData(CloudRegistry.LANDING);
		// (and your own body pouring up a step catches up with you over a moment, like the view does)
		final Float flow = ((FabricRenderState) state).getData(CloudRegistry.FLOW);
		final double rise = flow != null ? flow * FLOW_BODY : 0.0;
		return landing != null && landing.any() ? original.add(0.0, -nanotechbody.client.look.LandingLook.sink(landing) * state.scale + rise, 0.0)
			: rise != 0.0 ? original.add(0.0, rise, 0.0) : original;
	}

	/** (1.32.0) Hanging from the grapple arm's strand: the whole body leans along it, from its hands (see GrappleLook.lean). */
	@Inject(method = "setupRotations(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;FF)V", at = @At("HEAD"))
	private void nanotech$hangFromStrand(final AvatarRenderState state, final PoseStack poseStack, final float bodyRot, final float scale, final CallbackInfo ci) {
		final org.joml.Vector3f lean = ((FabricRenderState) state).getData(CloudRegistry.LEAN);
		if (lean != null) {
			poseStack.translate(0.0F, (float) nanotechbody.form.GrappleRules.HANDS, 0.0F);
			poseStack.rotate(nanotechbody.client.look.GrappleLook.turn(lean));
			poseStack.translate(0.0F, (float) -nanotechbody.form.GrappleRules.HANDS, 0.0F);
		}
	}

	/** How much of the view's catching up on a step the body does too (all of it would sink its feet into the ledge). */
	@org.spongepowered.asm.mixin.Unique
	private static final double FLOW_BODY = 0.0;

	@WrapOperation(
		method = "submitHand",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModelPart(Lnet/minecraft/client/model/geom/ModelPart;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IILnet/minecraft/client/renderer/texture/UvMapping;)V"
		)
	)
	private void nanotech$cubeArm(
		final SubmitNodeCollector collector,
		final ModelPart arm,
		final PoseStack poseStack,
		final RenderType renderType,
		final int light,
		final int overlay,
		final @Nullable UvMapping uvMapping,
		final Operation<Void> original,
		@Local(argsOnly = true) final Identifier skinTexture
	) {
		if (!NanoSettings.enabled || !NanoSettings.cubeHands) {
			original.call(collector, arm, poseStack, renderType, light, overlay, uvMapping);
			return;
		}
		final Player player = Minecraft.getInstance().player;
		if (player == null || !NanoLook.drawsCubes(player)) {
			original.call(collector, arm, poseStack, renderType, light, overlay, uvMapping);
			return;
		}
		// the nano-tool hand: your main arm's forearm becomes the tool you're using
		final ToolLook.Pose toolPose = ToolLook.update(player, Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
		final nanotechbody.form.NanoForm form = NanoAttachments.get(player).form();
		if (!form.bodyShaped() && !(toolPose.any() && nanotechbody.form.NanoTools.handsFree(form))) {
			// you're a block, boat or glider right now: no arm to show (climbing, squeezed or as a mob copy, the arm
			// still shows while it's a tool, so you can see what you're digging with)
			return;
		}
		final nanotechbody.client.look.GrappleLook.Pose grapple = nanotechbody.client.look.GrappleLook.update(player,
			Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
		if (grapple.any() && arm == ((AvatarRenderer<?>) (Object) this).getModel().getArm(grapple.left() ? HumanoidArm.LEFT : HumanoidArm.RIGHT)) {
			return; // that arm is out as the grapple's strand (drawn out in the world, see GrappleStrand)
		}
		final nanotechbody.client.look.GrabLook.Pose grab = nanotechbody.client.look.GrabLook.update(player,
			Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
		if (grab.any() && arm == ((AvatarRenderer<?>) (Object) this).getModel().getArm(grab.left() ? HumanoidArm.LEFT : HumanoidArm.RIGHT)) {
			return; // that arm is out grabbing a drop (drawn out in the world, see GrabStrand)
		}
		final float time = VoxelSubmit.clockTicks();
		final TileTextures.Tiles tiles = TileTextures.of(skinTexture,
			TileTextures.variant(nanotechbody.form.Looks.shape(nanotechbody.form.Looks.of(player)), nanotechbody.form.Looks.SLEEK, false));
		final float halfU = tiles != null ? tiles.halfU() : 0.0F;
		final float halfV = tiles != null ? tiles.halfV() : 0.0F;
		final ModelPart mainArm = ((AvatarRenderer<?>) (Object) this).getModel().getArm(toolPose.left() ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
		final VoxelRenderer.Tool tool = toolPose.any() && arm == mainArm ? new VoxelRenderer.Tool(arm, toolPose, true, true) : null;
		// suited up: your arm's cubes are plates too
		final SuitRenderer.Frame suit = SuitRenderer.arm(((AvatarRenderer<?>) (Object) this).getModel(), SuitLook.update(player), skinTexture);
		float splitOff = DecoyRules.out(player) ? 0.5F : HeldWaterRenderer.away(player);
		collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(tiles != null ? tiles.id() : skinTexture), (pose, buffer) -> {
			final PoseStack armPose = new PoseStack();
			armPose.last().set(pose);
			SuitRenderer.begin(suit, pose);
			VoxelRenderer.splitOff = splitOff;
			try {
				VoxelRenderer.renderPart(arm, armPose, buffer, light, overlay, -1, time, 1.0F, halfU, halfV, new VoxelLevels.Detail(skinTexture, 0, 1.0F), tool, 0);
			} finally {
				VoxelRenderer.splitOff = 0.0F;
			}
			SuitRenderer.end();
		});
		if (suit != null) {
			final TileTextures.Tiles plain = TileTextures.white(suit.plateTiles());
			collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(plain != null ? plain.id() : CloudDraw.WHITE), (pose, buffer) -> {
				final PoseStack armPose = new PoseStack();
				armPose.last().set(pose);
				SuitRenderer.renderPlatesPart(arm, armPose, buffer, light, overlay, suit, new VoxelLevels.Detail(skinTexture, 0, 1.0F), plain != null);
			});
			if (NanoSettings.glow) {
				collector.submitCustomGeometry(poseStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> {
					final PoseStack armPose = new PoseStack();
					armPose.last().set(pose);
					SuitRenderer.renderGlowPart(arm, armPose, buffer, suit, new VoxelLevels.Detail(skinTexture, 0, 1.0F), time);
				}));
			}
		}
		final net.minecraft.client.player.LocalPlayer self = Minecraft.getInstance().player;
		final BodyGlow glow = self != null && NanoAttachments.get(self).suited()
			? BodyGlow.steady(time / 20.0F).withTint(nanotechbody.form.SuitColors.lightColor(nanotechbody.form.SuitColors.lights(nanotechbody.form.SuitColors.of(self))))
			: BodyGlow.steady(time / 20.0F);
		if (glow.any()) {
			collector.submitCustomGeometry(poseStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> {
				final PoseStack armPose = new PoseStack();
				armPose.last().set(pose);
				VoxelRenderer.splitOff = splitOff;
				try {
					VoxelRenderer.glowPart(arm, armPose, buffer, glow, time, 1.0F, true, new VoxelLevels.Detail(skinTexture, 0, 1.0F), tool, false);
				} finally {
					VoxelRenderer.splitOff = 0.0F;
				}
			}));
		}
	}

	/**
	 * While the game gathers what to draw for a player, copy their form onto the render state.
	 * A block disguise also loses its name tag, which would give it away (the shadow goes in LivingEntityRendererMixin).
	 */
	@Inject(
		method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
		at = @At("TAIL")
	)
	private void nanotech$copyForm(final Avatar entity, final AvatarRenderState state, final float partialTicks, final CallbackInfo ci) {
		float dirX = 0.0F;
		float dirZ = 0.0F;
		boolean hasDir = false;
		if (entity.hurtTime > 0) {
			DamageSource source = entity.getLastDamageSource();
			Vec3 from = source != null ? source.getSourcePosition() : null;
			if (from != null) {
				dirX = (float)(from.x - entity.getX());
				dirZ = (float)(from.z - entity.getZ());
				float length = (float)Math.sqrt(dirX * dirX + dirZ * dirZ);
				if (length > 0.001F) {
					dirX /= length;
					dirZ /= length;
					hasDir = true;
				}
			}
		}

		state.setData(CloudRegistry.HIT, new PlayerFrame.Hit(entity.hurtTime, dirX, dirZ, hasDir));
		int decoyOf = NanoAttachments.decoyOf(entity);
		state.setData(CloudRegistry.CUBES, entity instanceof Player p ? NanoLook.drawsCubes(p) : decoyOf != 0 || NanoSettings.cubeMannequins);
		if (!(entity instanceof Player player)) {
			if (decoyOf != 0
				&& Minecraft.getInstance().options.getCameraType().isFirstPerson()
				&& Minecraft.getInstance().gameRenderer.mainCamera().position().distanceToSqr(state.x, state.y + 1.5, state.z) < 1.9599999999999997) {
				state.isInvisible = true;
				state.isInvisibleToPlayer = true;
				state.shadowRadius = 0.0F;
				state.nameTag = null;
			}

			state.setData(
				CloudRegistry.DECOY,
				decoyOf != 0
					? new PlayerFrame.DecoyLook(false, true, Math.max(0.0F, (entity.tickCount + partialTicks - 4.0F) / 20.0F))
					: PlayerFrame.DecoyLook.NONE
			);
		} else {
			boolean thin = DecoyRules.out(player);
			float water = thin ? 0.0F : HeldWaterRenderer.away(player);
			state.setData(
				CloudRegistry.DECOY,
				thin ? PlayerFrame.DecoyLook.THIN : (water > 0.005F ? new PlayerFrame.DecoyLook(true, false, water) : PlayerFrame.DecoyLook.NONE)
			);
			NanoState nano = NanoAttachments.get(player);
			state.setData(CloudRegistry.NANO, nano);
			ToolLook.Pose tool = ToolLook.update(player, partialTicks);
			state.setData(CloudRegistry.TOOL, tool);
			state.setData(CloudRegistry.INSIDE, InsideOnBody.of(player, tool));
			Drawn cape = NaniteCape.of(player);
			state.setData(CloudRegistry.CAPE, cape);
			state.setData(CloudRegistry.COMPANION, NaniteCompanion.of(player));
			if (cape != null) {
				state.showCape = false;
			}

			for (int hand = 0; hand < 2; hand++) {
				if (TakeLook.hidesHeld(player, hand == 1)) {
					boolean right = state.mainArm == HumanoidArm.RIGHT == (hand == 0);
					if (right) {
						state.rightHandItemState.clear();
						state.rightHandItemStack = ItemStack.EMPTY;
					} else {
						state.leftHandItemState.clear();
						state.leftHandItemStack = ItemStack.EMPTY;
					}
				}
			}

			nanotechbody.client.look.SuitLook.Pose suitPose = SuitLook.update(player);
			state.setData(CloudRegistry.MIMIC, MimicLook.update(player, state.skin.body().texturePath(), partialTicks));
			state.setData(CloudRegistry.SUIT, suitPose);
			state.setData(CloudRegistry.NANITE_ARMOR, !suitPose.any() && !nano.suited() ? 0 : SuitRules.seen(player));
			int glint = 0;
			if (suitPose.any() || nano.suited()) {
				for (Holder<Enchantment> enchantment : SuitEnchants.active(player, Part.ARMOR).keySet()) {
					glint |= SuitEnchants.pieces(enchantment);
				}

				glint &= SuitRules.built(player);
			}

			state.setData(CloudRegistry.SUIT_GLINT, glint);
			state.setData(CloudRegistry.SUIT_FLASH, SoakLook.flash(player, partialTicks));
			state.setData(CloudRegistry.SUIT_COLORS, SuitColors.of(player));
			state.setData(CloudRegistry.LOOKS, SuitRules.seen(player, Looks.of(player)));
			nanotechbody.client.look.ThrustLook.Pose thrust = ThrustLook.update(player, partialTicks);
			state.setData(CloudRegistry.THRUST, thrust);
			if (thrust.posed()) {
				state.isFallFlying = true;
				state.fallFlyingTimeInTicks = 10.0F * (float)Math.sqrt(thrust.tilt());
				state.shouldApplyFlyingYRot = false;
				state.walkAnimationSpeed = 0.0F;
				state.isCrouching = false;
			}

			state.setData(CloudRegistry.GRAPPLE, GrappleLook.update(player, partialTicks));
			state.setData(CloudRegistry.LEAN, GrappleLook.lean(player, partialTicks));
			nanotechbody.client.look.GrabLook.Pose grab = GrabLook.update(player, partialTicks);
			state.setData(CloudRegistry.GRAB, grab.on() && NanoAttachments.get(player).form().bodyShaped() ? GrabLook.withHand(grab, player) : null);
			state.setData(CloudRegistry.LANDING, LandingLook.of(player.getId(), state.walkAnimationSpeed > 0.2F));
			state.setData(CloudRegistry.STEP, FlowEvents.step(player.getId(), player.level().getGameTime()));
			state.setData(CloudRegistry.GAPS, FlowEvents.gaps(player.getId()));
			final float packed = nanotechbody.client.world.FlowEvents.packed(player.getId(), partialTicks);
			state.setData(CloudRegistry.PACKED, packed > 0.0F ? packed : null);
			float flow = FlowLook.offset(player, partialTicks);
			state.setData(CloudRegistry.FLOW, flow != 0.0F ? flow : null);
			state.setData(CloudRegistry.KINETIC, KineticLook.of(player));
			if (tool.toolness() >= 0.5F) {
				if (tool.left() && state.leftArmPose == ArmPose.EMPTY) {
					state.leftArmPose = ArmPose.ITEM;
				} else if (!tool.left() && state.rightArmPose == ArmPose.EMPTY) {
					state.rightArmPose = ArmPose.ITEM;
				}
			}

			nanotechbody.client.look.ClimbLook.Pose climb = nanotechbody.client.look.ClimbLook.Pose.NONE;
			if (nano.form() == NanoForm.CLIMB) {
				final boolean roofed = ClimbRules.roofed(player);
				ClimbRules.Wall wall = roofed ? null : ClimbRules.shown(player);
				if (roofed) {
					// (1.34.0) under a ceiling: flat against it
					final double roof = ClimbRules.roof(player);
					climb = new nanotechbody.client.look.ClimbLook.Pose(0, 0, Double.isNaN(roof) ? state.y + player.getBbHeight() : roof, 0.0F, state.bodyRot, true);
				} else if (wall != null) {
					float yaw = (float)Math.toDegrees(Math.atan2(-wall.dx(), wall.dz()));
					double along = -wall.dz() * state.x + wall.dx() * state.z;
					climb = new nanotechbody.client.look.ClimbLook.Pose(wall.dx(), wall.dz(), wall.surface(), (float)((state.y + along) * 2.4), yaw, false);
					float headYaw = state.bodyRot + state.yRot;
					state.bodyRot = yaw;
					state.yRot = NanoMath.clamp(Mth.wrapDegrees(headYaw - yaw), -80.0F, 80.0F);
				}
			}

			state.setData(CloudRegistry.CLIMB, climb);
			state.setData(CloudRegistry.MOB, nano.form() == NanoForm.MOB ? MobLook.extract(player, partialTicks) : null);
			if (nano.form() == NanoForm.MOB && nano.feature(262144L)) {
				boolean lookedAt = Minecraft.getInstance().crosshairPickEntity == player;
				state.nameTag = lookedAt ? nano.mob().flatMap(MobCopy::name).orElse(null) : null;
				state.scoreText = null;
			} else if (nano.form() == NanoForm.BLOCK
				|| nano.form() == NanoForm.SWARM
				|| nano.form() == NanoForm.WALL
				|| nano.form() == NanoForm.BRIDGE
				|| nano.blending()) {
				state.nameTag = null;
				state.scoreText = null;
			} else if (nano.mimic().isPresent() && nano.feature(262144L) && state.nameTag != null) {
				state.nameTag = nano.mimic().get().name().map(name -> Component.literal(name)).orElse(null);
				state.scoreText = null;
			}

			if (thin) {
				state.nameTag = null;
				state.scoreText = null;
			}
		}
	}
}
