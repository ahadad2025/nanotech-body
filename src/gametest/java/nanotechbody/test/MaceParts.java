package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * A mace inside makes the superhero landing a real smash (NANOTECH_ONLY=macesmash, 1.8.0): the mace's damage for the
 * fall, less toward the edge, over an area that grows with the fall; pets, villagers and armor stands spared, other
 * mobs hit (not just monsters); the mace worn; a crater of the soft ground, lumps thrown out to land in a ring, the rest
 * dropped; stone and a chest left alone; and no crater where the world keeps its ground whole.
 */
final class MaceParts {
	private MaceParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -26400;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] macesmash: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static <T extends LivingEntity> T spawn(final ServerLevel level, final EntityType<T> type, final double x, final double z, final String tag) {
		final T mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.setPos(x, GROUND, z);
		if (mob instanceof net.minecraft.world.entity.Mob m) {
			m.setNoAi(true);
		}
		mob.addTag(tag);
		level.addFreshEntity(mob);
		return mob;
	}

	private static String health(final ServerLevel level, final String tag) {
		final List<Entity> found = level.getEntities((Entity) null, new AABB(X - 30, GROUND - 5, -30, X + 30, GROUND + 30, 30),
			e -> e.entityTags().contains(tag));
		if (found.isEmpty() || !(found.getFirst() instanceof LivingEntity living)) {
			return "gone";
		}
		return living.isAlive() ? String.format(Locale.ROOT, "%.1f of %.0f", living.getHealth(), living.getMaxHealth()) : "dead";
	}

	/** A field: stone, two layers of dirt, grass on top with some flowers and grass growing; a stone patch; a chest. */
	private static void field(final TestServerContext server, final int x) {
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 5) + " -16 " + (x + 16) + " " + (GROUND + 20) + " 16 minecraft:air");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 5) + " -16 " + (x + 16) + " " + (GROUND - 4) + " 16 minecraft:stone");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 3) + " -16 " + (x + 16) + " " + (GROUND - 2) + " 16 minecraft:dirt");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 1) + " -16 " + (x + 16) + " " + (GROUND - 1) + " 16 minecraft:grass_block");
		server.runCommand("fill " + (x - 4) + " " + (GROUND - 1) + " -5 " + (x - 2) + " " + (GROUND - 1) + " -4 minecraft:stone");
		server.runCommand("fill " + (x + 1) + " " + GROUND + " 1 " + (x + 3) + " " + GROUND + " 3 minecraft:short_grass");
		server.runCommand("setblock " + (x - 1) + " " + GROUND + " -1 minecraft:poppy");
		server.runCommand("setblock " + (x + 2) + " " + GROUND + " -2 minecraft:chest");
		server.runCommand("fill " + (x - 2) + " " + GROUND + " 2 " + (x - 2) + " " + (GROUND + 1) + " 3 minecraft:oak_planks");
		server.runCommand("setblock " + (x + 1) + " " + (GROUND - 1) + " -3 minecraft:farmland");
		server.runCommand("setblock " + (x + 1) + " " + GROUND + " -3 minecraft:wheat[age=7]");
	}

	private static int soft(final ServerLevel level, final int x) {
		int count = 0;
		for (int dx = -7; dx <= 7; dx++) {
			for (int dz = -7; dz <= 7; dz++) {
				for (int dy = -3; dy <= -1; dy++) {
					final var state = level.getBlockState(new BlockPos(x + dx, GROUND + dy, dz));
					count += state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT) ? 1 : 0;
				}
			}
		}
		return count;
	}

	static void mace(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 30");
		context.waitTicks(40);
		field(server, X);
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("nanoworld craters on");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			nanotechbody.form.SuitEnchants.set(p, net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY);
			Inside.set(p, Inside.EMPTY.with(InsideKind.MACE, new ItemStack(Items.MACE)));
		});
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 30");
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerLevel level = player(s).level();
			spawn(level, EntityTypes.ZOMBIE, CX, 2.5, "near");
			spawn(level, EntityTypes.ZOMBIE, CX, 6.5, "middle");
			spawn(level, EntityTypes.ZOMBIE, CX, 12.5, "far");
			spawn(level, EntityTypes.COW, CX + 3.0, 0.5, "cow");
			spawn(level, EntityTypes.VILLAGER, CX - 3.0, 0.5, "villager");
			final var wolf = spawn(level, EntityTypes.WOLF, CX, -2.5, "wolf");
			wolf.tame(player(s));
			spawn(level, EntityTypes.ARMOR_STAND, CX + 2.0, -1.5, "stand");
			spawn(level, EntityTypes.IRON_GOLEM, CX - 3.0, 3.5, "golem").setPlayerCreated(true);
			spawn(level, EntityTypes.SNOW_GOLEM, CX + 3.0, 3.5, "snowman");
			log("before: soft ground around " + soft(level, X));
		});
		server.runCommand("effect give @e[type=zombie] minecraft:fire_resistance 600 0 true"); // (it's daytime: no burning in the sun)
		context.waitTicks(10);

		// 1. the smash: a 20-block fall, held crouch
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ServerLevel level = p.level();
			p.setShiftKeyDown(true);
			NanoServer.onLanding(p, 20.0);
			p.setShiftKeyDown(false);
			log("a mace smash from 20 blocks: the zombie 2 blocks off " + health(level, "near") + " (expect dead), 6 off " + health(level, "middle")
				+ " (expect hurt badly), 12 off " + health(level, "far") + " (expect untouched: the reach is 8)");
			log("  the cow " + health(level, "cow") + " (expect hurt: the smash isn't just for monsters), the villager " + health(level, "villager")
				+ " (expect untouched), your wolf " + health(level, "wolf") + " (expect untouched), the armor stand " + health(level, "stand")
				+ ", the iron golem you made " + health(level, "golem") + ", the snow golem " + health(level, "snowman") + " (expect both untouched)");
			log("  the mace inside worn " + Inside.of(p).get(InsideKind.MACE).getDamageValue() + " (expect 1)");
			log("  the ground: soft blocks around " + soft(level, X) + "; lumps flying " + level.getEntitiesOfClass(FallingBlockEntity.class,
				new AABB(p.blockPosition()).inflate(20.0)).size() + "; drops " + level.getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(20.0)).size()
				+ "; the chest " + level.getBlockState(new BlockPos(X + 2, GROUND, -2)).getBlock().getName().getString() + " (expect Chest), the stone patch "
				+ level.getBlockState(new BlockPos(X - 3, GROUND - 1, -4)).getBlock().getName().getString() + " (expect Stone)");
			log("  under the chest " + level.getBlockState(new BlockPos(X + 2, GROUND - 1, -2)).getBlock().getName().getString()
				+ ", under the plank wall " + level.getBlockState(new BlockPos(X - 2, GROUND - 1, 2)).getBlock().getName().getString()
				+ ", the wheat " + level.getBlockState(new BlockPos(X + 1, GROUND, -3)).getBlock().getName().getString() + " on "
				+ level.getBlockState(new BlockPos(X + 1, GROUND - 1, -3)).getBlock().getName().getString()
				+ " (expect all still there: nothing that stays is left floating)");
		});
		context.waitTicks(6);
		ActionScreenshots.snap(context, "macesmash-thrown");
		context.waitTicks(60);
		server.runOnServer(s -> {
			final ServerLevel level = player(s).level();
			int ring = 0;
			for (int dx = -14; dx <= 14; dx++) {
				for (int dz = -14; dz <= 14; dz++) {
					final double d = Math.sqrt(dx * dx + dz * dz);
					if (d > 3.5 && (level.getBlockState(new BlockPos(X + dx, GROUND, dz)).is(Blocks.DIRT)
						|| level.getBlockState(new BlockPos(X + dx, GROUND, dz)).is(Blocks.GRASS_BLOCK))) {
						ring++;
					}
				}
			}
			log("three seconds on: lumps landed on the ground around the crater " + ring + " (a ring); still flying "
				+ level.getEntitiesOfClass(FallingBlockEntity.class, new AABB(player(s).blockPosition()).inflate(30.0)).size());
		});
		server.runCommand("tp @a " + CX + " " + (GROUND + 12) + " -12 0 50");
		context.waitTicks(10);
		ActionScreenshots.snap(context, "macesmash-crater");

		// 2. where the world keeps its ground whole: the smash still hits, the ground stays
		server.runCommand("nanoworld craters off");
		server.runCommand("kill @e[type=!player]");
		field(server, X);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 30");
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ServerLevel level = p.level();
			spawn(level, EntityTypes.ZOMBIE, CX, 3.5, "near2");
			final int before = soft(level, X);
			p.setShiftKeyDown(true);
			NanoServer.onLanding(p, 20.0);
			p.setShiftKeyDown(false);
			log("with craters off: the zombie " + health(level, "near2") + " (expect dead); the soft ground " + before + " -> " + soft(level, X)
				+ " (expect no change)");
		});

		// 3. without a mace: the plain landing (monsters only, no crater)
		server.runCommand("nanoworld craters on");
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ServerLevel level = p.level();
			Inside.set(p, Inside.EMPTY);
			spawn(level, EntityTypes.COW, CX + 2.0, 0.5, "cow2");
			spawn(level, EntityTypes.ZOMBIE, CX, 2.5, "near3");
			final int before = soft(level, X);
			p.setShiftKeyDown(true);
			NanoServer.onLanding(p, 20.0);
			p.setShiftKeyDown(false);
			log("no mace: the zombie " + health(level, "near3") + " (expect hurt, not by as much), the cow " + health(level, "cow2")
				+ " (expect untouched: the plain landing only hurts monsters); the soft ground " + before + " -> " + soft(level, X) + " (expect no change)");
		});
		server.runCommand("kill @e[type=!player]");
		server.runCommand("nanoworld costs off");
		server.runCommand("effect clear @a");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(5);
	}
}
