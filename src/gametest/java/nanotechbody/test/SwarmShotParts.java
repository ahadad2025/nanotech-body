package nanotechbody.test;

import java.util.Locale;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoState;
import nanotechbody.server.SwarmShotServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The swarm shot (NANOTECH_ONLY=swarmshot): punch a mob out of reach with an empty hand (or pick it on the power wheel)
 * and a ball of nanites flies out, locks on, stings it for a second (2 hearts) and flies back. No cooldown, just energy;
 * up to 5 out at once. Aimed at things lying on the ground, or at a mob it kills, it brings them back. Not your own pets.
 */
@SuppressWarnings("UnstableApiUsage")
final class SwarmShotParts {
	private SwarmShotParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -15000;
	private static final double CX = X + 0.5;

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void log(final String text) {
		System.out.println("[nanotech-test] swarmshot: " + text);
	}

	private static Entity tagged(final MinecraftServer s, final String tag) {
		return s.overworld().getEntities((Entity) null, new AABB(CX - 48, GROUND - 8, -48, CX + 48, GROUND + 40, 60),
			e -> e.entityTags().contains(tag)).stream().findFirst().orElse(null);
	}

	private static String health(final MinecraftServer s, final String tag) {
		final Entity e = tagged(s, tag);
		return e == null ? tag + " gone" : String.format(Locale.ROOT, "%s health %.1f", tag, e instanceof LivingEntity l ? l.getHealth() : -1.0F);
	}

	private static String now(final ServerPlayer p) {
		return String.format(Locale.ROOT, "energy %.1f, out %d (%s)", NanoAttachments.energy(p), SwarmShotServer.out(p), SwarmShotServer.describe());
	}

	/** Everything but the player taken away, back at the start looking down the field. */
	private static void reset(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runOnServer(s -> {
			final java.util.List<Entity> all = new java.util.ArrayList<>();
			s.overworld().getAllEntities().forEach(all::add);
			for (Entity e : all) {
				if (!(e instanceof net.minecraft.world.entity.player.Player)) {
					e.discard();
				}
			}
			SwarmShotServer.clear();
			NanoAttachments.setEnergy(player(s), nanotechbody.form.EnergyRules.MAX);
		});
		server.runCommand("clear @a");
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 0 0", CX, GROUND));
		context.waitTicks(15);
	}

	/** The player (both sides: the world aims from its own idea of where you look) looks at this one. */
	private static void lookAt(final ClientGameTestContext context, final TestServerContext server, final String tag) {
		// (tags aren't sent to players' games: the client finds it by the world's id for it)
		final int id = server.computeOnServer(s -> {
			final Entity e = tagged(s, tag);
			if (e == null) {
				return -1;
			}
			player(s).lookAt(EntityAnchorArgument.Anchor.EYES, e.getBoundingBox().getCenter());
			return e.getId();
		});
		context.waitTicks(2);
		context.runOnClient(client -> {
			final Entity e = client.level.getEntity(id);
			if (e != null) {
				client.player.lookAt(EntityAnchorArgument.Anchor.EYES, e.getBoundingBox().getCenter());
			}
		});
		context.waitTicks(2);
	}

	private static void punch(final ClientGameTestContext context) {
		context.getInput().pressKey(options -> options.keyAttack);
	}

