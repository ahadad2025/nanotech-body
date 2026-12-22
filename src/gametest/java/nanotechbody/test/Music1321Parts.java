package nanotechbody.test;

import nanotechbody.NanoSounds;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.bloom.Bloomback;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 1.32.1's checks (NANOTECH_ONLY=music1321): the discs in a jukebox, where they're found, and what plays in the Bloom by day, by night and below. */
final class Music1321Parts {
	private Music1321Parts() {
	}

	private static void log(final String text) {
		System.out.println("[nanotech-test] music1321: " + text);
	}

	private static void check(final String what, final boolean ok, final Object found) {
		log((ok ? "PASS " : "FAIL ") + what + " (" + found + ")");
	}

	private static ServerPlayer player(final net.minecraft.server.MinecraftServer server) {
		return server.getPlayerList().getPlayers().get(0);
	}

	private static String playsNow(final Minecraft minecraft) {
		final Music music = minecraft.getSituationalMusic();
		return music == null ? "nothing" : music.sound().value().location().getPath();
	}

	static void music(final ClientGameTestContext context, final TestServerContext server) {
		// every song's file is there, and streamed
		context.runOnClient(minecraft -> {
			for (SoundEvent event : new SoundEvent[] {NanoSounds.MUSIC_DISC_NIGHTBLOOM, NanoSounds.MUSIC_DISC_DAYBLOOM, NanoSounds.MUSIC_DISC_BLOOMBACK,
				NanoSounds.MUSIC_DISC_DEEP_BLOOM, NanoSounds.MUSIC_DISC_OVERCHARGE, NanoSounds.MUSIC_BLOOM,
				NanoSounds.MUSIC_BLOOM_NIGHT, NanoSounds.MUSIC_DEEP_BLOOM}) {
				final net.minecraft.client.sounds.WeighedSoundEvents found = minecraft.getSoundManager().getSoundEvent(event.location());
				final net.minecraft.client.resources.sounds.Sound sound = found == null ? null : found.getSound(net.minecraft.util.RandomSource.create(1L));
				check(event.location().getPath() + " has its song", sound != null && sound.shouldStream() && minecraft.getResourceManager().getResource(sound.getPath()).isPresent(),
					sound == null ? "none" : sound.getPath());
			}
		});
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer player = player(s);
			final BlockPos at = player.blockPosition().offset(3, 0, 0);
			for (Item disc : new Item[] {Bloom.MUSIC_DISC_NIGHTBLOOM, Bloom.MUSIC_DISC_DAYBLOOM, Bloom.MUSIC_DISC_BLOOMBACK, Bloom.MUSIC_DISC_DEEP_BLOOM, Bloom.MUSIC_DISC_OVERCHARGE}) {
				level.setBlockAndUpdate(at, Blocks.JUKEBOX.defaultBlockState());
				final JukeboxBlockEntity box = (JukeboxBlockEntity) level.getBlockEntity(at);
				box.setTheItem(new ItemStack(disc));
				check("a jukebox plays " + new ItemStack(disc).getHoverName().getString() + " " + BuiltInRegistries.ITEM.getKey(disc).getPath(), box.getSongPlayer().isPlaying(),
					box.getSongPlayer().getSong() == null ? "silence" : box.getSongPlayer().getSong().description().getString() + ", " + box.getSongPlayer().getSong().lengthInTicks() / 20 + " s, comparator "
						+ level.getBlockState(at).getAnalogOutputSignal(level, at, net.minecraft.core.Direction.NORTH));
				box.setTheItem(ItemStack.EMPTY);
				level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
			}
			// the Hive's vault
			final net.minecraft.world.level.storage.loot.LootTable table = s.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("nanotechbody", "vaults/hive")));
			int over = 0;
			int night = 0;
			for (int i = 0; i < 400; i++) {
				for (ItemStack stack : table.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(at)).withParameter(LootContextParams.THIS_ENTITY, player)
					.create(LootContextParamSets.VAULT))) {
					over += stack.is(Bloom.MUSIC_DISC_OVERCHARGE) ? 1 : 0;
					night += stack.is(Bloom.MUSIC_DISC_NIGHTBLOOM) ? 1 : 0;
				}
			}
			check("the Hive's vault gives Overcharge", over > 0, over + " in 400, Nightbloom " + night);
			// the chests
			for (String where : new String[] {"chests/bloom_heart", "chests/hive"}) {
				final net.minecraft.world.level.storage.loot.LootTable chest = s.reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("nanotechbody", where)));
				final java.util.Map<String, Integer> found = new java.util.TreeMap<>();
				for (int i = 0; i < 400; i++) {
					for (ItemStack stack : chest.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(at)).create(LootContextParamSets.CHEST))) {
						final String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
						if (id.startsWith("music_disc")) {
							found.merge(id, 1, Integer::sum);
						}
					}
				}
				check(where + " has its discs", where.endsWith("hive") ? found.getOrDefault("music_disc_deep_bloom", 0) > 40 : found.size() == 2, found + " in 400");
			}
			// a brush, over and over
			final Bloomback back = BloomMobs.BLOOMBACK.create(level, EntitySpawnReason.COMMAND);
			back.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
			back.setNoAi(true);
			level.addFreshEntity(back);
			int discs = 0;
			int tries = 0;
			for (; tries < 480; tries++) {
				back.setBare(false);
				player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
				back.mobInteract(player, InteractionHand.MAIN_HAND);
			}
			for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(6.0))) {
				discs += item.getItem().is(Bloom.MUSIC_DISC_BLOOMBACK) ? item.getItem().getCount() : 0;
				item.discard();
			}
			back.discard();
			player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			check("brushing a Bloomback finds its disc now and then", discs > 4 && discs < 60, discs + " in " + tries + " brushes, 1 in " + Bloomback.DISC_IN + " expected");
		});
		// what plays where, and when
		final BlockPos home = server.computeOnServer(s -> player(s).blockPosition());
		for (String biome : new String[] {"nanotechbody:nanite_bloom", "nanotechbody:deep_bloom", "minecraft:plains"}) {
			server.runCommand("fillbiome " + (home.getX() - 12) + " " + Math.max(-64, home.getY() - 8) + " " + (home.getZ() - 12) + " " + (home.getX() + 12) + " " + (home.getY() + 12) + " " + (home.getZ() + 12) + " " + biome);
			for (String time : new String[] {"noon", "midnight"}) {
				server.runCommand("time set " + time);
				context.waitTicks(30);
				final String now = context.computeOnClient(Music1321Parts::playsNow);
				final String want = biome.endsWith("nanite_bloom") ? (time.equals("noon") ? "music.nanite_bloom" : "music.nanite_bloom.night") : biome.endsWith("deep_bloom") ? "music.deep_bloom" : null;
				check(biome + " at " + time, want == null ? !now.contains("bloom") : now.equals(want), now);
			}
		}
		server.runCommand("time set noon");
	}
}
