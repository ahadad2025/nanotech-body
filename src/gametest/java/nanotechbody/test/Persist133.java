package nanotechbody.test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.TameSentry;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Test-only: everything 1.33 keeps, written down, the world saved and left, opened again, and written down once more. */
final class Persist133 {
	private Persist133() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final BlockPos LEVER = new BlockPos(-3, GROUND + 1, 6);
	private static final BlockPos GATE = new BlockPos(0, GROUND + 1, 6);
	/** What changes by itself from one tick to the next, or is made up new every time. */
	private static final List<String> MOVES = List.of("Motion", "OnGround", "Air", "Fire", "fall_distance", "FallDistance", "HurtTime", "HurtByTimestamp", "DeathTime", "PortalCooldown", "Brain",
		"attributes", "Attributes", "Rotation", "Pos", "foodTickTimer", "current_impulse_context_reset_grace_time", "SleepTimer", "seenCredits", "XpSeed", "last_hurt_by_mob", "ticks_since_last_hurt_by_mob",
		"last_hurt_by_player", "last_hurt_by_player_memory_time", "raid_omen_position", "respawn", "warden_spawn_tracker", "recipeBook", "last_arrow_impact", "recovery_compass");

	static void say(final String text) {
		System.out.println("[nanotech-test] persist133: " + text);
	}

	private static ServerPlayer player(final MinecraftServer s) {
		return s.getPlayerList().getPlayers().get(0);
	}

