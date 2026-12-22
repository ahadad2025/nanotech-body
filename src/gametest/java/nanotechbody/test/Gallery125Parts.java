package nanotechbody.test;

import java.util.Locale;
import nanotechbody.bloom.Bloom;
import nanotechbody.bloom.BloomMobs;
import nanotechbody.bloom.Bloomback;
import nanotechbody.bloom.Lurker;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 1.25.0's big test pass: the Bloom's new creatures with their own minds (not frozen for pictures), what the suit's senses
 * make of a sleeping Lurker, mob copies of the Bloom's creatures, the suit in the Nether and the End, a crowd of Bloom
 * creatures, and (in a normal world) what really comes to a Bloom at night.
 */
final class Gallery125Parts {
	private Gallery125Parts() {
	}

	private static final int X = -58000;
	private static final double CX = X + 0.5;
	private static final double CZ = 0.5;
	private static final int GROUND = ActionScreenshots.GROUND;

	private static void log(final String part, final String text) {
		System.out.println("[nanotech-test] " + part + ": " + text);
	}

	private static ServerPlayer player(final net.minecraft.server.MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	/** A patch of the Bloom 33 blocks across, empty above, at night, you in survival with nanites in you. */
	private static void setup(final ClientGameTestContext context, final TestServerContext server, final int x) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d %.1f 0 10", x + 0.5, GROUND, CZ));
		context.waitTicks(30);
		server.runCommand("fill " + (x - 16) + " " + GROUND + " -16 " + (x + 16) + " " + (GROUND + 12) + " 16 minecraft:air");
		server.runCommand("fill " + (x - 16) + " " + (GROUND - 1) + " -16 " + (x + 16) + " " + (GROUND - 1) + " 16 nanotechbody:bloom_moss");
		server.runCommand("fillbiome " + (x - 16) + " " + (GROUND - 4) + " -16 " + (x + 16) + " " + (GROUND + 16) + " 16 nanotechbody:nanite_bloom");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("effect clear @a");
		server.runCommand("clear @a");
		server.runCommand("weather clear");
		server.runCommand("gamerule advance_time false");
		server.runCommand("time set midnight");
		server.runCommand("difficulty normal");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:instant_health 1 5 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven()
				.withFeatures(NanoFeatures.ALL).withSuited(false).withChill(0L));
			p.getFoodData().setFoodLevel(20);
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		context.waitTicks(10);
	}

	private static Lurker lurker(final ServerLevel level, final double x, final double z) {
		final Lurker lurker = BloomMobs.LURKER.spawn(level, BlockPos.containing(x, GROUND, z), EntitySpawnReason.SPAWN_ITEM_USE);
		lurker.setPersistenceRequired();
		return lurker;
	}

	private static void tp(final TestServerContext server, final double x, final double y, final double z, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", x, y, z, yaw, pitch));
	}

	private static String state(final Lurker l, final ServerPlayer p) {
		return String.format(Locale.ROOT, "%s, target %s, health %.1f, at %.2f %.2f %.2f, %.1f blocks from you",
			l.hidden() ? "shut" : "open", l.getTarget() == p ? "you" : l.getTarget() == null ? "none" : l.getTarget().getType().getDescription().getString(),
			l.getHealth(), l.getX() - X, l.getY() - GROUND, l.getZ(), l.distanceTo(p));
	}

	// ------------------------------------------------------------------------------------------------ the Lurker

	/**
	 * (NANOTECH_ONLY=lurker125) A Lurker with its own mind: shut at 8 blocks, open at 3 (at night, in survival), biting;
	 * settles back down after you're gone (square on its block); stays shut while you sneak past; by day stays shut until
	 * hit, and takes half again the damage; and you can stand on one.
	 */
	static void lurker(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "lurker125";
		setup(context, server, X);
		final Lurker[] one = new Lurker[1];
		server.runOnServer(s -> one[0] = lurker(s.overworld(), CX, CZ + 8.0));
		tp(server, CX, GROUND, CZ, 0.0F, 10.0F);
		context.waitTicks(40);
		server.runOnServer(s -> log(part, "8 blocks away, at night: " + state(one[0], player(s)) + " (expect shut)"));
		// walk up to it: within 4 blocks it wakes
		tp(server, CX, GROUND, CZ + 5.0, 0.0F, 10.0F);
		server.runCommand("effect give @a minecraft:resistance 60 3 true");
		context.waitTicks(20);
		server.runOnServer(s -> log(part, "3 blocks away: " + state(one[0], player(s)) + " (expect open, target you)"));
		ActionScreenshots.snap(context, "lurker125-wakes");
		final float[] before = new float[1];
		server.runOnServer(s -> before[0] = player(s).getHealth());
		context.waitTicks(100);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "after 5 seconds by it (resistance IV): your health %.1f -> %.1f (expect lower); %s",
			before[0], player(s).getHealth(), state(one[0], player(s)))));
		// lose it: 40 blocks off, and it settles down again on its own
		tp(server, CX, GROUND, CZ - 14.0, 0.0F, 10.0F);
		server.runCommand("effect give @a minecraft:instant_health 1 5 true");
		server.runOnServer(s -> {
			// (a long way off, in creative where nothing hunts you: it can't follow)
			player(s).setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		});
		context.waitTicks(320);
		server.runOnServer(s -> {
			final Lurker l = one[0];
			log(part, "16 seconds after you got away: " + state(l, player(s)) + String.format(Locale.ROOT,
				", square on its block: %s (expect shut, centred)", Math.abs(l.getX() - Math.floor(l.getX()) - 0.5) < 0.01 && Math.abs(l.getZ() - Math.floor(l.getZ()) - 0.5) < 0.01));
			player(s).setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			l.discard();
		});
		// sneaking past: it sleeps on
		final Lurker[] two = new Lurker[1];
		server.runOnServer(s -> two[0] = lurker(s.overworld(), CX + 6.0, CZ + 6.0));
		tp(server, CX + 6.0, GROUND, CZ, 0.0F, 10.0F);
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(5);
		tp(server, CX + 6.0, GROUND, CZ + 4.2, 0.0F, 10.0F);
		context.waitTicks(60);
		server.runOnServer(s -> log(part, "sneaking 2 blocks from it for 3 seconds: " + state(two[0], player(s)) + " (expect shut)"));
		context.getInput().releaseKey(options -> options.keyShift);
		context.waitTicks(20);
		server.runOnServer(s -> log(part, "then standing up: " + state(two[0], player(s)) + " (expect open)"));
		server.runOnServer(s -> two[0].discard());
		// by day: shut even right next to you, until you hit it (half again the damage)
		server.runCommand("time set noon");
		final Lurker[] three = new Lurker[1];
		server.runOnServer(s -> three[0] = lurker(s.overworld(), CX - 6.0, CZ + 6.0));
		tp(server, CX - 6.0, GROUND, CZ + 4.0, 0.0F, 10.0F);
		context.waitTicks(60);
		server.runOnServer(s -> log(part, "by day, 2 blocks from it for 3 seconds: " + state(three[0], player(s)) + " (expect shut)"));
		server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD)));
		// a full-strength swing: wait out the sword's swing time
		context.waitTicks(20);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final float health = three[0].getHealth();
			// feet on the ground: no critical hit
			p.resetFallDistance();
			p.setOnGround(true);
			p.attack(three[0]);
			log(part, String.format(Locale.ROOT, "hit asleep with an iron sword (6): health %.1f -> %.1f (expect 9 lost), %s", health,
				three[0].getHealth(), three[0].hidden() ? "still shut" : "awake"));
		});
		context.waitTicks(30);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final float health = three[0].getHealth();
			// feet on the ground: no critical hit
			p.resetFallDistance();
			p.setOnGround(true);
			p.attack(three[0]);
			log(part, String.format(Locale.ROOT, "hit awake: health %.1f -> %.1f (expect 6 lost)", health, three[0].getHealth()));
			three[0].discard();
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		// standing on one, by day (it stays shut, and holds you up)
		final Lurker[] four = new Lurker[1];
		server.runOnServer(s -> four[0] = lurker(s.overworld(), CX, CZ - 8.0));
		context.waitTicks(5);
		final double[] top = new double[3];
		server.runOnServer(s -> {
			top[0] = four[0].getX();
			top[1] = four[0].getY() + 1.2;
			top[2] = four[0].getZ();
		});
		// commands go from the test thread, not the server's
		tp(server, top[0], top[1], top[2], 0.0F, 30.0F);
		context.waitTicks(40);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, String.format(Locale.ROOT, "standing on a shut one: your feet %.2f above the ground, on ground %s (expect about 0.98, true); it %s",
				p.getY() - GROUND, p.onGround(), four[0].hidden() ? "stays shut" : "woke"));
		});
		ActionScreenshots.snap(context, "lurker125-standing");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set midnight");
		log(part, "done");
	}

	// ------------------------------------------------------------------------------------------------ the Bloomback

	private static Bloomback bloomback(final ServerLevel level, final double x, final double z) {
		final Bloomback b = BloomMobs.BLOOMBACK.spawn(level, BlockPos.containing(x, GROUND, z), EntitySpawnReason.SPAWN_ITEM_USE);
		b.setPersistenceRequired();
		return b;
	}

	private static int around(final ServerLevel level, final Vec3 at, final double r, final net.minecraft.world.item.Item item) {
		int n = 0;
		for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(r))) {
			if (e.getItem().is(item)) {
				n += e.getItem().getCount();
			}
		}
		return n;
	}

	/**
	 * (NANOTECH_ONLY=bloomback125) A Bloomback with its own mind: a brush takes a Glow Nanite off its back (and wears the
	 * brush), a bare one gives nothing more, a Cube Bloom grows its garden back at once, it grows back by itself in time,
	 * Cube Blooms lead it and breed two of them, and a herd plants Cube Blooms on the moss.
	 */
	static void bloomback(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "bloomback125";
		final int x = X + 40;
		setup(context, server, x);
		server.runCommand("time set noon");
		final Bloomback[] b = new Bloomback[2];
		server.runOnServer(s -> {
			b[0] = bloomback(s.overworld(), x + 0.5, CZ + 3.0);
			b[1] = bloomback(s.overworld(), x + 2.5, CZ + 3.0);
			b[0].setNoAi(true);
		});
		tp(server, x + 0.5, GROUND, CZ, 0.0F, 20.0F);
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ServerLevel level = s.overworld();
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
			final var result = p.interactOn(b[0], InteractionHand.MAIN_HAND, b[0].position());
			log(part, String.format(Locale.ROOT, "brushed: %s, bare %s, Glow Nanites dropped %d, brush worn %d (expect success, true, 1, 16)", result,
				b[0].bare(), around(level, b[0].position(), 3.0, nanotechbody.gadget.Gadgets.GLOW_NANITES), p.getMainHandItem().getDamageValue()));
			final var again = p.interactOn(b[0], InteractionHand.MAIN_HAND, b[0].position());
			log(part, String.format(Locale.ROOT, "brushed again while bare: %s, Glow Nanites now %d (expect no more: 1)", again,
				around(level, b[0].position(), 3.0, nanotechbody.gadget.Gadgets.GLOW_NANITES)));
		});
		context.waitTicks(5);
		ActionScreenshots.snap(context, "bloomback125-bare");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Bloom.CUBE_BLOOM_ITEM, 4));
			final var fed = p.interactOn(b[0], InteractionHand.MAIN_HAND, b[0].position());
			log(part, String.format(Locale.ROOT, "fed a Cube Bloom while bare: %s, bare %s, Cube Blooms left %d (expect false, 3)", fed, b[0].bare(),
				p.getMainHandItem().getCount()));
		});
		// growing back by itself: brushed, then its time nearly run out
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
			p.interactOn(b[0], InteractionHand.MAIN_HAND, b[0].position());
			try {
				final var regrow = Bloomback.class.getDeclaredField("regrow");
				regrow.setAccessible(true);
				regrow.setInt(b[0], 20);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		context.waitTicks(40);
		server.runOnServer(s -> log(part, "brushed, with its time run down: bare " + b[0].bare() + " (expect false: grown back)"));
		// Cube Blooms lead it
		server.runOnServer(s -> {
			b[0].discard();
			player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Bloom.CUBE_BLOOM_ITEM, 8));
			b[1].snapTo(x + 0.5, GROUND, CZ + 9.0, 180.0F, 0.0F);
		});
		tp(server, x + 0.5, GROUND, CZ, 0.0F, 20.0F);
		context.waitTicks(5);
		final double[] start = new double[1];
		server.runOnServer(s -> start[0] = b[1].distanceTo(player(s)));
		context.waitTicks(140);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "holding Cube Blooms: one 9 blocks off came from %.1f to %.1f blocks (expect under 4)",
			start[0], b[1].distanceTo(player(s)))));
		// breeding
		final Bloomback[] pair = new Bloomback[1];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			pair[0] = bloomback(s.overworld(), b[1].getX() + 1.5, b[1].getZ());
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Bloom.CUBE_BLOOM_ITEM, 8));
			p.interactOn(b[1], InteractionHand.MAIN_HAND, b[1].position());
			p.interactOn(pair[0], InteractionHand.MAIN_HAND, pair[0].position());
			log(part, "fed two: in love " + b[1].isInLove() + " and " + pair[0].isInLove() + " (expect true, true)");
		});
		context.waitTicks(200);
		server.runOnServer(s -> {
			final long babies = s.overworld().getEntitiesOfClass(Bloomback.class, new AABB(x - 16, GROUND - 2, -16, x + 16, GROUND + 6, 16), Bloomback::isBaby).size();
			log(part, "10 seconds later: " + babies + " baby Bloombacks (expect 1)");
		});
		ActionScreenshots.snap(context, "bloomback125-family");
		// a herd on the moss plants Cube Blooms: six for a minute in a pen
		server.runCommand("kill @e[type=!player]");
		server.runCommand("fill " + (x - 6) + " " + GROUND + " -6 " + (x + 6) + " " + (GROUND + 1) + " 6 minecraft:oak_fence hollow");
		server.runCommand("fill " + (x - 5) + " " + GROUND + " -5 " + (x + 5) + " " + (GROUND + 1) + " 5 minecraft:air");
		final int[] blooms = new int[1];
		server.runOnServer(s -> {
			for (int i = 0; i < 6; i++) {
				bloomback(s.overworld(), x - 3.5 + (i % 3) * 3.0, -2.0 + (i / 3) * 4.0);
			}
			blooms[0] = count(s.overworld(), x);
		});
		tp(server, x + 0.5, GROUND + 6.0, -12.0, 0.0F, 30.0F);
		server.runOnServer(s -> {
			player(s).setGameMode(net.minecraft.world.level.GameType.CREATIVE);
			player(s).getAbilities().flying = true;
			player(s).onUpdateAbilities();
		});
		context.waitTicks(1200);
		server.runOnServer(s -> {
			log(part, "six in a pen of moss for a minute: " + (count(s.overworld(), x) - blooms[0]) + " Cube Blooms planted (expect a few; on average 4.8 tries)");
			player(s).setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		});
		ActionScreenshots.snap(context, "bloomback125-planted");
		// and with mob griefing off, none (like a snow golem's trail)
		server.runCommand("gamerule mob_griefing false");
		server.runOnServer(s -> {
			blooms[0] = count(s.overworld(), x);
			player(s).setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		});
		context.waitTicks(1200);
		server.runOnServer(s -> {
			log(part, "another minute with mob griefing off: " + (count(s.overworld(), x) - blooms[0]) + " Cube Blooms planted (expect 0)");
			player(s).setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		});
		server.runCommand("gamerule mob_griefing true");
		server.runCommand("fill " + (x - 6) + " " + GROUND + " -6 " + (x + 6) + " " + (GROUND + 1) + " 6 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		log(part, "done");
	}

	private static int count(final ServerLevel level, final int x) {
		int n = 0;
		for (BlockPos pos : BlockPos.betweenClosed(x - 6, GROUND, -6, x + 6, GROUND, 6)) {
			if (level.getBlockState(pos).is(Bloom.CUBE_BLOOM)) {
				n++;
			}
		}
		return n;
	}

	// ------------------------------------------------------------------------------------------------ the senses

	/**
	 * (NANOTECH_ONLY=senses125) What the suit makes of a sleeping Lurker: the grapple arm's and the swarm shot's aim lock on
	 * to an open one near the crosshair but not a shut one (aimed right at, they find either), the rangefinder calls a shut
	 * one Bloom Moss, the sky view marks only the open one, a shut one doesn't keep you from your bed, and a grab wakes it.
	 */
	static void senses(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "senses125";
		final int x = X + 80;
		setup(context, server, x);
		final Lurker[] l = new Lurker[2];
		server.runOnServer(s -> {
			l[0] = lurker(s.overworld(), x + 0.5, CZ + 12.0);
			l[1] = lurker(s.overworld(), x + 6.5, CZ + 12.0);
			l[1].setHidden(false);
			l[0].setNoAi(true);
			l[1].setNoAi(true);
		});
		context.waitTicks(10);
		context.runOnClient(client -> {
			final var p = client.player;
			final Vec3 eye = p.getEyePosition();
			for (int k = 0; k < 2; k++) {
				final Entity e = client.level.getEntity(l[k].getId());
				final Vec3 at = e.getBoundingBox().getCenter();
				final Vec3 right = at.subtract(eye).normalize();
				// 6 degrees to the side of it: past what counts as aimed right at it (about 4 here), inside the lock-on (about 7)
				final double yaw = Math.atan2(-(at.x - eye.x), at.z - eye.z) + Math.toRadians(6.0);
				final double pitch = -Math.atan2(at.y - eye.y, Math.hypot(at.x - eye.x, at.z - eye.z));
				final Vec3 off = Vec3.directionFromRotation((float) Math.toDegrees(pitch), (float) Math.toDegrees(yaw));
				final String which = k == 0 ? "the shut one" : "the open one";
				log(part, String.format(Locale.ROOT, "%s: the arm aimed 6 degrees off finds %s, aimed at it %s; the swarm shot 6 degrees off %s, at it %s (expect nothing and the Lurker for the shut one, the Lurker each time for the open one)",
					which, name(nanotechbody.form.YankRules.aim(p, eye, off, null, true, true)), name(nanotechbody.form.YankRules.aim(p, eye, right, null, true, true)),
					name(nanotechbody.form.SwarmShotRules.aim(p, eye, off, null, true)), name(nanotechbody.form.SwarmShotRules.aim(p, eye, right, null, true))));
			}
		});
		// the rangefinder: right up to the shut one, looking at it (in creative, which doesn't wake it)
		server.runCommand("gamemode creative @a");
		tp(server, x + 0.5, GROUND, CZ + 9.5, 0.0F, 25.0F);
		context.waitTicks(10);
		context.runOnClient(client -> {
			try {
				final var target = nanotechbody.client.look.SuitHud.class.getDeclaredMethod("target", net.minecraft.client.Minecraft.class,
					net.minecraft.client.player.LocalPlayer.class, float.class);
				target.setAccessible(true);
				final String[] lines = (String[]) target.invoke(null, client, client.player, 1.0F);
				log(part, "the rangefinder on the shut one: " + (lines == null ? "nothing" : String.join(" / ", lines)) + " (expect Bloom Moss)"
					+ "; what the crosshair is on: " + (client.hitResult == null ? "nothing" : client.hitResult.getType()));
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
		// the sky view, 20 blocks up over them
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withSuited(true));
			p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
		});
		tp(server, x + 3.5, GROUND + 20.0, CZ + 4.0, 0.0F, 60.0F);
		context.waitTicks(40);
		context.runOnClient(client -> {
			final var creatures = nanotechbody.client.look.SkyView.creatures();
			log(part, String.format(Locale.ROOT, "the sky view (on %s, %d blocks up) marks: %s (expect only the open one)", nanotechbody.client.look.SkyView.active(),
				nanotechbody.client.look.SkyView.ground(), creatures.stream().map(c -> c.entity() instanceof Lurker lk ? (lk.hidden() ? "a shut Lurker" : "an open Lurker")
					: c.entity().getType().getDescription().getString()).toList()));
		});
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "keeps you from your bed: the shut one " + l[0].isPreventingPlayerRest(s.overworld(), p) + ", the open one "
				+ l[1].isPreventingPlayerRest(s.overworld(), p) + " (expect false, true)");
			NanoServer.setForm(p, NanoAttachments.get(p).withSuited(false));
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
			p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		});
		// a grab of the grapple arm wakes a shut one
		tp(server, x + 0.5, GROUND, CZ + 4.0, 0.0F, 10.0F);
		context.waitTicks(20);
		server.runOnServer(s -> l[0].setNoAi(false));
		context.runOnClient(client -> {
			final Entity e = client.level.getEntity(l[0].getId());
			final Vec3 eye = client.player.getEyePosition();
			final Vec3 at = e.getBoundingBox().getCenter();
			client.player.setYRot((float) Math.toDegrees(Math.atan2(-(at.x - eye.x), at.z - eye.z)));
			client.player.setXRot((float) -Math.toDegrees(Math.atan2(at.y - eye.y, Math.hypot(at.x - eye.x, at.z - eye.z))));
		});
		context.waitTicks(3);
		context.runOnClient(client -> {
			nanotechbody.client.NanoInput.send(new nanotechbody.net.NanoPayloads.Yank(l[0].getId()));
			nanotechbody.client.NanoInput.send(new nanotechbody.net.NanoPayloads.Action(nanotechbody.net.NanoPayloads.Action.YANK_PULL));
			nanotechbody.client.NanoInput.send(new nanotechbody.net.NanoPayloads.Action(nanotechbody.net.NanoPayloads.Action.UNYANK));
		});
		context.waitTicks(30);
		server.runOnServer(s -> log(part, "grabbed with the arm while shut: " + (l[0].hidden() ? "still shut" : "awake") + ", now "
			+ String.format(Locale.ROOT, "%.1f", l[0].distanceTo(player(s))) + " blocks from you (expect awake, pulled in)"));
		server.runCommand("kill @e[type=!player]");
		log(part, "done");
	}

	private static String name(final Entity e) {
		if (e == null) {
			return "nothing";
		}
		return e instanceof Lurker l ? (l.hidden() ? "the shut Lurker" : "the open Lurker") : e.getType().getDescription().getString();
	}

	// ------------------------------------------------------------------------------------------------ mob copies

	/** (NANOTECH_ONLY=copy125) A mob copy of each of the Bloom's six creatures: the copy, its size, and a picture of each. */
	static void copy(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "copy125";
		final int x = X + 120;
		setup(context, server, x);
		server.runCommand("time set noon");
		final java.util.List<EntityType<? extends Mob>> kinds = java.util.List.of(BloomMobs.BLOOMBACK, BloomMobs.LURKER, BloomMobs.TUMBLER,
			BloomMobs.SHARDLING, BloomMobs.SENTRY, BloomMobs.GLIMMER);
		for (EntityType<? extends Mob> kind : kinds) {
			final String id = EntityType.getKey(kind).getPath();
			ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
			server.runCommand("kill @e[type=!player]");
			tp(server, x + 0.5, GROUND, CZ, 0.0F, 15.0F);
			context.waitTicks(10);
			final Mob[] mob = new Mob[1];
			server.runOnServer(s -> {
				mob[0] = kind.create(s.overworld(), EntitySpawnReason.COMMAND);
				mob[0].snapTo(x + 0.5, GROUND + (kind == BloomMobs.GLIMMER ? 0.8 : kind == BloomMobs.SHARDLING || kind == BloomMobs.SENTRY ? 0.4 : 0.0), CZ + 3.0, 180.0F, 0.0F);
				mob[0].setNoAi(true);
				mob[0].setPersistenceRequired();
				s.overworld().addFreshEntity(mob[0]);
				if (mob[0] instanceof Lurker lk) {
					lk.setHidden(false);
				}
			});
			context.waitTicks(10);
			context.runOnClient(client -> {
				final Entity e = client.level.getEntity(mob[0].getId());
				final Vec3 eye = client.player.getEyePosition();
				final Vec3 at = e.getBoundingBox().getCenter();
				client.player.setYRot((float) Math.toDegrees(Math.atan2(-(at.x - eye.x), at.z - eye.z)));
				client.player.setXRot((float) -Math.toDegrees(Math.atan2(at.y - eye.y, Math.hypot(at.x - eye.x, at.z - eye.z))));
			});
			context.waitTicks(3);
			ActionScreenshots.doubleCrouch(context);
			context.waitTicks(40);
			ActionScreenshots.logCopy(server, "copying a " + id);
			server.runOnServer(s -> mob[0].discard());
			// from in front, third person
			context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(10);
			ActionScreenshots.snap(context, "copy125-" + id);
			context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		}
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		log(part, "done");
	}

	// ------------------------------------------------------------------------------------------------ other worlds

	/**
	 * (NANOTECH_ONLY=dims125) The suit in the Nether and the End: the visor's clock hidden where there's no day, the biome's
	 * name, gliding down and the thrusters climbing (over the End's void too), and back home.
	 */
	static void dims(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "dims125";
		setup(context, server, X + 160);
		// the same glide at home first, to compare with (3 seconds from a standstill, a little nose-down)
		final double[] home = new double[3];
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.GLIDER).withSuited(true));
			p.teleportTo(p.level(), X + 160.5, GROUND + 30.0, 0.5, java.util.Set.of(), 0.0F, 10.0F, true);
			home[0] = p.getX();
			home[1] = p.getY();
			home[2] = p.getZ();
		});
		context.getInput().holdKey(options -> options.keyUp);
		context.waitTicks(60);
		context.getInput().releaseKey(options -> options.keyUp);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, String.format(Locale.ROOT, "in the overworld gliding 3 seconds: %.1f blocks on, %.1f down, form %s (to compare)",
				Math.hypot(p.getX() - home[0], p.getZ() - home[2]), home[1] - p.getY(), NanoAttachments.get(p).form()));
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withSuited(false));
		});
		server.runCommand("effect give @a minecraft:slow_falling 10 0 true");
		context.waitTicks(20);
		server.runCommand("effect clear @a");
		for (String dim : new String[] {"the_nether", "the_end"}) {
			final int y = dim.equals("the_nether") ? 100 : 70;
			// there first, so the chunks are loaded for the building (slow falling meanwhile)
			server.runCommand("effect give @a minecraft:slow_falling 10 0 true");
			server.runCommand("execute in minecraft:" + dim + " run tp @a 2002.5 " + (y + 2) + " 2002.5 0 10");
			context.waitTicks(60);
			server.runCommand("effect clear @a");
			server.runCommand("execute in minecraft:" + dim + " run fill 2000 " + (y - 1) + " 2000 2004 " + (y - 1) + " 2004 minecraft:obsidian");
			server.runCommand("execute in minecraft:" + dim + " run fill 2000 " + y + " 2000 2004 " + (y + 6) + " 2004 minecraft:air");
			// a clear way for the glide (no netherrack or island to land on in the first 3 seconds)
			server.runCommand("execute in minecraft:" + dim + " run fill 1996 " + (y - 24) + " 2005 2008 " + (y + 10) + " 2045 minecraft:air");
			// and a floor at its bottom (the End has nothing under its islands)
			server.runCommand("execute in minecraft:" + dim + " run fill 1996 " + (y - 25) + " 2005 2008 " + (y - 25) + " 2045 minecraft:obsidian");
			server.runCommand("execute in minecraft:" + dim + " run tp @a 2002.5 " + y + " 2002.5 0 10");
			context.waitTicks(80);
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withSuited(true));
			});
			context.waitTicks(40);
			context.runOnClient(client -> log(part, String.format(Locale.ROOT, "in %s: the clock %s, the biome shown %s, suited %s", dim,
				nanotechbody.client.look.SuitHud.clock(client), nanotechbody.client.look.SuitHud.biomeName(), NanoAttachments.get(client.player).suited())));
			ActionScreenshots.snap(context, "dims125-" + dim);
			// off the edge as a glider for 3 seconds
			final double[] at = new double[3];
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.GLIDER));
				p.teleportTo(p.level(), 2002.5, y + 8.0, 2006.5, java.util.Set.of(), 0.0F, 10.0F, true);
				at[0] = p.getX();
				at[1] = p.getY();
				at[2] = p.getZ();
			});
			context.getInput().holdKey(options -> options.keyUp);
			context.waitTicks(60);
			context.getInput().releaseKey(options -> options.keyUp);
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				log(part, String.format(Locale.ROOT, "in %s gliding 3 seconds: %.1f blocks on, %.1f down, form %s (expect about as far on as at home, 9-11)", dim,
					Math.hypot(p.getX() - at[0], p.getZ() - at[2]), at[1] - p.getY(), NanoAttachments.get(p).form()));
				NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.THRUST));
				at[1] = p.getY();
			});
			context.getInput().holdKey(options -> options.keyJump);
			context.waitTicks(40);
			context.getInput().releaseKey(options -> options.keyJump);
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				log(part, String.format(Locale.ROOT, "in %s, 2 seconds on the thrusters: %.1f blocks up (expect up)", dim, p.getY() - at[1]));
				NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withSuited(false));
			});
			server.runCommand("effect give @a minecraft:slow_falling 10 0 true");
			context.waitTicks(20);
		}
		server.runCommand("execute in minecraft:overworld run tp @a " + (X + 160.5) + " " + GROUND + " 0.5 0 10");
		server.runCommand("effect clear @a");
		context.waitTicks(60);
		context.runOnClient(client -> log(part, String.format(Locale.ROOT, "home again: the clock %s, alive %s, health %.1f",
			nanotechbody.client.look.SuitHud.clock(client), client.player.isAlive(), client.player.getHealth())));
		log(part, "done");
	}

	// ------------------------------------------------------------------------------------------------ a crowd

	/** (NANOTECH_ONLY=stress125) 130 of the Bloom's creatures round you at night: the game's tick time and frame rate, before and with them. */
	static void stress(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "stress125";
		final int x = X + 200;
		setup(context, server, x);
		server.runCommand("gamemode creative @a");
		tp(server, x + 0.5, GROUND + 8.0, -14.0, 0.0F, 25.0F);
		server.runOnServer(s -> {
			player(s).getAbilities().flying = true;
			player(s).onUpdateAbilities();
		});
		context.waitTicks(100);
		final String before = measure(context, server);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final java.util.Random r = new java.util.Random(125);
			final Object[][] crowd = {{BloomMobs.LURKER, 30}, {BloomMobs.BLOOMBACK, 30}, {BloomMobs.TUMBLER, 15}, {BloomMobs.SHARDLING, 15},
				{BloomMobs.SENTRY, 10}, {BloomMobs.GLIMMER, 30}};
			for (Object[] c : crowd) {
				@SuppressWarnings("unchecked")
				final EntityType<? extends Mob> type = (EntityType<? extends Mob>) c[0];
				for (int i = 0; i < (int) c[1]; i++) {
					final Mob m = type.spawn(level, BlockPos.containing(x - 14 + r.nextInt(29) + 0.5, GROUND, -14 + r.nextInt(29) + 0.5), EntitySpawnReason.SPAWN_ITEM_USE);
					if (m != null) {
						m.setPersistenceRequired();
					}
				}
			}
		});
		context.waitTicks(100);
		final String with = measure(context, server);
		ActionScreenshots.snap(context, "stress125-crowd");
		log(part, "with nothing: " + before + "; with 130 of the Bloom's creatures: " + with);
		server.runCommand("kill @e[type=!player]");
		server.runCommand("gamemode survival @a");
		log(part, "done");
	}

	private static String measure(final ClientGameTestContext context, final TestServerContext server) {
		final long[] t = new long[1];
		final int[] frames = new int[2];
		final long[] wall = new long[2];
		context.runOnClient(client -> {
			frames[0] = client.getFps();
		});
		wall[0] = System.nanoTime();
		context.waitTicks(200);
		wall[1] = System.nanoTime();
		server.runOnServer(s -> t[0] = s.getAverageTickTimeNanos());
		context.runOnClient(client -> frames[1] = client.getFps());
		return String.format(Locale.ROOT, "server tick %.1f ms, %.0f frames a second (%d -> %d), 200 ticks took %.1f s", t[0] / 1.0E6,
			(double) frames[1], frames[0], frames[1], (wall[1] - wall[0]) / 1.0E9);
	}

	// ------------------------------------------------------------------------------------------------ a real Bloom

	/**
	 * (NANOTECH_ONLY=bloomspawn125, in a normal world: NANOTECH_WORLD=normal) The nearest real Bloom: what comes at night
	 * (counted every 10 seconds for a minute and a half, you in survival), what's about by day, and how far its Bloom Heart is.
	 */
	/** (a normal world) Finds the nearest Bloom, goes to about its middle and returns the ground there (null: none). */
	static BlockPos toBloom(final ClientGameTestContext context, final TestServerContext server, final String part) {
		final BlockPos[] bloom = new BlockPos[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var found = level.findClosestBiome3d(h -> h.is(nanotechbody.bloom.BloomKeys.BIOME), player(s).blockPosition(), 6400, 32, 64);
			bloom[0] = found == null ? null : found.getFirst();
			log(part, "the nearest Bloom: " + (bloom[0] == null ? "none" : bloom[0].toShortString()));
		});
		if (bloom[0] == null) {
			return null;
		}
		// into the middle of it a little: the search finds its edge
		server.runCommand("gamemode creative @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %d 200 %d", bloom[0].getX(), bloom[0].getZ()));
		context.waitTicks(200);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			// walk toward where there's most Bloom round it
			BlockPos best = bloom[0];
			int bestCount = -1;
			for (int dx = -96; dx <= 96; dx += 32) {
				for (int dz = -96; dz <= 96; dz += 32) {
					int n = 0;
					for (int ex = -32; ex <= 32; ex += 16) {
						for (int ez = -32; ez <= 32; ez += 16) {
							if (level.getBiome(bloom[0].offset(dx + ex, 0, dz + ez).atY(70)).is(nanotechbody.bloom.BloomKeys.BIOME)) {
								n++;
							}
						}
					}
					if (n > bestCount) {
						bestCount = n;
						best = bloom[0].offset(dx, 0, dz);
					}
				}
			}
			bloom[0] = best;
			log(part, "its middle, about: " + best.toShortString() + " (" + bestCount + " of 25 points round it in the Bloom)");
		});
		server.runCommand(String.format(Locale.ROOT, "tp @a %d 200 %d", bloom[0].getX(), bloom[0].getZ()));
		context.waitTicks(200);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bloom[0].getX(), bloom[0].getZ());
			bloom[0] = new BlockPos(bloom[0].getX(), y, bloom[0].getZ());
			log(part, "the ground there: " + bloom[0].toShortString() + ", " + level.getBlockState(bloom[0].below()).getBlock().getName().getString());
		});
		server.runCommand(String.format(Locale.ROOT, "tp @a %d %d %d", bloom[0].getX(), bloom[0].getY() + 1, bloom[0].getZ()));
		return bloom[0];
	}

	static void bloomSpawn(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "bloomspawn125";
		final BlockPos middle = toBloom(context, server, part);
		if (middle == null) {
			log(part, "done");
			return;
		}
		final BlockPos[] bloom = {middle};
		server.runCommand("difficulty normal");
		server.runCommand("gamerule advance_time false");
		context.waitTicks(100);
		// by day first: what lives there
		server.runCommand("time set noon");
		context.waitTicks(200);
		server.runOnServer(s -> log(part, "by day, round you (64 blocks): " + census(s.overworld(), player(s))));
		ActionScreenshots.snap(context, "bloomspawn125-day");
		// the night: you in survival (resistance, so you last)
		server.runCommand("time set midnight");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance 200 4 true");
		server.runCommand("effect give @a minecraft:regeneration 200 4 true");
		server.runCommand("effect give @a minecraft:saturation 200 1 true");
		for (int k = 1; k <= 9; k++) {
			context.waitTicks(200);
			final int at = k * 10;
			server.runOnServer(s -> log(part, "night, " + at + " s: " + census(s.overworld(), player(s))));
		}
		ActionScreenshots.snap(context, "bloomspawn125-night");
		// the rest of a night, sped up (the time going on as it does in play): what's round you by then
		server.runCommand("gamerule advance_time true");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("effect give @a minecraft:regeneration 600 4 true");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		final long[] started = new long[1];
		server.runOnServer(s -> started[0] = s.overworld().getGameTime());
		server.runCommand("tick sprint 4000");
		for (int k = 0; k < 120; k++) {
			context.waitTicks(20);
			final boolean[] done = new boolean[1];
			server.runOnServer(s -> done[0] = s.overworld().getGameTime() - started[0] >= 3990);
			if (done[0]) {
				break;
			}
		}
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "%d ticks of night later (time %d): %s; your health %.1f",
			s.overworld().getGameTime() - started[0], Math.floorMod(s.overworld().getOverworldClockTime(), 24000L), census(s.overworld(), player(s)), player(s).getHealth())));
		server.runCommand("gamerule advance_time false");
		// its Bloom Heart
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final var structures = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
			final var heart = structures.get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
				net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", "bloom_heart")));
			if (heart.isEmpty()) {
				log(part, "no bloom_heart structure in this world");
				return;
			}
			final var found = level.getChunkSource().getGenerator().findNearestMapStructure(level, net.minecraft.core.HolderSet.direct(heart.get()), bloom[0], 100, false);
			log(part, "the nearest Bloom Heart: " + (found == null ? "none" : found.getFirst().toShortString() + String.format(Locale.ROOT, " (%.0f blocks)",
				Math.sqrt(found.getFirst().distSqr(bloom[0])))));
		});
		server.runCommand("gamemode creative @a");
		server.runCommand("effect clear @a");
		server.runCommand("time set noon");
		log(part, "done");
	}

	/** How many of each kind of creature are within 64 blocks (and how many of those monsters are the Bloom's own). */
	private static String census(final ServerLevel level, final ServerPlayer p) {
		final java.util.Map<String, Integer> count = new java.util.TreeMap<>();
		// (and of the monsters standing in the Bloom itself: how many of the game's own kinds are nanite, and how many are the Bloom's)
		int others = 0;
		int nanite = 0;
		int own = 0;
		for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(64.0))) {
			String name = m.getType().getDescription().getString();
			if (m instanceof Lurker l && l.hidden()) {
				name += " (shut)";
			}
			if (nanotechbody.mob.NaniteMobs.is(m)) {
				name = "nanite " + name;
			}
			count.merge(name, 1, Integer::sum);
			if (m instanceof net.minecraft.world.entity.monster.Enemy && level.getBiome(m.blockPosition()).is(nanotechbody.bloom.BloomKeys.BIOME)) {
				if (EntityType.getKey(m.getType()).getNamespace().equals("nanotechbody")) {
					own++;
				} else {
					others++;
					if (nanotechbody.mob.NaniteMobs.is(m)) {
						nanite++;
					}
				}
			}
		}
		return (count.isEmpty() ? "nothing" : count.toString()) + String.format(Locale.ROOT,
			"; standing in the Bloom: %d of %d of the game's own monsters nanite (expect about 70%%), and %d of the Bloom's own", nanite, others, own);
	}

	// ------------------------------------------------------------------------------------------------ the Moss Trap

	/**
	 * (NANOTECH_ONLY=trap125) A Moss Trap: a zombie walking onto it is bitten and held, the trap open with a redstone signal
	 * (a lamp beside it lights), then shut again 3 seconds later; you sneaking across it: nothing; you walking on it: bitten.
	 * And Lurkers killed by you leave their jaws now and then.
	 */
	static void trap(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "trap125";
		final int x = X + 240;
		setup(context, server, x);
		server.runCommand("time set noon");
		final BlockPos trap = new BlockPos(x, GROUND - 1, 4);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			level.setBlockAndUpdate(trap, Bloom.MOSS_TRAP.defaultBlockState());
			level.setBlockAndUpdate(trap.east(), net.minecraft.world.level.block.Blocks.REDSTONE_LAMP.defaultBlockState());
		});
		tp(server, x + 0.5, GROUND, CZ - 2.0, 0.0F, 25.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "trap125-shut");
		final Mob[] z = new Mob[1];
		server.runOnServer(s -> {
			z[0] = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(s.overworld(), EntitySpawnReason.COMMAND);
			// it's noon: no burning in the sun, so its health shows only the bite
			z[0].addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 2400));
			z[0].snapTo(x + 0.5, GROUND + 0.5, 6.5, 180.0F, 0.0F);
			z[0].setPersistenceRequired();
			s.overworld().addFreshEntity(z[0]);
			z[0].getNavigation().moveTo(x + 0.5, GROUND, 4.5, 1.0);
		});
		context.waitTicks(60);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final BlockState state = level.getBlockState(trap);
			log(part, String.format(Locale.ROOT, "a zombie walked onto it: trap %s, zombie health %.1f, slowed %s, the lamp beside it %s (expect open, about 16, true, lit)",
				state.getValue(nanotechbody.bloom.MossTrapBlock.OPEN) ? "open" : "shut", z[0].getHealth(), z[0].hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS),
				level.getBlockState(trap.east()).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT) ? "lit" : "dark"));
		});
		ActionScreenshots.snap(context, "trap125-open");
		server.runOnServer(s -> z[0].discard());
		context.waitTicks(80);
		server.runOnServer(s -> log(part, "4 seconds later: trap " + (s.overworld().getBlockState(trap).getValue(nanotechbody.bloom.MossTrapBlock.OPEN) ? "open" : "shut")
			+ " (expect shut)"));
		// you, sneaking across it, then walking on it
		context.getInput().holdKey(options -> options.keyShift);
		context.waitTicks(5);
		tp(server, x + 0.5, GROUND, 4.5, 0.0F, 25.0F);
		context.waitTicks(30);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "you sneaking on it: trap %s, your health %.1f (expect shut, 20.0)",
			s.overworld().getBlockState(trap).getValue(nanotechbody.bloom.MossTrapBlock.OPEN) ? "open" : "shut", player(s).getHealth())));
		context.getInput().releaseKey(options -> options.keyShift);
		tp(server, x + 0.5, GROUND, 2.5, 0.0F, 25.0F);
		context.waitTicks(10);
		tp(server, x + 0.5, GROUND, 4.5, 0.0F, 25.0F);
		context.waitTicks(20);
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "you walking on it: trap %s, your health %.1f (expect open, 16.0)",
			s.overworld().getBlockState(trap).getValue(nanotechbody.bloom.MossTrapBlock.OPEN) ? "open" : "shut", player(s).getHealth())));
		// what Lurkers leave: 20 killed by you
		server.runCommand("effect give @a minecraft:instant_health 1 5 true");
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			int jaws = 0;
			for (int i = 0; i < 20; i++) {
				final Lurker l = lurker(level, x + 6.5, CZ + 6.0);
				l.hurtServer(level, level.damageSources().playerAttack(p), 1000.0F);
			}
			jaws = around(level, new Vec3(x + 6.5, GROUND, CZ + 6.0), 4.0, Bloom.LURKER_JAW);
			log(part, "20 Lurkers killed by you left " + jaws + " jaws (expect about 10)");
		});
		server.runCommand("kill @e[type=!player]");
		// the recipe: a jaw and a block of moss
		server.runOnServer(s -> {
			final var recipe = s.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
				net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", "moss_trap")));
			log(part, "its recipe is there: " + recipe.isPresent());
		});
		log(part, "done");
	}

	// ------------------------------------------------------------------------------------------------ more Lurker and Bloomback

	/**
	 * (NANOTECH_ONLY=lurkermore125) A sleeping Lurker nudged off its block squares up on the new one (or gets up, on stone);
	 * a dome raised over one shoves it out awake, and it settles again outside; the Nanite Brush combs a Bloomback too.
	 */
	static void lurkerMore(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "lurkermore125";
		final int x = X + 280;
		setup(context, server, x);
		server.runCommand("time set noon");
		final Lurker[] l = new Lurker[2];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			l[0] = lurker(level, x + 4.5, 4.5);
			level.setBlockAndUpdate(new BlockPos(x + 8, GROUND - 1, 4), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
		});
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(part, "a Lurker by day: " + state(l[0], p) + " (expect shut, at 4.50 0.00 4.50)");
			l[0].teleportTo(x + 4.8, GROUND, 4.3);
		});
		context.waitTicks(10);
		server.runOnServer(s -> log(part, "nudged 0.3 sideways while it sleeps: " + state(l[0], player(s)) + " (expect shut, back at 4.50 0.00 4.50)"));
		server.runOnServer(s -> l[0].teleportTo(x + 8.5, GROUND, 4.5));
		context.waitTicks(10);
		server.runOnServer(s -> log(part, "moved onto stone while it sleeps: " + state(l[0], player(s)) + " (expect open: no moss there)"));
		server.runOnServer(s -> l[0].discard());

		// a dome raised over a sleeping one: 4 rods around it, put down the way the rods' item does
		server.runOnServer(s -> l[1] = lurker(s.overworld(), x + 0.5, 6.5));
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			log(part, "before the dome: " + state(l[1], p) + " (expect shut)");
			final ItemStack rods = new ItemStack(nanotechbody.base.BaseItems.ITEM);
			for (int[] c : new int[][] {{-5, 1}, {5, 1}, {-5, 11}, {5, 11}}) {
				final BlockPos at = new BlockPos(x + c[0], GROUND, c[1]);
				level.setBlockAndUpdate(at, nanotechbody.base.BaseItems.ROD.defaultBlockState());
				rods.set(nanotechbody.base.BaseItems.ROD_SET, nanotechbody.base.Rods.placed(level, p, at, rods));
			}
			final java.util.List<nanotechbody.base.Dome> domes = nanotechbody.base.Bases.get(level).domes();
			final nanotechbody.base.Dome dome = domes.isEmpty() ? null : domes.getFirst();
			log(part, "the dome is up: " + (dome != null) + "; the Lurker right after: " + state(l[1], p) + ", inside the dome "
				+ (dome != null && dome.contains(l[1].getBoundingBox().getCenter())) + " (expect true; open; false)");
		});
		// creative, so it loses interest in you (in survival it would keep at the dome's wall, like any monster)
		server.runCommand("gamemode creative @a");
		tp(server, x + 0.5, GROUND, 6.5, 180.0F, 20.0F);
		context.waitTicks(30);
		ActionScreenshots.snap(context, "lurkermore125-dome");
		context.waitTicks(Lurker.SETTLES + 60);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final java.util.List<nanotechbody.base.Dome> domes = nanotechbody.base.Bases.get(level).domes();
			final boolean inside = !domes.isEmpty() && domes.getFirst().contains(l[1].getBoundingBox().getCenter());
			final double offX = Math.abs(l[1].getX() - (Math.floor(l[1].getX()) + 0.5));
			final double offZ = Math.abs(l[1].getZ() - (Math.floor(l[1].getZ()) + 0.5));
			log(part, String.format(Locale.ROOT, "%d ticks later: %s, inside the dome %s, off its block's middle by %.2f %.2f (expect shut again, false, 0.00 0.00)",
				Lurker.SETTLES + 60, state(l[1], player(s)), inside, offX, offZ));
		});

		// the Nanite Brush on a Bloomback
		final Bloomback[] b = new Bloomback[1];
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(x - 20, GROUND - 5, -20, x + 20, GROUND + 20, 20), e -> !(e instanceof ServerPlayer))) {
				e.discard();
			}
			b[0] = bloomback(level, x - 3.5, -4.5);
			player(s).setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			final ServerPlayer p = player(s);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(nanotechbody.gadget.Gadgets.NANITE_BRUSH));
		});
		tp(server, x - 3.5, GROUND, -2.5, 180.0F, 30.0F);
		context.waitTicks(10);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			final var result = p.interactOn(b[0], InteractionHand.MAIN_HAND, b[0].position().add(0.0, 0.8, 0.0));
			log(part, String.format(Locale.ROOT, "the Nanite Brush on a Bloomback: %s, bare %s, Glow Nanites dropped %d, the brush's wear %d (expect a success, true, 1, 16)",
				result, b[0].bare(), around(level, b[0].position(), 4.0, nanotechbody.gadget.Gadgets.GLOW_NANITES), p.getMainHandItem().getDamageValue()));
		});
		server.runCommand("kill @e[type=!player]");
		log(part, "done");
	}

	// ------------------------------------------------------------------------------------------------ the Sentry Eye

	private static String eye(final ServerLevel level, final BlockPos eye, final BlockPos... lamps) {
		final BlockState state = level.getBlockState(eye);
		final StringBuilder out = new StringBuilder(state.getValue(nanotechbody.bloom.SentryEyeBlock.POWERED) ? "on" : "off");
		out.append(" (").append(state.getValue(nanotechbody.bloom.SentryEyeBlock.WATCH).getSerializedName()).append(")");
		for (BlockPos lamp : lamps) {
			out.append(", lamp ").append(level.getBlockState(lamp).getValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT) ? "lit" : "dark");
		}
		return out.toString();
	}

	/**
	 * (NANOTECH_ONLY=eye125) The Sentry Eye: on while it sees a monster in its cone (8 blocks), off behind a wall, too far
	 * or too far to the side; powers the lamp beside it and, through the wall it's set in, the lamp behind; right-click
	 * changes what it watches for (players: you; any creature: a pig, not an armor stand); a sleeping Lurker passes for
	 * moss. And Sentries leave their lenses now and then.
	 */
	static void sentryEye(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "eye125";
		final int x = X + 320;
		setup(context, server, x);
		final int y = GROUND + 1;
		final BlockPos eye = new BlockPos(x, y, 0);
		final BlockPos wall = eye.north();
		final BlockPos lampBehind = eye.north(2);
		final BlockPos lampSide = eye.east();
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			level.setBlockAndUpdate(wall, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(lampBehind, net.minecraft.world.level.block.Blocks.REDSTONE_LAMP.defaultBlockState());
			level.setBlockAndUpdate(lampSide, net.minecraft.world.level.block.Blocks.REDSTONE_LAMP.defaultBlockState());
			level.setBlockAndUpdate(eye, Bloom.SENTRY_EYE.defaultBlockState().setValue(nanotechbody.bloom.SentryEyeBlock.FACING, net.minecraft.core.Direction.SOUTH));
		});
		// you, off to the side and behind it, out of its sight
		tp(server, x + 3.5, GROUND, -2.5, 120.0F, 15.0F);
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "nothing in sight: " + eye(s.overworld(), eye, lampBehind, lampSide) + " (expect off, dark, dark)"));
		final Mob[] z = new Mob[1];
		server.runOnServer(s -> {
			z[0] = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(s.overworld(), EntitySpawnReason.COMMAND);
			z[0].snapTo(x + 0.5, GROUND, 5.5, 0.0F, 0.0F);
			z[0].setNoAi(true);
			z[0].setPersistenceRequired();
			s.overworld().addFreshEntity(z[0]);
		});
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "a zombie 5 blocks out in front: " + eye(s.overworld(), eye, lampBehind, lampSide) + " (expect on, lit, lit)"));
		tp(server, x + 4.5, y + 1.0, 2.5, 120.0F, 20.0F);
		context.waitTicks(5);
		ActionScreenshots.snap(context, "eye125-on");
		server.runCommand("fill " + (x - 2) + " " + GROUND + " 3 " + (x + 2) + " " + (GROUND + 3) + " 3 minecraft:stone");
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "a stone wall between them: " + eye(s.overworld(), eye, lampBehind, lampSide) + " (expect off, dark, dark)"));
		server.runCommand("fill " + (x - 2) + " " + GROUND + " 3 " + (x + 2) + " " + (GROUND + 3) + " 3 minecraft:air");
		server.runOnServer(s -> z[0].teleportTo(x + 0.5, GROUND, 11.5));
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "the zombie 11 blocks out: " + eye(s.overworld(), eye) + " (expect off: it sees 8)"));
		server.runOnServer(s -> z[0].teleportTo(x + 5.5, GROUND, 3.5));
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "the zombie 60 degrees off to the side: " + eye(s.overworld(), eye) + " (expect off)"));
		server.runOnServer(s -> z[0].teleportTo(x + 2.5, GROUND, 4.5));
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "the zombie 25 degrees off to the side: " + eye(s.overworld(), eye) + " (expect on)"));
		server.runOnServer(s -> z[0].addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 200, 0)));
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "the zombie invisible: " + eye(s.overworld(), eye) + " (expect off)"));
		server.runOnServer(s -> z[0].removeEffect(net.minecraft.world.effect.MobEffects.INVISIBILITY));

		// right-click it with an empty hand: watch for players
		server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
		tp(server, x + 0.5, GROUND, 2.5, 180.0F, 5.0F);
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "right-clicked, you 2 blocks out in front, the zombie too: " + eye(s.overworld(), eye) + " (expect on (players))"));
		tp(server, x + 3.5, GROUND, -2.5, 120.0F, 15.0F);
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "you out of sight, the zombie still there: " + eye(s.overworld(), eye) + " (expect off (players))"));
		// right-click again (from the side): any creature
		tp(server, x + 0.5, GROUND, 2.5, 180.0F, 5.0F);
		context.waitTicks(5);
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(5);
		tp(server, x + 3.5, GROUND, -2.5, 120.0F, 15.0F);
		server.runOnServer(s -> {
			z[0].discard();
			final ServerLevel level = s.overworld();
			final net.minecraft.world.entity.decoration.ArmorStand stand = net.minecraft.world.entity.EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
			stand.snapTo(x + 0.5, GROUND, 4.5, 0.0F, 0.0F);
			level.addFreshEntity(stand);
		});
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "any creature, an armor stand in front: " + eye(s.overworld(), eye) + " (expect off (creatures))"));
		server.runOnServer(s -> {
			final Mob pig = net.minecraft.world.entity.EntityTypes.PIG.create(s.overworld(), EntitySpawnReason.COMMAND);
			pig.snapTo(x + 0.5, GROUND, 6.5, 0.0F, 0.0F);
			pig.setNoAi(true);
			s.overworld().addFreshEntity(pig);
		});
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "any creature, a pig in front: " + eye(s.overworld(), eye) + " (expect on (creatures))"));
		server.runCommand("kill @e[type=!player]");
		// back to monsters: a sleeping Lurker passes for moss
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			level.setBlockAndUpdate(eye, level.getBlockState(eye).setValue(nanotechbody.bloom.SentryEyeBlock.WATCH, nanotechbody.bloom.SentryEyeBlock.Watch.MONSTERS));
			lurker(level, x + 0.5, 4.5);
		});
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "a sleeping Lurker in front: " + eye(s.overworld(), eye) + " (expect off (monsters))"));
		server.runOnServer(s -> {
			for (Lurker l : s.overworld().getEntitiesOfClass(Lurker.class, new AABB(x - 4, GROUND - 2, 0, x + 4, GROUND + 4, 8))) {
				l.setHidden(false);
				l.setNoAi(true);
			}
		});
		context.waitTicks(15);
		server.runOnServer(s -> log(part, "the Lurker up: " + eye(s.overworld(), eye) + " (expect on (monsters))"));
		server.runCommand("kill @e[type=!player]");

		// what Sentries leave: 20 killed by you
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = player(s);
			for (int i = 0; i < 20; i++) {
				final Mob sentry = BloomMobs.SENTRY.spawn(level, BlockPos.containing(x - 6.5, GROUND, -6.5), EntitySpawnReason.COMMAND);
				sentry.hurtServer(level, level.damageSources().playerAttack(p), 1000.0F);
			}
			log(part, "20 Sentries killed by you left " + around(level, new Vec3(x - 6.5, GROUND, -6.5), 5.0, Bloom.SENTRY_LENS) + " lenses (expect about 10)");
			final var recipe = s.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
				net.minecraft.resources.Identifier.fromNamespaceAndPath("nanotechbody", "sentry_eye")));
			log(part, "its recipe is there: " + recipe.isPresent());
		});
		server.runCommand("kill @e[type=!player]");
		log(part, "done");
	}

	// ------------------------------------------------------------------------------------------------ a walk in a real Bloom

	/**
	 * (NANOTECH_WORLD=normal NANOTECH_ONLY=walk125) As a player would: into a real Bloom at dusk, suited, in survival (with
	 * Resistance, to last), walking and sprinting with the real keys for 20 seconds as night falls, a picture every 2
	 * seconds; then up on the thrusters for the visor's sky view, and a scan with the real key; then still on the ground
	 * a while among the moss, to see what comes.
	 */
	static void walk(final ClientGameTestContext context, final TestServerContext server) {
		final String part = "walk125";
		final BlockPos ground = toBloom(context, server, part);
		if (ground == null) {
			log(part, "no Bloom found; done");
			return;
		}
		server.runCommand("difficulty normal");
		server.runCommand("gamerule advance_time true");
		server.runCommand("time set 13000");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:resistance 300 4 true");
		server.runCommand("effect give @a minecraft:regeneration 300 2 true");
		server.runCommand("effect give @a minecraft:saturation 300 1 true");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			NanoServer.setForm(p, NanoAttachments.get(p).withForm(NanoForm.HUMAN).withAbsorbed(true).withStarterGiven()
				.withFeatures(NanoFeatures.ALL).withSuited(true).withChill(0L));
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		context.waitTicks(40);
		ActionScreenshots.snap(context, "walk125-00-dusk");
		// walking, sprinting now and then, turning a little each second
		context.getInput().holdKey(options -> options.keyUp);
		for (int k = 1; k <= 10; k++) {
			if (k % 3 == 0) {
				context.getInput().holdKey(options -> options.keySprint);
			}
			for (int t = 0; t < 2; t++) {
				context.runOnClient(client -> client.player.setYRot(client.player.getYRot() + 12.0F));
				context.getInput().holdKey(options -> options.keyJump);
				context.waitTicks(2);
				context.getInput().releaseKey(options -> options.keyJump);
				context.waitTicks(18);
			}
			context.getInput().releaseKey(options -> options.keySprint);
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "walk125-%02d", k));
			final int at = k;
			server.runOnServer(s -> log(part, String.format(Locale.ROOT, "walking, %d s: at %s, health %.1f, time %d, round you: %s", at * 2,
				player(s).blockPosition().toShortString(), player(s).getHealth(), Math.floorMod(s.overworld().getOverworldClockTime(), 24000L),
				census(s.overworld(), player(s)))));
		}
		context.getInput().releaseKey(options -> options.keyUp);
		// up on the thrusters: the sky view
		ActionScreenshots.setFormEverywhere(server, NanoForm.THRUST);
		context.waitTicks(10);
		context.runOnClient(client -> client.player.setXRot(35.0F));
		context.getInput().holdKey(options -> options.keyJump);
		context.waitTicks(60);
		context.getInput().releaseKey(options -> options.keyJump);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "walk125-sky");
		context.getInput().pressKey(options -> nanotechbody.client.NanoInput.SCAN_KEY);
		context.waitTicks(30);
		ActionScreenshots.snap(context, "walk125-sky-scan");
		server.runOnServer(s -> log(part, String.format(Locale.ROOT, "up on the thrusters: %.0f blocks over the ground, health %.1f",
			player(s).getY() - ground.getY(), player(s).getHealth())));
		// back down, still on the moss for 20 seconds
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		context.waitTicks(100);
		context.runOnClient(client -> client.player.setXRot(10.0F));
		for (int k = 1; k <= 4; k++) {
			context.waitTicks(100);
			context.runOnClient(client -> client.player.setYRot(client.player.getYRot() + 90.0F));
			context.waitTicks(2);
			ActionScreenshots.snap(context, "walk125-still-" + k);
			final int at = k;
			server.runOnServer(s -> log(part, String.format(Locale.ROOT, "standing still, %d s: health %.1f, round you: %s", at * 5,
				player(s).getHealth(), census(s.overworld(), player(s)))));
		}
		server.runCommand("gamerule advance_time false");
		server.runCommand("gamemode creative @a");
		server.runCommand("effect clear @a");
		log(part, "done");
	}
}
