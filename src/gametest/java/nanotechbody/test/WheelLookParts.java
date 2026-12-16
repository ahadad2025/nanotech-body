package nanotechbody.test;

import java.util.List;
import java.util.Locale;
import nanotechbody.client.NanoInput;
import nanotechbody.client.PowerWheel;
import nanotechbody.form.Inside;
import nanotechbody.form.InsideKind;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoForm;
import nanotechbody.form.SuitEnchants;
import nanotechbody.server.NanoServer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * The power wheel and the mod's screens at three screen sizes (NANOTECH_ONLY=wheellook, 1.18.0): a big Mac screen's GUI
 * (411 by 257 GUI pixels, as at GUI scale 7 on 2880 by 1800), the smallest the game allows (320 by 240) and a roomy one
 * (960 by 540). Everything that can be is inside, worn and enchanted, so each page is as full as it gets.
 */
final class WheelLookParts {
	private WheelLookParts() {
	}

	private static final int GROUND = ActionScreenshots.GROUND;
	private static final int X = -51600;

	private static void log(final String text) {
		System.out.println("[nanotech-test] wheellook: " + text);
	}

	/** Window size and GUI scale, and the name for the pictures. */
	private record Size(int width, int height, int scale, String name) {
	}

	static final List<Size> SIZES = List.of(new Size(1234, 771, 3, "mac"), new Size(960, 720, 3, "small"), new Size(1920, 1080, 2, "roomy"));

	private static void size(final ClientGameTestContext context, final Size size) {
		context.getInput().resizeWindow(size.width(), size.height());
		context.waitTicks(4);
		context.runOnClient(client -> {
			client.options.guiScale().set(size.scale());
			client.resizeGui();
		});
		context.waitTicks(6);
		final int[] gui = context.computeOnClient(client -> new int[] {client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight(),
			client.getWindow().getGuiScale()});
		log(size.name() + ": the GUI is " + gui[0] + " by " + gui[1] + " at scale " + gui[2]);
	}

