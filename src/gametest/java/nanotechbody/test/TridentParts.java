package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoForm;
import nanotechbody.form.NanoUse;
import nanotechbody.form.SuitEnchants;
import nanotechbody.server.InsideServer;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.AABB;

/**
 * The trident inside (NANOTECH_ONLY=trident, 1.9.0): picked for the empty hand's right-click on the Inside you page; held
 * and let go, it's thrown (a copy, with the trident's own enchantments), hits a zombie, and comes back by itself into
 * you (not into the inventory), its wear on the one inside; the trident on your body hidden while it's out; a
 * right-click while it's out calls it straight back; taken out of you while it's on its way, it doesn't come back as a
 * second trident; nothing ever drops.
 */
final class TridentParts {
	private TridentParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -31600;
	private static final double CX = X + 0.5;

	private static void log(final String text) {
		System.out.println("[nanotech-test] trident: " + text);
	}

	private static ServerPlayer player(final MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static List<ThrownTrident> thrown(final ServerPlayer p) {
		return p.level().getEntitiesOfClass(ThrownTrident.class, new AABB(p.blockPosition()).inflate(120.0), trident -> trident.getOwner() == p);
	}

	private static int count(final ServerPlayer p, final net.minecraft.world.item.Item item) {
		int n = 0;
		for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
			final ItemStack stack = p.getInventory().getItem(i);
			n += stack.is(item) ? stack.getCount() : 0;
		}
		return n;
	}