	static void swarmShot(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 20) + " " + GROUND + " -8 " + (X + 20) + " " + (GROUND + 20) + " 44 minecraft:air");
		server.runCommand("fill " + (X - 20) + " " + (GROUND - 1) + " -8 " + (X + 20) + " " + (GROUND - 1) + " 44 minecraft:grass_block");
		server.runCommand("gamemode survival @a");
		server.runCommand("time set noon");
		server.runCommand("nanoworld costs on");
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});

		// 1. a punch at a husk 12 blocks off, empty-handed: the ball flies out, the swarm stings it for a second (4 stings,
		// half a heart each: 20 -> about 16, through its bit of armor) and comes back; 4 energy. Seen from your own eyes.
		reset(context, server);
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runCommand("summon minecraft:husk " + CX + " " + GROUND + " 12.5 {Tags:[\"ss\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(10);
		lookAt(context, server, "ss");
		server.runOnServer(s -> log("before the punch: " + health(s, "ss") + ", " + now(player(s))));
		punch(context);
		context.waitTicks(2);
		server.runOnServer(s -> log("right after the punch: " + now(player(s))));
		context.runOnClient(client -> log("drawn right after: " + nanotechbody.client.look.SwarmShotLook.describe()));
		context.waitTicks(1);
		ActionScreenshots.snap(context, "swarmshot-1-ball-flying");
		context.waitTicks(8);
		server.runOnServer(s -> log("stinging: " + health(s, "ss") + ", " + now(player(s))));
		ActionScreenshots.snap(context, "swarmshot-2-stinging");
		context.waitTicks(20);
		server.runOnServer(s -> log("after the sting: " + health(s, "ss") + ", " + now(player(s))));
		ActionScreenshots.snap(context, "swarmshot-3-coming-back");
		context.waitTicks(30);
		server.runOnServer(s -> log("all done: " + health(s, "ss") + ", " + now(player(s))));
		context.runOnClient(client -> {
			log("drawn at the end: " + nanotechbody.client.look.SwarmShotLook.describe());
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});

		// 1b. the same seen from the side, for the pictures: out, stinging, back
		reset(context, server);
		server.runCommand("summon minecraft:husk " + CX + " " + GROUND + " 10.5 {Tags:[\"ss\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(10);
		lookAt(context, server, "ss");
		FixedCamera.set(CX + 8.0, GROUND + 1.9, 5.5, 90.0F, 6.0F);
		context.waitTicks(2);
		punch(context);
		for (int k = 1; k <= 12; k++) {
			context.waitTicks(3);
			ActionScreenshots.snap(context, "swarmshot-side-" + k);
		}
		FixedCamera.active = false;
		context.waitTicks(20);
		server.runOnServer(s -> log("the side husk: " + health(s, "ss") + ", " + now(player(s))));

		// 2. a punch at a husk within reach: just a punch (no swarm); a punch at the empty sky: nothing
		reset(context, server);
		server.runCommand("summon minecraft:husk " + CX + " " + GROUND + " 2.5 {Tags:[\"ss\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(10);
		lookAt(context, server, "ss");
		punch(context);
		context.waitTicks(3);
		server.runOnServer(s -> log("a punch within reach: " + health(s, "ss") + ", " + now(player(s))));
		server.runOnServer(s -> {
			player(s).setXRot(-60.0F);
		});
		context.runOnClient(client -> client.player.setXRot(-60.0F));
		context.waitTicks(2);
		punch(context);
		context.waitTicks(3);
		server.runOnServer(s -> log("a punch at the sky: " + now(player(s))));

		// 3. no cooldown: six throws in one go at a husk 10 off: five go out (16 energy... 20 spent), the sixth is refused
		reset(context, server);
		server.runCommand("summon minecraft:husk " + CX + " " + GROUND + " 10.5 {Tags:[\"ss\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(10);
		lookAt(context, server, "ss");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final int id = tagged(s, "ss").getId();
			for (int i = 0; i < 6; i++) {
				SwarmShotServer.throwAt(p, id);
			}
			log("six throws at once: " + now(p));
		});
		FixedCamera.set(CX + 8.0, GROUND + 1.9, 5.5, 90.0F, 6.0F);
		context.waitTicks(10);
		ActionScreenshots.snap(context, "swarmshot-4-five-at-once");
		FixedCamera.active = false;
		context.waitTicks(60);
		server.runOnServer(s -> log("five swarms later: " + health(s, "ss") + ", " + now(player(s)) + ", rotten flesh brought back "
			+ player(s).getInventory().countItem(Items.ROTTEN_FLESH)));

		// 4. not enough energy: refused (nothing spent, nothing out)
		reset(context, server);
		server.runCommand("summon minecraft:husk " + CX + " " + GROUND + " 10.5 {Tags:[\"ss\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(10);
		lookAt(context, server, "ss");
		server.runOnServer(s -> {
			NanoAttachments.setEnergy(player(s), 3.0F);
			SwarmShotServer.throwAt(player(s), tagged(s, "ss").getId());
			log("with 3 energy: " + now(player(s)));
			NanoAttachments.setEnergy(player(s), nanotechbody.form.EnergyRules.MAX);
		});

		// 5. switched off (for you, then for the world), and as the scout swarm: refused; back on: works
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final NanoState state = NanoAttachments.get(p);
			NanoAttachments.set(p, state.withFeatures(state.features() & ~NanoFeatures.SWARM_SHOT));
			SwarmShotServer.throwAt(p, tagged(s, "ss").getId());
			log("switched off for you: " + now(p));
			NanoAttachments.set(p, NanoAttachments.get(p).withFeatures(NanoAttachments.get(p).features() | NanoFeatures.SWARM_SHOT));
		});
		server.runCommand("nanoworld swarmshot off");
		context.waitTicks(3);
		server.runOnServer(s -> {
			SwarmShotServer.throwAt(player(s), tagged(s, "ss").getId());
			log("switched off for the world: " + now(player(s)));
		});
		server.runCommand("nanoworld swarmshot on");
		context.waitTicks(3);
		ActionScreenshots.setFormEverywhere(server, NanoForm.SWARM);
		context.waitTicks(3);
		server.runOnServer(s -> {
			SwarmShotServer.throwAt(player(s), tagged(s, "ss").getId());
			log("as the scout swarm: " + now(player(s)));
		});
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		context.waitTicks(3);
		server.runOnServer(s -> {
			SwarmShotServer.throwAt(player(s), tagged(s, "ss").getId());
			log("back on, as yourself: " + now(player(s)));
		});
		context.waitTicks(60);

		// 6. your own wolf right where you aim: the swarm leaves it alone
		reset(context, server);
		server.runCommand("summon minecraft:wolf " + CX + " " + GROUND + " 9.5 {Tags:[\"ss\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(5);
		server.runOnServer(s -> ((net.minecraft.world.entity.animal.wolf.Wolf) tagged(s, "ss")).tame(player(s)));
		context.waitTicks(5);
		lookAt(context, server, "ss");
		server.runOnServer(s -> log("your wolf before: " + health(s, "ss")));
		punch(context);
		context.waitTicks(3);
		server.runOnServer(s -> log("a punch at your own wolf: " + now(player(s))));
		server.runOnServer(s -> SwarmShotServer.throwAt(player(s), tagged(s, "ss").getId()));
		context.waitTicks(50);
		server.runOnServer(s -> log("your wolf after a throw at it: " + health(s, "ss") + ", " + now(player(s))));

		// 7. three diamonds lying 10 blocks off (and a display item next to them that can never be picked up): the swarm
		// brings the diamonds back into your inventory, and leaves the display where it is
		reset(context, server);
		server.runCommand("summon minecraft:item " + CX + " " + GROUND + " 10.5 {Tags:[\"ssd\"],Item:{id:\"minecraft:diamond\",count:3}}");
		server.runCommand("summon minecraft:item " + (CX + 1.0) + " " + GROUND + " 10.5 {Tags:[\"ssx\"],PickupDelay:32767s,Item:{id:\"minecraft:emerald\",count:1}}");
		context.waitTicks(10);
		lookAt(context, server, "ssd");
		server.runOnServer(s -> {
			SwarmShotServer.throwAt(player(s), tagged(s, "ssd").getId());
			log("thrown at the diamonds: " + now(player(s)));
		});
		FixedCamera.set(CX + 7.0, GROUND + 1.6, 5.5, 90.0F, 6.0F);
		context.waitTicks(14);
		server.runOnServer(s -> log("on its way back: " + now(player(s))));
		ActionScreenshots.snap(context, "swarmshot-5-bringing-diamonds");
		context.waitTicks(2);
		ActionScreenshots.snap(context, "swarmshot-5b-bringing-diamonds");
		FixedCamera.active = false;
		context.waitTicks(40);
		server.runOnServer(s -> log("diamonds in the inventory: " + player(s).getInventory().countItem(Items.DIAMOND) + ", the emerald display still there: "
			+ (tagged(s, "ssx") != null) + ", " + now(player(s))));

		// 8. a chicken (2 hearts): one swarm finishes it off and brings back what it dropped
		reset(context, server);
		server.runCommand("summon minecraft:chicken " + CX + " " + GROUND + " 9.5 {Tags:[\"ss\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(10);
		lookAt(context, server, "ss");
		punch(context);
		context.waitTicks(70);
		server.runOnServer(s -> log("after a swarm at a chicken: " + health(s, "ss") + ", raw chicken in the inventory "
			+ player(s).getInventory().countItem(Items.CHICKEN) + ", feathers " + player(s).getInventory().countItem(Items.FEATHER) + ", " + now(player(s))));

		// 9. at the spot you're looking at (no mob, nothing lying there): it goes there, waits a moment, comes back
		reset(context, server);
		server.runOnServer(s -> {
			player(s).setXRot(20.0F);
			SwarmShotServer.throwAt(player(s), -1);
			log("thrown at the ground ahead: " + now(player(s)));
		});
		context.waitTicks(50);
		server.runOnServer(s -> log("from the ground: " + now(player(s))));

		// 10. the power wheel has it (with what it costs), and picking it throws one at the husk
		reset(context, server);
		server.runCommand("summon minecraft:husk " + CX + " " + GROUND + " 10.5 {Tags:[\"ss\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
		context.waitTicks(10);
		lookAt(context, server, "ss");
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		context.getInput().holdKey(nanotechbody.client.NanoInput.WHEEL_KEY);
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("on the wheel: " + wheel.describe("Swarm shot"));
			}
		});
		ActionScreenshots.snap(context, "swarmshot-6-wheel");
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("picked on the wheel: " + wheel.click("Swarm shot"));
			}
		});
		context.getInput().releaseKey(nanotechbody.client.NanoInput.WHEEL_KEY);
		context.waitTicks(3);
		server.runOnServer(s -> log("after picking it on the wheel: " + now(player(s))));
		context.waitTicks(50);
		server.runOnServer(s -> log("the husk after the wheel's throw: " + health(s, "ss")));
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			for (nanotechbody.client.PowerGuide.Power power : nanotechbody.client.PowerGuide.powers()) {
				if (power.bit() == NanoFeatures.SWARM_SHOT) {
					log("in the guide: " + power.name() + ": " + power.how() + ". " + power.more());
				}
			}
		});
		context.waitTicks(5);
	}
}
