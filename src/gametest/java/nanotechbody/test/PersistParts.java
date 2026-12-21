package nanotechbody.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.bloom.Bloomback;
import nanotechbody.bloom.Lurker;
import nanotechbody.bloom.Tumbler;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * (1.25.0; NANOTECH_PERSIST=1, a game of its own) Save, quit and come back: a world with a player who took in maxed-out
 * nanites (every upgrade, enchantment and carried item), suited, with energy part spent, colors, a look, a marker; and the
 * Bloom's creatures in odd states (a shut Lurker, a bare Bloomback, a little one, a tamed Tumbler sitting with something
 * in it, a gold Glimmer). Everything the mod keeps is written down before and after, and compared.
 */
@SuppressWarnings("UnstableApiUsage")
final class PersistParts {
	private PersistParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;

	private static void log(final String text) {
		System.out.println("[nanotech-test] persist125: " + text);
	}

	static void run(final ClientGameTestContext context) {
		TestSingleplayerContext world = context.worldBuilder().create();
		final TestWorldSave save = world.getWorldSave();
		world.getConnection().waitForChunksRender();
		setUp(context, world.getServer());
		final Map<String, String> before = dump(context, world.getServer());
		log("written down before: " + before.size() + " things");
		ActionScreenshots.snap(context, "persist125-before");
		world.close();
		log("saved and quit");
		world = save.open();
		world.getConnection().waitForChunksRender();
		context.waitTicks(40);
		final Map<String, String> after = dump(context, world.getServer());
		ActionScreenshots.snap(context, "persist125-after");
		int same = 0;
		final List<String> differ = new ArrayList<>();
		for (Map.Entry<String, String> e : before.entrySet()) {
			final String now = after.get(e.getKey());
			if (e.getValue().equals(now)) {
				same++;
			} else {
				differ.add(e.getKey() + ": before " + shorten(e.getValue()) + " | after " + shorten(now));
			}
		}
		for (String key : after.keySet()) {
			if (!before.containsKey(key)) {
				differ.add(key + ": new after reopening: " + shorten(after.get(key)));
			}
		}
		log("the same after reopening: " + same + " of " + before.size());
		for (String d : differ) {
			log("DIFFERENT " + d);
		}
		world.close();
		log("done");
	}

	private static String shorten(final String s) {
		return s == null ? "(none)" : s.length() > 400 ? s.substring(0, 400) + "..." : s;
	}

