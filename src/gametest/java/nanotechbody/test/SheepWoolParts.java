package nanotechbody.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import nanotechbody.client.look.SheepWool;
import nanotechbody.form.NanoForm;
import nanotechbody.mob.NaniteAbilities;
import nanotechbody.mob.NaniteMobs;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.phys.AABB;

/**
 * A nanite sheep's wool (NANOTECH_ONLY=sheepwool, 1.18.0): the color of the very pixels under its hooves, mixed the way
 * eyes see color; and a hurt one hiding (holding still, head down, its wool taking on everything round it, mobs further than
 * a few blocks losing track of it). Prints each sheep's wool and dye, OK or FAIL for the checks, and takes pictures.
 */
final class SheepWoolParts {
	private SheepWoolParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -54800;
	private static int failures;

	private static void log(final String text) {
		System.out.println("[nanotech-test] sheepwool: " + text);
	}

	private static void check(final String what, final boolean ok, final String detail) {
		if (!ok) {
			failures++;
		}
		log((ok ? "OK   " : "FAIL ") + what + " (" + detail + ")");
	}

	private static <T extends Mob> T mob(final ServerLevel level, final EntityType<T> type, final double x, final double z, final float yaw,
		final boolean nanite, final boolean ai) {
		final T mob = type.create(level, EntitySpawnReason.COMMAND);
		mob.snapTo(x, GROUND, z, yaw, 0.0F);
		mob.setYBodyRot(yaw);
		mob.setYHeadRot(yaw);
		mob.setNoAi(!ai);
		mob.setPersistenceRequired();
		mob.addTag("sheepwool");
		level.addFreshEntity(mob);
		if (nanite) {
			NaniteMobs.set(mob, true);
		}
		return mob;
	}

