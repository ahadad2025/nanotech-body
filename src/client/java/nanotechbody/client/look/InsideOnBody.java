package nanotechbody.client.look;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import nanotechbody.client.NanoSettings;
import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.form.InsideKind;
import nanotechbody.form.InsideLook;
import nanotechbody.form.Looks;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoState;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * What's inside you, shown on your body (1.8.0), the way you picked on the Look page (see Looks): sheathed (weapons
 * crossed on your back over the shield, the pocket's box at your waist, tools along your forearms: the usual), on your
 * shoulders, sticking out of your back like spikes, etched flat onto you and glowing, or as little copies circling you.
 * Or hidden. Everyone sees it (what's inside is sent to everyone: InsideLook). An elytra shows as its wings when you glide
 * (see ElytraShape), and the forearm's tool steps aside while the forearm itself becomes a tool (ToolLook).
 */
public final class InsideOnBody extends RenderLayer<AvatarRenderState, PlayerModel> {
	public InsideOnBody(final RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	/** One thing to show, and what it is. */
	public record Shown(InsideKind kind, ItemStackRenderState item, float heat) {
	}

	/** What to draw for one player: how it's shown, the things, and whether each forearm is busy being a tool. */
	public record Drawn(int showing, List<Shown> items, boolean rightArmBusy, boolean leftArmBusy, float back) {
	}

	/**
	 * (1.23.0) How far behind the body's middle its back is (pixels), for the etching to lie on it: the suit's plates (thicker on a
	 * heavy suit), a chestplate, or the cubes themselves. (It used to lie at the skin, under all of them, and never showed.)
	 */
	static float back(final boolean suited, final int style, final boolean chestplate) {
		return suited ? (style == Looks.HEAVY ? 3.55F : 3.0F) : chestplate ? 3.2F : 2.45F;
	}

	/** Weapons, worn on the back (or shoulder) in this order (1.14.0: and a lightning rod, like an aerial), and tools, worn on the forearms. */
	private static final InsideKind[] WEAPONS = {InsideKind.SWORD, InsideKind.MACE, InsideKind.SPEAR, InsideKind.TRIDENT, InsideKind.BOW,
		InsideKind.CROSSBOW, InsideKind.LIGHTNING_ROD};
	private static final InsideKind[] RIGHT_TOOLS = {InsideKind.PICKAXE, InsideKind.SHOVEL, InsideKind.HOE};
	private static final InsideKind[] LEFT_TOOLS = {InsideKind.AXE, InsideKind.SHEARS, InsideKind.HOE};
	private static final int FULL_BRIGHT = 15728880;

	/** Worked out as the game gets this player ready to draw: null for nothing to show. */
	public static @Nullable Drawn of(final Player player, final ToolLook.Pose tool) {
		final NanoState nano = NanoAttachments.get(player);
		if (!nano.absorbed() || !nano.form().bodyShaped() || player.isSpectator()) {
			return null;
		}
		final int showing = Looks.showing(Looks.of(player));
		if (showing == Looks.HIDDEN) {
			return null;
		}
		final InsideLook look = InsideLook.of(player);
		final Minecraft minecraft = Minecraft.getInstance();
		final List<Shown> items = new ArrayList<>();
		for (InsideKind kind : InsideKind.values()) {
			final ItemStack stack = look.get(kind);
			if (kind == InsideKind.ELYTRA || stack.isEmpty()) {
				continue; // (an elytra shows as its wings when you glide)
			}
			if (TakeLook.arriving(player, kind)) {
				continue; // (just taken in: still on its way up your arm)
			}
			if (kind == InsideKind.TRIDENT && thrown(player)) {
				continue; // (thrown: it's out there, on its way back)
			}
			final ItemStackRenderState item = new ItemStackRenderState();
			minecraft.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.FIXED, player.level(), player, player.getId() * 31 + kind.ordinal());
			if (!item.isEmpty()) {
				// (while it can still grow: how hot its luck is, for its shimmer; NaN when it can't)
				final Float luck = stack.get(nanotechbody.item.NanoItems.UPGRADE_LUCK);
				items.add(new Shown(kind, item, luck != null ? nanotechbody.form.UpgradeRules.heat(luck) : Float.NaN));
			}
		}
		if (items.isEmpty()) {
			return null;
		}
		final boolean busy = tool.toolness() > 0.05F;
		final boolean chestplate = !player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty();
		return new Drawn(showing, items, busy && !tool.left(), busy && tool.left(), back(nano.suited(), Looks.style(Looks.of(player)), chestplate));
	}

	/**
	 * (1.23.0) For Your look's preview: the things inside you, shown the way picked, whatever you are right now; with nothing
	 * inside, a sword, a pickaxe, a bow and a shield to show it with (so each choice shows something).
	 */
	public static @Nullable Drawn preview(final Player player, final int looks, final boolean suited) {
		final int showing = Looks.showing(looks);
		if (showing == Looks.HIDDEN) {
			return null;
		}
		final InsideLook look = InsideLook.of(player);
		final Minecraft minecraft = Minecraft.getInstance();
		final List<Shown> items = new ArrayList<>();
		for (int pass = 0; pass < 2 && items.isEmpty(); pass++) {
			for (InsideKind kind : InsideKind.values()) {
				ItemStack stack = pass == 0 ? look.get(kind) : example(kind);
				if (kind == InsideKind.ELYTRA || stack.isEmpty()) {
					continue;
				}
				final ItemStackRenderState item = new ItemStackRenderState();
				minecraft.getItemModelResolver().updateForTopItem(item, stack, ItemDisplayContext.FIXED, player.level(), player, player.getId() * 31 + kind.ordinal());
				if (!item.isEmpty()) {
					items.add(new Shown(kind, item, Float.NaN));
				}
			}
		}
		if (items.isEmpty()) {
			return null;
		}
		final boolean chestplate = !player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty();
		return new Drawn(showing, items, false, false, back(suited, Looks.style(looks), chestplate));
	}

	/** Something to show for each of a few kinds, for the preview when nothing is inside you. */
	private static ItemStack example(final InsideKind kind) {
		return switch (kind) {
			case SWORD -> new ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
			case PICKAXE -> new ItemStack(net.minecraft.world.item.Items.IRON_PICKAXE);
			case BOW -> new ItemStack(net.minecraft.world.item.Items.BOW);
			case SHIELD -> new ItemStack(net.minecraft.world.item.Items.SHIELD);
			default -> ItemStack.EMPTY;
		};
	}

	@Override
	public void submit(final PoseStack poseStack, final SubmitNodeCollector collector, final int light, final AvatarRenderState state, final float yRot,
		final float xRot) {
		final Drawn drawn = ((FabricRenderState) state).getData(CloudRegistry.INSIDE);
		if (drawn == null || state.isInvisible || state.isSpectator) {
			return;
		}
		switch (drawn.showing()) {
			case Looks.SHOULDERS -> this.shoulders(poseStack, collector, light, state, drawn);
			case Looks.SPIKES -> this.spikes(poseStack, collector, light, state, drawn);
			case Looks.ETCHED -> this.etched(poseStack, collector, state, drawn);
			case Looks.ORBIT -> this.orbit(poseStack, collector, light, state, drawn);
			default -> this.sheathed(poseStack, collector, light, state, drawn);
		}
	}

	// ------------------------------------------------------------------ the ways of showing them

	/** The shield flat on the back, and the pocket's box at the waist (sheathed, on the shoulders, as spikes). True if there's a shield. */
	private boolean shieldAndPocket(final PoseStack poseStack, final SubmitNodeCollector collector, final int light, final AvatarRenderState state,
		final Drawn drawn) {
		final PlayerModel model = this.getParentModel();
		// (1.33.7: a cape hangs over it: it's under there, and its edge doesn't poke through)
		final Shown shield = ((FabricRenderState) state).getData(CloudRegistry.CAPE) == null ? find(drawn, InsideKind.SHIELD) : null;
		if (shield != null) {
			poseStack.pushPose();
			model.root().translateAndRotate(poseStack);
			model.body.translateAndRotate(poseStack);
			// (1.17.0: flat against the back, not standing off it)
			poseStack.translate(0.0F, 5.5F / 16.0F, 2.3F / 16.0F);
			draw(poseStack, collector, light, state, shield, 0.6F, 0.0F, 0.025F);
			poseStack.popPose();
		}
		final Shown box = find(drawn, InsideKind.SHULKER_BOX);
		if (box != null) {
			poseStack.pushPose();
			model.root().translateAndRotate(poseStack);
			model.body.translateAndRotate(poseStack);
			poseStack.translate(3.0F / 16.0F, 10.2F / 16.0F, 2.6F / 16.0F);
			draw(poseStack, collector, light, state, box, 0.2F, 0.0F, 0.0F);
			poseStack.popPose();
		}
		return shield != null;
	}

	/** Weapons crossed on the back behind the shield, the pocket at the waist, a tool along each forearm. */
	private void sheathed(final PoseStack poseStack, final SubmitNodeCollector collector, final int light, final AvatarRenderState state, final Drawn drawn) {
		final PlayerModel model = this.getParentModel();
		final List<Shown> weapons = pick(drawn, WEAPONS);
		final boolean shielded = this.shieldAndPocket(poseStack, collector, light, state, drawn);
		// weapons, crossed (one each way, the next ones in between), tips up over the shoulders
		for (int i = 0; i < weapons.size() && i < 4; i++) {
			final float angle = switch (i) {
				case 0 -> weapons.size() == 1 ? 20.0F : 32.0F;
				case 1 -> -32.0F;
				case 2 -> 8.0F;
				default -> -8.0F;
			};
			poseStack.pushPose();
			model.root().translateAndRotate(poseStack);
			model.body.translateAndRotate(poseStack);
			// (1.17.0: smaller, and close against the back, so their tips don't stand up past your shoulders)
			poseStack.translate(0.0F, 6.6F / 16.0F, (((FabricRenderState) state).getData(CloudRegistry.CAPE) != null ? 2.3F : Math.max(shielded ? 3.0F : 2.3F, drawn.back() - 0.1F)) / 16.0F + i * 0.004F);
			poseStack.rotate(Axis.ZP.rotationDegrees(angle));
			draw(poseStack, collector, light, state, weapons.get(i), 0.66F, -45.0F, 0.0F);
			poseStack.popPose();
		}
		// a tool along the outside of each forearm, its head at the elbow (stepping aside while the forearm is a tool itself)
		final Shown right = first(drawn, RIGHT_TOOLS, null);
		final Shown left = first(drawn, LEFT_TOOLS, right != null ? right.kind() : null);
		if (right != null && !drawn.rightArmBusy() && model.rightArm.visible) {
			poseStack.pushPose();
			model.root().translateAndRotate(poseStack);
			model.rightArm.translateAndRotate(poseStack);
			// (1.17.0: lying along the forearm, not sticking out from it)
			poseStack.translate(-2.45F / 16.0F, 6.5F / 16.0F, 0.0F);
			poseStack.rotate(Axis.YP.rotationDegrees(90.0F));
			draw(poseStack, collector, light, state, right, 0.42F, 135.0F, 0.0F);
			poseStack.popPose();
		}
		if (left != null && !drawn.leftArmBusy() && model.leftArm.visible) {
			poseStack.pushPose();
			model.root().translateAndRotate(poseStack);
			model.leftArm.translateAndRotate(poseStack);
			poseStack.translate(2.45F / 16.0F, 6.5F / 16.0F, 0.0F);
			poseStack.rotate(Axis.YP.rotationDegrees(-90.0F));
			draw(poseStack, collector, light, state, left, 0.42F, -135.0F, 0.0F);
			poseStack.popPose();
		}
	}

	/** Weapons standing up off the right shoulder, everything else off the left, fanned out a little. */
	private void shoulders(final PoseStack poseStack, final SubmitNodeCollector collector, final int light, final AvatarRenderState state, final Drawn drawn) {
		final PlayerModel model = this.getParentModel();
		this.shieldAndPocket(poseStack, collector, light, state, drawn);
		final List<Shown> right = new ArrayList<>();
		final List<Shown> left = new ArrayList<>();
		for (Shown shown : drawn.items()) {
			if (shown.kind() != InsideKind.SHIELD && shown.kind() != InsideKind.SHULKER_BOX) {
				(isWeapon(shown.kind()) ? right : left).add(shown);
			}
		}
		for (int side = 0; side < 2; side++) {
			final List<Shown> these = side == 0 ? right : left;
			final float sign = side == 0 ? -1.0F : 1.0F;
			for (int i = 0; i < these.size() && i < 3; i++) {
				poseStack.pushPose();
				model.root().translateAndRotate(poseStack);
			model.body.translateAndRotate(poseStack);
				poseStack.translate(sign * 5.0F / 16.0F, -0.5F / 16.0F, (1.2F + i * 0.8F) / 16.0F);
				// leaning out from the shoulder and back, each a little further than the last
				poseStack.rotate(Axis.ZP.rotationDegrees(sign * (12.0F + i * 16.0F)));
				poseStack.rotate(Axis.XP.rotationDegrees(-18.0F));
				poseStack.translate(0.0F, -0.3F, 0.0F);
				draw(poseStack, collector, light, state, these.get(i), 0.62F, sign < 0 ? -45.0F : 45.0F, 0.0F);
				poseStack.popPose();
			}
		}
	}

	/** Everything sticking out of the upper back, fanned out like spikes (or a peacock's tail). */
	private void spikes(final PoseStack poseStack, final SubmitNodeCollector collector, final int light, final AvatarRenderState state, final Drawn drawn) {
		final PlayerModel model = this.getParentModel();
		this.shieldAndPocket(poseStack, collector, light, state, drawn);
		final List<Shown> spikes = new ArrayList<>();
		for (Shown shown : drawn.items()) {
			if (shown.kind() != InsideKind.SHIELD && shown.kind() != InsideKind.SHULKER_BOX) {
				spikes.add(shown);
			}
		}
		final int n = Math.min(spikes.size(), 9);
		for (int i = 0; i < n; i++) {
			final float across = n == 1 ? 0.0F : -70.0F + 140.0F * i / (n - 1);
			poseStack.pushPose();
			model.root().translateAndRotate(poseStack);
			model.body.translateAndRotate(poseStack);
			poseStack.translate(0.0F, 3.5F / 16.0F, 2.4F / 16.0F + i * 0.003F);
			poseStack.rotate(Axis.ZP.rotationDegrees(across));
			poseStack.rotate(Axis.XP.rotationDegrees(-30.0F));
			// handle at the spine, the tip pointing out
			poseStack.translate(0.0F, -0.36F, 0.0F);
			draw(poseStack, collector, light, state, spikes.get(i), 0.62F, -45.0F, 0.0F);
			poseStack.popPose();
		}
	}

	/** Etched flat onto the back and glowing, like circuit tattoos, in rows. */
	private void etched(final PoseStack poseStack, final SubmitNodeCollector collector, final AvatarRenderState state, final Drawn drawn) {
		final PlayerModel model = this.getParentModel();
		final int n = Math.min(drawn.items().size(), 8);
		for (int i = 0; i < n; i++) {
			final int column = i % 2;
			final int row = i / 2;
			poseStack.pushPose();
			model.root().translateAndRotate(poseStack);
			model.body.translateAndRotate(poseStack);
			poseStack.translate((n == 1 ? 0.0F : column == 0 ? -1.9F : 1.9F) / 16.0F, (2.2F + row * 2.7F) / 16.0F, (drawn.back() + 0.04F) / 16.0F);
			poseStack.scale(1.0F, 1.0F, 0.04F);
			draw(poseStack, collector, FULL_BRIGHT, state, drawn.items().get(i), 0.2F, 0.0F, 0.0F);
			poseStack.popPose();
		}
	}

	/** Little copies circling you at the waist, each turning as it goes and bobbing. */
	private void orbit(final PoseStack poseStack, final SubmitNodeCollector collector, final int light, final AvatarRenderState state, final Drawn drawn) {
		final int n = drawn.items().size();
		final float t = state.ageInTicks / 20.0F;
		for (int i = 0; i < n; i++) {
			final float angle = t * 1.2F + i * (float) (Math.PI * 2.0) / n;
			poseStack.pushPose();
			this.getParentModel().root().translateAndRotate(poseStack);
			// (the model's own frame: its middle at your feet's middle, 24 pixels down to your feet)
			poseStack.translate(Math.cos(angle) * 0.72F, (12.0F + 1.0F * (float) Math.sin(t * 2.0F + i)) / 16.0F, Math.sin(angle) * 0.72F);
			poseStack.rotate(Axis.YP.rotation(-angle + (float) (Math.PI / 2.0)));
			draw(poseStack, collector, light, state, drawn.items().get(i), 0.32F, 0.0F, 0.0F);
			poseStack.popPose();
		}
	}

	// ------------------------------------------------------------------ helpers

	/**
	 * Draws a thing centered where the pose stands, its longest side {@code size} blocks, turned in its own plane by
	 * {@code turn} degrees (the game's pictures hold a tool corner to corner) and stood {@code out} blocks out from the
	 * surface.
	 */
	private static void draw(final PoseStack poseStack, final SubmitNodeCollector collector, final int light, final AvatarRenderState state,
		final Shown shown, final float size, final float turn, final float out) {
		final ItemStackRenderState item = shown.item();
		final AABB box = item.getModelBoundingBox();
		final double longest = Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize()));
		// (anything solid, the pocket's box, kept small: it's as big as it looks every way round)
		final boolean solid = Math.min(box.getXsize(), Math.min(box.getYsize(), box.getZsize())) > longest * 0.5;
		// (1.33.7) through bars, a fence or a door they come apart with you: gone while your middle is in it, back on the other side
		final Float packed = ((FabricRenderState) state).getData(CloudRegistry.PACKED);
		if (packed != null && packed > 0.97F) {
			return;
		}
		final float scale = (longest > 1.0E-4 ? (float) (size / longest) : size) * (solid ? Math.min(1.0F, 0.18F / size) : 1.0F) * (packed == null ? 1.0F : 1.0F - packed);
		poseStack.pushPose();
		poseStack.translate(0.0F, 0.0F, out);
		// (the model's frame is upside down: the right way up first)
		poseStack.rotate(Axis.ZP.rotationDegrees(180.0F + turn));
		// facing out from the back (the model's +z is behind you)
		poseStack.rotate(Axis.YP.rotationDegrees(180.0F));
		poseStack.scale(scale, scale, scale);
		poseStack.translate(-box.getCenter().x, -box.getCenter().y, -box.getCenter().z);
		item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
		if (!Float.isNaN(shown.heat()) && NanoSettings.glow) {
			shimmer(poseStack, collector, box, shown, state.ageInTicks / 20.0F);
		}
		poseStack.popPose();
	}

	/** How many sparkles run over a thing that can still grow, and how fast they come at the middle of its luck (a second). */
	private static final int SPARKLES = 5;
	private static final float SPARKLE_RATE = 0.7F;

	/**
	 * The shimmer of a thing that can still grow (1.8.0): sparkles running over it, quicker the hotter its luck (up to
	 * four times as quick at the hottest), slower the colder (down to a quarter).
	 */
	private static void shimmer(final PoseStack poseStack, final SubmitNodeCollector collector, final AABB box, final Shown shown, final float seconds) {
		// (the game's Glint Speed and Glint Strength settings slow it, still it, dim it or turn it off)
		final float rate = SPARKLE_RATE * (float) Math.pow(4.0, shown.heat()) * nanotechbody.client.NanoLook.glintSpeed();
		final float strength = 0.8F * nanotechbody.client.NanoLook.glintStrength();
		if (strength <= 0.01F) {
			return;
		}
		final float seed = shown.kind().ordinal() * 7.31F;
		collector.submitCustomGeometry(poseStack, SoftLight.type(), SoftLight.lit((pose, buffer) -> {
			final org.joml.Matrix4f m = pose.pose();
			final org.joml.Vector3f center = new org.joml.Vector3f();
			final org.joml.Vector3f axis = new org.joml.Vector3f();
			final float[] axes = new float[9];
			final float half = (float) Math.max(box.getXsize(), box.getYsize()) * 0.07F;
			for (int k = 0; k < SPARKLES; k++) {
				// each sparkle has its own beat, and turns up somewhere new on the thing each time
				final float phase = seconds * rate + k / (float) SPARKLES + seed;
				final int beat = (int) Math.floor(phase);
				final float within = phase - beat;
				final float flash = within < 0.25F ? (float) Math.sin(within / 0.25F * Math.PI) : 0.0F;
				if (flash <= 0.02F) {
					continue;
				}
				final float u = fract((beat * 0.618F + k * 0.37F + seed) * 3.7F);
				final float v = fract((beat * 0.414F + k * 0.71F + seed) * 5.3F);
				// (on either face, alternately: whichever way it's turned, some show)
				final float z = k % 2 == 0 ? (float) box.maxZ + 0.02F : (float) box.minZ - 0.02F;
				m.transformPosition((float) (box.minX + box.getXsize() * u), (float) (box.minY + box.getYsize() * v), z, center);
				for (int j = 0; j < 3; j++) {
					m.transformDirection(j == 0 ? half : 0.0F, j == 1 ? half : 0.0F, j == 2 ? half * 0.3F : 0.0F, axis);
					axes[j * 3] = axis.x;
					axes[j * 3 + 1] = axis.y;
					axes[j * 3 + 2] = axis.z;
				}
				Glow.box(buffer, center.x, center.y, center.z, axes, Glow.color(strength * flash, 0.3F, 0.6F));
			}
		}));
	}

	/**
	 * Is this player's trident from inside them out, thrown? (Yours, the world tells this game; someone else's: a thrown
	 * trident of theirs is about. Looked for once a tick.)
	 */
	private static boolean thrown(final Player player) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (player == minecraft.player) {
			return nanotechbody.client.NanoInput.tridentIsOut(minecraft);
		}
		final long tick = player.level().getGameTime();
		final Boolean known = THROWN_SEEN.get(player.getId());
		if (known != null && THROWN_TICK.getOrDefault(player.getId(), -1L) == tick) {
			return known;
		}
		final boolean out = !player.level().getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.ThrownTrident.class,
			player.getBoundingBox().inflate(96.0), trident -> trident.getOwner() == player).isEmpty();
		if (THROWN_SEEN.size() > 64) {
			THROWN_SEEN.clear();
			THROWN_TICK.clear();
		}
		THROWN_SEEN.put(player.getId(), out);
		THROWN_TICK.put(player.getId(), tick);
		return out;
	}

	private static final java.util.Map<Integer, Boolean> THROWN_SEEN = new java.util.HashMap<>();
	private static final java.util.Map<Integer, Long> THROWN_TICK = new java.util.HashMap<>();

	private static float fract(final float x) {
		return x - (float) Math.floor(x);
	}

	private static boolean isWeapon(final InsideKind kind) {
		for (InsideKind weapon : WEAPONS) {
			if (weapon == kind) {
				return true;
			}
		}
		return kind == InsideKind.SHIELD;
	}

	private static List<Shown> pick(final Drawn drawn, final InsideKind[] kinds) {
		final List<Shown> out = new ArrayList<>();
		for (InsideKind kind : kinds) {
			final Shown shown = find(drawn, kind);
			if (shown != null) {
				out.add(shown);
			}
		}
		return out;
	}

	private static @Nullable Shown find(final Drawn drawn, final InsideKind kind) {
		for (Shown shown : drawn.items()) {
			if (shown.kind() == kind) {
				return shown;
			}
		}
		return null;
	}

	private static @Nullable Shown first(final Drawn drawn, final InsideKind[] kinds, final @Nullable InsideKind not) {
		for (InsideKind kind : kinds) {
			if (kind != not) {
				final Shown shown = find(drawn, kind);
				if (shown != null) {
					return shown;
				}
			}
		}
		return null;
	}
}
