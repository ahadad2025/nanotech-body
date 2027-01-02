package nanotechbody.client.look;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import nanotechbody.NanotechBody;
import nanotechbody.client.mixin.LivingAnimationAccessor;
import nanotechbody.form.MobCopyRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.WalkAnimationState;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.feline.Ocelot;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A finished mob copy is drawn as the real mob: once the change is done, nothing gives it away (no cubes, no light,
 * no name). The copy's stand-in mob follows the player every frame: where they are, which way they face, how their
 * legs and arms move, what they hold and wear, when they're hurt. And between the frames it leads its own life
 * ({@link #live}).
 */
public final class MobLook {
	private MobLook() {
	}

	/** What to draw for a copying player this frame: the mob's own renderer and what it gathered. */
	public record Drawn(EntityRenderer<?, ?> renderer, EntityRenderState state) {
	}

	/** The slots the stand-in copies from the player (armor and hands; a player has no saddle or body armor). */
	private static final EquipmentSlot[] WORN = {
		EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
	};

	/** What a stand-in's own step moves, so it doesn't move the player's: legs, arms, and the last blow it has seen. */
	private static final class Own {
		private final WalkAnimationState walk;
		private final LivingEntity.SwingState swing;
		private float blow;

		private Own(final Mob mob) {
			this.walk = mob.walkAnimation;
			this.swing = ((LivingAnimationAccessor) mob).nanotech$swingState();
		}
	}

	private static final Map<Mob, Own> OWN = new WeakHashMap<>();
	/** Creatures whose step only would be heard (a phantom's wings beat by themselves, its flapping is loud), and any other mod's that can't be stepped like this. */
	private static final Set<EntityType<?>> STILL = ConcurrentHashMap.newKeySet();

	static {
		STILL.add(EntityTypes.PHANTOM);
	}

	/**
	 * (1.33.9) Every tick: the stand-in takes a step of its creature's own, in the game's own code, the way the game does
	 * it for every creature you see. So a fish knows it's in water and swims upright, bats, chickens and parrots beat their
	 * wings, squid pull their arms in, rabbits hop, slimes squash, and an enderman has its purple sparks. (Without it a copy
	 * was a figure: a cod lay on its side on the sea floor.)
	 */
	public static void live(final Minecraft minecraft) {
		if (minecraft.level == null || minecraft.isPaused()) {
			return;
		}
		for (Player player : minecraft.level.players()) {
			if (player == minecraft.player && minecraft.options.getCameraType().isFirstPerson() && minecraft.gui.screen() == null || player.isInvisible()) {
				continue; // (nobody sees it: no sparks in your own face, and none that give away an invisible one. In your inventory you do)
			}
			final Mob mob = MobCopyRules.standIn(player);
			if (mob == null || STILL.contains(mob.getType())) {
				continue;
			}
			try {
				step(mob, player);
			} catch (RuntimeException e) {
				STILL.add(mob.getType());
				NanotechBody.LOG.warn("A copied {} stands still: its own step doesn't work outside the world", mob.getType(), e);
			}
		}
	}

	/** The creatures that stand still (for tests). */
	public static Set<EntityType<?>> still() {
		return STILL;
	}

	private static void step(final Mob mob, final Player player) {
		follow(mob, player);
		final Own own = OWN.get(mob);
		final LivingAnimationAccessor mobAnimation = (LivingAnimationAccessor) mob;
		mobAnimation.nanotech$setWalkAnimation(own.walk);
		mobAnimation.nanotech$setSwingState(own.swing);
		mob.setDeltaMovement(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo);
		mob.noPhysics = true; // (or it would push you away from yourself)
		mob.setSwimming(player.isSwimming()); // (a drowned stretches out)
		mob.setSprinting(false);
		final double way = mob.getDeltaMovement().horizontalDistanceSqr();
		final boolean up = mob.getDeltaMovement().y > 0.1 && !player.onGround();
		if (mob instanceof Rabbit rabbit) {
			if ((up || player.onGround() && way > 1.0E-4) && rabbit.getJumpCompletion(0.0F) == 0.0F) {
				rabbit.handleEntityEvent((byte) 1);
			}
		} else if (mob instanceof Frog) {
			final boolean leaping = !mob.isInWater() && (up || !player.onGround() && mob.getPose() == Pose.LONG_JUMPING);
			mob.setPose(leaping ? Pose.LONG_JUMPING : Pose.STANDING);
		}
		// a blow: those that strike with their arms, their horns or their whole head do
		final float blow = player.getSwingAnimation(1.0F);
		if (blow > 0.0F && (own.blow == 0.0F || blow < own.blow)
			&& (mob instanceof IronGolem || mob instanceof Ravager || mob instanceof Hoglin || mob instanceof Zoglin || mob instanceof Warden || mob instanceof Creaking)) {
			mob.handleEntityEvent((byte) 4);
		}
		own.blow = blow;
		mob.tick();
		if (mob instanceof Cat || mob instanceof Ocelot) {
			mob.setSprinting(player.isSprinting()); // (only now: the dust at their feet is yours already)
		}
	}

	/** Gathers what to draw for this player's copy (null when they aren't copying a mob). */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static @Nullable Drawn extract(final Player player, final float partialTicks) {
		final Mob mob = MobCopyRules.standIn(player);
		if (mob == null) {
			return null;
		}
		follow(mob, player);
		final EntityRenderer renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer((Entity) mob);
		final EntityRenderState state = renderer.createRenderState(mob, partialTicks);
		return new Drawn(renderer, state);
	}

	/** The stand-in takes the player's place: position, facing, animations, hurt flash, held items and armor. */
	private static void follow(final Mob mob, final Player player) {
		mob.setSilent(true);
		mob.setPos(player.getX(), player.getY(), player.getZ());
		mob.xo = player.xo;
		mob.yo = player.yo;
		mob.zo = player.zo;
		mob.xOld = player.xOld;
		mob.yOld = player.yOld;
		mob.zOld = player.zOld;
		mob.setYRot(player.getYRot());
		mob.yRotO = player.yRotO;
		mob.setXRot(player.getXRot());
		mob.xRotO = player.xRotO;
		mob.yBodyRot = player.yBodyRot;
		mob.yBodyRotO = player.yBodyRotO;
		mob.yHeadRot = player.yHeadRot;
		mob.yHeadRotO = player.yHeadRotO;
		OWN.computeIfAbsent(mob, Own::new);
		final LivingAnimationAccessor mobAnimation = (LivingAnimationAccessor) mob;
		mobAnimation.nanotech$setWalkAnimation(player.walkAnimation);
		mobAnimation.nanotech$setSwingState(((LivingAnimationAccessor) player).nanotech$swingState());
		mob.tickCount = player.tickCount;
		mob.setOnGround(player.onGround());
		mob.hurtTime = player.hurtTime;
		mob.hurtDuration = player.hurtDuration;
		mob.deathTime = player.deathTime;
		mob.setInvisible(player.isInvisible());
		// drawing a bow (or eating, or blocking): a skeleton copy raises its bow like a real one taking aim
		mob.setAggressive(player.isUsingItem());
		for (EquipmentSlot slot : WORN) {
			final ItemStack wanted = player.getItemBySlot(slot);
			if (!ItemStack.matches(mob.getItemBySlot(slot), wanted)) {
				mob.setItemSlot(slot, wanted.copy());
			}
		}
	}

	/**
	 * Draws the copy where the player stands ({@code root} is the pose at their feet, {@code lift} undoes the drop
	 * the game gives a crouching player), with the mob's own shadow. A glowing player's copy glows the same.
	 */
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void submit(
		final Drawn drawn, final PoseStack.Pose root, final float lift, final int outlineColor, final SubmitNodeCollector collector,
		final CameraRenderState camera
	) {
		final PoseStack poseStack = new PoseStack();
		poseStack.last().set(root);
		poseStack.translate(0.0F, lift, 0.0F);
		final EntityRenderState state = drawn.state();
		if (outlineColor != 0) {
			state.outlineColor = outlineColor;
		}
		((EntityRenderer) drawn.renderer()).submit(state, poseStack, collector, camera);
		if (state.shadowRadius > 0.0F && !state.shadowPieces.isEmpty()) {
			collector.submitShadow(poseStack, state.shadowRadius, state.shadowPieces);
		}
	}
}