	private static void camera(final double x, final double y, final double z, final double tx, final double ty, final double tz) {
		final double dx = tx - x;
		final double dy = ty - y;
		final double dz = tz - z;
		FixedCamera.set(x, y, z, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
		FixedCamera.active = true;
	}

	private static String hex(final int rgb) {
		return rgb < 0 ? "none" : String.format(Locale.ROOT, "#%06X", rgb);
	}

	/** Each patch: what's under the sheep's front hooves, and under its back ones (it faces south, +z). */
	private static final String[][] PATCHES = {
		{"grass_block", "grass_block"}, {"grass_block", "sand"}, {"lime_concrete", "red_terracotta"}, {"dirt", "dirt"}, {"snow_block", "snow_block"},
		{"blue_wool", "yellow_wool"}, {"cherry_leaves", "cherry_leaves"}};

	static void sheepWool(final ClientGameTestContext context, final TestServerContext server) {
		failures = 0;
		server.runCommand("tp @a " + (X + 0.5) + " " + (GROUND + 2) + " -6.5 0 30");
		context.waitTicks(30);
		server.runCommand("fill " + (X - 20) + " " + GROUND + " -14 " + (X + 20) + " " + (GROUND + 12) + " 14 minecraft:air");
		server.runCommand("fill " + (X - 20) + " " + (GROUND - 1) + " -14 " + (X + 20) + " " + (GROUND - 1) + " 14 minecraft:grass_block");
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamemode spectator @a");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		// the patches: front hooves on the first ground (z 0), back ones on the second (z -1)
		for (int i = 0; i < PATCHES.length; i++) {
			final int x = X - 9 + i * 3;
			server.runCommand("fill " + (x - 1) + " " + (GROUND - 1) + " 0 " + (x + 1) + " " + (GROUND - 1) + " 1 minecraft:" + PATCHES[i][0]);
			server.runCommand("fill " + (x - 1) + " " + (GROUND - 1) + " -2 " + (x + 1) + " " + (GROUND - 1) + " -1 minecraft:" + PATCHES[i][1]);
		}
		final List<Sheep> standing = new ArrayList<>();
		server.runOnServer(s -> {
			for (int i = 0; i < PATCHES.length; i++) {
				standing.add(mob(s.overworld(), EntityTypes.SHEEP, X - 9 + i * 3 + 0.5, 0.0, 0.0F, true, false));
			}
			// and a plain sheep, and a dyed nanite one, on grass: neither changes
			final Sheep plain = mob(s.overworld(), EntityTypes.SHEEP, X + 13.5, 0.0, 0.0F, false, false);
			final Sheep dyed = mob(s.overworld(), EntityTypes.SHEEP, X + 16.5, 0.0, 0.0F, true, false);
			dyed.setColor(net.minecraft.world.item.DyeColor.PINK);
			dyed.setAttached(NaniteAbilities.OWN_COLOR, true);
			standing.add(plain);
			standing.add(dyed);
		});
		context.waitTicks(60);
		for (int i = 0; i < standing.size(); i++) {
			final Sheep sheep = standing.get(i);
			final int id = sheep.getId();
			final int wool = context.computeOnClient(client -> client.level.getEntity(id) instanceof Sheep seen ? SheepWool.now(seen) : -2);
			final String where = i < PATCHES.length ? PATCHES[i][0] + " / " + PATCHES[i][1] : i == PATCHES.length ? "a plain sheep" : "a dyed nanite sheep";
			log(String.format(Locale.ROOT, "%s: wool %s, dye %s", where, hex(wool), sheep.getColor()));
			if (i >= PATCHES.length) {
				check(where + " keeps the game's own wool", wool == -1, hex(wool));
			}
		}
		final int grass = context.computeOnClient(client -> client.level.getEntity(standing.get(0).getId()) instanceof Sheep seen ? SheepWool.now(seen) : -2);
		check("On grass, the wool is green", grass >= 0 && ((grass >> 8) & 0xFF) > ((grass >> 16) & 0xFF) && ((grass >> 8) & 0xFF) > (grass & 0xFF), hex(grass));
		final int dirt = context.computeOnClient(client -> client.level.getEntity(standing.get(3).getId()) instanceof Sheep seen ? SheepWool.now(seen) : -2);
		check("On dirt, it's brown", dirt >= 0 && ((dirt >> 16) & 0xFF) > (dirt & 0xFF), hex(dirt));
		final int snow = context.computeOnClient(client -> client.level.getEntity(standing.get(4).getId()) instanceof Sheep seen ? SheepWool.now(seen) : -2);
		check("On snow, it's near white", snow >= 0 && (snow & 0xFF) > 200 && ((snow >> 16) & 0xFF) > 200, hex(snow));
		// (colors across from each other cancel out: a soft gray, not the muddy beige an average of red, green and blue makes, and
		// not some odd new color either)
		final int blueYellow = context.computeOnClient(client -> client.level.getEntity(standing.get(5).getId()) instanceof Sheep seen ? SheepWool.now(seen) : -2);
		final int spread = Math.max(Math.max((blueYellow >> 16) & 0xFF, (blueYellow >> 8) & 0xFF), blueYellow & 0xFF)
			- Math.min(Math.min((blueYellow >> 16) & 0xFF, (blueYellow >> 8) & 0xFF), blueYellow & 0xFF);
		check("On blue and yellow, a soft gray (not brown, not a new color)", blueYellow >= 0 && spread < 24
			&& standing.get(5).getColor() != net.minecraft.world.item.DyeColor.BROWN, hex(blueYellow) + ", dye " + standing.get(5).getColor());
		camera(X + 0.5, GROUND + 3.2, -9.0, X + 0.5, GROUND + 0.4, 0.0);
		context.waitTicks(6);
		ActionScreenshots.snap(context, "sheepwool-1-standing");
		camera(X - 4.0, GROUND + 1.6, -3.6, X - 4.0, GROUND + 0.5, 0.0);
		context.waitTicks(6);
		ActionScreenshots.snap(context, "sheepwool-2-close");

		// walking across stripes: the wool drifts from one to the next
		server.runCommand("fill " + (X - 14) + " " + (GROUND - 1) + " 6 " + (X + 14) + " " + (GROUND - 1) + " 8 minecraft:grass_block");
		for (int x = X - 14; x <= X + 14; x += 4) {
			server.runCommand("fill " + x + " " + (GROUND - 1) + " 6 " + (x + 1) + " " + (GROUND - 1) + " 8 minecraft:yellow_concrete");
		}
		final Sheep[] walker = new Sheep[1];
		server.runOnServer(s -> {
			walker[0] = mob(s.overworld(), EntityTypes.SHEEP, X - 12.5, 7.5, -90.0F, true, true);
		});
		context.waitTicks(5);
		final List<String> walked = new ArrayList<>();
		for (int i = 0; i < 12; i++) {
			server.runOnServer(s -> walker[0].getNavigation().moveTo(X + 12.5, GROUND, 7.5, 1.0));
			context.waitTicks(8);
			final int id = walker[0].getId();
			final int wool = context.computeOnClient(client -> client.level.getEntity(id) instanceof Sheep seen ? SheepWool.now(seen) : -2);
			walked.add(String.format(Locale.ROOT, "x %.1f %s", walker[0].getX() - X, hex(wool)));
			if (i == 6) {
				camera(walker[0].getX(), GROUND + 1.8, 3.2, walker[0].getX(), GROUND + 0.5, 7.5);
				context.waitTicks(1);
				ActionScreenshots.snap(context, "sheepwool-3-walking");
			}
		}
		log("walking over yellow and grass stripes: " + String.join(", ", walked));

		// hiding: in a field of flowers, a wolf after it from 7 blocks off, another right by it
		server.runCommand("fill " + (X - 4) + " " + (GROUND - 1) + " -12 " + (X + 4) + " " + (GROUND - 1) + " -6 minecraft:grass_block");
		server.runCommand("fill " + (X - 4) + " " + GROUND + " -12 " + (X + 4) + " " + GROUND + " -6 minecraft:poppy");
		server.runCommand("fill " + (X - 4) + " " + GROUND + " -10 " + (X + 4) + " " + GROUND + " -10 minecraft:dandelion");
		server.runCommand("fill " + (X - 1) + " " + GROUND + " -9 " + (X + 1) + " " + GROUND + " -8 minecraft:cornflower");
		final Sheep[] hider = new Sheep[2];
		final Mob[] wolves = new Mob[2];
		server.runOnServer(s -> {
			hider[0] = mob(s.overworld(), EntityTypes.SHEEP, X + 0.5, -8.5, 0.0F, true, true);
			hider[1] = mob(s.overworld(), EntityTypes.SHEEP, X + 3.5, -8.5, 0.0F, true, false);
		});
		context.waitTicks(40);
		server.runOnServer(s -> {
			final ServerPlayer player = s.getPlayerList().getPlayers().getFirst();
			NaniteAbilities.hideNow(hider[0], player);
			wolves[0] = mob(s.overworld(), EntityTypes.WOLF, X + 0.5, -15.5, 0.0F, false, true);
			wolves[1] = mob(s.overworld(), EntityTypes.WOLF, X + 2.0, -8.5, 90.0F, false, false);
		});
		context.waitTicks(4);
		server.runOnServer(s -> {
			check("Scared, it hides", NaniteAbilities.hiding(hider[0]), "hiding " + NaniteAbilities.hiding(hider[0]));
			check("Hiding, it holds still", hider[0].getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0,
				"speed " + hider[0].getAttributeValue(Attributes.MOVEMENT_SPEED));
			check("A wolf 7 blocks off can't go after it", !wolves[0].canAttack(hider[0]), "can " + wolves[0].canAttack(hider[0]));
			check("A wolf right by it still can", wolves[1].canAttack(hider[0]), "can " + wolves[1].canAttack(hider[0]));
			wolves[0].setTarget(hider[0]);
		});
		context.waitTicks(30);
		server.runOnServer(s -> check("The far wolf loses track of it", wolves[0].getTarget() != hider[0], "target " + wolves[0].getTarget()));
		final int hid = context.computeOnClient(client -> client.level.getEntity(hider[0].getId()) instanceof Sheep seen ? SheepWool.now(seen) : -2);
		final int plain = context.computeOnClient(client -> client.level.getEntity(hider[1].getId()) instanceof Sheep seen ? SheepWool.now(seen) : -2);
		log("in the flowers: hiding " + hex(hid) + ", standing beside it (only the grass under its hooves) " + hex(plain));
		camera(X + 2.0, GROUND + 1.5, -13.2, X + 2.0, GROUND + 0.4, -8.5);
		context.waitTicks(4);
		ActionScreenshots.snap(context, "sheepwool-4-hiding-in-flowers");
		// found: a hit while it hides, and it bolts
		server.runOnServer(s -> {
			hider[0].hurtServer(s.overworld(), s.overworld().damageSources().mobAttack(wolves[1]), 1.0F);
		});
		context.waitTicks(2);
		server.runOnServer(s -> {
			check("Hit while hiding, it stops hiding", !NaniteAbilities.hiding(hider[0]), "hiding " + NaniteAbilities.hiding(hider[0]));
			check("And it can run again", hider[0].getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.0, "speed " + hider[0].getAttributeValue(Attributes.MOVEMENT_SPEED));
		});
		// left alone, it stops hiding by itself
		server.runOnServer(s -> NaniteAbilities.hideNow(hider[1], null));
		context.waitTicks(NaniteAbilities.HIDE_FOR + 10);
		server.runOnServer(s -> check("Left alone, it stops hiding after a while", !NaniteAbilities.hiding(hider[1]), "hiding " + NaniteAbilities.hiding(hider[1])));

		// (1.19.0) trouble coming, before any hit: ten sheep, each with a wolf after it (the wolves held still). Each one reacts,
		// and not all the same way: some freeze and blend in, some bolt.
		server.runCommand("fill " + (X - 23) + " " + (GROUND - 1) + " 8 " + (X + 9) + " " + (GROUND - 1) + " 40 minecraft:grass_block");
		server.runCommand("fill " + (X - 23) + " " + GROUND + " 8 " + (X + 9) + " " + (GROUND + 4) + " 40 minecraft:air");
		final Sheep[] herd = new Sheep[10];
		server.runOnServer(s -> {
			for (int i = 0; i < herd.length; i++) {
				herd[i] = mob(s.overworld(), EntityTypes.SHEEP, X - 20.5 + i * 3, 10.5, 0.0F, true, true);
			}
		});
		context.waitTicks(20);
		server.runOnServer(s -> {
			for (int i = 0; i < herd.length; i++) {
				final Mob wolf = mob(s.overworld(), EntityTypes.WOLF, X - 20.5 + i * 3, 17.5, 180.0F, false, false);
				wolf.setTarget(herd[i]);
			}
		});
		context.waitTicks(25);
		server.runOnServer(s -> {
			int froze = 0;
			int ran = 0;
			for (Sheep one : herd) {
				if (NaniteAbilities.hiding(one)) {
					froze++;
				} else if (one.getLastHurtByMob() != null) {
					ran++;
				}
			}
			check("A wolf after it: each sheep reacts before it's hit", froze + ran == herd.length, froze + " hid, " + ran + " bolted");
			check("Not all the same way", froze > 0 && ran > 0, froze + " hid, " + ran + " bolted");
		});
		// a player coming at it: noticed with a weapon out and looking its way (running from farther off, walking up nearer,
		// creeping up crouched only close by); never with empty hands or looking away (and never a spectator: the pictures'
		// one, till now)
		server.runCommand("gamemode creative @a");
		context.waitTicks(2);
		server.runOnServer(s -> {
			final ServerLevel level = s.overworld();
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			final Sheep target = mob(level, EntityTypes.SHEEP, X + 0.5, 30.5, 0.0F, true, false);
			final String[] seen = new String[1];
			final java.util.function.BiConsumer<Double, Float> at = (away, yaw) -> {
				final double eye = p.getEyeHeight();
				final float pitch = (float) Math.toDegrees(Math.atan2(eye - 0.6, away));
				p.snapTo(X + 0.5, GROUND, 30.5 - away, yaw, pitch);
				p.setYHeadRot(yaw); // (where a player looks is where their head turns: the camera moves both)
				seen[0] = NaniteAbilities.danger(level, target) == p ? "noticed" : "not noticed";
			};
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			p.setSprinting(false);
			at.accept(4.0, 0.0F);
			check("Empty hands, walking up 4 blocks off: not trouble", seen[0].equals("not noticed"), seen[0]);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			at.accept(4.0, 0.0F);
			check("A sword out, walking up 4 blocks off: trouble", seen[0].equals("noticed"), seen[0]);
			at.accept(6.0, 0.0F);
			check("A sword out, walking 6 blocks off: not yet", seen[0].equals("not noticed"), seen[0]);
			at.accept(4.0, 180.0F);
			check("A sword out, 4 blocks off but looking away: not trouble", seen[0].equals("not noticed"), seen[0]);
			p.setSprinting(true);
			at.accept(7.0, 0.0F);
			check("A sword out, running at it 7 blocks off: trouble", seen[0].equals("noticed"), seen[0]);
			p.setSprinting(false);
			p.setPose(net.minecraft.world.entity.Pose.CROUCHING);
			at.accept(3.0, 0.0F);
			check("Creeping up crouched 3 blocks off: not noticed", seen[0].equals("not noticed"), seen[0]);
			at.accept(1.5, 0.0F);
			check("Creeping up crouched, right by it: noticed", seen[0].equals("noticed"), seen[0]);
			p.setPose(net.minecraft.world.entity.Pose.STANDING);
			p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
			at.accept(4.0, 0.0F);
			check("A bow in hand, 4 blocks off: trouble", seen[0].equals("noticed"), seen[0]);
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});

		FixedCamera.active = false;
		server.runOnServer(s -> {
			for (Entity e : s.overworld().getEntitiesOfClass(Entity.class, new AABB(X - 30, GROUND - 5, -30, X + 30, GROUND + 20, 40), e -> e.entityTags().contains("sheepwool"))) {
				e.discard();
			}
		});
		server.runCommand("gamemode creative @a");
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		log("done, " + failures + " failed");
	}
}
