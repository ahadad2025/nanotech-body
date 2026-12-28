package nanotechbody.client.look;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import nanotechbody.NanoSounds;
import nanotechbody.Txt;
import nanotechbody.bloom.LatticeBlock;
import nanotechbody.bloom.LatticeColor;
import nanotechbody.bloom.LatticeLines;
import nanotechbody.client.NanoInput;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.Upgrades;
import nanotechbody.form.Upgrades.Track;
import nanotechbody.mob.NaniteMobs;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The scan pulse (V): every cube in your body pings at once, and a ring of nanites is flung out from your chest,
 * racing out across the world, slowing as it goes, and streaming back into you once it's done. As it passes, the ores and creatures within {@link #RANGE} blocks light up through walls for a few
 * seconds: creatures get a glowing outline (red if they'd hurt you, green if not, gold for players), ores
 * a box in their own color. It's only on your screen.
 *
 * Where powers cost energy (survival, see EnergyRules), a pulse costs 30 and reaches less far for ores: common
 * ores within 16 blocks, the rare ones (diamond, emerald, ancient debris) within 8. Creatures still light up
 * within 24.
 */
public final class ScanPulse {
	private ScanPulse() {
	}

	public static final float RANGE = 24.0F;
	/** How far this scan reaches (1.14.0: farther than RANGE with the Scan upgrade). */
	private static float reach = RANGE;
	/** Where powers cost energy: how far common ores and rare ones light up. */
	public static final float FAIR_ORES = 16.0F;
	public static final float FAIR_RARE_ORES = 8.0F;
	/**
	 * How the ring travels: thrown out this fast (blocks a second), slowed by the air at this rate, so it reaches
	 * {@link #RANGE} in about 0.8 seconds and far things light up a moment after near ones.
	 */
	private static final float OUT_SPEED = 60.0F;
	private static final float OUT_DRAG = 2.0F;
	/**
	 * (1.20.0) From up high (see SkyView): the ring drops below you and spreads over the land, thrown faster and slowed less
	 * (it reaches about 100 blocks), lighting creatures out in the open as far as the sky view sees.
	 */
	private static final float SKY_SPEED = 150.0F;
	private static final float SKY_DRAG = 1.45F;
	/** This scan's: the usual, or from up high. */
	private static float outSpeed = OUT_SPEED;
	private static float outDrag = OUT_DRAG;
	/** Where the ring spreads from up high (the ground under you), or null. */
	private static net.minecraft.world.phys.@org.jspecify.annotations.Nullable Vec3 skyFrom;
	/** How many nanites make up the ring at waist height, and the one skimming the ground. */
	private static final int RING = 300;
	private static final int GROUND_RING = 110;
	/** How long things stay lit (seconds), the last part fading out. */
	private static final float HOLD = 8.0F;
	private static final float FADE = 2.0F;
	/** Wait between scans (seconds). */
	public static final float COOLDOWN = 2.5F;
	/** At most this many ore blocks light up (the nearest). */
	private static final int MOST_ORES = 500;

	private record Ore(BlockPos pos, int color, float distance, net.minecraft.world.item.ItemStack icon) {
	}

	/**
	 * A fluid's surface lit by the scan (1.12.0): lava (a soft orange sheet over each pool, through walls) and water
	 * underground (a faint blue one; open water under the sky isn't news).
	 */
	private record Surface(BlockPos pos, float top, boolean lava, float distance) {
	}

	/** How far fluids light up (blocks): lava, and water underground; farther where powers are free. */
	public static final float LAVA_RANGE = 12.0F;
	public static final float WATER_RANGE = 10.0F;
	/** At most this many surface blocks light up (the nearest). */
	private static final int MOST_SURFACES = 600;
	public static final int LAVA = 0xFFFF7A1A;
	public static final int WATER = 0xFF3A8CFF;

	/**
	 * The cave sketched (1.12.0): underground, the scan traces faint dotted lines along where each tunnel's floor meets
	 * its walls, so you see the shape of the caves around you through the rock; tunnels you've already been through are
	 * drawn fainter than new ones.
	 */
	private record Edge(float x1, float y1, float z1, float x2, float y2, float z2, float distance, boolean visited) {
	}

	private record LineEdge(Vec3 from, Vec3 to, float distance, int color) {
	}

	/** How far the sketch reaches (blocks; farther where powers are free), and its most lines (the nearest). */
	public static final float SKETCH_RANGE = 16.0F;
	private static final int MOST_EDGES = 2000;
	private static final List<Edge> EDGES = new ArrayList<>();
	/** Where you've been this time in the world: 8-block cells (for the sketch's fainter old tunnels). */
	private static final java.util.Set<Long> VISITED = new java.util.HashSet<>();
	private static net.minecraft.resources.@org.jspecify.annotations.Nullable ResourceKey<net.minecraft.world.level.Level> visitedIn;
	private static final List<ScanPulse.LineEdge> LINE = new ArrayList<>();

	private static final List<Ore> ORES = new ArrayList<>();
	private static final List<Surface> SURFACES = new ArrayList<>();
	/** Creatures lit up: entity id to its distance when scanned. */
	private static final Map<Integer, Float> CREATURES = new HashMap<>();
	private static long startNanos = -1L;
	private static Vec3 origin = Vec3.ZERO;

	private static float seconds() {
		return startNanos < 0L ? Float.MAX_VALUE : (System.nanoTime() - startNanos) / 1.0E9F;
	}

	public static boolean ready() {
		return seconds() >= COOLDOWN;
	}

	/** How far the last pulse went (for tests). */
	public static float reach() {
		return reach;
	}

	/** Sends out a pulse from where you stand (false when there isn't enough energy for one: you're told). */
	public static boolean start(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		ClientLevel level = minecraft.level;
		if (player != null && level != null) {
			boolean fair = EnergyRules.fair(player);
			if (!EnergyRules.affords(player, 8.0F)) {
				minecraft.gui
					.hud
					.setOverlayMessage(
						Txt.t("energy.not_enough", "Not enough energy (needs %s, you have %s)", new Object[]{8, (int)NanoAttachments.energy(player)}), false
					);
				level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(), NanoSounds.ENERGY_LOW, SoundSource.PLAYERS, 0.6F, 1.0F, false);
				return false;
			}

			NanoInput.send(new NanoPayloads.Action(29));
			startNanos = System.nanoTime();
			origin = player.position().add(0.0, 1.0, 0.0);
			ORES.clear();
			SURFACES.clear();
			EDGES.clear();
			CREATURES.clear();
			line(player, level);
			BlockPos center = BlockPos.containing(origin);
			boolean underground = !level.canSeeSky(BlockPos.containing(player.getEyePosition()));
			float sketch = fair ? 16.0F : 24.0F;
			int upgrade = Upgrades.level(player, Track.SCAN);
			float ores = fair ? Upgrades.scanOres(upgrade) : 24.0F;
			float rareOres = fair ? Upgrades.scanRareOres(upgrade) : 24.0F;
			float creatures = fair ? Upgrades.scanCreatures(upgrade) : 24.0F;
			reach = Math.max(24.0F, Math.max(ores, creatures));
			float blocks = Math.max(24.0F, ores);
			int r = (int)Math.ceil(blocks);
			MutableBlockPos at = new MutableBlockPos();

			for (int dx = -r; dx <= r; dx++) {
				for (int dy = -r; dy <= r; dy++) {
					for (int dz = -r; dz <= r; dz++) {
						float distance = Mth.sqrt(dx * dx + dy * dy + dz * dz);
						if (!(distance > blocks)) {
							at.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
							BlockState state = level.getBlockState(at);
							int color = oreColor(state);
							if (color != 0 && distance <= (rare(state) ? rareOres : ores)) {
								ORES.add(new ScanPulse.Ore(at.immutable(), color, distance, new ItemStack(state.getBlock().asItem())));
							}

							if (underground && distance <= sketch && state.isAir()) {
								edges(level, at, distance);
							}

							FluidState fluid = state.getFluidState();
							if (!fluid.isEmpty()) {
								boolean lava = fluid.is(FluidTags.LAVA);
								boolean water = !lava && fluid.is(FluidTags.WATER);
								if ((lava && distance <= (fair ? 12.0F : 24.0F) || water && distance <= (fair ? 10.0F : 18.0F))
									&& !level.getFluidState(at.above()).is(lava ? FluidTags.LAVA : FluidTags.WATER)
									&& (lava || !level.canSeeSky(at.above()))) {
									SURFACES.add(new ScanPulse.Surface(at.immutable(), fluid.getHeight(level, at), lava, distance));
								}
							}
						}
					}
				}
			}

			ORES.sort((a, b) -> Float.compare(a.distance, b.distance));

			while (ORES.size() > 500) {
				ORES.removeLast();
			}

			SURFACES.sort((a, b) -> Float.compare(a.distance, b.distance));

			while (SURFACES.size() > 600) {
				SURFACES.removeLast();
			}

			EDGES.sort((a, b) -> Float.compare(a.distance, b.distance));

			while (EDGES.size() > 2000) {
				EDGES.removeLast();
			}

			boolean sky = SkyView.active();
			outSpeed = sky ? 150.0F : Math.max(60.0F, reach * 2.0F * 1.25F);
			outDrag = sky ? 1.45F : 2.0F;
			skyFrom = sky ? new Vec3(player.getX(), player.getY() - SkyView.ground() + 0.3, player.getZ()) : null;

			for (Entity entity : level.getEntities(player, new AABB(origin, origin).inflate(creatures), e -> e instanceof LivingEntity && e.isAlive())) {
				float distance = (float)entity.position().distanceTo(origin);
				if (distance <= creatures) {
					CREATURES.put(entity.getId(), sky ? (float)Math.hypot(entity.getX() - player.getX(), entity.getZ() - player.getZ()) : distance);
				}
			}

			if (sky) {
				double far = SkyView.reach();

				for (Entity entity : level.getEntities(
					player,
					new AABB(
						player.getX() - far,
						player.getY() - SkyView.ground() - 48.0,
						player.getZ() - far,
						player.getX() + far,
						player.getY() + 24.0,
						player.getZ() + far
					),
					e -> e instanceof LivingEntity && e.isAlive()
				)) {
					float along = (float)Math.hypot(entity.getX() - player.getX(), entity.getZ() - player.getZ());
					if (along <= far && level.canSeeSky(BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ()))) {
						CREATURES.merge(entity.getId(), along, Math::min);
					}
				}

				reach = Math.max(reach, (float)far);
			}

			level.playLocalSound(player.getX(), player.getY() + 1.0, player.getZ(), NanoSounds.SCAN, SoundSource.PLAYERS, 0.9F, 1.0F, false);
			if (sky) {
				skyRing(player);
			} else {
				ring(player);
			}

			Notices.scanned();
			MarkerLook.show(minecraft, 9.0F);
			CocoonLook.scanned(minecraft, 9.0F);
			return true;
		} else {
			return false;
		}
	}

	/**
	 * The lit ore box you're looking straight at (through walls, as they're drawn), or null (1.9.0: its icon shows by the
	 * crosshair while it's lit, so a box says what's in it).
	 */
	public static net.minecraft.world.item.@org.jspecify.annotations.Nullable ItemStack lookedAt(final LocalPlayer player) {
		if (ORES.isEmpty()) {
			return null;
		}
		final net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
		final net.minecraft.world.phys.Vec3 end = eye.add(player.getViewVector(1.0F).scale(reach + 4.0));
		Ore best = null;
		double bestDistance = Double.MAX_VALUE;
		for (Ore ore : ORES) {
			if (lit(ore.distance) <= 0.0F) {
				continue;
			}
			final java.util.Optional<net.minecraft.world.phys.Vec3> hit = new AABB(ore.pos).clip(eye, end);
			if (hit.isPresent() && hit.get().distanceToSqr(eye) < bestDistance) {
				bestDistance = hit.get().distanceToSqr(eye);
				best = ore;
			}
		}
		return best == null || best.icon.isEmpty() ? null : best.icon;
	}

	/** The icon of the lit ore box you look straight at, just off the crosshair (drawn with the control hints' layer). */
	public static void drawLook(final net.minecraft.client.gui.GuiGraphicsExtractor graphics, final LocalPlayer player) {
		final net.minecraft.world.item.ItemStack icon = lookedAt(player);
		if (icon != null) {
			graphics.item(icon, graphics.guiWidth() / 2 + 8, graphics.guiHeight() / 2 - 8);
		}
	}

	private static void line(final LocalPlayer player, final ClientLevel level) {
		LINE.clear();
		Vec3 eye = player.getEyePosition();
		BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getViewVector(1.0F).scale(24.0)), Block.OUTLINE, Fluid.NONE, player));
		if (hit.getType() == Type.BLOCK && level.getBlockState(hit.getBlockPos()).getBlock() instanceof LatticeBlock) {
			List<BlockPos> pieces = LatticeLines.line(level, hit.getBlockPos());
			LongOpenHashSet in = new LongOpenHashSet();
			int power = 15;

			for (BlockPos p : pieces) {
				in.add(p.asLong());
				power = Math.min(power, level.getBlockState(p).getValue(LatticeBlock.POWER));
			}

			int color = 0xFF000000 | LatticeColor.rgb(level.getBlockState(hit.getBlockPos()).getValue(LatticeBlock.COLOR));
			LongOpenHashSet[] done = new LongOpenHashSet[]{new LongOpenHashSet(), new LongOpenHashSet(), new LongOpenHashSet()};

			for (BlockPos p : pieces) {
				for (int axis = 0; axis < 3; axis++) {
					int ux = axis == 0 ? 0 : 1;
					int uy = axis == 0 ? 1 : 0;
					int vy = axis == 2 ? 1 : 0;
					int vz = axis == 2 ? 0 : 1;

					for (int c = 0; c < 4; c++) {
						BlockPos q = p.offset(ux * (c & 1), uy * (c & 1) + vy * (c >> 1), vz * (c >> 1));
						if (done[axis].add(q.asLong())) {
							boolean a = in.contains(q.asLong());
							boolean b = in.contains(q.offset(-ux, -uy, 0).asLong());
							boolean d = in.contains(q.offset(0, -vy, -vz).asLong());
							boolean e = in.contains(q.offset(-ux, -uy - vy, -vz).asLong());
							int n = (a ? 1 : 0) + (b ? 1 : 0) + (d ? 1 : 0) + (e ? 1 : 0);
							if (n == 1 || n == 3 || n == 2 && a == e) {
								Vec3 from = new Vec3(q.getX(), q.getY(), q.getZ());
								LINE.add(
									new ScanPulse.LineEdge(
										from,
										from.add(axis == 0 ? 1.0 : 0.0, axis == 1 ? 1.0 : 0.0, axis == 2 ? 1.0 : 0.0),
										(float)Math.min(24.0, from.distanceTo(origin)),
										color
									)
								);
							}
						}
					}
				}
			}

			NanoInput.label(Txt.s("lattice.line", "This line: signal %s, %s pieces", new Object[]{power, pieces.size()}));
		}
	}

	/** When the ring reaches this far (seconds after it's sent out). */
	private static float reaches(final float distance) {
		final float share = distance * outDrag / outSpeed;
		return share >= 0.999F ? Float.MAX_VALUE : (float) (-Math.log(1.0F - share) / outDrag);
	}

	/**
	 * The ring itself: nanites flung out all around from your chest in a thin band (a fainter, slower ring just
	 * behind it), slowing as they go; past the range they turn and fly back into your hand.
	 */
	private static void ring(final LocalPlayer player) {
		RandomSource random = player.getRandom();
		float back = reaches(reach);

		for (int k = 0; k < 300; k++) {
			double angle = (k + random.nextFloat() * 0.6F) * Math.PI * 2.0 / 300.0;
			float c = (float)Math.cos(angle);
			float s = (float)Math.sin(angle);
			boolean trailing = k % 3 == 0;
			float speed = outSpeed * (trailing ? 0.86F : 0.97F + 0.06F * random.nextFloat());
			float up = (random.nextFloat() - 0.5F) * 1.2F;
			int color = trailing ? -9447184 : (random.nextInt(6) == 0 ? -1638401 : -6295297);
			Dust.nanite(
				origin.x + c * 0.3,
				origin.y - 0.2 + up * 0.15,
				origin.z + s * 0.3,
				c * speed,
				up,
				s * speed,
				back + 2.4F,
				color,
				0.034F + 0.018F * random.nextFloat(),
				0.0F,
				2.0F,
				-1.0E9,
				player.getId(),
				back + 0.2F * random.nextFloat(),
				true
			);
		}

		for (int k = 0; k < 110; k++) {
			double angle = (k + random.nextFloat()) * Math.PI * 2.0 / 110.0;
			float c = (float)Math.cos(angle);
			float s = (float)Math.sin(angle);
			float speed = outSpeed * (0.9F + 0.05F * random.nextFloat());
			Dust.nanite(
				player.getX() + c * 0.25,
				player.getY() + 0.06,
				player.getZ() + s * 0.25,
				c * speed,
				0.0F,
				s * speed,
				back + 2.4F,
				-7345926,
				0.03F + 0.012F * random.nextFloat(),
				0.0F,
				2.0F,
				-1.0E9,
				player.getId(),
				back + 0.25F * random.nextFloat(),
				true
			);
		}
	}

	/**
	 * (1.20.0) The ring from up high: a stream of nanites pours down from you to the land, and a ring of them spreads out
	 * over it from there, fast at first and slowing, then they fly back up to you.
	 */
	private static void skyRing(final LocalPlayer player) {
		final net.minecraft.util.RandomSource random = player.getRandom();
		final net.minecraft.world.phys.Vec3 from = skyFrom;
		if (from == null) {
			return;
		}
		final float back = reaches(reach);
		final float drop = (float) (player.getY() - from.y);
		for (int k = 0; k < 70; k++) {
			// the stream down: each a little behind the last
			final float fall = drop / (0.18F + 0.12F * random.nextFloat());
			Dust.nanite(player.getX() + (random.nextFloat() - 0.5F) * 0.4, player.getY() + 0.6, player.getZ() + (random.nextFloat() - 0.5F) * 0.4,
				(random.nextFloat() - 0.5F) * 0.6F, -fall, (random.nextFloat() - 0.5F) * 0.6F, 0.45F, random.nextInt(5) == 0 ? 0xFFE6FFFF : 0xFF9FF0FF,
				0.03F + 0.015F * random.nextFloat(), 0.0F, 0.0F, from.y, player.getId(), 0.4F, true);
		}
		for (int k = 0; k < RING + GROUND_RING; k++) {
			final double angle = (k + random.nextFloat() * 0.6F) * Math.PI * 2.0 / (RING + GROUND_RING);
			final float c = (float) Math.cos(angle);
			final float s = (float) Math.sin(angle);
			final boolean trailing = k % 3 == 0;
			final float speed = outSpeed * (trailing ? 0.86F : 0.97F + 0.06F * random.nextFloat());
			final int color = trailing ? 0xFF6FD8F0 : random.nextInt(6) == 0 ? 0xFFE6FFFF : 0xFF9FF0FF;
			// (bigger than the waist ring's: seen from up high, far off)
			Dust.nanite(from.x + c * 0.4, from.y + random.nextFloat() * 0.5, from.z + s * 0.4, c * speed, 0.0F, s * speed, back + 2.4F, color,
				0.14F + 0.08F * random.nextFloat(), 0.0F, outDrag, Dust.NO_FLOOR, player.getId(), back + 0.2F * random.nextFloat(), true);
		}
	}

	/** An air block on solid floor: its floor's edges against solid walls (each side that has one). */
	private static void edges(final ClientLevel level, final BlockPos at, final float distance) {
		final BlockPos below = at.below();
		if (!level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)) {
			return;
		}
		final boolean visited = VISITED.contains(cell(at));
		final float x = at.getX();
		final float y = at.getY() + 0.02F;
		final float z = at.getZ();
		for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
			final BlockPos wall = at.relative(side);
			if (!level.getBlockState(wall).isFaceSturdy(level, wall, side.getOpposite())) {
				continue;
			}
			// the floor's edge on that side
			switch (side) {
				case NORTH -> EDGES.add(new Edge(x, y, z, x + 1.0F, y, z, distance, visited));
				case SOUTH -> EDGES.add(new Edge(x, y, z + 1.0F, x + 1.0F, y, z + 1.0F, distance, visited));
				case WEST -> EDGES.add(new Edge(x, y, z, x, y, z + 1.0F, distance, visited));
				default -> EDGES.add(new Edge(x + 1.0F, y, z, x + 1.0F, y, z + 1.0F, distance, visited));
			}
		}
	}

	/** The 8-block cell a block is in. */
	private static long cell(final BlockPos pos) {
		return BlockPos.asLong(pos.getX() >> 3, pos.getY() >> 3, pos.getZ() >> 3);
	}

	/** Every tick: the cell you're in counts as visited (for the cave sketch). */
	private static void visit(final Minecraft minecraft) {
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		if (visitedIn != minecraft.level.dimension()) {
			VISITED.clear();
			visitedIn = minecraft.level.dimension();
		}
		if (VISITED.size() < 50000) {
			VISITED.add(cell(minecraft.player.blockPosition()));
		}
	}

	/** The ores that are worth the most (and so are only found close by where powers cost energy). */
	private static boolean rare(final BlockState state) {
		return state.is(ConventionalBlockTags.DIAMOND_ORES) || state.is(ConventionalBlockTags.EMERALD_ORES)
			|| state.is(ConventionalBlockTags.NETHERITE_SCRAP_ORES);
	}

	/** The ore's own color, or 0 for a block that isn't an ore (the shared "c:" ore tags, so other mods' ores count too). */
	private static int oreColor(final BlockState state) {
		if (state.isAir()) {
			return 0;
		}
		if (state.is(ConventionalBlockTags.DIAMOND_ORES)) {
			return 0xFF5CF2E8;
		}
		if (state.is(ConventionalBlockTags.EMERALD_ORES)) {
			return 0xFF3BE36A;
		}
		if (state.is(ConventionalBlockTags.GOLD_ORES)) {
			return 0xFFFFD43C;
		}
		if (state.is(ConventionalBlockTags.IRON_ORES)) {
			return 0xFFE8C8A8;
		}
		if (state.is(ConventionalBlockTags.REDSTONE_ORES)) {
			return 0xFFFF3030;
		}
		if (state.is(ConventionalBlockTags.LAPIS_ORES)) {
			return 0xFF3060FF;
		}
		if (state.is(ConventionalBlockTags.COPPER_ORES)) {
			return 0xFFE8803C;
		}
		if (state.is(ConventionalBlockTags.COAL_ORES)) {
			return 0xFF8A8A8A;
		}
		if (state.is(ConventionalBlockTags.QUARTZ_ORES)) {
			return 0xFFF4F0E8;
		}
		if (state.is(ConventionalBlockTags.NETHERITE_SCRAP_ORES)) {
			return 0xFFB0603C;
		}
		if (state.is(ConventionalBlockTags.ORES)) {
			return 0xFFFFFFFF; // another mod's ore
		}
		return 0;
	}

	/** How lit something this far away is right now (0 to 1): on as the ring reaches it, fading at the end. */
	private static float lit(final float distance) {
		final float since = seconds() - reaches(distance);
		if (since < 0.0F || since > HOLD) {
			return 0.0F;
		}
		return Math.min(Math.min(1.0F, since / 0.15F), (HOLD - since) / FADE);
	}

	/** Every tick: the lit ores (drawn through walls). (The ring is its nanites, see Dust.) */
	public static void tick(final Minecraft minecraft) {
		visit(minecraft);
		float t = seconds();
		if (!(t > 8.0F + reaches(reach) + 0.5F)) {
			for (ScanPulse.LineEdge edge : LINE) {
				float light = lit(edge.distance);
				if (light > 0.0F) {
					Gizmos.line(edge.from, edge.to, ARGB.multiplyAlpha(edge.color, light * 0.9F), 2.5F).setAlwaysOnTop();
				}
			}

			for (ScanPulse.Edge edge : EDGES) {
				float light = lit(edge.distance);
				if (!(light <= 0.0F)) {
					float mx = (edge.x1 + edge.x2) * 0.5F;
					float mz = (edge.z1 + edge.z2) * 0.5F;
					int color = ARGB.multiplyAlpha(-4197121, light * (edge.visited ? 0.22F : 0.6F));
					Gizmos.line(
							new Vec3(edge.x1 + (mx - edge.x1) * 0.25, edge.y1, edge.z1 + (mz - edge.z1) * 0.25),
							new Vec3(mx + (edge.x2 - mx) * 0.25, edge.y2, mz + (edge.z2 - mz) * 0.25),
							color,
							1.5F
						)
						.setAlwaysOnTop();
				}
			}

			for (ScanPulse.Surface surface : SURFACES) {
				float light = lit(surface.distance);
				if (!(light <= 0.0F)) {
					double x = surface.pos.getX();
					double y = surface.pos.getY() + surface.top + 0.01;
					double z = surface.pos.getZ();
					int color = ARGB.multiplyAlpha(surface.lava ? -34278 : -12940033, light * (surface.lava ? 0.32F : 0.16F));
					Gizmos.rect(new Vec3(x, y, z), new Vec3(x + 1.0, y, z + 1.0), Direction.UP, GizmoStyle.fill(color)).setAlwaysOnTop();
				}
			}

			for (ScanPulse.Ore ore : ORES) {
				float light = lit(ore.distance);
				if (!(light <= 0.0F)) {
					int stroke = ARGB.multiplyAlpha(ore.color, light);
					int fill = ARGB.multiplyAlpha(ore.color, light * 0.22F);
					Gizmos.cuboid(new AABB(ore.pos).deflate(0.03), GizmoStyle.strokeAndFill(stroke, 2.0F, fill)).setAlwaysOnTop();
				}
			}
		} else {
			LINE.clear();
			if (!ORES.isEmpty() || !CREATURES.isEmpty() || !SURFACES.isEmpty() || !EDGES.isEmpty()) {
				ORES.clear();
				SURFACES.clear();
				EDGES.clear();
				CREATURES.clear();
			}
		}
	}

	/** How many ore blocks the last scan found (for tests). */
	/** How many creatures the last scan lights up, and the farthest (for tests). */
	public static int creatureCount() {
		return CREATURES.size();
	}

	public static float farthestCreature() {
		return CREATURES.values().stream().reduce(0.0F, Math::max);
	}

	public static int oreCount() {
		return ORES.size();
	}

	/** How many cave sketch lines the last scan drew (for tests). */
	public static int edgeCount() {
		return EDGES.size();
	}

	/** How many lava (or water) surface blocks the last scan found (for tests). */
	public static int surfaceCount(final boolean lava) {
		return (int) SURFACES.stream().filter(surface -> surface.lava == lava).count();
	}

	/** Extra light in your own body for a moment as the pulse goes out (0 when there's none). */
	public static float bodyFlash(final int entityId) {
		final Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.player.getId() != entityId) {
			return 0.0F;
		}
		final float t = seconds();
		return t < 0.5F ? 0.9F * (1.0F - t / 0.5F) : 0.0F;
	}

	/** Is this creature lit up by the scan right now? */
	public static boolean lit(final Entity entity) {
		final Float distance = CREATURES.get(entity.getId());
		return distance != null && lit(distance) > 0.0F;
	}

	/** Its outline color: nanite cyan for nanite mobs (1.11.0), red if it would hurt you, gold for players, green for the rest. */
	public static int color(final Entity entity) {
		if (!(entity instanceof Player) && nanotechbody.mob.NaniteMobs.is(entity)) {
			return 0x40E8FF;
		}
		if (entity instanceof Enemy) {
			return 0xFF4040;
		}
		if (entity instanceof Player) {
			return 0xFFD040;
		}
		return 0x50FF70;
	}
}
