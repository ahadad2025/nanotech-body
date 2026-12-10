package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.NanoForm;
import nanotechbody.gadget.Gadgets;
import nanotechbody.gadget.NaniteEating;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Naniteball (NANOTECH_ONLY=naniteball): thrown like a snowball, its nanites eat at what it hits. A creature gets a
 * coat that bites half a heart every half second for 2 seconds (5 bites; hitting it again starts that over); fire burns it
 * off. A block is slowly eaten away (stone in about 4 seconds), then drops what it was made of; obsidian and bedrock are
 * safe. It flies through water as if it weren't there; underwater a hit spreads to every creature in the water within 4.5
 * blocks, and a block hit takes the blocks left, right, in front, behind and under it too. Lava burns it up. Dispensers
 * throw them. Your own pets are safe.
 */
@SuppressWarnings("UnstableApiUsage")
final class NaniteballParts {
	private NaniteballParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -16400;
	private static final double CX = X + 0.5;

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void log(final String text) {
		System.out.println("[nanotech-test] naniteball: " + text);
	}

	private static Entity tagged(final MinecraftServer s, final String tag) {
		return s.overworld().getEntities((Entity) null, new AABB(CX - 48, GROUND - 8, -48, CX + 48, GROUND + 40, 60),
			e -> e.entityTags().contains(tag)).stream().findFirst().orElse(null);
	}

	private static String state(final MinecraftServer s, final String tag) {
		final Entity e = tagged(s, tag);
		if (!(e instanceof LivingEntity living)) {
			return tag + " gone";
		}
		return String.format(Locale.ROOT, "%s health %.2f, coat %d%s", tag, living.getHealth(), NaniteEating.coatAge(living), living.isAlive() ? "" : " (dead)");
	}

	private static String block(final MinecraftServer s, final int x, final int y, final int z) {
		return s.overworld().getBlockState(new BlockPos(x, y, z)).getBlock().getDescriptionId().replace("block.minecraft.", "");
	}

	private static int naniteballsFlying(final MinecraftServer s) {
		return s.overworld().getEntities(Gadgets.NANITEBALL_ENTITY, new AABB(CX - 48, GROUND - 8, -48, CX + 48, GROUND + 40, 60), e -> true).size();
	}

