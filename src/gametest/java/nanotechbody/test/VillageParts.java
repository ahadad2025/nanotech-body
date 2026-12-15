package nanotechbody.test;

import java.util.Locale;
import nanotechbody.base.VillageDefence;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BellBlockEntity;

/**
 * Defending a village (NANOTECH_ONLY=village): five hostile mobs killed at night near a village's bell, then dawn: the
 * bell rings, the village remembers you (trades cheaper, and the villager nearest the bell brings a gift); four aren't
 * enough, and day kills don't count.
 */
final class VillageParts {
	private VillageParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -40000;

	private static void log(final String text) {
		System.out.println("[nanotech-test] village: " + text);
	}

	/** What you carry: how many of each item. */
	private static java.util.Map<net.minecraft.world.item.Item, Integer> carried(final ServerPlayer player) {
		final java.util.Map<net.minecraft.world.item.Item, Integer> counts = new java.util.HashMap<>();
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			final net.minecraft.world.item.ItemStack stack = player.getInventory().getItem(i);
			if (!stack.isEmpty()) {
				counts.merge(stack.getItem(), stack.getCount(), Integer::sum);
			}
		}
		return counts;
	}

	/** What's new since then ("3 Bread"), empty if nothing. */
	private static java.util.List<String> gained(final java.util.Map<net.minecraft.world.item.Item, Integer> before,
		final java.util.Map<net.minecraft.world.item.Item, Integer> now) {
		final java.util.List<String> gained = new java.util.ArrayList<>();
		now.forEach((item, count) -> {
			final int more = count - before.getOrDefault(item, 0);
			if (more > 0) {
				gained.add(more + " " + new net.minecraft.world.item.ItemStack(item).getHoverName().getString());
			}
		});
		return gained;
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void kills(final ServerLevel level, final ServerPlayer player, final int count) {
		for (int i = 0; i < count; i++) {
			final Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
			zombie.snapTo(X + 6.5 + i, GROUND, 6.5, 0.0F, 0.0F);
			level.addFreshEntity(zombie);
			zombie.hurtServer(level, level.damageSources().playerAttack(player), 200.0F);
		}
	}

	static void village(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %d %.2f 0 0", X + 0.5, GROUND, 0.5));
		context.waitTicks(40);
		server.runCommand("fill " + (X - 16) + " " + GROUND + " -16 " + (X + 16) + " " + (GROUND + 8) + " 16 minecraft:air");
		server.runCommand("fill " + (X - 16) + " " + (GROUND - 3) + " -16 " + (X + 16) + " " + (GROUND - 1) + " 16 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("difficulty normal");
		final BlockPos bell = new BlockPos(X, GROUND, 0);
		server.runCommand("setblock " + bell.getX() + " " + bell.getY() + " " + bell.getZ() + " minecraft:bell[attachment=floor,facing=north]");
		server.runCommand("summon minecraft:villager " + (X + 3) + " " + GROUND + " 2 {VillagerData:{profession:\"minecraft:librarian\",level:2,type:\"minecraft:plains\"},PersistenceRequired:1b}");
		context.waitTicks(40); // (the bell's point of interest is noted)

		// 1. four kills at night aren't enough; day kills don't count
		server.runCommand("time set 18000");
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			kills(level, p, 4);
			VillageDefence.dawnForTest(s);
			final Villager villager = level.getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(bell).inflate(10)).getFirst();
			log("4 zombies killed at night, then dawn: remembered " + VillageDefence.remembers(villager, p) + " (expect false)");
		});
		server.runCommand("time set 6000");
		context.waitTicks(5);
		server.runOnServer(s -> {
			kills(s.overworld(), player(s), 6);
			VillageDefence.dawnForTest(s);
			final Villager villager = s.overworld().getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(bell).inflate(10)).getFirst();
			log("6 zombies killed by day, then dawn: remembered " + VillageDefence.remembers(villager, player(s)) + " (expect false)");
		});

		// 2. five at night: at dawn the bell rings, trades are cheaper, a gift comes
		server.runCommand("time set 18000");
		context.waitTicks(5);
		server.runOnServer(s -> kills(s.overworld(), player(s), 5));
		server.runCommand("kill @e[type=item]"); // (the zombies' drops, before dawn: only the gift counts below)
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			VillageDefence.dawnForTest(s);
			final Villager villager = level.getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(bell).inflate(10)).getFirst();
			log("5 zombies killed at night, then dawn: remembered " + VillageDefence.remembers(villager, p) + " (expect true), the bell shaking "
				+ (level.getBlockEntity(bell) instanceof BellBlockEntity ring && ring.shaking) + " (expect true)");
			villager.getOffers();
			for (MerchantOffer offer : villager.getOffers()) {
				offer.resetSpecialPriceDiff();
			}
			VillageDefence.discount(villager, p);
			MerchantOffer dearest = null;
			for (MerchantOffer offer : villager.getOffers()) {
				if (dearest == null || offer.getBaseCostA().getCount() > dearest.getBaseCostA().getCount()) {
					dearest = offer;
				}
			}
			log(dearest == null ? "the villager has no trades" : String.format(Locale.ROOT, "its dearest trade: %d %s, now %d (expect about 10%% less, at least 1 less)",
				dearest.getBaseCostA().getCount(), dearest.getBaseCostA().getHoverName().getString(), dearest.getCostA().getCount()));
			final StringBuilder all = new StringBuilder();
			for (MerchantOffer offer : villager.getOffers()) {
				all.append(offer.getBaseCostA().getCount()).append(' ').append(offer.getBaseCostA().getHoverName().getString()).append(" -> ")
					.append(offer.getCostA().getCount()).append(" for ").append(offer.getResult().getHoverName().getString()).append("; ");
			}
			log("  all its trades: " + all + "(villager level " + villager.getVillagerData().level() + ")");
		});
		// (the gift lands at your feet; from 1.12.0 drops that close come to you, so it can end up carried instead)
		final java.util.Map<net.minecraft.world.item.Item, Integer> before = new java.util.HashMap<>();
		server.runOnServer(s -> before.putAll(carried(player(s))));
		final int[] waited = {0};
		final long[] gifts = {0};
		while (waited[0] < 40 * 20 && gifts[0] == 0) {
			context.waitTicks(20);
			waited[0] += 20;
			server.runOnServer(s -> gifts[0] = s.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
				player(s).getBoundingBox().inflate(6.0)).size() + gained(before, carried(player(s))).size());
		}
		server.runOnServer(s -> {
			final java.util.List<net.minecraft.world.entity.item.ItemEntity> near = s.overworld().getEntitiesOfClass(
				net.minecraft.world.entity.item.ItemEntity.class, player(s).getBoundingBox().inflate(6.0));
			log(String.format(Locale.ROOT, "after %.0f s: things lying near you %d%s, new in your inventory %s (expect the gift, one way or the"
				+ " other, within 30 s)", waited[0] / 20.0, near.size(),
				near.isEmpty() ? "" : " (" + near.getFirst().getItem().getCount() + " " + near.getFirst().getItem().getHoverName().getString() + ")",
				gained(before, carried(player(s)))));
		});
		ActionScreenshots.snap(context, "village-1-gift");
		server.runCommand("time set 6000");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("setblock " + bell.getX() + " " + bell.getY() + " " + bell.getZ() + " minecraft:air");
	}
}
