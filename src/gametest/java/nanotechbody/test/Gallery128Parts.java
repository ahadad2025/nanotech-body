package nanotechbody.test;

import java.util.Locale;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomKeys;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** 1.28.0: the Deep Bloom (in a real world), and its Nanite Pools (on the test flat). */
final class Gallery128Parts {
	private Gallery128Parts() {
	}

	private static final int X = -66000;
	private static final int GROUND = ActionScreenshots.GROUND;

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer player(final net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	private static int count(final ServerLevel level, final BlockPos at, final int r, final Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, -r, -r), at.offset(r, r, r))) {
			if (level.getBlockState(p).is(block)) {
				n++;
			}
		}
		return n;
	}

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=deep128) The nearest Deep Bloom: where it is, the land over it, what's in it
	 * (Bloomstone, Glimroots, Nanite Pools, Bloom Moss, Cube Blooms, Lattice) within 24 blocks of a spot in its caves, and
	 * "The Bloom beneath". Pictures as you'd see it, and with night vision.
	 */
	static void deep(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "deep128";
		final BlockPos[] found = new BlockPos[1];
		server.runCommand("gamemode creative @a");
		server.runCommand("time set noon");
		server.runCommand("gamerule advance_time false");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var near = level.findClosestBiome3d(h -> h.is(BloomKeys.DEEP), player(s).blockPosition(), 6400, 32, 16);
			found[0] = near == null ? null : near.getFirst();
			log(part, "the nearest Deep Bloom: " + (found[0] == null ? "none within 6400" : found[0].toShortString()));
		});
		if (found[0] == null) {
			log(part, "done");
			return;
		}
		tp(server, found[0].getX() + 0.5, 200, found[0].getZ() + 0.5, 0.0F, 30.0F);
		context.waitTicks(200);
		final BlockPos[] spot = new BlockPos[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final BlockPos f = found[0];
			final int top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, f.getX(), f.getZ());
			log(part, "the land over it: " + level.getBiome(f.atY(top)).unwrapKey().map(k -> k.identifier().toString()).orElse("?") + " at y " + top);
			// a spot in its caves: air, in the Deep Bloom, with ground under it and room over it
			BlockPos best = null;
			for (int r = 0; r <= 24 && best == null; r += 2) {
				for (BlockPos p : BlockPos.betweenClosed(f.offset(-r, -24, -r), f.offset(r, 24, r))) {
					if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && level.getBlockState(p.below()).isSolid()
						&& level.getBiome(p).is(BloomKeys.DEEP)) {
						best = p.immutable();
						break;
					}
				}
			}
			spot[0] = best;
			log(part, "a spot in its caves: " + (best == null ? "none near" : best.toShortString()));
		});
		if (spot[0] == null) {
			log(part, "done");
			return;
		}
		tp(server, spot[0].getX() + 0.5, spot[0].getY(), spot[0].getZ() + 0.5, 0.0F, 0.0F);
		context.waitTicks(100);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			log(part, String.format(Locale.ROOT, "within 24 blocks: %d Bloomstone, %d Glimroots, %d Nanite Pool, %d Bloom Moss, %d Cube Blooms, %d Lattice;"
				+ " \"The Bloom beneath\" %s",
				count(level, spot[0], 24, Bloom.BLOOMSTONE), count(level, spot[0], 24, Bloom.GLIMROOT), count(level, spot[0], 24, Bloom.NANITE_POOL),
				count(level, spot[0], 24, Bloom.BLOOM_MOSS), count(level, spot[0], 24, Bloom.CUBE_BLOOM), count(level, spot[0], 24, Bloom.LATTICE),
				nanotechbody.server.Advance.done(player(s), "deep_bloom") ? "done" : "not done"));
		});
		// the pictures: from a spot with room over it (4 blocks), looking where the most of what's its own is in view, far
		// off rather than close (a cave, not a tunnel), and the more of its kinds the better (Bloomstone, Glimroots, Bloom
		// Moss, Cube Blooms, Nanite Pools, Lattice): 25 sight lines each way from each spot; a wider view, without the HUD
		final double[] view = new double[6];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final Block[] kinds = {Bloom.BLOOMSTONE, Bloom.GLIMROOT, Bloom.BLOOM_MOSS, Bloom.CUBE_BLOOM, Bloom.NANITE_POOL, Bloom.LATTICE};
			double best = -1.0;
			for (BlockPos p : BlockPos.betweenClosed(spot[0].offset(-24, -12, -24), spot[0].offset(24, 12, 24))) {
				if ((p.getX() + p.getY() + p.getZ()) % 2 != 0 || !level.getBlockState(p.below()).isSolid() || !level.getBiome(p).is(BloomKeys.DEEP)) {
					continue;
				}
				boolean room = true;
				for (int up = 0; up < 4 && room; up++) {
					room = level.getBlockState(p.above(up)).isAir();
				}
				if (!room) {
					continue;
				}
				final net.minecraft.world.phys.Vec3 eye = new net.minecraft.world.phys.Vec3(p.getX() + 0.5, p.getY() + 1.62, p.getZ() + 0.5);
				for (int d = 0; d < 8; d++) {
					double score = 0.0;
					int seen = 0;
					for (int a = -2; a <= 2; a++) {
						for (int b = -2; b <= 2; b++) {
							final net.minecraft.world.phys.Vec3 dir = net.minecraft.world.phys.Vec3.directionFromRotation(b * 10.0F, d * 45.0F + a * 14.0F);
							for (int k = 1; k <= 32; k++) {
								final net.minecraft.world.level.block.state.BlockState hit = level.getBlockState(BlockPos.containing(eye.add(dir.scale(k))));
								if (hit.isAir()) {
									continue;
								}
								for (int i = 0; i < kinds.length; i++) {
									if (hit.is(kinds[i])) {
										score += Math.min(k, 20) / 20.0;
										seen |= 1 << i;
									}
								}
								break;
							}
						}
					}
					score += 2.0 * Integer.bitCount(seen);
					if (score > best) {
						best = score;
						view[0] = p.getX() + 0.5;
						view[1] = p.getY();
						view[2] = p.getZ() + 0.5;
						view[3] = d * 45.0;
						view[4] = score;
						view[5] = Integer.bitCount(seen);
					}
				}
			}
			log(part, String.format(Locale.ROOT, "the pictures from %.0f %.0f %.0f, looking %.0f degrees: score %.1f, %.0f of its 6 kinds in view", view[0],
				view[1], view[2], view[3], view[4], view[5]));
		});
		final int[] fov = new int[1];
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, false);
			fov[0] = client.options.fov().get();
			client.options.fov().set(85);
		});
		for (int k = 0; k < 2; k++) {
			tp(server, view[0], view[1], view[2], (float) view[3], k == 0 ? 0.0F : 12.0F);
			context.waitTicks(20);
			ActionScreenshots.snap(context, "deep128-" + k);
		}
		server.runCommand("effect give @a minecraft:night_vision 30 0 true");
		for (int k = 0; k < 2; k++) {
			tp(server, view[0], view[1], view[2], (float) view[3], k == 0 ? 0.0F : 12.0F);
			context.waitTicks(20);
			ActionScreenshots.snap(context, "deep128-nv" + k);
		}
		context.runOnClient(client -> client.options.fov().set(fov[0]));
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		server.runCommand("effect clear @a");
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=pool128) A Nanite Pool in the floor: you wade through it slower; standing in it your energy refills
	 * twice as fast; a hurt Tumbler mends in it (a hurt zombie doesn't); an empty bucket scoops it up (a Bucket of
	 * Nanites, the block gone) and pours it out again elsewhere.
	 */
	static void pool(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "pool128";
		final int x = X;
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, x + 0.5, GROUND, 0.5, 0.0F, 10.0F);
		context.waitTicks(30);
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 8) + " 16 minecraft:air");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 2) + " -16 " + (x + 16) + " " + (GROUND - 1) + " 16 minecraft:stone");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set noon");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("nanoworld costs on");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL)
				.withSuited(false).withChill(0L));
			p.getFoodData().setFoodLevel(20);
		});
		// a pool 3 wide, 12 long, in the floor (z 2 to 13)
		server.runCommand("fill " + (x - 1) + " " + (GROUND - 1) + " 2 " + (x + 1) + " " + (GROUND - 1) + " 13 nanotechbody:nanite_pool");
		context.waitTicks(5);
		final double[] z = new double[4];
		// walking 1.5 seconds on the stone beside it, then 1.5 seconds in it
		for (int k = 0; k < 2; k++) {
			final int which = k;
			tp(server, (k == 0 ? x + 4.5 : x + 0.5), GROUND - (k == 0 ? 0 : 1), 2.5, 0.0F, 10.0F);
			context.waitTicks(10);
			server.runOnServer(s -> z[which * 2] = player(s).getZ());
			context.getInput().holdKey(options -> options.keyUp);
			context.waitTicks(30);
			context.getInput().releaseKey(options -> options.keyUp);
			server.runOnServer(s -> z[which * 2 + 1] = player(s).getZ());
		}
		log(part, String.format(Locale.ROOT, "walking 1.5 seconds: %.1f blocks on stone, %.1f wading in the pool (expect about 6.5, and about 4)", z[1] - z[0], z[3] - z[2]));
		// energy: a second's refill standing in it, then beside it
		final float[] e = new float[2];
		for (int k = 0; k < 2; k++) {
			final int which = k;
			tp(server, (k == 0 ? x + 0.5 : x + 4.5), GROUND - (k == 0 ? 1 : 0), 8.5, 0.0F, 10.0F);
			context.waitTicks(20);
			server.runOnServer(s -> NanoAttachments.setEnergy(player(s), 0.0F));
			context.waitTicks(30);
			server.runOnServer(s -> e[which] = NanoAttachments.energy(player(s)));
		}
		log(part, String.format(Locale.ROOT, "1.5 seconds' refill: %.1f in the pool, %.1f beside it (ratio %.2f, expect 2)", e[0], e[1], e[1] > 0 ? e[0] / e[1] : 0.0F));
		// mending: a hurt Tumbler and a hurt zombie, both in the pool
		final net.minecraft.world.entity.Mob[] mobs = new net.minecraft.world.entity.Mob[2];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			mobs[0] = BloomMobs.TUMBLER.create(level, EntitySpawnReason.COMMAND);
			mobs[1] = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
			for (int i = 0; i < 2; i++) {
				mobs[i].snapTo(x + 0.5, GROUND - 1, 4.5 + i * 6, 0.0F, 0.0F);
				mobs[i].setNoAi(true);
				mobs[i].setPersistenceRequired();
				level.addFreshEntity(mobs[i]);
				mobs[i].setHealth(mobs[i].getMaxHealth() - 6.0F);
				// no burning in the sun, so the zombie's health shows only the pool's (not) mending it
				mobs[i].addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 2400));
			}
		});
		context.waitTicks(100);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "5 seconds in the pool, 6 short of full: the Tumbler %.1f short, the zombie %.1f short (expect about 1, 6)",
			mobs[0].getMaxHealth() - mobs[0].getHealth(), mobs[1].getMaxHealth() - mobs[1].getHealth())));
		server.runCommand("kill @e[type=!player]");
		// scooped with an empty bucket, poured out on the stone
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.BUCKET)));
		// looking down at the pool's near end (it starts 1.5 blocks ahead): steeper and you'd see the stone short of it
		tp(server, x + 0.5, GROUND, 0.5, 0.0F, 38.0F);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "an empty bucket on the pool: in hand %s, the block there now %s (expect a Bucket of Nanites, air)",
			player(s).getMainHandItem().getHoverName().getString(),
			s.overworld().getBlockState(new BlockPos(x, GROUND - 1, 2)).getBlock().getName().getString())));
		tp(server, x + 4.5, GROUND, 0.5, 0.0F, 50.0F);
		context.waitTicks(10);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(10);
		server.runOnServer(s -> {
			int pools = 0;
			for (BlockPos p : BlockPos.betweenClosed(new BlockPos(x + 3, GROUND - 1, 0), new BlockPos(x + 6, GROUND + 1, 4))) {
				if (s.overworld().getBlockState(p).is(Bloom.NANITE_POOL)) {
					pools++;
				}
			}
			log(part, String.format(Locale.ROOT, "poured out on the stone: %d pool block(s) there, in hand %s (expect 1, Bucket)", pools,
				player(s).getMainHandItem().getHoverName().getString()));
		});
		tp(server, x + 4.5, GROUND + 2, -3.5, 0.0F, 30.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "pool128");
		server.runCommand("nanoworld costs off");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 1) + " -16 " + (x + 16) + " " + (GROUND + 8) + " 16 minecraft:air");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 1) + " -16 " + (x + 16) + " " + (GROUND - 1) + " 16 minecraft:grass_block");
		log(part, "done");
	}

	/**
	 * (NANOTECH_ONLY=disc128) Nightbloom, the Bloom's music disc: its song (length, what a comparator reads, its title), a
	 * jukebox playing it after a real right-click, and how often a Bloom Heart's chest has it (its loot, 400 tries).
	 */
	static void disc(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "disc128";
		final int x = X + 40;
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		tp(server, x + 0.5, GROUND, 0.5, 0.0F, 35.0F);
		context.waitTicks(30);
		server.runCommand("fill " + (x - 6) + " " + GROUND + " -6 " + (x + 6) + " " + (GROUND + 6) + " 6 minecraft:air");
		server.runCommand("fill " + (x - 6) + " " + (GROUND - 1) + " -6 " + (x + 6) + " " + (GROUND - 1) + " 6 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set noon");
		final BlockPos box = new BlockPos(x, GROUND, 2);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			level.setBlockAndUpdate(box, net.minecraft.world.level.block.Blocks.JUKEBOX.defaultBlockState());
			level.setBlockAndUpdate(box.east(), net.minecraft.world.level.block.Blocks.COMPARATOR.defaultBlockState()
				.setValue(net.minecraft.world.level.block.ComparatorBlock.FACING, net.minecraft.core.Direction.WEST));
			player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Bloom.MUSIC_DISC_NIGHTBLOOM));
			final net.minecraft.world.item.JukeboxSong song = s.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.JUKEBOX_SONG)
				.getValueOrThrow(Bloom.NIGHTBLOOM);
			log(part, String.format(Locale.ROOT, "the song: \"%s\", %.1f seconds, a comparator reads %d (expect Claude - Nightbloom, 144.0, 9)",
				song.description().getString(), song.lengthInSeconds(), song.comparatorOutput()));
		});
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(30);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final boolean playing = level.getBlockEntity(box) instanceof net.minecraft.world.level.block.entity.JukeboxBlockEntity j && j.getSongPlayer().isPlaying();
			final int signal = level.getBlockEntity(box.east()) instanceof net.minecraft.world.level.block.entity.ComparatorBlockEntity c ? c.getOutputSignal() : -1;
			log(part, String.format(Locale.ROOT, "right-clicked the jukebox with it: playing %s, the disc in your hand %s, the comparator %d (expect true, gone, 9)",
				playing, player(s).getMainHandItem().isEmpty() ? "gone" : "still there", signal));
		});
		ActionScreenshots.snap(context, "disc128-jukebox");
		// the disc itself, lying on the grass in front of you
		server.runOnServer(s -> {
			final net.minecraft.world.entity.item.ItemEntity item = new net.minecraft.world.entity.item.ItemEntity(s.overworld(), x - 1.5, GROUND + 0.1, 1.6,
				new ItemStack(Bloom.MUSIC_DISC_NIGHTBLOOM), 0.0, 0.0, 0.0);
			item.setPickUpDelay(32767);
			s.overworld().addFreshEntity(item);
		});
		tp(server, x - 1.5, GROUND, 0.2, 0.0F, 55.0F);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "disc128-item");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final net.minecraft.world.level.storage.loot.LootTable table = s.reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(
				net.minecraft.core.registries.Registries.LOOT_TABLE, net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", "chests/bloom_heart")));
			int with = 0;
			for (int i = 0; i < 400; i++) {
				final net.minecraft.world.level.storage.loot.LootParams params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
					.withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, net.minecraft.world.phys.Vec3.atCenterOf(box))
					.create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
				if (table.getRandomItems(params).stream().anyMatch(stack -> stack.is(Bloom.MUSIC_DISC_NIGHTBLOOM))) {
					with++;
				}
			}
			log(part, with + " of 400 Bloom Heart chests have it (expect about 100)");
		});
		server.runOnServer(s -> s.overworld().setBlockAndUpdate(box, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()));
		server.runCommand("kill @e[type=!player]");
		server.runCommand("fill " + (x - 6) + " " + GROUND + " -6 " + (x + 6) + " " + (GROUND + 6) + " 6 minecraft:air");
		log(part, "done");
	}

	private static void look(final ClientGameTestContext context, final float yaw, final float pitch) {
		context.runOnClient(client -> {
			client.player.setYRot(yaw);
			client.player.setXRot(pitch);
			client.player.yRotO = yaw;
			client.player.xRotO = pitch;
		});
	}

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=media128) Pictures for the README and CurseForge, in the nearest real Bloom at
	 * midnight: riding a saddled Bloomback (its garden lighting the way round you), from in front, four ways round; and
	 * the lattice tree nearest the Bloom's middle, struck by lightning: as the bolt comes down, and charged a moment later.
	 */
	static void media(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "media128";
		final BlockPos middle = Gallery125Parts.toBloom(context, server, part);
		if (middle == null) {
			log(part, "done");
			return;
		}
		server.runCommand("difficulty peaceful");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("time set 18000");
		context.waitTicks(40);
		// riding a Bloomback: a still one (no AI) each way, the camera in front of you
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		});
		final nanotechbody.bloom.Bloomback[] ride = new nanotechbody.bloom.Bloomback[1];
		for (int k = 0; k < 4; k++) {
			final float yaw = k * 90.0F;
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				if (ride[0] != null) {
					player(s).stopRiding();
					ride[0].discard();
				}
				final nanotechbody.bloom.Bloomback b = BloomMobs.BLOOMBACK.create(level, EntitySpawnReason.COMMAND);
				b.snapTo(middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5, yaw, 0.0F);
				b.setYHeadRot(yaw);
				b.setYBodyRot(yaw);
				b.setNoAi(true);
				b.setPersistenceRequired();
				level.addFreshEntity(b);
				b.setItemSlot(net.minecraft.world.entity.EquipmentSlot.SADDLE, new ItemStack(net.minecraft.world.item.Items.SADDLE));
				player(s).startRiding(b, true, true);
				ride[0] = b;
			});
			context.waitTicks(10);
			look(context, yaw, 12.0F);
			// the plants (grass, Cube Blooms) in front of you, where the camera looks back from
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final double fx = -Math.sin(Math.toRadians(yaw));
				final double fz = Math.cos(Math.toRadians(yaw));
				for (int ahead = 1; ahead <= 5; ahead++) {
					for (int side = -1; side <= 1; side++) {
						for (int up = 0; up <= 2; up++) {
							final BlockPos q = BlockPos.containing(middle.getX() + 0.5 + fx * ahead - fz * side, middle.getY() + up, middle.getZ() + 0.5 + fz * ahead + fx * side);
							final net.minecraft.world.level.block.state.BlockState st = level.getBlockState(q);
							if (!st.isAir() && st.canBeReplaced() && st.getFluidState().isEmpty()) {
								level.setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
							}
						}
					}
				}
			});
			context.waitTicks(30);
			server.runOnServer(s -> log(part, String.format(Locale.ROOT, "riding, facing %.0f: block light on its back %d", yaw,
				s.overworld().getBrightness(net.minecraft.world.level.LightLayer.BLOCK, ride[0].blockPosition().above()))));
			ActionScreenshots.snap(context, "media128-ride-" + k);
		}
		server.runOnServer(s -> {
			player(s).stopRiding();
			ride[0].discard();
		});
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		// the lattice tree nearest the middle: the 4 by 4 columns with the most Lattice
		final BlockPos[] tree = new BlockPos[2];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final java.util.Map<Long, int[]> cells = new java.util.HashMap<>();
			for (BlockPos p : BlockPos.betweenClosed(middle.offset(-56, -8, -56), middle.offset(56, 32, 56))) {
				if (level.getBlockState(p).is(Bloom.LATTICE)) {
					final long key = BlockPos.asLong(p.getX() >> 2, 0, p.getZ() >> 2);
					final int[] c = cells.computeIfAbsent(key, q -> new int[] {0, Integer.MAX_VALUE, Integer.MIN_VALUE, 0, 0});
					c[0]++;
					c[1] = Math.min(c[1], p.getY());
					c[2] = Math.max(c[2], p.getY());
					c[3] += p.getX();
					c[4] += p.getZ();
				}
			}
			int most = 0;
			for (int[] c : cells.values()) {
				if (c[0] > most && c[2] - c[1] >= 4) {
					most = c[0];
					tree[0] = new BlockPos(Math.round((float) c[3] / c[0]), c[1], Math.round((float) c[4] / c[0]));
					tree[1] = new BlockPos(0, c[2], 0);
				}
			}
			log(part, "the lattice tree: " + (tree[0] == null ? "none near" : tree[0].toShortString() + ", " + most + " Lattice, up to y " + tree[1].getY()));
		});
		if (tree[0] != null) {
			// a spot 13 blocks off with the clearest view of it
			final double[] cam = new double[5];
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				final net.minecraft.world.phys.Vec3 mid = new net.minecraft.world.phys.Vec3(tree[0].getX() + 0.5, (tree[0].getY() + tree[1].getY()) / 2.0 + 0.5,
					tree[0].getZ() + 0.5);
				int fewest = Integer.MAX_VALUE;
				for (int d = 0; d < 16; d++) {
					final double a = d * Math.PI / 8.0;
					final int cx = (int) Math.floor(tree[0].getX() + 0.5 + Math.sin(a) * 13.0);
					final int cz = (int) Math.floor(tree[0].getZ() + 0.5 + Math.cos(a) * 13.0);
					final int cy = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
					final net.minecraft.world.phys.Vec3 eye = new net.minecraft.world.phys.Vec3(cx + 0.5, cy + 1.62 + 1.0, cz + 0.5);
					final net.minecraft.world.phys.Vec3 to = mid.subtract(eye);
					int blocked = 0;
					for (int k = 1; k < 26; k++) {
						final net.minecraft.world.level.block.state.BlockState st = level.getBlockState(BlockPos.containing(eye.add(to.scale(k / 26.0))));
						if (!st.isAir() && !st.is(Bloom.LATTICE)) {
							blocked++;
						}
					}
					if (blocked < fewest) {
						fewest = blocked;
						cam[0] = cx + 0.5;
						cam[1] = cy + 1.0;
						cam[2] = cz + 0.5;
						cam[3] = Math.toDegrees(Math.atan2(-to.x, to.z));
						cam[4] = -Math.toDegrees(Math.atan2(to.y, Math.sqrt(to.x * to.x + to.z * to.z)));
					}
				}
				log(part, String.format(Locale.ROOT, "looking at it from %.0f %.0f %.0f (%d blocks in the way)", cam[0], cam[1], cam[2], fewest));
			});
			server.runCommand("gamemode spectator @a");
			tp(server, cam[0], cam[1], cam[2], (float) cam[3], (float) cam[4]);
			context.waitTicks(60);
			ActionScreenshots.snap(context, "media128-lattice-before");
			final int groundY = tree[0].getY();
			server.runCommand(String.format(Locale.ROOT, "summon minecraft:lightning_bolt %d %d %d", tree[0].getX() + 1, groundY, tree[0].getZ()));
			context.waitTicks(1);
			ActionScreenshots.snap(context, "media128-lattice-bolt");
			context.waitTicks(40);
			server.runOnServer(s -> {
				final ServerLevel level = s.overworld();
				int lit = 0;
				for (BlockPos p : BlockPos.betweenClosed(tree[0].offset(-6, -2, -6), tree[0].offset(6, tree[1].getY() - tree[0].getY() + 2, 6))) {
					final net.minecraft.world.level.block.state.BlockState st = level.getBlockState(p);
					if (st.is(Bloom.LATTICE) && st.hasProperty(nanotechbody.bloom.LatticeBlock.CHARGED) && st.getValue(nanotechbody.bloom.LatticeBlock.CHARGED)) {
						lit++;
					}
				}
				log(part, "the tree charged: " + lit + " Lattice");
			});
			server.runCommand(String.format(Locale.ROOT, "fill %d %d %d %d %d %d minecraft:air replace minecraft:fire", tree[0].getX() - 8, groundY - 3,
				tree[0].getZ() - 8, tree[0].getX() + 8, groundY + 6, tree[0].getZ() + 8));
			context.waitTicks(10);
			ActionScreenshots.snap(context, "media128-lattice-charged");
			tp(server, cam[0], cam[1] + 3.0, cam[2], (float) cam[3], (float) cam[4] + 10.0F);
			context.waitTicks(20);
			ActionScreenshots.snap(context, "media128-lattice-charged-2");
			server.runCommand("gamemode creative @a");
		}
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		server.runCommand("gamerule advance_time true");
		server.runCommand("difficulty normal");
		log(part, "done");
	}

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=deepspread128) Where the Deep Bloom is, from the world's own biome source (no
	 * chunks made): every 48 blocks over 6,000 by 6,000, at y -24 and -40: how many columns have it, and of those, how many
	 * have the Nanite Bloom over them (at the height of the land there) or within 64 blocks of that; lush caves to compare.
	 */
	static void deepSpread(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "deepspread128";
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var generator = level.getChunkSource().getGenerator();
			final var heights = level.getChunkSource().randomState();
			final var source = generator.getBiomeSource().createUncachedResolver(heights);
			int columns = 0;
			int deep = 0;
			int lush = 0;
			int under = 0;
			int near = 0;
			int bloomTop = 0;
			final java.util.Map<String, Integer> over = new java.util.TreeMap<>();
			for (int x = -3000; x <= 3000; x += 48) {
				for (int z = -3000; z <= 3000; z += 48) {
					columns++;
					final int top = generator.getFirstOccupiedHeight(x, z, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, heights);
					final boolean bloomHere = source.getNoiseBiome(x >> 2, top >> 2, z >> 2).is(BloomKeys.BIOME);
					if (bloomHere) {
						bloomTop++;
					}
					boolean d = false;
					boolean l = false;
					for (int y : new int[] {-24, -40}) {
						final var b = source.getNoiseBiome(x >> 2, y >> 2, z >> 2);
						d |= b.is(BloomKeys.DEEP);
						l |= b.is(net.minecraft.world.level.biome.Biomes.LUSH_CAVES);
					}
					if (l) {
						lush++;
					}
					if (!d) {
						continue;
					}
					deep++;
					if (bloomHere) {
						under++;
					}
					boolean n = bloomHere;
					for (int k = 0; k < 8 && !n; k++) {
						final double a = k * Math.PI / 4.0;
						final int nx = x + (int) Math.round(Math.sin(a) * 64);
						final int nz = z + (int) Math.round(Math.cos(a) * 64);
						final int nt = generator.getFirstOccupiedHeight(nx, nz, net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, level, heights);
						n = source.getNoiseBiome(nx >> 2, nt >> 2, nz >> 2).is(BloomKeys.BIOME);
					}
					if (n) {
						near++;
					} else {
						final String key = source.getNoiseBiome(x >> 2, top >> 2, z >> 2).unwrapKey().map(k -> k.identifier().getPath()).orElse("?");
						over.merge(key, 1, Integer::sum);
					}
				}
			}
			log(part, String.format(Locale.ROOT, "%d columns: the Nanite Bloom on top in %d (%.1f%%); the Deep Bloom at y -24 or -40 in %d (%.1f%%), lush caves in %d (%.1f%%)",
				columns, bloomTop, 100.0 * bloomTop / columns, deep, 100.0 * deep / columns, lush, 100.0 * lush / columns));
			log(part, String.format(Locale.ROOT, "of the Deep Bloom's: the Bloom right over it %d (%.0f%%), within 64 blocks %d (%.0f%%); under other land: %s",
				under, 100.0 * under / Math.max(1, deep), near, 100.0 * near / Math.max(1, deep), over));
		});
		log(part, "done");
	}
}