	static CompoundTag nbt(final ServerLevel level, final Entity e) {
		final var out = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, level.registryAccess());
		e.saveWithoutId(out);
		return out.buildResult();
	}

	static void setUp(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("gamemode creative @a");
		server.runCommand("gamerule spawn_mobs false");
		server.runCommand("gamerule doMobSpawning false");
		server.runCommand("gamerule random_tick_speed 0");
		server.runCommand("gamerule randomTickSpeed 0");
		server.runCommand("tp @a 1.5 " + GROUND + " -3.5 0 5");
		context.waitTicks(30);
		server.runCommand("fill -16 " + GROUND + " -14 30 " + (GROUND + 12) + " 30 minecraft:air");
		server.runCommand("kill @e[type=!minecraft:player]");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL).withSuited(true));
			// what the Nether and the End give you, taken in
			final ItemStack coil = new ItemStack(nanotechbody.burnt.Burnt.HEAT_COIL);
			final ItemStack memory = new ItemStack(nanotechbody.lost.Lost.STRAY_MEMORY);
			Inside inside = Inside.of(p);
			for (ItemStack what : new ItemStack[] {coil, memory}) {
				final InsideKind kind = InsideKind.of(what);
				say(what + " goes in as " + kind);
				if (kind != null) {
					inside = inside.with(kind, what);
				}
			}
			p.setAttached(NanoAttachments.INSIDE, inside);
			// a gate that's open
			for (int dx = -1; dx <= 2; dx++) {
				for (int y = 0; y < 5; y++) {
					if (dx == -1 || dx == 2 || y == 0 || y == 4) {
						final boolean gap = dx == -1 && (y == 1 || y == 2);
						level.setBlockAndUpdate(new BlockPos(dx, GROUND + y, 6), gap ? Bloom.LATTICE.defaultBlockState() : Blocks.OBSIDIAN.defaultBlockState());
					}
				}
			}
			level.setBlockAndUpdate(new BlockPos(-2, GROUND + 1, 6), Bloom.LATTICE.defaultBlockState());
			level.setBlockAndUpdate(LEVER.below(), Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
			((LeverBlock) Blocks.LEVER).pull(level.getBlockState(LEVER), level, LEVER, p);
		});
		// lattice with parts in it, on a line with a signal
		final String[] line = {"minecraft:redstone_block", "nanotechbody:lattice", "nanotechbody:lattice_repeater[delay=3,facing=west]", "nanotechbody:lattice", "nanotechbody:lattice_comparator[facing=west]",
			"nanotechbody:lattice_bulb[kind=5]", "nanotechbody:lattice", "nanotechbody:lattice_observer[facing=up]", "nanotechbody:lattice_torch[facing=up]", "nanotechbody:lattice"};
		for (int i = 0; i < line.length; i++) {
			server.runCommand("setblock " + (6 + i) + " " + (GROUND + 1) + " 10 " + line[i]);
		}
		server.runCommand("setblock 4 " + GROUND + " 14 nanotechbody:signal_core");
		server.runCommand("setblock -6 " + GROUND + " 10 nanotechbody:burnt_sentry");
		server.runCommand("setblock -8 " + GROUND + " 10 nanotechbody:slag_lump");
		server.runCommand("setblock -10 " + (GROUND + 2) + " 10 nanotechbody:nanite_pool");
		server.runCommand("summon nanotechbody:tumbler 10.5 " + GROUND + " 4.5 {Dye:4,PersistenceRequired:1b,NoAI:1b,CustomName:\"dyed tumbler\"}");
		server.runCommand("summon nanotechbody:tumbler 12.5 " + GROUND + " 4.5 {Kiln:1b,PersistenceRequired:1b,NoAI:1b,CustomName:\"kiln tumbler\"}");
		server.runCommand("summon nanotechbody:cinder 14.5 " + GROUND + " 4.5 {Asleep:1b,PersistenceRequired:1b,NoAI:1b,CustomName:\"cinder asleep\"}");
		server.runCommand("summon nanotechbody:cinder 16.5 " + GROUND + " 4.5 {Asleep:0b,PersistenceRequired:1b,NoAI:1b,CustomName:\"cinder awake\"}");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			for (var type : BuiltInRegistries.ENTITY_TYPE) {
				if (BuiltInRegistries.ENTITY_TYPE.getKey(type).toString().startsWith("nanotechbody:") && make(type, level) instanceof TameSentry sentry) {
					sentry.setPos(8.5, GROUND + 3, 16.5);
					sentry.setCustomName(net.minecraft.network.chat.Component.literal("my sentry"));
					sentry.setPersistenceRequired();
					sentry.setAttached(TameSentry.OWNER, p.getUUID());
					sentry.setAttached(TameSentry.POST, new TameSentry.Post(List.of(new Vec3(8.5, GROUND + 3, 16.5), new Vec3(12.5, GROUND + 3, 18.5), new Vec3(8.5, GROUND + 3, 20.5)), true, 40.0F,
						Optional.of(new BlockPos(8, GROUND, 16))));
					level.addFreshEntity(sentry);
				}
			}
		});
		context.waitTicks(100);
	}

	private static Entity make(final net.minecraft.world.entity.EntityType<?> type, final ServerLevel level) {
		return type.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
	}

	static Map<String, String> dump(final TestServerContext server) {
		return server.computeOnServer(s -> {
			final Map<String, String> out = new LinkedHashMap<>();
			final ServerLevel level = s.overworld();
			for (BlockPos at : BlockPos.betweenClosed(new BlockPos(-14, GROUND, -10), new BlockPos(28, GROUND + 10, 28))) {
				final BlockState state = level.getBlockState(at);
				if (!state.isAir() && !BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("pale_")) {
					out.put("block " + at.toShortString(), state.toString().replace("Block{", "").replace("}", ""));
				}
				final BlockEntity its = level.getBlockEntity(at);
				if (its != null) {
					keys(out, "block entity " + at.toShortString(), its.saveWithoutMetadata(level.registryAccess()));
				}
			}
			for (Entity e : level.getAllEntities()) {
				final String id = BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
				if (e instanceof ServerPlayer) {
					keys(out, "you", nbt(level, e));
				} else if (id.startsWith("nanotechbody:")) {
					keys(out, id + " " + (e.getCustomName() == null ? "" : e.getCustomName().getString()), nbt(level, e));
				}
			}
			return out;
		});
	}

	private static void keys(final Map<String, String> out, final String whose, final CompoundTag tag) {
		for (String key : new java.util.TreeSet<>(names(tag))) {
			if (!MOVES.contains(key)) {
				if (key.equals("fabric:attachments") || key.equals("neoforge:attachments")) {
					keys(out, whose + " " + key, (CompoundTag) tag.get(key));
				} else {
					out.put(whose + ": " + key, String.valueOf(tag.get(key)));
				}
			}
		}
	}

	private static java.util.Set<String> names(final CompoundTag tag) {
		return tag.keySet();
	}

	static void compare(final Map<String, String> before, final Map<String, String> after) {
		int same = 0;
		final List<String> differ = new ArrayList<>();
		for (Map.Entry<String, String> e : before.entrySet()) {
			if (e.getValue().equals(after.get(e.getKey()))) {
				same++;
			} else {
				differ.add(e.getKey() + ": before " + shorten(e.getValue()) + " | after " + shorten(after.get(e.getKey())));
			}
		}
		for (String key : after.keySet()) {
			if (!before.containsKey(key)) {
				differ.add(key + ": only after: " + shorten(after.get(key)));
			}
		}
		say("the same after opening the world again: " + same + " of " + before.size());
		differ.forEach(d -> say("DIFFERENT " + d));
	}

	private static String shorten(final String s) {
		return s == null ? "(gone)" : s.length() > 300 ? s.substring(0, 300) + "..." : s;
	}

	/** Does it all still work? */
	static void works(final ClientGameTestContext context, final TestServerContext server) {
		say("the gate after opening the world again: " + server.computeOnServer(s -> s.overworld().getBlockState(GATE)));
		server.runOnServer(s -> ((LeverBlock) Blocks.LEVER).pull(s.overworld().getBlockState(LEVER), s.overworld(), LEVER, player(s)));
		context.waitTicks(20);
		say("lever off: " + server.computeOnServer(s -> s.overworld().getBlockState(GATE)));
		server.runOnServer(s -> ((LeverBlock) Blocks.LEVER).pull(s.overworld().getBlockState(LEVER), s.overworld(), LEVER, player(s)));
		context.waitTicks(20);
		say("lever on: " + server.computeOnServer(s -> s.overworld().getBlockState(GATE)));
		server.runCommand("setblock 6 " + (GROUND + 1) + " 10 minecraft:air");
		context.waitTicks(30);
		say("the line without its signal: " + server.computeOnServer(s -> {
			final StringBuilder b = new StringBuilder();
			for (int i = 1; i < 10; i++) {
				b.append(s.overworld().getBlockState(new BlockPos(6 + i, GROUND + 1, 10)).toString().replace("Block{nanotechbody:", "").replace("}", "")).append(' ');
			}
			return b.toString();
		}));
	}

	static void run(final ClientGameTestContext context) {
		var world = context.worldBuilder().create();
		final var save = world.getWorldSave();
		world.getConnection().waitForChunksRender();
		setUp(context, world.getServer());
		final Map<String, String> before = dump(world.getServer());
		say("written down: " + before.size() + " things");
		for (Map.Entry<String, String> e : before.entrySet()) {
			if (!e.getKey().startsWith("block ") && !e.getKey().startsWith("you:")) {
				say("  " + e.getKey() + " = " + shorten(e.getValue()));
			}
		}
		world.close();
		say("saved and left");
		world = save.open();
		world.getConnection().waitForChunksRender();
		context.waitTicks(20);
		compare(before, dump(world.getServer()));
		works(context, world.getServer());
		world.close();
		say("done");
	}
}
