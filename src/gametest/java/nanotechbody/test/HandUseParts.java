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
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.AABB;

/**
 * An empty hand using what's inside (NANOTECH_ONLY=handuse, 1.8.0): picking the bow, the crossbow or the shield for the
 * right-click on the Inside you page; the bow drawn and shot (arrows used, or not with Infinity, the suit's or the
 * bow's; the wear on the bow inside; the zoom; the bow in hand while drawing, in first and third person); the crossbow
 * loaded and fired; the shield raised and a hit blocked (the wear on the shield inside); a use stopped by something put
 * in the hand, or by the thing taken out; and the grapple again when the picked thing isn't inside.
 */
final class HandUseParts {
	private HandUseParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -24800;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] handuse: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static Holder<Enchantment> holder(final MinecraftServer server, final ResourceKey<Enchantment> key) {
		return server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}

	private static int count(final ServerPlayer p, final net.minecraft.world.item.Item item) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			final ItemStack stack = p.getInventory().getItem(i);
			n += stack.is(item) ? stack.getCount() : 0;
		}
		return n;
	}

	private static String arrows(final ServerPlayer p) {
		final List<AbstractArrow> flying = p.level().getEntitiesOfClass(AbstractArrow.class, new AABB(p.blockPosition()).inflate(80.0),
			arrow -> arrow.getOwner() == p);
		final StringBuilder text = new StringBuilder();
		for (AbstractArrow arrow : flying) {
			text.append(text.isEmpty() ? "" : ", ").append(arrow.getType() == net.minecraft.world.entity.EntityTypes.ARROW ? "arrow" : arrow.getType().toShortString())
				.append(String.format(Locale.ROOT, " (speed %.1f, %s)", arrow.getDeltaMovement().length(),
					arrow.pickup == AbstractArrow.Pickup.ALLOWED ? "can be picked up" : "can't be picked up"));
		}
		return flying.size() + (flying.isEmpty() ? "" : ": " + text);
	}

	private static void hold(final ClientGameTestContext context, final int ticks) {
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(ticks);
	}

	private static void letGo(final ClientGameTestContext context) {
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(4);
	}

	private static void pick(final TestServerContext server, final int choice) {
		server.runOnServer(s -> Inside.set(player(s), Inside.of(player(s)).withRightClick(choice)));
	}

	static void handUse(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 -25");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 10) + " " + (GROUND - 3) + " -10 " + (X + 10) + " " + (GROUND - 1) + " 60 minecraft:grass_block");
		server.runCommand("fill " + (X - 10) + " " + GROUND + " -10 " + (X + 10) + " " + (GROUND + 30) + " 60 minecraft:air");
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
			final ItemStack bow = new ItemStack(Items.BOW);
			bow.enchant(holder(s, Enchantments.POWER), 1);
			Inside.set(p, Inside.EMPTY.with(InsideKind.BOW, bow).with(InsideKind.CROSSBOW, new ItemStack(Items.CROSSBOW))
				.with(InsideKind.SHIELD, new ItemStack(Items.SHIELD)));
			p.getInventory().setSelectedSlot(0);
			p.getInventory().setItem(8, new ItemStack(Items.ARROW, 8));
		});
		context.waitTicks(5);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));

		// 1. the Inside you page: the right-click choices (the grapple, and each thing inside that can be picked)
		context.runOnClient(client -> nanotechbody.client.PowerWheel.openInside(client, client.player));
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("the Inside you page: " + wheel.names());
				log("  Right-click: grapple says: " + wheel.describe("Right-click: grapple"));
				log("  picking it: " + wheel.click("Right-click: grapple"));
			}
		});
		context.waitTicks(4);
		context.runOnClient(client -> nanotechbody.client.PowerWheel.openInside(client, client.player));
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("  then the page: " + wheel.names() + "; Right-click: bow says: " + wheel.describe("Right-click: bow"));
			}
		});
		log("  pointing at it: " + ActionScreenshots.pointAt(context, "Right-click: bow"));
		context.waitTicks(3);
		ActionScreenshots.snap(context, "handuse-inside-page");
		context.runOnClient(client -> client.gui.setScreen(null));
		context.waitTicks(3);
		server.runOnServer(s -> log("the right-click now: " + Inside.of(player(s)).rightClick() + " (expect " + NanoUse.BOW + ", the bow)"));

		// 2. the bow: drawn with the empty hand's right-click (aiming at the sky over the field), shot on letting go
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 -25");
		context.waitTicks(5);
		hold(context, 12);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "drawing: using %s, the item %s, a copy %s; the view zooms to %.3f (1 is none)",
			client.player.isUsingItem(), client.player.getUseItem().getHoverName().getString(), NanoUse.isHands(client.player.getUseItem()),
			client.player.getFieldOfViewModifier(true, 1.0F))));
		server.runOnServer(s -> log("  the world: using " + player(s).isUsingItem() + ", the item " + player(s).getUseItem().getHoverName().getString()
			+ ", the main hand really holds " + (player(s).getMainHandItem().isEmpty() ? "nothing" : player(s).getMainHandItem().getHoverName().getString())));
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		context.waitTicks(2);
		ActionScreenshots.snap(context, "handuse-bow-drawn-first-person");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(10);
		ActionScreenshots.snap(context, "handuse-bow-drawn-third-person");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		letGo(context);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("shot: arrows flying " + arrows(p) + "; arrows left " + count(p, Items.ARROW) + " (expect 7); the bow inside worn "
				+ Inside.of(p).get(InsideKind.BOW).getDamageValue() + " (expect 1); using " + p.isUsingItem() + " (false)");
		});
		server.runCommand("kill @e[type=minecraft:arrow]");

		// 3. with the suit's Infinity: no arrow used up (one's still needed)
		server.runOnServer(s -> SuitEnchants.set(player(s), new ItemEnchantments.Mutable(ItemEnchantments.EMPTY) {{
			set(holder(s, Enchantments.INFINITY), 1);
		}}.toImmutable()));
		context.waitTicks(3);
		hold(context, 22);
		letGo(context);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			log("with the suit's Infinity: arrows flying " + arrows(p) + "; arrows left " + count(p, Items.ARROW) + " (expect 7: none used up); the bow worn "
				+ Inside.of(p).get(InsideKind.BOW).getDamageValue() + " (expect 2); the bow itself still has "
				+ SuitEnchants.of(Inside.of(p).get(InsideKind.BOW)).size() + " enchantment (Power; the Infinity was the suit's, on the hand's copy)");
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
		});
		server.runCommand("kill @e[type=minecraft:arrow]");

		// 4. a use stopped: something put in the hand while drawing
		hold(context, 8);
		server.runOnServer(s -> player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT)));
		context.waitTicks(4);
		server.runOnServer(s -> log("dirt put in the hand while drawing: the world's using " + player(s).isUsingItem() + " (expect false)"));
		context.runOnClient(client -> log("  this game's using " + client.player.isUsingItem() + " (expect false)"));
		letGo(context);
		server.runOnServer(s -> {
			log("  no arrow shot: flying " + arrows(player(s)) + " (expect 0)");
			player(s).setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		});
		context.waitTicks(4);

		// 5. the crossbow: loaded with a long right-click, fired with the next
		pick(server, NanoUse.CROSSBOW);
		context.waitTicks(3);
		hold(context, 32);
		letGo(context);
		server.runOnServer(s -> {
			final ItemStack crossbow = Inside.of(player(s)).get(InsideKind.CROSSBOW);
			final ChargedProjectiles loaded = crossbow.get(DataComponents.CHARGED_PROJECTILES);
			log("the crossbow after holding: loaded " + (loaded != null && !loaded.isEmpty()) + " (expect true); arrows left " + count(player(s), Items.ARROW)
				+ " (expect 6)");
		});
		context.runOnClient(client -> {
			final ChargedProjectiles loaded = Inside.of(client.player).get(InsideKind.CROSSBOW).get(DataComponents.CHARGED_PROJECTILES);
			log("  this game sees it loaded: " + (loaded != null && !loaded.isEmpty()));
		});
		hold(context, 3);
		letGo(context);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final ChargedProjectiles loaded = Inside.of(p).get(InsideKind.CROSSBOW).get(DataComponents.CHARGED_PROJECTILES);
			log("fired: arrows flying " + arrows(p) + "; the crossbow loaded " + (loaded != null && !loaded.isEmpty()) + " (expect false), worn "
				+ Inside.of(p).get(InsideKind.CROSSBOW).getDamageValue() + " (expect 1)");
		});
		server.runCommand("kill @e[type=minecraft:arrow]");

		// 6. the shield: raised for as long as the right-click's held; a hit from the front blocked
		pick(server, NanoUse.SHIELD);
		context.waitTicks(3);
		hold(context, 10);
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			final net.minecraft.world.entity.monster.zombie.Zombie zombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(p.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
			zombie.setPos(p.getX(), p.getY(), p.getZ() + 2.0);
			zombie.setNoAi(true);
			p.level().addFreshEntity(zombie);
			final float before = p.getHealth();
			log("the shield raised: blocking " + p.isBlocking() + " (expect true), with " + p.getUseItem().getHoverName().getString());
			p.hurtServer(p.level(), p.level().damageSources().mobAttack(zombie), 6.0F);
			log("  a 6-point hit from the zombie in front: health " + before + " -> " + p.getHealth() + " (expect no change)");
		});
		context.runOnClient(client -> ActionScreenshots.setHud(client, true));
		context.waitTicks(2);
		ActionScreenshots.snap(context, "handuse-shield-first-person");
		context.runOnClient(client -> ActionScreenshots.setHud(client, false));
		letGo(context);
		server.runOnServer(s -> log("lowered: the shield inside worn " + Inside.of(player(s)).get(InsideKind.SHIELD).getDamageValue()
			+ " (expect 7: a block of 6 wears it 1 + 6)"));
		server.runCommand("kill @e[type=minecraft:zombie]");

		// 7. a use stopped: the thing taken out mid-use
		hold(context, 6);
		server.runOnServer(s -> nanotechbody.server.InsideServer.takeOut(player(s), InsideKind.SHIELD));
		context.waitTicks(4);
		server.runOnServer(s -> log("the shield taken out while raised: the hand's copy in use " + NanoUse.isHands(player(s).getUseItem())
			+ " (expect false); in the hand now " + player(s).getMainHandItem().getHoverName().getString() + " (the shield, out: the right-click"
			+ " still held raises it the usual way, " + player(s).isUsingItem() + ")"));
		letGo(context);

		// 8. the axe inside takes over a hit on someone blocking: their shield goes down (a stand-in player holding one up)
		server.runCommand("gamerule pvp true");
		for (boolean withAxe : new boolean[] {true, false}) {
			server.runOnServer(s -> {
				final ServerPlayer p = player(s);
				p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
				Inside.set(p, withAxe ? Inside.EMPTY.with(InsideKind.SWORD, new ItemStack(Items.IRON_SWORD)).with(InsideKind.AXE, new ItemStack(Items.IRON_AXE))
					: Inside.EMPTY.with(InsideKind.SWORD, new ItemStack(Items.IRON_SWORD)));
				// (a stand-in that can be hurt: the usual ones can't)
				final net.fabricmc.fabric.api.entity.FakePlayer blocker = new net.fabricmc.fabric.api.entity.FakePlayer(p.level(),
					new com.mojang.authlib.GameProfile(java.util.UUID.fromString("0d0d0d0d-0000-4000-8000-00000000b10c"), "Blocker")) {
					@Override
					public boolean isInvulnerableTo(final net.minecraft.server.level.ServerLevel level, final net.minecraft.world.damagesource.DamageSource source) {
						return false;
					}
				};
				blocker.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket()); // (or it can't be hurt)
				blocker.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); // (nor in creative)
				blocker.snapTo(p.getX(), p.getY(), p.getZ() + 2.0, 180.0F, 0.0F);
				blocker.setYHeadRot(180.0F);
				blocker.getCooldowns().removeCooldown(net.minecraft.resources.Identifier.withDefaultNamespace("shield"));
				blocker.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
				blocker.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
				((nanotechbody.test.mixin.UseTicksAccessor) blocker).nanotech$setUseItemRemaining(blocker.getUseItem().getUseDuration(blocker) - 20);
				blocker.setHealth(20.0F);
				p.resetAttackStrengthTicker();
				p.getAttributes().getInstance(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED).setBaseValue(1000.0);
				final boolean blocking = blocker.isBlocking();
				p.attack(blocker);
				log((withAxe ? "with an axe inside" : "with only a sword inside") + ": the stand-in blocking " + blocking + " (expect true); after the empty"
					+ " hand's hit its shield is down " + blocker.getCooldowns().isOnCooldown(blocker.getOffhandItem()) + " (expect " + withAxe + "), health "
					+ blocker.getHealth() + " (expect 20: blocked); the axe inside worn " + Inside.of(p).get(InsideKind.AXE).getDamageValue()
					+ ", the sword " + Inside.of(p).get(InsideKind.SWORD).getDamageValue());
				p.getAttributes().getInstance(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED).setBaseValue(4.0);
			});
			context.waitTicks(3);
		}

		// 9. the grapple again: the picked thing isn't inside any more
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			Inside.set(p, Inside.of(p).withRightClick(NanoUse.SHIELD));
			log("no shield inside: the right-click picked " + Inside.of(p).rightClick() + ", what it does " + NanoUse.choice(p) + " (expect "
				+ NanoUse.GRAPPLE + ", the grapple)");
			Inside.set(p, Inside.EMPTY);
			p.getInventory().clearContent();
		});
		server.runCommand("nanoworld costs off");
		server.runCommand("effect clear @a");
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(5);
	}
}