	private static void setup(final ClientGameTestContext context, final TestServerContext server) {
		ActionScreenshots.setFormEverywhere(server, NanoForm.HUMAN);
		server.runCommand("tp @a " + (X + 0.5) + " " + GROUND + " 0.5 0 0");
		context.waitTicks(30);
		server.runCommand("fill " + (X - 6) + " " + (GROUND - 1) + " -6 " + (X + 6) + " " + (GROUND - 1) + " 6 minecraft:grass_block");
		server.runCommand("fill " + (X - 6) + " " + GROUND + " -6 " + (X + 6) + " " + (GROUND + 6) + " 6 minecraft:air");
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamemode survival @a");
		server.runCommand("clear @a");
		server.runCommand("effect give @a minecraft:resistance 600 4 true");
		server.runCommand("item replace entity @a armor.head with minecraft:diamond_helmet");
		server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
		server.runCommand("item replace entity @a armor.legs with minecraft:diamond_leggings");
		server.runCommand("item replace entity @a armor.feet with minecraft:diamond_boots");
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			NanoServer.setForm(p, NanoAttachments.get(p).withAbsorbed(true).withStarterGiven().withFeatures(NanoFeatures.ALL).withChill(0L));
			Inside inside = Inside.EMPTY;
			final Object[][] things = {
				{InsideKind.PICKAXE, Items.DIAMOND_PICKAXE}, {InsideKind.AXE, Items.DIAMOND_AXE}, {InsideKind.SHOVEL, Items.DIAMOND_SHOVEL},
				{InsideKind.HOE, Items.DIAMOND_HOE}, {InsideKind.SHEARS, Items.SHEARS}, {InsideKind.SWORD, Items.DIAMOND_SWORD},
				{InsideKind.MACE, Items.MACE}, {InsideKind.SPEAR, Items.DIAMOND_SPEAR}, {InsideKind.TRIDENT, Items.TRIDENT},
				{InsideKind.BOW, Items.BOW}, {InsideKind.CROSSBOW, Items.CROSSBOW}, {InsideKind.SHIELD, Items.SHIELD},
				{InsideKind.SHULKER_BOX, Items.SHULKER_BOX}, {InsideKind.ELYTRA, Items.ELYTRA},
				{InsideKind.LIGHTNING_ROD, net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace("lightning_rod"))}};
			for (Object[] thing : things) {
				inside = inside.with((InsideKind) thing[0], new ItemStack((net.minecraft.world.item.Item) thing[1]));
			}
			Inside.set(p, inside);
			final net.minecraft.core.Registry<Enchantment> registry = s.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
			final ItemEnchantments.Mutable all = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
			final List<ResourceKey<Enchantment>> keys = List.of(Enchantments.PROTECTION, Enchantments.FEATHER_FALLING, Enchantments.DEPTH_STRIDER,
				Enchantments.THORNS, Enchantments.RESPIRATION, Enchantments.AQUA_AFFINITY, Enchantments.SWIFT_SNEAK, Enchantments.SOUL_SPEED,
				Enchantments.SHARPNESS, Enchantments.KNOCKBACK, Enchantments.FIRE_ASPECT, Enchantments.LOOTING, Enchantments.EFFICIENCY,
				Enchantments.FORTUNE, Enchantments.POWER, Enchantments.PUNCH, Enchantments.FLAME, Enchantments.RIPTIDE, Enchantments.MENDING,
				Enchantments.UNBREAKING, Enchantments.WIND_BURST, Enchantments.DENSITY, Enchantments.BREACH);
			for (ResourceKey<Enchantment> key : keys) {
				final Holder<Enchantment> holder = registry.getOrThrow(key);
				all.set(holder, holder.value().getMaxLevel());
			}
			SuitEnchants.set(p, all.toImmutable());
		});
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			ActionScreenshots.setHud(client, true);
		});
		context.waitTicks(20);
	}

	private static PowerWheel wheel(final net.minecraft.client.Minecraft client) {
		return client.gui.screen() instanceof PowerWheel wheel ? wheel : null;
	}

	static void wheelLook(final ClientGameTestContext context, final TestServerContext server) {
		setup(context, server);
		for (Size size : SIZES) {
			size(context, size);
			context.getInput().holdKey(NanoInput.WHEEL_KEY);
			context.waitTicks(8);
			final List<String> tabs = context.computeOnClient(client -> wheel(client) != null ? wheel(client).tabNames() : List.of());
			log(size.name() + ": the wheel's pages: " + tabs);
			// as it opens: the pointer in the middle, nothing picked (how the page works, in the middle)
			ActionScreenshots.snap(context, "wheellook-" + size.name() + "-open");
			for (String tab : tabs) {
				context.runOnClient(client -> {
					if (wheel(client) != null) {
						wheel(client).showTab(tab);
					}
				});
				context.waitTicks(3);
				final double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
				final int[] slot = context.computeOnClient(client -> wheel(client) != null ? wheel(client).slotAt(2) : new int[] {0, 0});
				context.getInput().setCursorPos(slot[0] * scale, slot[1] * scale);
				context.waitTicks(3);
				final List<String> names = context.computeOnClient(client -> wheel(client) != null ? wheel(client).names() : List.of());
				log(String.format(Locale.ROOT, "%s, %s: %d on the page, pointing at %s", size.name(), tab, names.size(),
					context.computeOnClient(client -> wheel(client) != null ? wheel(client).pointedNow() : -2)));
				ActionScreenshots.snap(context, "wheellook-" + size.name() + "-" + tab.toLowerCase(Locale.ROOT).replace(' ', '-'));
			}
			// let go in the middle: nothing picked, it closes
			final int[] middle = context.computeOnClient(client -> new int[] {client.getWindow().getGuiScaledWidth() / 2, client.getWindow().getGuiScaledHeight() / 2});
			final double scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
			context.getInput().setCursorPos(middle[0] * scale, middle[1] * scale);
			context.waitTicks(2);
			context.getInput().releaseKey(NanoInput.WHEEL_KEY);
			context.waitTicks(10);
			// the powers screen and the Handbook at this size
			context.getInput().pressKey(NanoInput.MENU_KEY);
			context.waitTicks(10);
			ActionScreenshots.snap(context, "wheellook-" + size.name() + "-powers-screen");
			context.runOnClient(client -> client.gui.setScreen(null));
			context.waitTicks(6);
			ActionScreenshots.snap(context, "wheellook-" + size.name() + "-hud");
		}
		context.getInput().resizeWindow(1280, 720);
		context.runOnClient(client -> {
			client.options.guiScale().set(0);
			client.resizeGui();
		});
		server.runCommand("clear @a");
		server.runOnServer(s -> {
			final ServerPlayer p = s.getPlayerList().getPlayers().getFirst();
			Inside.set(p, Inside.EMPTY);
			SuitEnchants.set(p, ItemEnchantments.EMPTY);
		});
		context.waitTicks(10);
		log("done");
	}
}