	private static int dropped(final ServerPlayer p) {
		return p.level().getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(120.0), item -> item.getItem().is(Items.TRIDENT)).size();
	}

	private static String state(final ServerPlayer p) {
		final List<ThrownTrident> out = thrown(p);
		final StringBuilder text = new StringBuilder();
		for (ThrownTrident trident : out) {
			text.append(String.format(Locale.ROOT, " [at %.1f blocks, %s, %s]", trident.position().distanceTo(p.position()),
				trident.pickup.name().toLowerCase(Locale.ROOT), trident.getPickupItemStackOrigin().has(nanotechbody.item.NanoItems.IN_USE) ? "a hand's copy" : "a real one"));
		}
		return "thrown " + out.size() + text + "; tridents in the inventory " + count(p, Items.TRIDENT) + ", dropped " + dropped(p) + "; inside: "
			+ (Inside.of(p).get(InsideKind.TRIDENT).isEmpty() ? "none" : "a trident worn " + Inside.of(p).get(InsideKind.TRIDENT).getDamageValue());
	}

	private static void hold(final ClientGameTestContext context, final int ticks) {
		context.getInput().holdKey(options -> options.keyUse);
		context.waitTicks(ticks);
	}

	private static void letGo(final ClientGameTestContext context) {
		context.getInput().releaseKey(options -> options.keyUse);
		context.waitTicks(2);
	}

	private static void look(final TestServerContext server, final float yaw, final float pitch) {
		server.runCommand(String.format(Locale.ROOT, "tp @a %.1f %d 0.5 %.1f %.1f", CX, GROUND, yaw, pitch));
	}

	/** Waits (up to max ticks) until the thrown trident is back; how long it took (-1: not back). */
	private static int waitBack(final ClientGameTestContext context, final TestServerContext server, final int max) {
		for (int t = 0; t < max; t += 2) {
			final boolean[] back = new boolean[1];
			server.runOnServer(s -> back[0] = thrown(player(s)).isEmpty());
			if (back[0]) {
				return t;
			}
			context.waitTicks(2);
		}
		return -1;
	}

	static void trident(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		look(server, 0.0F, 0.0F);
		context.waitTicks(40);
		server.runCommand("fill " + (X - 12) + " " + (GROUND - 3) + " -10 " + (X + 12) + " " + (GROUND - 1) + " 70 minecraft:grass_block");
		server.runCommand("fill " + (X - 12) + " " + GROUND + " -10 " + (X + 12) + " " + (GROUND + 40) + " 70 minecraft:air");
		server.runCommand("kill @e[type=!player]");
		server.runCommand("clear @a");
		server.runCommand("gamemode survival @a");
		server.runCommand("nanoworld costs on");
		server.runCommand("weather clear");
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
			final ItemStack trident = new ItemStack(Items.TRIDENT);
			trident.enchant(s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.IMPALING), 2);
			Inside.set(p, Inside.EMPTY.with(InsideKind.TRIDENT, trident).withRightClick(NanoUse.TRIDENT));
			p.getInventory().setSelectedSlot(0);
		});
		context.waitTicks(5);
		context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));

		// 1. the Inside you page: the trident picked for the right-click
		context.runOnClient(client -> nanotechbody.client.PowerWheel.openInside(client, client.player));
		context.waitTicks(4);
		context.runOnClient(client -> {
			if (client.gui.screen() instanceof nanotechbody.client.PowerWheel wheel) {
				log("the Inside you page: " + wheel.names());
				log("  Right-click: trident says: " + wheel.describe("Right-click: trident"));
			}
			client.gui.setScreen(null);
		});
		context.waitTicks(3);

		// 2. thrown at a zombie 12 blocks ahead: it hits, then comes back by itself, into you
		server.runCommand("summon minecraft:zombie " + CX + " " + GROUND + " 12.5 {NoAI:1b,Health:40f,Attributes:[{id:\"minecraft:max_health\",base:40}],Rotation:[180f,0f]}");
		look(server, 0.0F, 2.0F);
		context.waitTicks(5);
		hold(context, 14);
		context.runOnClient(client -> log(String.format(Locale.ROOT, "charging: using %s, the item %s, a hand's copy %s",
			client.player.isUsingItem(), client.player.getUseItem().getHoverName().getString(), NanoUse.isHands(client.player.getUseItem()))));
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
		context.waitTicks(6);
		ActionScreenshots.snap(context, "trident-charging-third-person");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		context.waitTicks(2);
		letGo(context);
		server.runOnServer(s -> log("let go: " + state(player(s)) + " (expect thrown 1, a hand's copy that can't be picked up; inside still a trident)"));
		context.runOnClient(client -> log("  this game knows it's out: " + nanotechbody.client.NanoInput.tridentIsOut(client)));
		context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
		context.waitTicks(3);
		ActionScreenshots.snap(context, "trident-thrown-from-behind");
		context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
		final int took = waitBack(context, server, 120);
		server.runOnServer(s -> {
			final List<LivingEntity> zombies = player(s).level().getEntitiesOfClass(LivingEntity.class, new AABB(player(s).blockPosition()).inflate(30.0),
				e -> e.getType() == net.minecraft.world.entity.EntityTypes.ZOMBIE);
			log(String.format(Locale.ROOT, "back after %d ticks: %s (expect thrown 0, none in the inventory, none dropped, inside worn 1); the zombie: %s",
				took, state(player(s)), zombies.isEmpty() ? "gone" : String.format(Locale.ROOT, "%.1f of 40 health", zombies.getFirst().getHealth())));
		});
		context.waitTicks(2);
		context.runOnClient(client -> log("  this game knows it's back: " + !nanotechbody.client.NanoInput.tridentIsOut(client)));
		server.runCommand("kill @e[type=minecraft:zombie]");

		// 3. thrown high and far, then called back with a right-click while it's out
		look(server, 0.0F, -40.0F);
		context.waitTicks(4);
		hold(context, 14);
		letGo(context);
		context.waitTicks(10);
		server.runOnServer(s -> log("thrown far: " + state(player(s))));
		hold(context, 2);
		letGo(context);
		context.runOnClient(client -> log("  the right-click while it's out: this game using " + client.player.isUsingItem() + " (expect false: a call back, no charge)"));
		final int recalled = waitBack(context, server, 120);
		server.runOnServer(s -> log("called back: back after " + recalled + " more ticks; " + state(player(s)) + " (expect thrown 0, inside worn 2)"));

		// 4. taken out of you while it's on its way: it comes back to nothing (no second trident)
		look(server, 0.0F, -30.0F);
		context.waitTicks(4);
		hold(context, 14);
		letGo(context);
		context.waitTicks(3);
		server.runOnServer(s -> {
			InsideServer.takeOut(player(s), InsideKind.TRIDENT);
			log("taken out while thrown: " + state(player(s)) + " (expect the real one in the inventory: 1)");
		});
		final int gone = waitBack(context, server, 160);
		server.runOnServer(s -> log("then: the thrown one gone after " + gone + " ticks; " + state(player(s)) + " (expect thrown 0, the inventory 1, dropped 0: no second trident)"));
		server.runCommand("clear @a");
		server.runOnServer(s -> Inside.set(player(s), Inside.EMPTY));
	}
}
