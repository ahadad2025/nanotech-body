package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoUse;
import nanotechbody.form.SuitEnchants;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.AABB;

/**
 * A spear inside (NANOTECH_ONLY=spear, 1.8.0): the blade becomes the spear (its hit and pace); a left-click at a mob or
 * the air jabs (its reach, not right up close, through everything in a line), a click at a block still digs; Lunge
 * (the spear's, or the suit's from a book) pushes you forward; a mob within the jab's reach isn't swarm-shot; the left
 * click can go back to the blade on the Inside you page; the right-click can hold the spear out for a charge; the wear
 * goes on the spear inside, never past its last use.
 */
final class SpearParts {
	private SpearParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -27200;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] spear: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static Holder<Enchantment> holder(final MinecraftServer server, final ResourceKey<Enchantment> key) {
		return server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	private static void zombie(final ServerLevel level, final double z, final String tag) {
		final Zombie zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
		zombie.setPos(CX, GROUND, 0.5 + z);
		zombie.setNoAi(true);
		zombie.setSilent(true);
		zombie.addTag(tag);
		zombie.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 6000, 0, true, false));
		level.addFreshEntity(zombie);
	}

	private static String health(final ServerLevel level, final String tag) {
		final List<Entity> found = level.getEntities((Entity) null, new AABB(X - 30, GROUND - 5, -30, X + 30, GROUND + 30, 40), e -> e.entityTags().contains(tag));
		if (found.isEmpty() || !(found.getFirst() instanceof LivingEntity living)) {
			return "gone";
		}
		return living.isAlive() ? String.format(Locale.ROOT, "%.1f", living.getHealth()) : "dead";
	}

	private static ItemStack spear(final ServerPlayer p) {
		return Inside.of(p).get(InsideKind.SPEAR);
	}

	private static void clearMobs(final ClientGameTestContext context, final TestServerContext server) {
		server.runCommand("kill @e[type=!player]");
		context.waitTicks(25);
		server.runCommand("kill @e[type=item]");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(5);
	}

	/** A left-click, once the attack's fully charged; how far you went in the 6 ticks after. */
	private static double click(final ClientGameTestContext context) {
		context.waitTicks(30);
		final double before = context.computeOnClient(client -> client.player.getZ());
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(6);
		return context.computeOnClient(client -> client.player.getZ()) - before;
	}

	static void spear(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 10) + " " + (GROUND - 3) + " -10 " + (X + 10) + " " + (GROUND - 1) + " 40 minecraft:grass_block");
		server.runCommand("fill " + (X - 10) + " " + GROUND + " -10 " + (X + 10) + " " + (GROUND + 20) + " 40 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("time set 6000");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("effect give @a minecraft:saturation 600 1 true");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
			final ItemStack spear = new ItemStack(Items.IRON_SPEAR);
			spear.enchant(holder(s, Enchantments.LUNGE), 2);
			Inside.set(p, Inside.EMPTY.with(InsideKind.SPEAR, spear).with(InsideKind.SWORD, new ItemStack(Items.IRON_SWORD)));
			p.getInventory().setSelectedSlot(0);
		});
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(10);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "with an iron spear inside: attack damage %.1f, attack speed %.2f (expect the spear's: 1 + its 2 = 3.0, and its pace);"
				+ " Lunge goes on the hands: %s", p.getAttributeValue(Attributes.ATTACK_DAMAGE), p.getAttributeValue(Attributes.ATTACK_SPEED),
				SuitEnchants.part(holder(s, Enchantments.LUNGE))));
		});

		// 1. the Inside you page: the left-click (the spear jab), the right-click choices (the grapple, the spear charge)
		context.runOnClient(client -> nanotechbody.client.PowerWheel.openInside(client, client.player));
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("the Inside you page: " + wheel.names());
				log("  Left-click: spear jab says: " + wheel.describe("Left-click: spear jab"));
			}
			client.gui.setScreen(null);
		});
		context.waitTicks(4);

		// 2. a jab: the zombie right up close isn't reached, the two in line in reach both are, the far one isn't
		server.runOnServer(s -> {
			final ServerLevel level = player(s).level();
			zombie(level, 1.2, "close");
			zombie(level, 2.9, "first");
			zombie(level, 3.9, "second");
			zombie(level, 6.5, "far");
		});
		final double lunged = click(context);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ServerLevel level = p.level();
			log(String.format(Locale.ROOT, "a jab with the iron spear (Lunge II): the zombie 1 block off %s (expect 20.0: too close), 3 blocks off %s,"
					+ " 4 blocks off %s (expect both hurt: through everything in a line), 6.5 off %s (expect 20.0: too far)",
				health(level, "close"), health(level, "first"), health(level, "second"), health(level, "far")));
			log(String.format(Locale.ROOT, "  Lunge pushed you %.2f blocks forward (expect about a block or more); the spear inside worn %d (expect 3: two hits and"
				+ " the lunge)", lunged, spear(p).getDamageValue()));
		});
		ActionScreenshots.snap(context, "spear-jab");
		// (the jab again, seen from the side)
		server.runCommand("kill @e[type=!player]");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
			ActionScreenshots.setHud(client, true);
		});
		context.waitTicks(30);
		context.getInput().pressKey(options -> options.keyAttack);
		context.waitTicks(2);
		ActionScreenshots.snap(context, "spear-jab-front");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, false);
		});

		// 3. a mob within the jab's reach (but out of a fist's) isn't swarm-shot: the jab gets it; a far one still is
		clearMobs(context, server);
		server.runOnServer(s -> {
			Inside.set(player(s), Inside.of(player(s)).with(InsideKind.SPEAR, new ItemStack(Items.IRON_SPEAR)));
			zombie(player(s).level(), 4.0, "reach");
		});
		click(context);
		server.runOnServer(s -> {
			final ServerLevel level = player(s).level();
			log("a zombie 4 blocks off (past a fist's reach, in the jab's): " + health(level, "reach") + " (expect hurt); swarm shots out: "
				+ nanotechbody.server.SwarmShotServer.out(player(s)) + " (expect 0)");
		});
		clearMobs(context, server);
		server.runOnServer(s -> zombie(player(s).level(), 9.0, "beyond"));
		click(context);
		context.waitTicks(2);
		server.runOnServer(s -> log("a zombie 9 blocks off: swarm shots out " + nanotechbody.server.SwarmShotServer.out(player(s))
			+ " (expect 1: out of the jab's reach, a punch at it still throws one)"));

		// 4. a click at a block still digs it
		clearMobs(context, server);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 60");
		context.waitTicks(30);
		context.getInput().holdKey(options -> options.keyAttack);
		context.waitTicks(60);
		context.getInput().releaseKey(options -> options.keyAttack);
		server.runOnServer(s -> {
			final BlockPos below = BlockPos.containing(CX, GROUND - 1, 1.5);
			log("holding the click at the grass in front: it's now " + player(s).level().getBlockState(below).getBlock().getName().getString()
				+ " (expect Air: dug, not jabbed at)");
		});
		server.runCommand("setblock " + X + " " + (GROUND - 1) + " 1 minecraft:grass_block");
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");

		// 5. the left-click back to the blade: a sword's hit and pace, no jab
		context.runOnClient(client -> nanotechbody.client.PowerWheel.openInside(client, client.player));
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("picking Left-click: spear jab: " + wheel.click("Left-click: spear jab"));
			}
		});
		context.waitTicks(6);
		context.runOnClient(client -> client.gui.setScreen(null));
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log(String.format(Locale.ROOT, "the left-click now: %d (expect %d, the blade); attack damage %.1f (expect the iron sword's 6.0)",
				Inside.of(p).leftClick(), NanoUse.LEFT_BLADE, p.getAttributeValue(Attributes.ATTACK_DAMAGE)));
			zombie(p.level(), 2.0, "blade");
			zombie(p.level(), 3.9, "behind");
		});
		final double still = click(context);
		server.runOnServer(s -> {
			final ServerLevel level = player(s).level();
			log(String.format(Locale.ROOT, "a blade hit: the zombie 2 blocks off %s (expect hurt), the one behind it %s (expect 20.0); you moved %.2f (expect 0)",
				health(level, "blade"), health(level, "behind"), still));
			Inside.set(player(s), Inside.of(player(s)).withLeftClick(NanoUse.LEFT_SPEAR));
		});
		clearMobs(context, server);

		// 6. the suit's Lunge (from a book), on a spear with none
		server.runOnServer(s -> {
			final ItemEnchantments.Mutable suit = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
			suit.set(holder(s, Enchantments.LUNGE), 3);
			SuitEnchants.set(player(s), suit.toImmutable());
		});
		final double suitLunge = click(context);
		server.runOnServer(s -> log(String.format(Locale.ROOT, "a jab at nothing, the suit's Lunge III on a plain spear: pushed %.2f blocks (expect more than"
			+ " Lunge II did)", suitLunge)));
		server.runOnServer(s -> SuitEnchants.set(player(s), ItemEnchantments.EMPTY));

		// 7. the right-click: the spear held out for a charge, and run into a zombie
		server.runOnServer(s -> {
			Inside.set(player(s), Inside.of(player(s)).withRightClick(NanoUse.SPEAR));
			zombie(player(s).level(), 9.0, "charged");
		});
		context.waitTicks(10);
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(12);
		context.runOnClient(client -> log("holding the right-click: using " + (client.player.isUsingItem() ? client.player.getUseItem().getHoverName().getString() : "nothing")
			+ " (expect Iron Spear), the pose " + client.player.getUseItem().getUseAnimation()));
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		ActionScreenshots.snap(context, "spear-charge");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(2);
		ActionScreenshots.snap(context, "spear-charge-front");
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, false);
		});
		for (int t = 0; t < 16; t++) {
			context.runOnClient(client -> client.player.setDeltaMovement(0.0, client.player.getDeltaMovement().y, 0.9));
			context.waitTick();
		}
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(6);
		server.runOnServer(s -> log("running into the zombie with the spear held out: it's " + health(player(s).level(), "charged")
			+ " (expect hurt); the spear inside worn " + spear(player(s)).getDamageValue() + "; using now: " + player(s).isUsingItem()));

		// 8. never past the last use: worn down to it, it stays there; at it, the blade swings instead and the charge waits
		clearMobs(context, server);
		server.runOnServer(s -> {
			final ItemStack spear = spear(player(s));
			spear.setDamageValue(spear.getMaxDamage() - 2);
			Inside.set(player(s), Inside.of(player(s)).refreshed());
			zombie(player(s).level(), 2.9, "worn1");
			zombie(player(s).level(), 3.9, "worn2");
		});
		context.waitTicks(30);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "  (before the jab: charged %.2f, the spear on cooldown %s, your game's jab %s, aiming at %s)",
			client.player.getAttackStrengthScale(0.0F), client.player.getCooldowns().isOnCooldown(Inside.of(client.player).get(InsideKind.SPEAR)),
			NanoUse.jabSpear(client.player).isEmpty() ? "the blade" : "the spear", client.hitResult == null ? "null" : client.hitResult.getType())));
		click(context);
		server.runOnServer(s -> {
			final ItemStack spear = spear(player(s));
			log("a jab with 2 uses left, hitting two (" + health(player(s).level(), "worn1") + ", " + health(player(s).level(), "worn2") + "): the spear "
				+ (spear.isEmpty() ? "gone" : (spear.getMaxDamage() - spear.getDamageValue()) + " use left")
				+ " (expect 1 use left: never broken); the jab now: " + (NanoUse.jabSpear(player(s)).isEmpty() ? "the blade" : "the spear") + " (expect the blade)");
		});
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(4);
		context.runOnClient(client -> log("the right-click at the last use: using " + client.player.isUsingItem() + " (expect false)"));

		server.runCommand("kill @e[type=!player]");
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY));
		server.runCommand("nanoworld costs off");
		server.runCommand("effect clear @a");
		context.waitTicks(5);
	}
}
