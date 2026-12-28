package nanotechbody.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.LatticeBlock;
import nanotechbody.bloom.LatticeColor;
import nanotechbody.bloom.LatticePart;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.lost.Echo;
import nanotechbody.lost.Lost;
import nanotechbody.seed.SeedData;
import nanotechbody.server.NanoServer;
import nanotechbody.server.SwarmShotServer;
import nanotechbody.world.WiredStronghold;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 1.33.0's last news: masks133 (the suit on loose cubes), shot133 (the swarm shot far off, at crystals and at what flies at
 * you, between bars), echo133 (three Echoes), intake133 (lattice takes a part in), gate133 (lattice holds a portal open),
 * trail133 (the trail's places), hold133 (a stronghold with nanites in its walls), audit133 (every mixin fits its class).
 */
final class V133Parts {
	private V133Parts() {
	}

	private static final int X = -133000;
	private static final int GROUND = ActionScreenshots.GROUND;
	private static int bad;

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static void check(final String part, final String what, final boolean ok) {
		if (!ok) {
			bad++;
		}
		log(part, (ok ? "ok     " : "FAILED ") + what);
	}

	private static ServerPlayer player(final MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static void setup(final ClientGameTestContext context, final TestServerContext server, final int x, final int far, final String mode) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", x + 0.5, GROUND));
		context.waitTicks(30);
		server.runOnServer(s -> {
			final List<Entity> all = new ArrayList<>();
			s.overworld().getAllEntities().forEach(all::add);
			all.stream().filter(e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
			SwarmShotServer.clear();
		});
		server.runCommand("fill " + (x - 14) + " " + GROUND + " -14 " + (x + 14) + " " + (GROUND + 16) + " " + Math.min(40, far) + " minecraft:air");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		server.runCommand("gamemode " + mode + " @a");
		server.runCommand("time set noon");
		server.runCommand("gamerule advance_time false");
		server.runCommand("nanoworld costs on");
		server.runCommand("gamerule spawn_mobs false");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL)
				.withSuited(false).withChill(0L));
			p.getFoodData().setFoodLevel(20);
			p.setHealth(20.0F);
			NanoAttachments.setEnergy(p, EnergyRules.MAX);
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.options.renderDistance().set(14);
			client.options.simulationDistance().set(12);
			client.options.fov().set(70);
			client.options.broadcastOptions(); // (the world hears how far you see: it shows you nothing beyond that)
		});
		FixedCamera.active = false;
		context.waitTicks(10);
	}

	private static void look(final ClientGameTestContext context, final TestServerContext server, final Vec3 at) {
		server.runOnServer(s -> player(s).lookAt(EntityAnchorArgument.Anchor.EYES, at));
		context.waitTicks(2);
		context.runOnClient(client -> client.player.lookAt(EntityAnchorArgument.Anchor.EYES, at));
		context.waitTicks(2);
	}

	/** Every mixin of ours put onto its class now, also of classes this run never uses: one that doesn't fit throws here. */
	static void audit() {
		org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit();
		log("audit133", "ok     every mixin fits");
	}

	// ------------------------------------------------------------------ the suit on loose cubes

	static void masks(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "masks133";
		final int x = X;
		setup(context, server, x, 14, "survival");
		server.runCommand("fill " + (x - 8) + " " + GROUND + " 3 " + (x - 4) + " " + (GROUND + 2) + " 3 minecraft:sandstone");
		server.runCommand("fill " + (x + 4) + " " + GROUND + " 3 " + (x + 8) + " " + (GROUND + 2) + " 3 minecraft:iron_bars");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		for (int style = 0; style < 4; style++) {
			final int st = style;
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				p.setAttached(NanoAttachments.LOOKS, nanotechbody.form.Looks.withStyle(0, st));
				NanoServer.setForm(p, NanoAttachments.get(p).withSuited(true));
			});
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", x + 0.5, GROUND));
			FixedCamera.set(x + 0.5 + 0.55, GROUND + 1.55, 0.5 + 1.9, 163.0F, 6.0F);
			context.waitTicks(60);
			ActionScreenshots.snap(context, "masks133-" + style + "-rest");
			server.runCommand("damage @p 1 minecraft:cactus");
			context.waitTicks(3);
			ActionScreenshots.snap(context, "masks133-" + style + "-hit");
			context.waitTicks(3);
			ActionScreenshots.snap(context, "masks133-" + style + "-hit2");
			context.waitTicks(40);
		}
		server.runOnServer(s -> player(s).setAttached(NanoAttachments.LOOKS, 0));
		context.waitTicks(20);
		// a landing
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", x + 0.5, GROUND + 9));
		context.waitTicks(8);
		for (int t = 0; t < 60 && !context.computeOnClient(client -> client.player.onGround()); t++) {
			context.waitTick();
		}
		for (int k = 0; k < 3; k++) {
			context.waitTicks(2);
			ActionScreenshots.snap(context, "masks133-landed-" + k);
		}
		context.waitTicks(40);
		// through a block with your own nanites in it, and through bars
		server.runOnServer(s -> {
			for (int dx = -8; dx <= -4; dx++) {
				for (int y = 0; y < 3; y++) {
					SeedData.of(s.overworld()).put(s.overworld(), new BlockPos(x + dx, GROUND + y, 3).asLong(), new SeedData.Seed(player(s).getUUID(), false, Optional.empty()));
				}
			}
		});
		for (int which = 0; which < 2; which++) {
			final double px = which == 0 ? x - 5.5 : x + 6.5;
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 1.5 0 0", px, GROUND));
			FixedCamera.set(px + 1.2, GROUND + 1.55, 5.6, 163.0F, 5.0F);
			context.waitTicks(25);
			context.getInput().holdKey(options -> options.keyUp);
			for (int k = 0; k < 11; k++) {
				context.waitTicks(1);
				ActionScreenshots.snap(context, "masks133-" + (which == 0 ? "seeded" : "bars") + "-" + String.format("%02d", k));
			}
			context.getInput().releaseKey(options -> options.keyUp);
			context.waitTicks(20);
			log(part, "z after " + (which == 0 ? "the block: " : "the bars: ") + server.computeOnServer(s -> String.format(Locale.ROOT, "%.2f", player(s).getZ())));
		}
		FixedCamera.active = false;
		server.runOnServer(s -> NanoServer.setForm(player(s), NanoAttachments.get(player(s)).withSuited(false)));
	}

	// ------------------------------------------------------------------ the swarm shot

	private static Entity put(final ServerLevel level, final String type, final Vec3 at, final String nbt) {
		final String tag = "t" + type.replace("minecraft:", "");
		level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput(),
			String.format(Locale.ROOT, "summon %s %.2f %.2f %.2f {Tags:[\"%s\"]%s}", type, at.x, at.y, at.z, tag, nbt.isEmpty() ? "" : "," + nbt));
		return level.getEntities((Entity) null, AABB.ofSize(at, 6, 6, 6), e -> e.entityTags().contains(tag)).stream().findFirst().orElse(null);
	}

	/** A punch at this spot; what the shot did in the next while: gone, hurt or nothing, and after how long. */
	private static String punch(final ClientGameTestContext context, final TestServerContext server, final Entity at, final Vec3 aim, final int wait) {
		look(context, server, aim);
		final float was = server.computeOnServer(s -> at instanceof LivingEntity l ? l.getHealth() : 0.0F);
		final float energy = server.computeOnServer(s -> NanoAttachments.energy(player(s)));
		context.getInput().pressKey(options -> options.keyAttack);
		for (int t = 1; t <= wait; t++) {
			context.waitTick();
			final String how = server.computeOnServer(s -> at.isRemoved() ? "gone" : at instanceof LivingEntity l && l.getHealth() < was - 0.01F ? "hurt" : "");
			if (!how.isEmpty()) {
				return how + " after " + t;
			}
		}
		return "nothing (" + server.computeOnServer(s -> SwarmShotServer.describe() + String.format(Locale.ROOT, ", energy %.1f of %.1f", NanoAttachments.energy(player(s)), energy)) + ")";
	}

	static void shot(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "shot133";
		final int x = X + 400;
		setup(context, server, x, 40, "survival");
		server.runCommand("forceload add " + (x - 8) + " 0 " + (x + 8) + " 190");
		context.waitTicks(100);
		final Entity[] e = new Entity[1];
		// a crystal on a tower, 80 blocks off; one in a cage of bars; behind a wall; beside it
		server.runOnServer(s -> {
			for (int y = 0; y < 12; y++) {
				s.overworld().setBlockAndUpdate(new BlockPos(x, GROUND + y, 80), Blocks.OBSIDIAN.defaultBlockState());
			}
			e[0] = put(s.overworld(), "minecraft:end_crystal", new Vec3(x + 0.5, GROUND + 12, 80.5), "ShowBottom:0b");
		});
		context.waitTicks(25);
		Vec3 at = new Vec3(x + 0.5, GROUND + 13, 80.5);
		look(context, server, at);
		check(part, "the mark shows a crystal 80 blocks off: " + context.computeOnClient(client -> nanotechbody.client.look.AimMark.describe()),
			"near".equals(context.computeOnClient(client -> nanotechbody.client.look.AimMark.describe())));
		context.runOnClient(client -> client.options.fov().set(30));
		context.waitTicks(2);
		ActionScreenshots.snap(context, "shot133-crystal");
		context.runOnClient(client -> client.options.fov().set(70));
		String how = punch(context, server, e[0], at, 90);
		check(part, "a crystal 80 blocks off, up a tower: " + how, how.startsWith("gone"));
		context.waitTicks(80);
		server.runCommand("fill " + x + " " + GROUND + " 80 " + x + " " + (GROUND + 12) + " 80 minecraft:air");
		server.runOnServer(s -> {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					for (int y = 0; y < 3; y++) {
						if (dx != 0 || dz != 0) {
							s.overworld().setBlockAndUpdate(new BlockPos(x + dx * 2, GROUND + y, 40 + dz * 2), Blocks.IRON_BARS.defaultBlockState());
						}
					}
				}
			}
			for (int k = -2; k <= 2; k++) {
				for (int y = 0; y < 3; y++) {
					s.overworld().setBlockAndUpdate(new BlockPos(x + k, GROUND + y, 38), Block.updateFromNeighbourShapes(Blocks.IRON_BARS.defaultBlockState(), s.overworld(), new BlockPos(x + k, GROUND + y, 38)));
				}
			}
			e[0] = put(s.overworld(), "minecraft:end_crystal", new Vec3(x + 0.5, GROUND, 40.5), "ShowBottom:0b");
		});
		context.waitTicks(25);
		how = punch(context, server, e[0], new Vec3(x + 0.5, GROUND + 1, 40.5), 60);
		check(part, "a crystal in a cage of bars: " + how, how.startsWith("gone"));
		context.waitTicks(60);
		server.runCommand("fill " + (x - 6) + " " + GROUND + " 30 " + (x + 6) + " " + (GROUND + 8) + " 46 minecraft:air");
		server.runOnServer(s -> e[0] = put(s.overworld(), "minecraft:end_crystal", new Vec3(x + 0.5, GROUND, 40.5), "ShowBottom:0b"));
		server.runCommand("fill " + (x - 4) + " " + GROUND + " 30 " + (x + 4) + " " + (GROUND + 5) + " 30 minecraft:stone");
		context.waitTicks(25);
		how = punch(context, server, e[0], new Vec3(x + 0.5, GROUND + 1, 40.5), 50);
		check(part, "a crystal behind a wall: " + how, how.startsWith("nothing"));
		server.runCommand("fill " + (x - 4) + " " + GROUND + " 30 " + (x + 4) + " " + (GROUND + 5) + " 30 minecraft:air");
		context.waitTicks(10);
		how = punch(context, server, e[0], new Vec3(x + 6.5, GROUND + 1, 40.5), 50);
		check(part, "aimed 6 blocks beside it: " + how, how.startsWith("nothing"));
		server.runOnServer(s -> e[0].discard());
		// far mobs
		for (int far : new int[] {60, 120}) {
			server.runOnServer(s -> e[0] = put(s.overworld(), "minecraft:husk", new Vec3(x + 0.5, GROUND, far + 0.5), "NoAI:1b,PersistenceRequired:1b"));
			context.waitTicks(30);
			how = punch(context, server, e[0], new Vec3(x + 0.5, GROUND + 1, far + 0.5), 130);
			check(part, "a husk " + far + " blocks off: " + how, how.startsWith("hurt"));
			context.waitTicks(100);
			server.runOnServer(s -> e[0].discard());
		}
		// a shulker's bullets: each is shot down before it gets here
		server.runOnServer(s -> {
			NanoAttachments.setEnergy(player(s), EnergyRules.MAX);
			e[0] = put(s.overworld(), "minecraft:husk", new Vec3(x + 0.5, GROUND, 24.5), "NoAI:1b,PersistenceRequired:1b");
		});
		int shotDown = 0;
		for (int k = 0; k < 5; k++) {
			final Entity[] bullet = new Entity[1];
			server.runOnServer(s -> {
				NanoAttachments.setEnergy(player(s), EnergyRules.MAX);
				final net.minecraft.world.entity.projectile.ShulkerBullet b = new net.minecraft.world.entity.projectile.ShulkerBullet(s.overworld(),
					(LivingEntity) e[0], player(s), Direction.Axis.Z);
				b.setPos(x + 0.5, GROUND + 1.2, 15.5);
				s.overworld().addFreshEntity(b);
				bullet[0] = b;
			});
			context.waitTicks(3);
			final Vec3 there = server.computeOnServer(s -> bullet[0].getBoundingBox().getCenter());
			look(context, server, there);
			if (k == 0) {
				ActionScreenshots.snap(context, "shot133-bullet");
			}
			final float hp = server.computeOnServer(s -> player(s).getHealth());
			context.getInput().pressKey(options -> options.keyAttack);
			for (int t = 0; t < 30 && !server.computeOnServer(s -> bullet[0].isRemoved()); t++) {
				context.waitTick();
			}
			final boolean ok = server.computeOnServer(s -> bullet[0].isRemoved() && player(s).getHealth() >= hp && !player(s).hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION));
			shotDown += ok ? 1 : 0;
			context.waitTicks(30);
		}
		check(part, shotDown + " of 5 shulker bullets shot down, with a husk standing behind them", shotDown == 5);
		// Test Fireball
		server.runOnServer(s -> {
			NanoAttachments.setEnergy(player(s), EnergyRules.MAX);
			e[0].discard();
			e[0] = put(s.overworld(), "minecraft:fireball", new Vec3(x + 0.5, GROUND + 1.6, 30.5), "Motion:[0.0,0.0,-0.4],acceleration_power:0.0d");
		});
		context.waitTicks(2);
		look(context, server, server.computeOnServer(s -> e[0].getBoundingBox().getCenter()));
		context.getInput().pressKey(options -> options.keyAttack);
		double vz = -1;
		for (int t = 0; t < 30 && vz <= 0; t++) {
			context.waitTick();
			vz = server.computeOnServer(s -> e[0].isRemoved() ? -9.0 : e[0].getDeltaMovement().z);
		}
		check(part, String.format(Locale.ROOT, "a fireball turned round: it flies at %.2f now", vz), vz > 0);
		server.runCommand("kill @e[type=minecraft:fireball]");
		server.runCommand("forceload remove all");
	}

	// ------------------------------------------------------------------ three Echoes

	static void echo(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "echo133";
		final int x = X + 800;
		setup(context, server, x, 14, "survival");
		server.runCommand("effect give @a minecraft:resistance infinite 4 true");
		context.waitTicks(90);
		final Echo[] one = new Echo[1];
		server.runOnServer(s -> {
			one[0] = Lost.ECHO.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.EVENT);
			one[0].snapTo(x + 0.5, GROUND, 6.5, 0.0F, 0.0F);
			s.overworld().addFreshEntity(one[0]);
		});
		context.waitTicks(50);
		FixedCamera.set(x + 8.5, GROUND + 5.5, 6.5, 90.0F, 28.0F);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		check(part, "its life: " + server.computeOnServer(s -> one[0].getHealth()), server.computeOnServer(s -> one[0].getHealth() == 120.0F));
		final List<String> health = new ArrayList<>();
		final int[] came = new int[3];
		for (int k = 0; k < 40 && server.computeOnServer(s -> one[0].isAlive()); k++) {
			final int hit = k;
			// (walking round it meanwhile, so each of them is somewhere of its own)
			server.runOnServer(s -> {
				final double a = hit * 0.35;
				player(s).teleportTo(s.overworld(), x + 0.5 + Math.sin(a) * 5.0, GROUND, 6.5 - Math.cos(a) * 5.0, java.util.Set.of(), (float) Math.toDegrees(a), 0.0F, true);
			});
			context.waitTicks(12);
			server.runOnServer(s -> {
				final int before = one[0].others().size();
				final float was = one[0].getHealth();
				one[0].hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 50.0F);
				health.add(String.format(Locale.ROOT, "%.0f", one[0].getHealth()));
				if (one[0].others().size() > before) {
					came[one[0].others().size()] = Math.round(one[0].getHealth());
				}
			});
			if (k == 14 || k == 24) {
				final String where = server.computeOnServer(s -> {
					final StringBuilder b = new StringBuilder("you " + at(player(s)) + ", first " + at(one[0]));
					one[0].others().forEach(o -> b.append(", then ").append(at(o)));
					return b.toString();
				});
				log(part, where);
				ActionScreenshots.snap(context, "echo133-" + k);
			}
		}
		log(part, "its life after each blow of 50: " + String.join(" ", health));
		check(part, "a second one came at " + came[1] + ", a third at " + came[2] + " of 120", came[1] <= 80 && came[1] > 60 && came[2] <= 40 && came[2] > 20);
		context.waitTicks(30);
		check(part, "all gone with the first", server.computeOnServer(s -> s.overworld().getEntities((Entity) null, new AABB(x - 20, GROUND - 5, -20, x + 20, GROUND + 20, 30),
			q -> q instanceof Echo && q.isAlive()).isEmpty()));
		// the third one does what you do as you do it
		server.runOnServer(s -> {
			one[0] = Lost.ECHO.create(s.overworld(), net.minecraft.world.entity.EntitySpawnReason.EVENT);
			one[0].snapTo(x + 0.5, GROUND, 6.5, 0.0F, 0.0F);
			s.overworld().addFreshEntity(one[0]);
			player(s).teleportTo(s.overworld(), x + 2.5, GROUND, 2.5, java.util.Set.of(), 0.0F, 0.0F, true);
		});
		context.waitTicks(45);
		for (int k = 0; k < 9; k++) {
			context.waitTicks(k == 4 ? 45 : 12);
			server.runOnServer(s -> one[0].hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 50.0F));
		}
		context.waitTicks(90);
		final double[][] z = new double[4][41];
		for (int t = 0; t <= 40; t++) {
			final int n = t;
			server.runOnServer(s -> {
				player(s).teleportTo(s.overworld(), x + 2.5, GROUND, 2.5 + n * 0.05, java.util.Set.of(), 0.0F, 0.0F, true);
			});
			context.waitTick();
			server.runOnServer(s -> {
				z[3][n] = player(s).getZ();
				z[0][n] = 13.0 - one[0].getZ();
				for (int o = 0; o < Math.min(2, one[0].others().size()); o++) {
					z[1 + o][n] = o == 0 ? one[0].others().get(o).getZ() : 13.0 - one[0].others().get(o).getZ();
				}
			});
		}
		log(part, String.format(Locale.ROOT, "two seconds on from standing still at 2.5: you %.2f; the first %.2f, the second %.2f, the third %.2f (each mirrored back)",
			z[3][40], z[0][40], z[1][40], z[2][40]));
		check(part, "the third is right with you, the second two seconds behind", Math.abs(z[2][40] - z[3][40]) < 0.16 && Math.abs(z[1][40] - 2.5) < 0.16 && Math.abs(z[0][40] - 2.5) < 0.01);
		server.runCommand("effect clear @a");
		FixedCamera.active = false;
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runOnServer(s -> {
			new ArrayList<>(one[0].others()).forEach(Entity::discard);
			one[0].discard();
		});
	}

	private static String at(final Entity e) {
		return String.format(Locale.ROOT, "%.1f %.1f", e.getX() - Math.floor(e.getX() / 100) * 100, e.getZ());
	}

	// ------------------------------------------------------------------ lattice takes a part in

	static void intake(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "intake133";
		final int x = X + 1200;
		setup(context, server, x, 14, "creative");
		final String[] items = {"repeater", "comparator", "redstone_torch", "observer", "copper_bulb", "waxed_oxidized_copper_bulb"};
		final int start = context.computeOnClient(client -> nanotechbody.client.seed.LatticeTakeIn.finished);
		for (int k = 0; k < items.length; k++) {
			final int n = k;
			final BlockPos at = new BlockPos(x - 6 + k * 2, GROUND + 1, 4);
			server.runOnServer(s -> s.overworld().setBlockAndUpdate(at, Bloom.LATTICE.defaultBlockState().setValue(LatticeBlock.COLOR,
				n == 3 ? LatticeColor.values()[2] : LatticeColor.NONE)));
			server.runCommand("item replace entity @a weapon.mainhand with minecraft:" + items[k]);
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 2.5 0 5", at.getX() + 0.5, GROUND));
			context.waitTicks(12);
			look(context, server, Vec3.atCenterOf(at));
			FixedCamera.set(at.getX() + 0.5 + 1.9, GROUND + 2.35, 2.4, 52.0F, 26.0F);
			context.waitTicks(4);
			context.getInput().pressKey(options -> options.keyUse);
			final List<String> seen = new ArrayList<>();
			for (int t = 0; t < 21; t++) {
				context.waitTick();
				if (k < 2 || t % 5 == 2 || t == 20) {
					ActionScreenshots.snap(context, String.format("intake133-%d-%02d", k, t));
				}
				seen.add(context.computeOnClient(client -> client.level.getBlockState(at).getBlock() instanceof LatticePart ? "P" : "l"));
			}
			final String there = server.computeOnServer(s -> s.overworld().getBlockState(at).toString().replace("Block{nanotechbody:", "").replace("}", ""));
			log(part, items[k] + ": your game shows " + String.join("", seen) + "; the world has " + there);
			check(part, items[k] + " is in, and shows in the end", there.startsWith("lattice_") && seen.get(20).equals("P") && seen.get(k < 2 ? 3 : 8).equals("l")); // (a picture every tick takes its time)
		}
		check(part, (context.computeOnClient(client -> nanotechbody.client.seed.LatticeTakeIn.finished) - start) + " of " + items.length + " taken in from start to end",
			context.computeOnClient(client -> nanotechbody.client.seed.LatticeTakeIn.finished) - start == items.length);
		// all of them together, close, from two sides
		FixedCamera.set(x - 1.0, GROUND + 2.0, 0.6, 0.0F, 9.0F);
		context.waitTicks(3);
		ActionScreenshots.snap(context, "intake133-all");
		FixedCamera.set(x - 5.5 + 0.1, GROUND + 2.6, 3.0, 0.0F, 38.0F);
		context.waitTicks(3);
		ActionScreenshots.snap(context, "intake133-close");
		FixedCamera.set(x - 3.5 + 0.1, GROUND + 1.9, 2.8, 0.0F, 14.0F);
		context.waitTicks(3);
		ActionScreenshots.snap(context, "intake133-close2");
		// from above and from below
		for (int up = 0; up < 2; up++) {
			final BlockPos at = new BlockPos(x + 9, GROUND + (up == 0 ? 0 : 3), 4);
			server.runOnServer(s -> s.overworld().setBlockAndUpdate(at, Bloom.LATTICE.defaultBlockState()));
			server.runCommand("item replace entity @a weapon.mainhand with minecraft:repeater");
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 %d", at.getX() + 0.5, GROUND + (up == 0 ? 1 : 0), 4.5, up == 0 ? 90 : -90));
			context.waitTicks(12);
			look(context, server, Vec3.atCenterOf(at));
			FixedCamera.set(at.getX() + 0.5 + 2.6, GROUND + 2.2, 2.4, 51.0F, up == 0 ? 25.0F : -8.0F);
			context.waitTicks(4);
			context.getInput().pressKey(options -> options.keyUse);
			for (int t = 0; t < 20; t++) {
				context.waitTick();
				if (t % 4 == 1 || t == 19) {
					ActionScreenshots.snap(context, String.format("intake133-%s-%02d", up == 0 ? "down" : "up", t));
				}
			}
			log(part, "from " + (up == 0 ? "above: " : "below: ") + server.computeOnServer(s -> s.overworld().getBlockState(at).toString()));
			server.runOnServer(s -> s.overworld().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()));
		}
		// broken on its way in: nothing's left of it
		final BlockPos at = new BlockPos(x + 9, GROUND + 1, 8);
		server.runOnServer(s -> s.overworld().setBlockAndUpdate(at, Bloom.LATTICE.defaultBlockState()));
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 6.5 0 5", at.getX() + 0.5, GROUND));
		context.waitTicks(12);
		look(context, server, Vec3.atCenterOf(at));
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(6);
		server.runOnServer(s -> s.overworld().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState()));
		context.waitTicks(30);
		check(part, "broken on its way in: air stays air", context.computeOnClient(client -> client.level.getBlockState(at).isAir()));
		FixedCamera.active = false;
	}

	// ------------------------------------------------------------------ lattice holds a portal open

	static void gate(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "gate133";
		final int x = X + 1600;
		setup(context, server, x, 14, "creative");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -3.5 0 0", x + 6.5, GROUND));
		final BlockPos lever = new BlockPos(x - 3, GROUND + 1, 6);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (int dx = -1; dx <= 2; dx++) {
				for (int y = 0; y < 5; y++) {
					if (dx == -1 || dx == 2 || y == 0 || y == 4) {
						// (three pieces missing: lattice there)
						final boolean gap = dx == -1 && (y == 1 || y == 2) || dx == 2 && y == 3;
						level.setBlockAndUpdate(new BlockPos(x + dx, GROUND + y, 6), gap && dx == -1 ? Bloom.LATTICE.defaultBlockState()
							: gap ? Bloom.LATTICE.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState());
					}
				}
			}
			// the other side's piece hangs on the same line, over the top
			for (int[] to : new int[][] {{-2, 2}, {-2, 3}, {-2, 4}, {-2, 5}, {-1, 5}, {0, 5}, {1, 5}, {2, 5}, {3, 5}, {3, 4}, {3, 3}, {-2, 1}}) {
				level.setBlockAndUpdate(new BlockPos(x + to[0], GROUND + to[1], 6), Bloom.LATTICE.defaultBlockState());
			}
			level.setBlockAndUpdate(lever.below(), Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
		});
		FixedCamera.set(x + 1.0, GROUND + 2.6, -0.2, 0.0F, 2.0F);
		context.waitTicks(20);
		check(part, "no signal: no portal", server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(x, GROUND + 1, 6)).isAir()));
		lever(server, lever, true);
		context.waitTicks(10);
		check(part, "lever on: the portal opens", server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(x, GROUND + 1, 6)).is(Blocks.NETHER_PORTAL)));
		context.waitTicks(10);
		ActionScreenshots.snap(context, "gate133-on");
		check(part, "Stand-in earned", server.computeOnServer(s -> player(s).getAdvancements().getOrStartProgress(s.getAdvancements().get(
			net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", "nanotech/stand_in"))).isDone()));
		lever(server, lever, false);
		context.waitTicks(10);
		check(part, "lever off: it shuts", server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(x, GROUND + 1, 6)).isAir()));
		ActionScreenshots.snap(context, "gate133-off");
		// charged by a punch (or lightning)
		server.runOnServer(s -> LatticeBlock.charge(s.overworld(), new BlockPos(x - 1, GROUND + 1, 6)));
		context.waitTicks(10);
		check(part, "charged: open again", server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(x, GROUND + 1, 6)).is(Blocks.NETHER_PORTAL)));
		// a window of nothing but lattice stays a window
		server.runOnServer(s -> {
			for (int dx = 5; dx <= 8; dx++) {
				for (int y = 0; y < 5; y++) {
					if (dx == 5 || dx == 8 || y == 0 || y == 4) {
						s.overworld().setBlockAndUpdate(new BlockPos(x + dx, GROUND + y, 9), Bloom.LATTICE.defaultBlockState());
					}
				}
			}
			LatticeBlock.charge(s.overworld(), new BlockPos(x + 5, GROUND, 9));
		});
		context.waitTicks(20);
		check(part, "nothing but lattice: a window", server.computeOnServer(s -> s.overworld().getBlockState(new BlockPos(x + 6, GROUND + 1, 9)).isAir()));
		FixedCamera.active = false;
	}

	private static void lever(final TestServerContext server, final BlockPos at, final boolean on) {
		server.runOnServer(s -> {
			final BlockState state = s.overworld().getBlockState(at);
			if (state.getValue(LeverBlock.POWERED) != on) {
				((LeverBlock) state.getBlock()).pull(state, s.overworld(), at, player(s));
			}
		});
	}

	// ------------------------------------------------------------------ the trail

	private static String count(final ServerLevel level, final BlockPos from, final BlockPos to) {
		final java.util.Map<String, Integer> n = new java.util.TreeMap<>();
		for (BlockPos at : BlockPos.betweenClosed(from, to)) {
			final BlockState state = level.getBlockState(at);
			if (!state.isAir() && !state.is(Blocks.GRASS_BLOCK) && !state.is(Blocks.DIRT) && !state.is(Blocks.BEDROCK)) {
				n.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
			}
		}
		return n.toString();
	}

	static void trail(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "trail133";
		final int x = X + 2000;
		setup(context, server, x, 14, "creative");
		context.waitTicks(20);
		// each of them put where the ground's flat here, whatever its own place asks for
		for (nanotechbody.world.Trail.Kind kind : nanotechbody.world.Trail.Kind.values()) {
			final int cx = x + kind.ordinal() * 32;
			server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d -6.5 0 10", cx + 0.5, GROUND + 3));
			context.waitTicks(60);
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final nanotechbody.world.TrailPiece piece = new nanotechbody.world.TrailPiece(net.minecraft.util.RandomSource.create(5), cx - 5, GROUND, 0, kind);
				final net.minecraft.world.level.levelgen.structure.BoundingBox its = piece.getBoundingBox();
				final net.minecraft.world.level.levelgen.structure.BoundingBox box = new net.minecraft.world.level.levelgen.structure.BoundingBox(
					its.minX() - 6, -64, its.minZ() - 6, its.maxX() + 6, 300, its.maxZ() + 6);
				piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), net.minecraft.util.RandomSource.create(7), box,
					new net.minecraft.world.level.ChunkPos(cx >> 4, 0), new BlockPos(cx, GROUND, 4));
				log(part, kind + ": " + count(level, new BlockPos(cx - 8, GROUND - 1, -3), new BlockPos(cx + 8, GROUND + 9, 12)));
			});
			context.waitTicks(30);
			FixedCamera.set(cx - 6.5, GROUND + 5.0, -4.5, -36.0F, 24.0F);
			context.waitTicks(5);
			ActionScreenshots.snap(context, "trail133-" + kind.getSerializedName());
			FixedCamera.set(cx + 8.0, GROUND + 3.0, 12.0, 142.0F, 16.0F);
			context.waitTicks(5);
			ActionScreenshots.snap(context, "trail133-" + kind.getSerializedName() + "-2");
		}
		FixedCamera.active = false;
		// the whole way through the game's own command
		for (String name : new String[] {"mended_portal", "burnt_camp", "last_camp", "mended_portal_nether"}) {
			log(part, "in the game's list: " + name + " " + server.computeOnServer(s -> s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
				.containsKey(net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", name))));
		}
	}

	// ------------------------------------------------------------------ a stronghold with nanites in its walls

	static void hold(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "hold133";
		int cx = (X >> 4) + 200;
		// (a chunk whose stronghold is one of them)
		while (((cx * 73856093 ^ 40 * 19349663) * 0x9E3779B1 >>> 13 & 1) != 0) {
			cx++;
		}
		final int x = cx * 16;
		final int z = 40 * 16;
		setup(context, server, x, 14, "spectator");
		server.runCommand("tp @a " + x + " -20 " + z);
		context.waitTicks(200);
		server.runCommand("place structure minecraft:stronghold " + x + " -30 " + z);
		context.waitTicks(60);
		final int[] found = new int[4];
		final BlockPos[] room = new BlockPos[2];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			int doors = 0;
			for (int a = -112; a <= 112; a++) {
				for (int b = -112; b <= 112; b++) {
					if (!level.isLoaded(new BlockPos(x + a, 0, z + b))) {
						continue;
					}
					for (int y = -64; y < 60; y++) {
						final BlockPos at = new BlockPos(x + a, y, z + b);
						final BlockState state = level.getBlockState(at);
						if (state.is(Bloom.LATTICE)) {
							found[0]++;
						} else if (state.is(Blocks.STONE_BRICKS) || state.is(Blocks.MOSSY_STONE_BRICKS) || state.is(Blocks.CRACKED_STONE_BRICKS)) {
							found[1]++;
						} else if (state.is(Bloom.BLOOM_MOSS)) {
							found[2]++;
						} else if (state.is(Blocks.LECTERN)) {
							room[0] = at;
						} else if (state.is(Blocks.IRON_DOOR)) {
							doors++;
							if (room[1] == null && state.getValue(net.minecraft.world.level.block.DoorBlock.HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) {
								room[1] = at;
							}
						}
					}
				}
			}
			found[3] = doors / 2;
		});
		log(part, found[0] + " lattice, " + found[1] + " stone bricks, " + found[2] + " moss, " + found[3] + " iron doors, the page's lectern at " + room[0]);
		check(part, "wires in the walls", found[0] > 100);
		server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
		if (room[0] != null) {
			final BlockPos at = room[0];
			for (int k = 0; k < 4; k++) {
				final double a = Math.PI / 2 * k + 0.6;
				server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f", at.getX() + 0.5 + Math.sin(a) * 4.5, at.getY() + 2.4, at.getZ() + 0.5 + Math.cos(a) * 4.5,
					at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5));
				context.waitTicks(20);
				ActionScreenshots.snap(context, "hold133-room-" + k);
			}
		}
		if (room[1] != null) {
			final BlockPos at = room[1];
			server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f facing %.2f %.2f %.2f", at.getX() + 2.6, at.getY() + 1.9, at.getZ() + 3.1, at.getX() + 0.5, at.getY() + 0.7, at.getZ() + 0.5));
			context.waitTicks(20);
			ActionScreenshots.snap(context, "hold133-door");
		}
		server.runCommand("effect clear @a");
		check(part, "near a wired wall, spawners make nanite mobs as in the Bloom", server.computeOnServer(s -> room[0] != null && WiredStronghold.near(s.overworld(), room[0])));
	}

	static void done() {
		log("v133", bad == 0 ? "all ok" : bad + " FAILED");
	}
}
