package nanotechbody.test;

import java.util.Locale;
import java.util.UUID;
import nanotechbody.base.BaseItems;
import nanotechbody.base.Bases;
import nanotechbody.base.Dome;
import nanotechbody.base.Domes;
import nanotechbody.base.NaniteRodBlock;
import nanotechbody.base.Rods;
import nanotechbody.client.base.ClientDomes;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Nanite Base Protection (NANOTECH_ONLY=base): putting the 4 rods down by hand, the dome forming, what it keeps out
 * (a zombie inside, a zombie walking at it, a skeleton's arrows, a blast outside, lava and water, a piston), what
 * someone not let in can't do (a stand-in player), what its owner can, rods coming up and going back, the Base screen,
 * and the rules (too far across, too near your other base).
 */
final class BaseParts {
	private BaseParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -38400;
	private static final int Z = 0;
	/** The rods: a 14-block square. */
	private static final int HALF = 7;

	private static void log(final String text) {
		System.out.println("[nanotech-test] base: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	private static Dome dome(final TestServerContext server) {
		final Dome[] found = {null};
		server.runOnServer(s -> {
			final java.util.List<Dome> domes = Bases.get(s.overworld()).domes();
			found[0] = domes.isEmpty() ? null : domes.getFirst();
		});
		return found[0];
	}

	/** Put a rod down the way a player does: stand south of the spot, look down at it, right-click. */
	private static void placeRod(final ClientGameTestContext context, final TestServerContext server, final int x, final int z) {
		tp(server, x + 0.5, GROUND, z + 1.6, 180.0F, 50.0F);
		context.waitTicks(4);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ItemStack hand = p.getMainHandItem();
			log(String.format(Locale.ROOT, "  rod at %d %d: block %s, in hand %s (%s rods)", x, z,
				s.overworld().getBlockState(new BlockPos(x, GROUND, z)).getBlock().getName().getString(),
				hand.isEmpty() ? "nothing" : hand.getHoverName().getString(), hand.isEmpty() ? 0 : BaseItems.rods(hand)));
		});
	}

	static void base(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, X + 0.5, GROUND, Z + 0.5, 0.0F, 0.0F);
		context.waitTicks(40);
		server.runCommand("fill " + (X - 40) + " " + GROUND + " " + (Z - 40) + " " + (X + 40) + " " + (GROUND + 30) + " " + (Z + 40) + " minecraft:air");
		server.runCommand("fill " + (X - 40) + " " + (GROUND - 3) + " " + (Z - 40) + " " + (X + 40) + " " + (GROUND - 1) + " " + (Z + 40) + " minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set 6000");
		server.runCommand("weather clear");
		server.runCommand("difficulty normal");
		server.runCommand("effect give @a minecraft:saturation 900 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(BaseItems.ITEM));
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		context.waitTicks(10);

		// 1. the 4 rods, by hand
		log("crafted: " + Rods.class.getSimpleName() + " item, 4 rods; putting them down");
		placeRod(context, server, X - HALF, Z - HALF);
		placeRod(context, server, X + HALF, Z - HALF);
		placeRod(context, server, X + HALF, Z + HALF);
		log("3 rods down, dome: " + (dome(server) != null) + " (expect false)");
		placeRod(context, server, X - HALF, Z + HALF);
		context.waitTicks(10);
		final Dome dome = dome(server);
		log("4th rod down, dome: " + (dome != null) + " (expect true)" + (dome == null ? "" : String.format(Locale.ROOT,
			": %d across, from y %d to %.0f (expect %d to %d), roof rises %.1f", dome.size(), dome.minY, dome.top, GROUND - 50, GROUND + 101, dome.rise)));
		server.runOnServer(s -> log("  rods lit: " + s.overworld().getBlockState(new BlockPos(X - HALF, GROUND, Z - HALF)).getValue(NaniteRodBlock.LIT)
			+ " (expect true)"));
		context.runOnClient(client -> log("  this game knows it: " + ClientDomes.domes().size() + " dome(s), let in: "
			+ (ClientDomes.domes().isEmpty() ? "?" : Domes.trusted(client.player, ClientDomes.domes().getFirst()))));
		tp(server, X + 0.5, GROUND, Z + HALF + 14.5, 180.0F, -8.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "base-1-outside");
		if (dome == null) {
			return;
		}

		// 2. a zombie inside goes out; one walking at it stays out
		tp(server, X + 0.5, GROUND, Z + 0.5, 180.0F, 0.0F);
		server.runCommand("summon minecraft:zombie " + (X + 2) + " " + GROUND + " " + (Z + 2));
		context.waitTicks(6);
		server.runOnServer(s -> {
			final Mob zombie = s.overworld().getEntitiesOfClass(Mob.class, dome.box.inflate(16), m -> m.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIE).stream().findFirst().orElse(null);
			log("zombie summoned inside: now " + (zombie == null ? "gone" : dome.contains(zombie.getBoundingBox().getCenter()) ? "inside" : "outside")
				+ " (expect outside)");
		});
		server.runCommand("kill @e[type=zombie]");
		server.runCommand("summon minecraft:zombie " + (X + 0.5) + " " + GROUND + " " + (Z - HALF - 10));
		final double[] deepest = {-99.0};
		for (int i = 0; i < 40; i++) {
			context.waitTicks(5);
			server.runOnServer(s -> s.overworld().getEntitiesOfClass(Mob.class, dome.box.inflate(16), m -> m.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIE)
				.forEach(m -> deepest[0] = Math.max(deepest[0], Dome.PAD - dome.edge(m.getX(), m.getZ()))));
		}
		log(String.format(Locale.ROOT, "zombie walking at you for 10 s: deepest it got past the wall %.2f blocks (expect at most 0.5ish)", deepest[0]));
		server.runCommand("kill @e[type=zombie]");

		// 3. a skeleton's arrows stop at the wall
		server.runOnServer(s -> player(s).setHealth(20.0F));
		server.runCommand("summon minecraft:skeleton " + (X + 0.5) + " " + GROUND + " " + (Z - HALF - 9));
		final int[] arrowsInside = {0};
		for (int i = 0; i < 60; i++) {
			context.waitTicks(4);
			server.runOnServer(s -> arrowsInside[0] += s.overworld().getEntitiesOfClass(net.minecraft.world.entity.projectile.arrow.AbstractArrow.class,
				dome.box, a -> dome.contains(a.position())).size());
		}
		server.runOnServer(s -> log(String.format(Locale.ROOT, "skeleton shooting for 12 s: health %.1f of 20 (expect 20), arrows seen inside %d (expect 0)",
			player(s).getHealth(), arrowsInside[0])));
		ActionScreenshots.snap(context, "base-2-arrows");
		server.runCommand("kill @e[type=skeleton]");
		server.runCommand("kill @e[type=arrow]");

		// 4. a blast outside the wall: blocks inside stay, you're not hurt
		server.runCommand("fill " + (X - 2) + " " + GROUND + " " + (Z - HALF + 1) + " " + (X + 2) + " " + (GROUND + 2) + " " + (Z - HALF + 1) + " minecraft:stone");
		tp(server, X + 0.5, GROUND, Z - HALF + 3.5, 180.0F, 0.0F);
		server.runOnServer(s -> player(s).setHealth(20.0F));
		server.runCommand("summon minecraft:tnt " + (X + 0.5) + " " + GROUND + " " + (Z - HALF - 1.5) + " {fuse:1}");
		context.waitTicks(10);
		server.runOnServer(s -> {
			int stone = 0;
			for (int dx = -2; dx <= 2; dx++) {
				for (int dy = 0; dy <= 2; dy++) {
					stone += s.overworld().getBlockState(new BlockPos(X + dx, GROUND + dy, Z - HALF + 1)).is(Blocks.STONE) ? 1 : 0;
				}
			}
			log(String.format(Locale.ROOT, "TNT just outside: stone inside the wall %d of 15 left (expect 15), health %.1f (expect 20)", stone,
				player(s).getHealth()));
		});

		// 5. lava and water don't flow in
		server.runCommand("setblock " + (X + 3) + " " + GROUND + " " + (Z - HALF - 1) + " minecraft:lava");
		server.runCommand("setblock " + (X - 3) + " " + GROUND + " " + (Z - HALF - 1) + " minecraft:water");
		context.waitTicks(80);
		server.runOnServer(s -> {
			int lava = 0;
			int water = 0;
			for (BlockPos pos : BlockPos.betweenClosed(X - HALF, GROUND, Z - HALF, X + HALF, GROUND, Z + HALF)) {
				if (dome.contains(pos)) {
					lava += s.overworld().getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA) ? 1 : 0;
					water += s.overworld().getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER) ? 1 : 0;
				}
			}
			log("lava and water poured just outside, 4 s later: lava inside " + lava + ", water inside " + water + " (expect 0 and 0)");
		});
		server.runCommand("fill " + (X - 30) + " " + GROUND + " " + (Z - 30) + " " + (X + 30) + " " + (GROUND + 3) + " " + (Z - HALF - 1) + " minecraft:air");

		// 6. a piston outside can't push into it
		server.runCommand("setblock " + (X + 0) + " " + GROUND + " " + (Z + HALF + 2) + " minecraft:piston[facing=north]");
		server.runCommand("setblock " + (X + 0) + " " + GROUND + " " + (Z + HALF + 1) + " minecraft:oak_planks");
		server.runCommand("setblock " + (X + 0) + " " + GROUND + " " + (Z + HALF + 3) + " minecraft:redstone_block");
		context.waitTicks(10);
		server.runOnServer(s -> log("piston outside pushing in: planks still at " + (s.overworld().getBlockState(new BlockPos(X, GROUND, Z + HALF + 1)).is(Blocks.OAK_PLANKS)
			? "the wall (expect this)" : "moved")));

		// 7. someone not let in (a stand-in player): can't change things inside or hurt the cow; can outside
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final net.fabricmc.fabric.api.entity.FakePlayer other = net.fabricmc.fabric.api.entity.FakePlayer.get(level,
				new com.mojang.authlib.GameProfile(UUID.fromString("0d0d0d0d-0000-4000-8000-0000000ba5e0"), "Visitor"));
			other.snapTo(X + 0.5, GROUND, Z + 0.5, 0.0F, 0.0F);
			final BlockPos inside = new BlockPos(X + 1, GROUND - 1, Z + 1);
			final BlockPos outside = new BlockPos(X + HALF + 6, GROUND - 1, Z);
			log("visitor: may change a block inside " + level.mayInteract(other, inside) + " (expect false), outside " + level.mayInteract(other, outside)
				+ " (expect true), may use a bucket inside " + other.mayUseItemAt(inside.above(), net.minecraft.core.Direction.UP, new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET))
				+ " (expect false)");
			final Cow cow = net.minecraft.world.entity.EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
			cow.snapTo(X + 2.5, GROUND, Z + 2.5, 0.0F, 0.0F);
			level.addFreshEntity(cow);
			final float before = cow.getHealth();
			cow.hurtServer(level, level.damageSources().playerAttack(other), 4.0F);
			log(String.format(Locale.ROOT, "visitor hits the cow inside: health %.1f -> %.1f (expect no change)", before, cow.getHealth()));
			final ServerPlayer owner = player(s);
			log("owner: may change a block inside " + level.mayInteract(owner, inside) + " (expect true)");
			// let them in, and they may
			Bases.setFriend(s, owner.getUUID(), other.getUUID(), "Visitor", true);
			log("visitor let in: may change a block inside " + level.mayInteract(other, inside) + " (expect true)");
			Bases.setFriend(s, owner.getUUID(), other.getUUID(), "Visitor", false);
			cow.discard();
		});

		// 8. its owner builds inside as usual
		tp(server, X + 0.5, GROUND, Z + 2.6, 180.0F, 50.0F);
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.OAK_PLANKS, 4)));
		context.waitTicks(4);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
		server.runOnServer(s -> log("owner places planks inside: " + s.overworld().getBlockState(new BlockPos(X, GROUND, Z + 1)).getBlock().getName().getString()
			+ " (expect Oak Planks)"));

		// 9. the Base screen: right-click a rod with an empty hand
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		tp(server, X - HALF + 0.5, GROUND, Z + HALF - 1.5, 0.0F, 30.0F);
		context.waitTicks(4);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		context.runOnClient(client -> log("right-click a rod: screen " + (client.gui.screen() == null ? "none" : client.gui.screen().getClass().getSimpleName())
			+ " (expect BaseScreen)"));
		ActionScreenshots.snap(context, "base-3-screen");
		context.runOnClient(client -> client.gui.setScreen(null));

		// 10. at night, inside, lit up; the view up through the roof
		server.runCommand("time set 18000");
		tp(server, X + 0.5, GROUND, Z + 0.5, 180.0F, -35.0F);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "base-4-inside-night");
		server.runCommand("time set 6000");

		// 11. rods up and back: 3 left keep it (a triangle), 2 bring it down, one back raises it again
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			level.getBlockState(new BlockPos(X - HALF, GROUND, Z + HALF)).getBlock()
				.playerWillDestroy(level, new BlockPos(X - HALF, GROUND, Z + HALF), level.getBlockState(new BlockPos(X - HALF, GROUND, Z + HALF)), p);
			level.removeBlock(new BlockPos(X - HALF, GROUND, Z + HALF), false);
			log("one rod up: dome " + (Bases.get(level).domes().size() == 1 ? "still up (expect this)" : "down"));
			final BlockPos second = new BlockPos(X + HALF, GROUND, Z + HALF);
			level.getBlockState(second).getBlock().playerWillDestroy(level, second, level.getBlockState(second), p);
			level.removeBlock(second, false);
			log("two up: dome " + (Bases.get(level).domes().isEmpty() ? "down (expect this)" : "still up"));
			final long drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, dome.box,
				e -> e.getItem().is(BaseItems.ITEM) && BaseItems.rods(e.getItem()) == 1).size();
			log("  single rods dropped: " + drops + " (expect 2)");
		});
		context.waitTicks(4);
		server.runCommand("kill @e[type=item]");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final UUID set = Bases.get(level).setAt(new BlockPos(X - HALF, GROUND, Z - HALF));
			final ItemStack single = BaseItems.single(set);
			final ServerPlayer p = player(s);
			final Component why = Rods.whyNot(level, p, single, new BlockPos(X + HALF, GROUND, Z + HALF));
			log("putting one back: " + (why == null ? "allowed" : why.getString()));
			level.setBlockAndUpdate(new BlockPos(X + HALF, GROUND, Z + HALF), BaseItems.ROD.defaultBlockState());
			Rods.placed(level, p, new BlockPos(X + HALF, GROUND, Z + HALF), single);
			log("one back: dome " + (Bases.get(level).domes().size() == 1 ? "up again (expect this)" : "still down"));
		});

		// 12. the rules: too far across; your next base too near this one
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			final UUID set = Bases.get(level).setAt(new BlockPos(X - HALF, GROUND, Z - HALF));
			final ItemStack single = BaseItems.single(set);
			final Component far = Rods.whyNot(level, p, single, new BlockPos(X + 110, GROUND, Z));
			log("a rod 110 blocks off: " + (far == null ? "allowed" : far.getString()) + " (expect allowed: 256 across since 1.16.1)");
			final Component farther = Rods.whyNot(level, p, single, new BlockPos(X + 300, GROUND, Z));
			log("a rod 300 blocks off: " + (farther == null ? "allowed" : farther.getString()) + " (expect: 256 blocks across at most)");
			final ItemStack fresh = new ItemStack(BaseItems.ITEM);
			BlockPos[] spots = {new BlockPos(X + 300, GROUND, Z), new BlockPos(X + 312, GROUND, Z), new BlockPos(X + 312, GROUND, Z + 12)};
			ItemStack next = fresh;
			for (BlockPos spot : spots) {
				final UUID id = Rods.placed(level, p, spot, next);
				next = next.copy();
				next.set(BaseItems.ROD_SET, id);
			}
			final Component near = Rods.whyNot(level, p, next, new BlockPos(X + 300, GROUND, Z + 12));
			log("a second base 300 blocks away, 4th rod: " + (near == null ? "allowed" : near.getString()) + " (expect: only ... blocks away)");
		});
		// 13. (1.16.1) a rod the world turns down stays in your hand: right-click the ground 600 blocks off with one of the set
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
			BaseItems.single(Bases.get(s.overworld()).setAt(new BlockPos(X - HALF, GROUND, Z - HALF)))));
		tp(server, X + 600.5, GROUND, Z + 1.6, 180.0F, 50.0F);
		context.waitTicks(40);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		context.runOnClient(client -> log("a rod 600 blocks off, right-clicked: in your hand (your game) "
			+ (client.player.getMainHandItem().isEmpty() ? "nothing" : client.player.getMainHandItem().getHoverName().getString())
			+ " (expect Nanite Rod), the block there " + client.level.getBlockState(new BlockPos(X + 600, GROUND, Z)).getBlock().getName().getString()
			+ " (expect Air)"));
		server.runOnServer(s -> log("  the world: in hand " + (player(s).getMainHandItem().isEmpty() ? "nothing" : player(s).getMainHandItem().getHoverName().getString())
			+ ", the block there " + s.overworld().getBlockState(new BlockPos(X + 600, GROUND, Z)).getBlock().getName().getString()));
		context.runOnClient(client -> {
			final net.minecraft.network.chat.Component said = ((nanotechbody.client.mixin.HudAccessor) client.gui.hud).nanotech$getOverlayMessage();
			log("  on screen: " + (said == null ? "-" : said.getString()));
		});
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		server.runCommand("kill @e[type=item]");
	}
}