	private static void setUp(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("gamemode survival @a");
		server.runCommand("difficulty normal");
		server.runCommand("gamerule advance_time false");
		server.runCommand("time set noon");
		server.runCommand("tp @a 0.5 " + GROUND + " 0.5 0 10");
		server.runCommand("nanoworld costs on");
		context.waitTicks(20);
		// maxed-out nanites, taken in with a right-click
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			p.setItemInHand(InteractionHand.MAIN_HAND, nanotechbody.server.MaxNanites.make(s.registryAccess()));
		});
		context.waitTicks(3);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(20);
		// suited, a little energy spent, colors, a look, a marker
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			NanoServer.setForm(p, NanoAttachments.get(p).withSuited(true).withForm(NanoForm.HUMAN));
			p.setAttached(NanoAttachments.ENERGY, 37.5F);
		});
		context.runOnClient(client -> {
			nanotechbody.client.NanoSettings.setSuitColors(nanotechbody.form.SuitColors.paletteIndex(5, 7), nanotechbody.form.SuitColors.paletteIndex(12, 3));
			nanotechbody.client.NanoSettings.looks = 0x0A0B0C;
			nanotechbody.client.NanoSettings.looksMore = 2;
			nanotechbody.client.NanoInput.sendLooks();
			nanotechbody.client.NanoInput.send(new nanotechbody.net.NanoPayloads.MarkerEdit(nanotechbody.server.MarkerServer.ADD, new BlockPos(30, GROUND, 40),
				"Home"));
		});
		context.waitTicks(20);
		// the Bloom's creatures in odd states, and a few blocks of the mod's
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			final Lurker shut = BloomMobs.LURKER.spawn(level, new BlockPos(4, GROUND, 6), EntitySpawnReason.SPAWN_ITEM_USE);
			shut.setPersistenceRequired();
			shut.setCustomName(net.minecraft.network.chat.Component.literal("shut lurker"));
			final Bloomback bare = BloomMobs.BLOOMBACK.spawn(level, new BlockPos(-4, GROUND, 6), EntitySpawnReason.SPAWN_ITEM_USE);
			bare.setPersistenceRequired();
			bare.setBare(true);
			bare.setCustomName(net.minecraft.network.chat.Component.literal("bare bloomback"));
			final Bloomback baby = BloomMobs.BLOOMBACK.spawn(level, new BlockPos(-6, GROUND, 8), EntitySpawnReason.SPAWN_ITEM_USE);
			baby.setPersistenceRequired();
			baby.setBaby(true);
			baby.setCustomName(net.minecraft.network.chat.Component.literal("baby bloomback"));
			final Tumbler tumbler = BloomMobs.TUMBLER.spawn(level, new BlockPos(0, GROUND, 8), EntitySpawnReason.SPAWN_ITEM_USE);
			tumbler.setPersistenceRequired();
			tumbler.tame(p);
			tumbler.setOrderedToSit(true);
			tumbler.getInventory().addItem(new ItemStack(Items.DIAMOND, 3));
			tumbler.setCustomName(net.minecraft.network.chat.Component.literal("my tumbler"));
			final var glimmer = BloomMobs.GLIMMER.spawn(level, new BlockPos(2, GROUND + 1, 10), EntitySpawnReason.SPAWN_ITEM_USE);
			glimmer.setPersistenceRequired();
			glimmer.setCustomName(net.minecraft.network.chat.Component.literal("a glimmer"));
			level.setBlockAndUpdate(new BlockPos(6, GROUND, 0), Bloom.BLOOM_CORE.defaultBlockState());
			// (1.26–1.28) a saddled Bloomback in storm bloom, a Storm Sentry, a Cube Cache with things in it and a Tumbler
			// that calls it home, a charged Lattice block (it fades a minute after it's struck), a Nanite Pool
			final Bloomback storm = BloomMobs.BLOOMBACK.spawn(level, new BlockPos(-8, GROUND, 4), EntitySpawnReason.SPAWN_ITEM_USE);
			storm.setPersistenceRequired();
			storm.setItemSlot(net.minecraft.world.entity.EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
			storm.setStorm(true);
			storm.setCustomName(net.minecraft.network.chat.Component.literal("storm bloomback"));
			final nanotechbody.bloom.Sentry sentry = BloomMobs.SENTRY.spawn(level, new BlockPos(12, GROUND, 8), EntitySpawnReason.SPAWN_ITEM_USE);
			sentry.setPersistenceRequired();
			sentry.setNoAi(true);
			sentry.setStorm(true);
			sentry.setCustomName(net.minecraft.network.chat.Component.literal("storm sentry"));
			final BlockPos cache = new BlockPos(8, GROUND, 0);
			level.setBlockAndUpdate(cache, Bloom.CUBE_CACHE.defaultBlockState());
			if (level.getBlockEntity(cache) instanceof nanotechbody.bloom.CubeCacheBlockEntity box) {
				box.setItem(0, new ItemStack(Items.EMERALD, 5));
			}
			final Tumbler home = BloomMobs.TUMBLER.spawn(level, new BlockPos(8, GROUND, 3), EntitySpawnReason.SPAWN_ITEM_USE);
			home.setPersistenceRequired();
			home.tame(p);
			home.callHome(cache);
			home.setCustomName(net.minecraft.network.chat.Component.literal("home tumbler"));
			level.setBlockAndUpdate(new BlockPos(10, GROUND, 0), Bloom.LATTICE.defaultBlockState());
			nanotechbody.bloom.LatticeBlock.charge(level, new BlockPos(10, GROUND, 0));
			level.setBlockAndUpdate(new BlockPos(12, GROUND - 1, 0), Bloom.NANITE_POOL.defaultBlockState());
		});
		context.waitTicks(40);
	}

	/** Everything the mod keeps, written down: the player's attachments, the world's, and the named creatures. */
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static Map<String, String> dump(final ClientGameTestContext context, final TestServerContext server) {
		final Map<String, String> out = new LinkedHashMap<>();
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			final ServerLevel level = s.overworld();
			final var ops = s.registryAccess().createSerializationContext(NbtOps.INSTANCE);
			for (java.lang.reflect.Field f : NanoAttachments.class.getDeclaredFields()) {
				if (!AttachmentType.class.isAssignableFrom(f.getType())) {
					continue;
				}
				try {
					final AttachmentType type = (AttachmentType) f.get(null);
					if (!type.isPersistent()) {
						continue;
					}
					for (Object[] target : new Object[][] {{"player", p}, {"overworld", level}}) {
						final Object value = ((AttachmentTarget) target[1]).getAttached(type);
						if (value == null) {
							continue;
						}
						final com.mojang.serialization.DataResult<?> result = type.persistenceCodec().encodeStart(ops, value);
						final String encoded = result.result().map(String::valueOf).orElse("(couldn't write)");
						out.put(target[0] + " " + f.getName(), encoded);
					}
				} catch (IllegalAccessException e) {
					throw new IllegalStateException(e);
				}
			}
			out.put("player health/food", String.format(Locale.ROOT, "%.1f %d", p.getHealth(), p.getFoodData().getFoodLevel()));
			out.put("player position", String.format(Locale.ROOT, "%.2f %.2f %.2f", p.getX(), p.getY(), p.getZ()));
			for (Entity e : level.getAllEntities()) {
				if (e.getCustomName() == null) {
					continue;
				}
				final String name = e.getCustomName().getString();
				final StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "%s at %.2f %.2f %.2f", e.getType().getDescription().getString(),
					e.getX(), e.getY(), e.getZ()));
				if (e instanceof Lurker l) {
					b.append(", ").append(l.hidden() ? "shut" : "open");
				}
				if (e instanceof Bloomback bb) {
					b.append(", bare ").append(bb.bare()).append(", baby ").append(bb.isBaby());
					try {
						final var regrow = Bloomback.class.getDeclaredField("regrow");
						regrow.setAccessible(true);
						b.append(", regrows in ").append(regrow.getInt(bb) / 20 / 10 * 10).append("ish s");
					} catch (ReflectiveOperationException x) {
						throw new IllegalStateException(x);
					}
				}
				if (e instanceof Bloomback bb) {
					b.append(", saddled ").append(bb.isSaddled()).append(", storm ").append(bb.storm());
				}
				if (e instanceof nanotechbody.bloom.Sentry se) {
					b.append(", storm ").append(se.storm());
				}
				if (e instanceof Tumbler t) {
					b.append(", home ").append(t.cache() == null ? "none" : t.cache().toShortString());
				}
				if (e instanceof Tumbler t) {
					b.append(", owner ").append(t.getOwner() == p ? "you" : String.valueOf(t.getOwner())).append(", sitting ").append(t.isOrderedToSit())
						.append(", carries ").append(t.getInventory().getItem(0)).append(", shows ").append(t.shown());
				}
				if (e instanceof nanotechbody.bloom.Glimmer g) {
					b.append(", color ").append(g.variant());
				}
				out.put("creature " + name, b.toString());
			}
			out.put("block at 6 0", level.getBlockState(new BlockPos(6, GROUND, 0)).toString());
			out.put("block at 8 0", level.getBlockState(new BlockPos(8, GROUND, 0)).toString() + (level.getBlockEntity(new BlockPos(8, GROUND, 0))
				instanceof nanotechbody.bloom.CubeCacheBlockEntity box ? ", holding " + box.getItem(0) : ""));
			out.put("block at 10 0", level.getBlockState(new BlockPos(10, GROUND, 0)).toString());
			out.put("block at 12 -1 0", level.getBlockState(new BlockPos(12, GROUND - 1, 0)).toString());
		});
		// what the player's own game knows (synced from the server)
		context.runOnClient(client -> {
			final var state = NanoAttachments.get(client.player);
			out.put("client: absorbed, suited, form", state.absorbed() + " " + state.suited() + " " + state.form());
			out.put("client: suit colors", String.valueOf(client.player.getAttached(NanoAttachments.SUIT_COLORS)));
			out.put("client: looks", String.valueOf(client.player.getAttached(NanoAttachments.LOOKS)) + " " + client.player.getAttached(NanoAttachments.LOOKS_MORE));
		});
		return out;
	}
}
