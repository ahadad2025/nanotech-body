package nanotechbody.client.look;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import nanotechbody.NanotechBody;
import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.client.mixin.ModelPartAccessor;
import nanotechbody.form.SuitRules;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import org.jspecify.annotations.Nullable;

/**
 * The nanite armor: while you're suited up, every armor slot you leave empty gets a nanite piece, drawn the way
 * the game draws any armor (same shapes, with its own picture: dark graphite plates with lines of cyan light),
 * so with the cube look on it's cubes too, and it ripples into place with the rest of the suit (see SuitRenderer).
 * It isn't an item and never touches your inventory: only the look is drawn here. What it protects is worked
 * out by the world (see SuitRules).
 */
public final class NaniteArmor extends RenderLayer<AvatarRenderState, PlayerModel> {
	public static final ResourceKey<EquipmentAsset> ASSET =
		ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "nanite"));
	/** Drawn in the same order the game draws real armor. */
	private static final EquipmentSlot[] ORDER = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD};
	/** The picture's colors that are light (the mod draws them again as light, so they glow in the dark). */
	private static final int LINE = 0x3FE6FF;
	private static final int CORE = 0xC8F8FF;

	private final ArmorModelSet<PlayerModel> models;
	private final EquipmentLayerRenderer equipment;

	private NaniteArmor(final RenderLayerParent<AvatarRenderState, PlayerModel> parent, final ArmorModelSet<PlayerModel> models,
		final EquipmentLayerRenderer equipment) {
		super(parent);
		this.models = models;
		this.equipment = equipment;
	}

	/** The layer for one kind of player renderer (wide or slim arms, the same as the game's own armor). */
	public static NaniteArmor layer(final RenderLayerParent<AvatarRenderState, PlayerModel> parent, final EntityRendererProvider.Context context) {
		final List<ModelPart.Cube> arm = ((ModelPartAccessor) (Object) parent.getModel().rightArm).nanotech$getCubes();
		final boolean slim = !arm.isEmpty() && arm.get(0).maxX - arm.get(0).minX < 3.5F;
		return new NaniteArmor(parent,
			ArmorModelSet.bake(slim ? ModelLayers.PLAYER_SLIM_ARMOR : ModelLayers.PLAYER_ARMOR, context.getModelSet(), part -> new PlayerModel(part, slim)),
			context.getEquipmentRenderer());
	}

	@Override
	public void submit(
		final PoseStack poseStack, final SubmitNodeCollector collector, final int light, final AvatarRenderState state, final float yRot, final float xRot
	) {
		final Integer build = ((FabricRenderState) state).getData(CloudRegistry.NANITE_ARMOR);
		if (build == null || build == 0 || state.isInvisible) {
			return;
		}
		// pieces carrying suit enchantments glint: drawn as cubes, the suit's own violet shimmer does it (see SuitRenderer); with
		// the cube look off, the game's own enchantment glint
		final Integer glint = ((FabricRenderState) state).getData(CloudRegistry.SUIT_GLINT);
		final Boolean cubes = ((FabricRenderState) state).getData(CloudRegistry.CUBES);
		final boolean plain = cubes == null || !cubes;
		for (EquipmentSlot slot : ORDER) {
			if ((build & SuitRules.bit(slot)) != 0) {
				final boolean shines = plain && glint != null && (glint & SuitRules.bit(slot)) != 0;
				this.equipment.renderLayers(
					slot == EquipmentSlot.LEGS ? EquipmentClientInfo.LayerType.HUMANOID_LEGGINGS : EquipmentClientInfo.LayerType.HUMANOID,
					ASSET, this.models.get(slot), state, shines ? foil() : ItemStack.EMPTY, poseStack, collector, light, state.outlineColor
				);
			}
		}
	}

	/** An item that glints, for the game to draw an enchanted piece's glint with (made on first use). */
	private static ItemStack foil;

	private static ItemStack foil() {
		if (foil == null) {
			foil = new ItemStack(nanotechbody.item.NanoItems.NANITES);
			foil.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		}
		return foil;
	}

	/** Is this one of the nanite armor's pictures? */
	public static boolean isNanite(final @Nullable Identifier texture) {
		return texture != null && NanotechBody.MOD_ID.equals(texture.getNamespace()) && texture.getPath().startsWith("textures/entity/equipment/");
	}

	/** How much light a pixel of the nanite armor's picture gives: 2 for the chest's core, 1 for a light line, 0 for plating. */
	public static int light(final int argb) {
		if ((argb >>> 24) < 128) {
			return 0;
		}
		final int rgb = argb & 0xFFFFFF;
		if (close(rgb, CORE)) {
			return 2;
		}
		return close(rgb, LINE) ? 1 : 0;
	}

	private static boolean close(final int a, final int b) {
		return Math.abs(((a >> 16) & 0xFF) - ((b >> 16) & 0xFF)) < 12 && Math.abs(((a >> 8) & 0xFF) - ((b >> 8) & 0xFF)) < 12
			&& Math.abs((a & 0xFF) - (b & 0xFF)) < 12;
	}
}