	/** Everything but the player taken away, back at the start looking down the field, with Naniteballs in hand. */
	private static void reset(final ClientGameTestContext context, final TestServerContext server, final double y, final double z) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runOnServer(s -> {
			final java.util.List<Entity> all = new java.util.ArrayList<>();
			s.overworld().getAllEntities().forEach(all::add);
			for (Entity e : all) {
				if (!(e instanceof net.minecraft.world.entity.player.Player)) {
					e.discard();
				}
			}
		});
		server.runCommand("clear @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %.1f %.1f 0 0", CX, y, z));
		server.runOnServer(s -> player(s).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Gadgets.NANITEBALL, 16)));
		context.waitTicks(15);
	}

	/** The player (both sides: the world aims from its own idea of where you look) looks at this spot. */
	private static void lookAt(final ClientGameTestContext context, final TestServerContext server, final Vec3 at) {
		server.runOnServer(s -> player(s).lookAt(EntityAnchorArgument.Anchor.EYES, at));
		context.runOnClient(client -> client.player.lookAt(EntityAnchorArgument.Anchor.EYES, at));
		context.waitTicks(2);
	}

	private static void lookAtTagged(final ClientGameTestContext context, final TestServerContext server, final String tag) {
		final Vec3 at = server.computeOnServer(s -> tagged(s, tag).getBoundingBox().getCenter());
		lookAt(context, server, at);
	}

	/** A camera here, looking at that spot. */
	private static void cameraAt(final double x, final double y, final double z, final double tx, final double ty, final double tz) {
		final double dx = tx - x;
		final double dy = ty - y;
		final double dz = tz - z;
		final float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		final float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		FixedCamera.set(x, y, z, yaw, pitch);
		FixedCamera.active = true;
	}

	private static void throwOne(final ClientGameTestContext context) {
		context.getInput().pressKey(options -> options.keyUse);
	}

	/** Waits (up to 30 ticks) until the nanites are on this one; how many ticks that took. */
	private static int waitCoated(final ClientGameTestContext context, final TestServerContext server, final String tag) {
		for (int k = 0; k < 30; k++) {
			if (server.computeOnServer(s -> tagged(s, tag) instanceof LivingEntity l && NaniteEating.coatAge(l) >= 0)) {
				return k;
			}
			context.waitTick();
		}
		return -1;
	}

	static void naniteball(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 20) + " " + GROUND + " -8 " + (X + 20) + " " + (GROUND + 20) + " 44 minecraft:air");
		server.runCommand("fill " + (X - 20) + " " + (GROUND - 1) + " -8 " + (X + 20) + " " + (GROUND - 1) + " 44 minecraft:grass_block");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set noon");
		server.runCommand("difficulty normal");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});

		// 0. in your hand (and the hotbar)
		reset(context, server, GROUND, 0.5);
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, true);
			client.options.setCameraType(CameraType.FIRST_PERSON);
		});
		context.waitTicks(5);
		ActionScreenshots.snap(context, "naniteball-0-in-hand");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});

		// 1. a husk 10 blocks off: coated, 5 bites of half a heart over 2 seconds (20 -> about 15.4 through its bit of armor)
		reset(context, server, GROUND, 0.5);
		server.runCommand("summon minecraft:husk " + CX + " " + GROUND + " 10.5 {Tags:[\"nb\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(10);
		lookAtTagged(context, server, "nb");
		server.runOnServer(s -> log("husk before: " + state(s, "nb")));
		cameraAt(CX - 2.4, GROUND + 1.7, 7.6, CX, GROUND + 1.0, 10.5);
		throwOne(context);
		context.waitTicks(3);
		ActionScreenshots.snap(context, "naniteball-1-flying");
		final float[] lowest = {99.0F};
		int hitAt = -1;
		for (int k = 0; k < 70; k++) {
			context.waitTick();
			final int age = server.computeOnServer(s -> tagged(s, "nb") instanceof LivingEntity l ? NaniteEating.coatAge(l) : -2);
			if (hitAt < 0 && age >= 0) {
				hitAt = k;
			}
			server.runOnServer(s -> {
				if (tagged(s, "nb") instanceof LivingEntity l) {
					lowest[0] = Math.min(lowest[0], l.getHealth());
				}
			});
			if (hitAt >= 0 && k == hitAt + 12) {
				ActionScreenshots.snap(context, "naniteball-2-husk-coated");
			}
		}
		final int hit = hitAt;
		server.runOnServer(s -> log("husk after: " + state(s, "nb") + ", coated from tick " + hit + " (after the throw), lowest health " + lowest[0]));
		FixedCamera.active = false;

		// 1b. hit again partway: the coat starts over (it doesn't add up)
		server.runOnServer(s -> ((LivingEntity) tagged(s, "nb")).setHealth(20.0F));
		context.waitTicks(5);
		throwOne(context);
		context.waitTicks(25);
		server.runOnServer(s -> log("husk 1b, 25 ticks after one throw: " + state(s, "nb")));
		throwOne(context);
		context.waitTicks(8);
		server.runOnServer(s -> log("husk 1b, 8 ticks after a second throw (coat started over?): " + state(s, "nb")));
		context.waitTicks(50);

		// 1c. fire burns the coat off over about a second (embers flying off); it bites until then
		server.runOnServer(s -> ((LivingEntity) tagged(s, "nb")).setHealth(20.0F));
		throwOne(context);
		final int took1c = waitCoated(context, server, "nb");
		context.waitTicks(2);
		server.runOnServer(s -> {
			log("husk 1c coated (" + took1c + " ticks): " + state(s, "nb"));
			tagged(s, "nb").igniteForSeconds(4.0F);
		});
		cameraAt(CX - 2.2, GROUND + 1.6, 8.2, CX, GROUND + 1.0, 10.5);
		context.waitTicks(4);
		server.runOnServer(s -> log("husk 1c, 4 ticks on fire (still on, burning): " + state(s, "nb")));
		context.waitTicks(4);
		ActionScreenshots.snap(context, "naniteball-2b-coat-burning-off");
		context.waitTicks(16);
		server.runOnServer(s -> log("husk 1c, 24 ticks on fire (gone): " + state(s, "nb")));
		FixedCamera.active = false;
		server.runCommand("data merge entity @e[tag=nb,limit=1] {Fire:0s}");
		context.waitTicks(40);

		// 1d. lava takes it at once
		server.runOnServer(s -> ((LivingEntity) tagged(s, "nb")).setHealth(20.0F));
		throwOne(context);
		final int took1d = waitCoated(context, server, "nb");
		context.waitTicks(2);
		server.runOnServer(s -> log("husk 1d coated (" + took1d + " ticks): " + state(s, "nb")));
		server.runCommand("setblock " + X + " " + GROUND + " 10 minecraft:lava");
		context.waitTicks(3);
		server.runOnServer(s -> log("husk 1d, 3 ticks in lava (gone at once): " + state(s, "nb")));
		server.runCommand("setblock " + X + " " + GROUND + " 10 minecraft:air");
		context.waitTicks(10);

		// 2. a cow: creatures that aren't hostile get eaten at too
		reset(context, server, GROUND, 0.5);
		server.runCommand("summon minecraft:cow " + CX + " " + GROUND + " 8.5 {Tags:[\"nb\"],NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		context.waitTicks(10);
		lookAtTagged(context, server, "nb");
		throwOne(context);
		context.waitTicks(60);
		server.runOnServer(s -> log("cow after: " + state(s, "nb")));

		// 3. your own wolf: safe
		reset(context, server, GROUND, 0.5);
		server.runCommand("summon minecraft:wolf " + CX + " " + GROUND + " 8.5 {Tags:[\"nb\"],NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		context.waitTicks(5);
		server.runOnServer(s -> ((net.minecraft.world.entity.animal.wolf.Wolf) tagged(s, "nb")).tame(player(s)));
		context.waitTicks(5);
		lookAtTagged(context, server, "nb");
		throwOne(context);
		context.waitTicks(40);
		server.runOnServer(s -> log("own wolf after (should be untouched, coat -1): " + state(s, "nb")));

		// 4. blocks: stone eaten in about 4 seconds (cracking as it goes), dirt quicker; obsidian and bedrock left alone
		reset(context, server, GROUND, 0.5);
		server.runCommand("fill " + (X - 3) + " " + GROUND + " 7 " + (X + 3) + " " + (GROUND + 2) + " 7 minecraft:air");
		server.runCommand("setblock " + X + " " + GROUND + " 7 minecraft:stone");
		server.runCommand("setblock " + (X + 2) + " " + GROUND + " 7 minecraft:dirt");
		server.runCommand("setblock " + (X - 2) + " " + GROUND + " 7 minecraft:obsidian");
		server.runCommand("setblock " + (X + 2) + " " + (GROUND + 2) + " 7 minecraft:bedrock");
		context.waitTicks(5);
		lookAt(context, server, new Vec3(CX, GROUND + 0.9, 7.0));
		throwOne(context);
		context.waitTicks(4);
		lookAt(context, server, new Vec3(CX + 2.0, GROUND + 0.9, 7.0));
		throwOne(context);
		context.waitTicks(4);
		lookAt(context, server, new Vec3(CX - 2.0, GROUND + 0.9, 7.0));
		throwOne(context);
		context.waitTicks(4);
		lookAt(context, server, new Vec3(CX + 2.0, GROUND + 2.5, 7.0));
		throwOne(context);
		context.waitTicks(6);
		server.runOnServer(s -> log("blocks being eaten: " + NaniteEating.eating() + " (stone and dirt: 2) at " + NaniteEating.eatingAt()));
		cameraAt(CX - 1.2, GROUND + 1.6, 4.4, CX + 0.4, GROUND + 0.4, 7.5);
		context.waitTicks(20);
		ActionScreenshots.snap(context, "naniteball-3-stone-being-eaten");
		context.waitTicks(15);
		server.runOnServer(s -> log("about 2 seconds in: stone " + block(s, X, GROUND, 7) + ", dirt " + block(s, X + 2, GROUND, 7)));
		ActionScreenshots.snap(context, "naniteball-4-stone-nearly-gone");
		context.waitTicks(55);
		FixedCamera.active = false;
		server.runOnServer(s -> {
			log("after: stone " + block(s, X, GROUND, 7) + ", dirt " + block(s, X + 2, GROUND, 7) + ", obsidian " + block(s, X - 2, GROUND, 7)
				+ ", bedrock " + block(s, X + 2, GROUND + 2, 7) + ", still eating " + NaniteEating.eating());
			final StringBuilder drops = new StringBuilder();
			for (ItemEntity item : s.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(CX - 6, GROUND - 2, 3, CX + 6, GROUND + 4, 11))) {
				drops.append(item.getItem().getCount()).append(' ').append(item.getItem().getItem().getDescriptionId().replace("block.minecraft.", "")).append("; ");
			}
			log("dropped: " + drops);
		});

		// 5. through water: a pool with glass sides; you stand on its rim. The ball flies through the water as through air
		reset(context, server, GROUND + 6, 4.5);
		server.runCommand("fill " + (X - 7) + " " + (GROUND - 1) + " 5 " + (X + 7) + " " + (GROUND + 5) + " 19 minecraft:glass");
		server.runCommand("fill " + (X - 6) + " " + (GROUND - 1) + " 6 " + (X + 6) + " " + (GROUND - 1) + " 18 minecraft:stone");
		server.runCommand("fill " + (X - 6) + " " + GROUND + " 6 " + (X + 6) + " " + (GROUND + 5) + " 18 minecraft:water");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 5.5 0 30", CX, GROUND + 6));
		context.waitTicks(20);
		// (a Naniteball and a snowball sent the same way side by side through the water: how far each gets in 8 ticks)
		server.runCommand(String.format(Locale.ROOT, "summon nanotechbody:naniteball %.1f %d 7.0 {Tags:[\"fly\"],Motion:[0.0,0.0,1.2],NoGravity:1b}", CX - 3.0, GROUND + 3));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:snowball %.1f %d 7.0 {Tags:[\"snow\"],Motion:[0.0,0.0,1.2],NoGravity:1b}", CX + 3.0, GROUND + 3));
		context.waitTicks(8);
		server.runOnServer(s -> {
			final Entity ball = tagged(s, "fly");
			final Entity snow = tagged(s, "snow");
			log(String.format(Locale.ROOT, "in water, 8 ticks: naniteball went %s, snowball went %s",
				ball == null ? "(gone)" : String.format(Locale.ROOT, "%.2f", ball.getZ() - 7.0), snow == null ? "(gone)" : String.format(Locale.ROOT, "%.2f", snow.getZ() - 7.0)));
		});
		context.waitTicks(20);

		// 6. a hit underwater spreads: three cod near each other, one far off; you hit the middle one
		server.runOnServer(s -> {
			for (Entity e : s.overworld().getEntities((Entity) null, new AABB(CX - 10, GROUND - 2, 4, CX + 10, GROUND + 8, 20), e -> !(e instanceof ServerPlayer))) {
				e.discard();
			}
		});
		final String fish = "{NoAI:1b,NoGravity:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"%s\"]}";
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:cod %.1f %d 11.5 " + fish, CX, GROUND + 2, "c1"));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:cod %.1f %d 12.5 " + fish, CX + 2.5, GROUND + 2, "c2"));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:cod %.1f %d 10.0 " + fish, CX - 3.0, GROUND + 1, "c3"));
		server.runCommand(String.format(Locale.ROOT, "summon minecraft:cod %.1f %d 17.0 " + fish, CX + 5.5, GROUND + 3, "far"));
		context.waitTicks(10);
		lookAtTagged(context, server, "c1");
		cameraAt(CX + 4.5, GROUND + 4.0, 8.0, CX, GROUND + 1.8, 11.5);
		throwOne(context);
		context.waitTicks(8);
		ActionScreenshots.snap(context, "naniteball-5-underwater-spread");
		server.runOnServer(s -> log("cod 8 ticks after the throw: " + state(s, "c1") + "; " + state(s, "c2") + "; " + state(s, "c3") + "; " + state(s, "far")));
		context.waitTicks(40);
		server.runOnServer(s -> log("cod after: " + state(s, "c1") + "; " + state(s, "c2") + "; " + state(s, "c3") + "; " + state(s, "far")));
		FixedCamera.active = false;

		// 7. a block hit underwater takes the ones around it (left, right, in front, behind and under) too
		lookAt(context, server, new Vec3(CX, GROUND - 0.02, 11.5));
		throwOne(context);
		final java.util.List<BlockPos> eaten = new java.util.ArrayList<>();
		for (int k = 0; k < 30 && eaten.isEmpty(); k++) {
			context.waitTick();
			server.runOnServer(s -> eaten.addAll(NaniteEating.eatingAt()));
		}
		server.runOnServer(s -> log("underwater floor: blocks being eaten " + eaten.size() + " (6) at " + eaten));
		context.waitTicks(110);
		server.runOnServer(s -> {
			if (eaten.isEmpty()) {
				log("underwater floor after: nothing was eaten");
				return;
			}
			final BlockPos at = eaten.getFirst();
			log("underwater floor after: hit " + block(s, at.getX(), at.getY(), at.getZ()) + ", left " + block(s, at.getX() - 1, at.getY(), at.getZ())
				+ ", right " + block(s, at.getX() + 1, at.getY(), at.getZ()) + ", front " + block(s, at.getX(), at.getY(), at.getZ() - 1) + ", behind "
				+ block(s, at.getX(), at.getY(), at.getZ() + 1) + ", under " + block(s, at.getX(), at.getY() - 1, at.getZ()) + "; diagonal (stays) "
				+ block(s, at.getX() + 1, at.getY(), at.getZ() + 1));
		});

		// 8. lava burns it up: nothing happens to the lava, and it's gone
		reset(context, server, GROUND, 0.5);
		server.runCommand("setblock " + (X + 6) + " " + (GROUND - 1) + " 4 minecraft:lava");
		server.runCommand(String.format(Locale.ROOT, "summon nanotechbody:naniteball %.1f %d 4.5 {Motion:[0.0,-0.4,0.0]}", CX + 6.0, GROUND + 2));
		context.waitTicks(20);
		server.runOnServer(s -> log("lava: naniteballs flying " + naniteballsFlying(s) + " (0), lava still " + block(s, X + 6, GROUND - 1, 4)));
		server.runCommand("setblock " + (X + 6) + " " + (GROUND - 1) + " 4 minecraft:grass_block");

		// 9. a dispenser throws them (the pool from before is gone: it stood in the way)
		reset(context, server, GROUND, -3.5);
		server.runCommand("fill " + (X - 7) + " " + GROUND + " 5 " + (X + 7) + " " + (GROUND + 5) + " 19 minecraft:air");
		server.runCommand("fill " + (X - 7) + " " + (GROUND - 1) + " 5 " + (X + 7) + " " + (GROUND - 1) + " 19 minecraft:grass_block");
		server.runCommand("setblock " + (X + 4) + " " + GROUND + " 2 minecraft:dispenser[facing=south]{Items:[{Slot:0b,id:\"nanotechbody:naniteball\",count:4}]}");
		server.runCommand("summon minecraft:husk " + (CX + 4.0) + " " + GROUND + " 7.5 {Tags:[\"nb\"],NoAI:1b,Silent:1b,PersistenceRequired:1b}");
		context.waitTicks(5);
		server.runCommand("setblock " + (X + 4) + " " + (GROUND + 1) + " 2 minecraft:redstone_block");
		for (int k = 0; k < 8; k++) {
			context.waitTick();
			final int tick = k;
			server.runOnServer(s -> {
				for (Entity ball : s.overworld().getEntities(Gadgets.NANITEBALL_ENTITY, new AABB(CX - 48, GROUND - 8, -48, CX + 48, GROUND + 40, 60), e -> true)) {
					log(String.format(Locale.ROOT, "dispenser tick %d: a ball at %.2f %.2f %.2f moving %s", tick, ball.getX() - CX, ball.getY() - GROUND, ball.getZ(),
						ball.getDeltaMovement()));
				}
			});
		}
		server.runOnServer(s -> log("dispenser fired: naniteballs flying " + naniteballsFlying(s) + ", left in it "
			+ (s.overworld().getBlockEntity(new BlockPos(X + 4, GROUND, 2)) instanceof net.minecraft.world.Container box ? box.getItem(0).getCount() : -1)));
		context.waitTicks(9);
		server.runOnServer(s -> log("dispenser: " + state(s, "nb")));
		context.waitTicks(40);
		server.runCommand("fill " + (X + 4) + " " + GROUND + " 2 " + (X + 4) + " " + (GROUND + 1) + " 2 minecraft:air");

		reset(context, server, GROUND, 0.5);
		server.runCommand("clear @a");
	}
}
