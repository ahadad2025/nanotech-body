package nanotechbody.test;

import java.util.Locale;
import nanotechbody.client.look.UpgradeLook;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.InsideLook;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.UpgradeRules;
import nanotechbody.item.NanoItems;
import nanotechbody.server.InsideServer;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * The upgrade moment and the shimmer (NANOTECH_ONLY=upgradefx, 1.8.0): a sword inside growing a level of Sharpness from
 * behind and in first person, the nanites growing one of their own, and the shimmer of a thing that can still grow, hot
 * and cold.
 */
final class UpgradeParts {
	private UpgradeParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -30400;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] upgrade: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static Holder<Enchantment> sharpness(final MinecraftServer s) {
		return s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
	}

	static void upgrade(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + CX + " " + GROUND + " 0.5 0 0");
		context.waitTicks(40);
		server.runCommand("fill " + (X - 6) + " " + GROUND + " -6 " + (X + 6) + " " + (GROUND + 6) + " 6 minecraft:air");
		server.runCommand("fill " + (X - 6) + " " + (GROUND - 1) + " -6 " + (X + 6) + " " + (GROUND - 1) + " 6 minecraft:grass_block");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("time set 6000");
		server.runCommand("clear @a");
		server.runOnServer(s -> {
			final ServerPlayer p = player(s);
			if (!NanoAttachments.get(p).absorbed()) {
				NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven());
			}
			// the nanites have Sharpness V (from books); the sword inside has II, and a hot spell
			final ItemEnchantments.Mutable suit = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
			suit.set(sharpness(s), 5);
			SuitEnchants.set(p, suit.toImmutable());
			final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
			sword.enchant(sharpness(s), 2);
			sword.set(NanoItems.UPGRADE_LUCK, UpgradeRules.HOTTEST);
			Inside.set(p, Inside.EMPTY.with(InsideKind.SWORD, sword));
		});
		context.runOnClient(client -> {
			ActionScreenshots.setHud(client, false);
			client.options.setCameraType(CameraType.THIRD_PERSON_BACK);
		});
		context.waitTicks(10);
		context.runOnClient(client -> {
			final Float luck = InsideLook.of(client.player).get(InsideKind.SWORD).get(NanoItems.UPGRADE_LUCK);
			log(String.format(Locale.ROOT, "the sword inside, as everyone sees it: luck %s, heat %s (expect hot: 1.00)", luck,
				luck != null ? String.format(Locale.ROOT, "%.2f", UpgradeRules.heat(luck)) : "none"));
		});

		// 1. the shimmer, hot: from behind (the sword sheathed on your back), a few frames
		FixedCamera.set(CX + 0.9, GROUND + 1.7, 0.5 - 2.2, 22.0F, 14.0F);
		context.runOnClient(client -> {
			client.player.setYBodyRot(0.0F);
			client.player.yBodyRotO = 0.0F;
		});
		context.waitTicks(3);
		for (int k = 0; k < 4; k++) {
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "upgrade-hot-%02d", k));
			context.waitTicks(3);
		}
		// ...and cold
		server.runOnServer(s -> {
			Inside.of(player(s)).get(InsideKind.SWORD).set(NanoItems.UPGRADE_LUCK, UpgradeRules.COLDEST);
			Inside.set(player(s), Inside.of(player(s)).refreshed());
		});
		context.waitTicks(5);
		context.runOnClient(client -> {
			final Float luck = InsideLook.of(client.player).get(InsideKind.SWORD).get(NanoItems.UPGRADE_LUCK);
			log(String.format(Locale.ROOT, "cold now: heat %s (expect -1.00)", luck != null ? String.format(Locale.ROOT, "%.2f", UpgradeRules.heat(luck)) : "none"));
		});
		for (int k = 0; k < 4; k++) {
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "upgrade-cold-%02d", k));
			context.waitTicks(3);
		}

		// 2. the moment: the sword grows a level, from in front of you
		FixedCamera.set(CX - 1.4, GROUND + 1.9, 0.5 + 3.4, -158.0F, -6.0F);
		context.waitTicks(3);
		server.runOnServer(s -> {
			InsideServer.grow(player(s), Inside.of(player(s)).get(InsideKind.SWORD), sharpness(s));
			Inside.set(player(s), Inside.of(player(s)).refreshed());
		});
		frames(context, "upgrade-moment", 16);
		server.runOnServer(s -> log("the sword's Sharpness now " + SuitEnchants.of(Inside.of(player(s)).get(InsideKind.SWORD)).getLevel(sharpness(s))
			+ " (expect 3)"));
		context.runOnClient(client -> log("moments still going " + UpgradeLook.going() + " (expect 0)"));

		// 3. the nanites themselves grow one (learned from the sword)
		server.runOnServer(s -> {
			final ItemEnchantments.Mutable suit = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
			suit.set(sharpness(s), 1);
			SuitEnchants.set(player(s), suit.toImmutable());
			InsideServer.learned(player(s), sharpness(s));
		});
		frames(context, "upgrade-nanites", 8);

		// 4. first person
		FixedCamera.active = false;
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			client.player.setXRot(0.0F);
		});
		context.waitTicks(5);
		server.runOnServer(s -> {
			final ItemEnchantments.Mutable suit = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
			suit.set(sharpness(s), 5);
			SuitEnchants.set(player(s), suit.toImmutable());
			InsideServer.grow(player(s), Inside.of(player(s)).get(InsideKind.SWORD), sharpness(s));
		});
		frames(context, "upgrade-fp", 12);
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		server.runOnServer(s -> {
			Inside.set(player(s), Inside.EMPTY);
			SuitEnchants.set(player(s), ItemEnchantments.EMPTY);
		});
		context.waitTicks(5);
	}

	/** A picture every few ticks. */
	private static void frames(final ClientGameTestContext context, final String name, final int count) {
		for (int k = 0; k < count; k++) {
			ActionScreenshots.snap(context, String.format(Locale.ROOT, "%s-%02d", name, k));
			context.waitTicks(2);
		}
	}
}
