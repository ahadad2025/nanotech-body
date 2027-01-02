package nanotechbody.client;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import nanotechbody.Txt;
import nanotechbody.base.BaseItems;
import nanotechbody.client.base.ClientDomes;
import nanotechbody.client.base.DomeLook;
import nanotechbody.client.base.DomeSky;
import nanotechbody.client.beacon.BeaconClient;
import nanotechbody.client.beacon.DomeBeams;
import nanotechbody.client.beacon.SignalHud;
import nanotechbody.client.bloom.BloomClient;
import nanotechbody.client.cloud.CloudRegistry;
import nanotechbody.client.cloud.FormClock;
import nanotechbody.client.gadget.CoolLight;
import nanotechbody.client.gadget.GadgetClient;
import nanotechbody.client.hive.HiveClient;
import nanotechbody.client.look.AimMark;
import nanotechbody.client.look.BallTrail;
import nanotechbody.client.look.BigMoment;
import nanotechbody.client.look.BridgeRide;
import nanotechbody.client.look.ChillLook;
import nanotechbody.client.look.CocoonLook;
import nanotechbody.client.look.ControlHints;
import nanotechbody.client.look.DecoyStream;
import nanotechbody.client.look.Dust;
import nanotechbody.client.look.EnergyHud;
import nanotechbody.client.look.FireworkLook;
import nanotechbody.client.look.FirstSteps;
import nanotechbody.client.look.FlowLook;
import nanotechbody.client.look.FootstepLook;
import nanotechbody.client.look.GrabLook;
import nanotechbody.client.look.GrabStrand;
import nanotechbody.client.look.GrappleLook;
import nanotechbody.client.look.GrappleStrand;
import nanotechbody.client.look.HorizonMarks;
import nanotechbody.client.look.HorizonMarks.Mark;
import nanotechbody.client.look.InsideOnBody;
import nanotechbody.client.look.KineticLook;
import nanotechbody.client.look.LatticeRide;
import nanotechbody.client.look.LavaSense;
import nanotechbody.client.look.LavaShellLook;
import nanotechbody.client.look.ListenLook;
import nanotechbody.client.look.MarkerLook;
import nanotechbody.client.look.NaniteArmor;
import nanotechbody.client.look.NaniteCape;
import nanotechbody.client.look.NaniteCompanion;
import nanotechbody.client.look.NaniteMobLayer;
import nanotechbody.client.look.NaniteMobTells;
import nanotechbody.client.look.Notices;
import nanotechbody.client.look.OverchargeLook;
import nanotechbody.client.look.PullLook;
import nanotechbody.client.look.ReachLook;
import nanotechbody.client.look.ScanPulse;
import nanotechbody.client.look.ShareStream;
import nanotechbody.client.look.SheepWool;
import nanotechbody.client.look.SkyView;
import nanotechbody.client.look.SoakLook;
import nanotechbody.client.look.StrandLook;
import nanotechbody.client.look.SuitHud;
import nanotechbody.client.look.SwallowedLook;
import nanotechbody.client.look.SwarmShotLook;
import nanotechbody.client.look.TakeLook;
import nanotechbody.client.look.ThreatArrows;
import nanotechbody.client.look.ThrustJets;
import nanotechbody.client.look.TileTextures;
import nanotechbody.client.look.UpgradeLook;
import nanotechbody.client.look.VeinLook;
import nanotechbody.client.look.VisorZoom;
import nanotechbody.client.look.WallView;
import nanotechbody.client.pickup.PickupScreen;
import nanotechbody.client.seed.MassSwarms;
import nanotechbody.client.seed.SeedClient;
import nanotechbody.client.seed.SeedLook;
import nanotechbody.client.voxel.VoxelLevels;
import nanotechbody.client.water.WaterClient;
import nanotechbody.client.world.FlowEvents;
import nanotechbody.form.ArrowRules;
import nanotechbody.form.BodyText;
import nanotechbody.form.ClimbRules;
import nanotechbody.form.EnergyRules;
import nanotechbody.form.FormRules;
import nanotechbody.form.NanoAttachments;
import nanotechbody.form.NanoFeatures;
import nanotechbody.form.NanoState;
import nanotechbody.form.RiptideRules;
import nanotechbody.form.SuitEnchants;
import nanotechbody.form.SwarmRules;
import nanotechbody.form.Upgrades;
import nanotechbody.form.Upgrades.Track;
import nanotechbody.form.WorldPowers;
import nanotechbody.gadget.Gadgets;
import nanotechbody.gadget.HandbookItem;
import nanotechbody.item.NaniteChill;
import nanotechbody.item.NaniteChill.Chill;
import nanotechbody.item.NanoItems;
import nanotechbody.net.NanoPayloads;
import nanotechbody.server.InsideServer;
import nanotechbody.server.UpgradeServer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.SlimeRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.HoverEvent.ShowText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;

/**
 * Client entry point. Registers the /nano chat command:
 *   /nano                        show what's on
 *   /nano menu                   the powers and settings screen (also its key, I, and a button on the pause menu)
 *   /nano on|off                 the cube look (only on your screen)
 *   /nano shimmer|hands|armor on|off
 *   /nano glow on|off            the nanites' light (between the cubes, sparks, shockwaves, trails)
 *   /nano climbview on|off       climbing in first person, the view eases back so you can see yourself crawl
 *   /nano trail on|off           a fast ball's trail of cubes (1.15.0)
 *   /nano detail on|off          the machined look of each cube up close
 *   /nano fill 0.5-1             how much of each slot a cube fills (1 = no gaps)
 *   /nano powers                 list the powers and whether each is on
 *   /nano power <name> on|off    switch a power (all, block, boat, glider, cushion, squeeze)
 *   /nano expel                  take your nanites back out (they return as an item)
 *   /nano mannequins on|off      draw mannequins as cubes too
 *   /nano say <text>             your body spells it out in giant letters above you for a few seconds
 *   /nano emote <picture>        the same with a picture (heart, smile, star, or your own face)
 */
public class NanotechBodyClient implements ClientModInitializer {
	@SuppressWarnings({"unchecked", "rawtypes"})
	private static net.minecraft.client.renderer.entity.layers.RenderLayer naniteLayer(final net.minecraft.client.renderer.entity.LivingEntityRenderer living) {
		return new nanotechbody.client.look.NaniteMobLayer(living);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static net.minecraft.client.renderer.entity.layers.RenderLayer swallowedLayer(final net.minecraft.client.renderer.entity.SlimeRenderer slime) {
		return new nanotechbody.client.look.SwallowedLook((net.minecraft.client.renderer.entity.RenderLayerParent) slime);
	}

	@Override
	public void onInitializeClient() {
		nanotechbody.client.gadget.ShaderCheck.tellIris(); // (1.33.9)
		nanotechbody.client.look.OwnBody.init();
		// Riptide: a dolphin leap out of the water, worked out here, is told to the world (so everyone sees you posed for it)
		nanotechbody.form.RiptideRules.onLeap = player -> NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.RIPTIDE_LEAP));
		nanotechbody.client.water.WaterClient.init();
		FormRules.clientHasPowers = NanoInput::worldHasMod;
		FormRules.clientThrustPress = NanoInput::thrustPressNow;
		nanotechbody.form.SwarmRules.clientLatticeRide = nanotechbody.client.look.LatticeRide::travel;
		FormRules.clientRainPress = NanoInput::rainPressNow;
		ClimbRules.clientInput = player -> player instanceof LocalPlayer local ? local.input.keyPresses : Input.EMPTY;
		NanoSettings.load();
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Splat.TYPE, (payload, context) ->
			CloudRegistry.splat(payload.entityId(), payload.speed(), payload.dirX(), payload.dirZ()));
		// the grapple arm on a mob: what each player's arm has hold of (see GrappleLook)
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.YankArm.TYPE, (payload, context) ->
			nanotechbody.client.look.GrappleLook.yank(payload.playerId(), payload.entityId(), payload.start()));
		// swarm shots: each step as it starts (see SwarmShotLook)
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.SwarmFx.TYPE, (payload, context) -> nanotechbody.client.look.SwarmShotLook.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Firework.TYPE, (payload, context) -> nanotechbody.client.look.FireworkLook.receive(payload));
		// taking things in and out of the nanites (see TakeLook)
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.InsideFx.TYPE, (payload, context) -> nanotechbody.client.look.TakeLook.receive(payload));
		// an enchantment level grown (see UpgradeLook)
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.UpgradeFx.TYPE, (payload, context) -> nanotechbody.client.look.UpgradeLook.receive(payload));
		// a Swarm Compass asked the way (see CompassLook)
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.CompassFx.TYPE, (payload, context) -> nanotechbody.client.look.CompassLook.receive(payload));
		// a nanite spider's strand (see StrandLook)
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Strand.TYPE, (payload, context) -> nanotechbody.client.look.StrandLook.receive(payload));
		// drops drawn in along a thread, and a vein lighting up before it comes out (1.12.0)
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Pull.TYPE, (payload, context) -> nanotechbody.client.look.PullLook.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Vein.TYPE, (payload, context) -> nanotechbody.client.look.VeinLook.receive(payload));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.LavaShell.TYPE, (payload, context) -> nanotechbody.client.look.LavaShellLook.receive(payload));
		// where home is, with each scan (1.12.0): shown on screen while the scan's lights last
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Home.TYPE, (payload, context) -> context.client().execute(() -> showHome(payload)));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.JunkAte.TYPE, (payload, context) -> context.client().execute(() -> nanotechbody.client.pickup.PickupScreen.ate(payload)));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.TeamMarkers.TYPE, (payload, context) ->
			context.client().execute(() -> nanotechbody.client.look.MarkerLook.team(payload)));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Listened.TYPE, (payload, context) ->
			context.client().execute(() -> nanotechbody.client.look.ListenLook.receive(payload)));
		// (1.22.0) the creatures after you, for the visor's threat arrows
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Threats.TYPE, (payload, context) ->
			context.client().execute(() -> nanotechbody.client.look.ThreatArrows.receive(payload.ids())));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Blast.TYPE, (payload, context) ->
			nanotechbody.client.look.KineticLook.blast(payload.entityId(), payload.power(), payload.reach(), payload.spread(), payload.flame()));
		// the powers this world has switched off for everyone (forgotten on leaving it)
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.WorldOff.TYPE, (payload, context) -> {
			nanotechbody.form.WorldPowers.off = payload.off();
			nanotechbody.form.WorldPowers.setFlags(payload.flags());
			nanotechbody.form.WorldPowers.grappleRange = payload.grapple();
		});

		nanotechbody.client.base.ClientDomes.init();
		nanotechbody.client.beacon.BeaconClient.init();
		nanotechbody.client.bloom.BloomClient.init();
		nanotechbody.client.hive.HiveClient.init(); // (1.29.0)
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			nanotechbody.client.base.ClientDomes.clear();
			nanotechbody.client.beacon.DomeBeams.clear();
			nanotechbody.client.beacon.SignalHud.clear();
			nanotechbody.client.seed.SeedClient.clear();
			nanotechbody.client.seed.SeedLook.clear();
			nanotechbody.client.seed.MassSwarms.clear();
			nanotechbody.client.look.Dust.clear();
			nanotechbody.client.look.GrabLook.clear();
			nanotechbody.client.look.SoakLook.clear();
			nanotechbody.client.look.GrappleLook.forgetYanks();
			nanotechbody.client.look.SwarmShotLook.clear();
			nanotechbody.client.look.FireworkLook.clear();
			nanotechbody.client.look.TakeLook.clear();
			nanotechbody.client.look.UpgradeLook.clear();
			nanotechbody.client.look.StrandLook.clear();
			nanotechbody.client.look.PullLook.clear();
			nanotechbody.client.look.VeinLook.clear();
			nanotechbody.client.look.LavaShellLook.clear();
			nanotechbody.client.look.HorizonMarks.clear();
			nanotechbody.client.look.ThreatArrows.clear();
			nanotechbody.client.look.FootstepLook.clear();
			nanotechbody.client.pickup.PickupScreen.clear();
			nanotechbody.client.world.FlowEvents.clear();
			nanotechbody.client.gadget.CoolLight.clear();
			nanotechbody.form.WorldPowers.off = 0;
			nanotechbody.form.WorldPowers.setFlags(0);
		});
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.BridgeRide.TYPE, (payload, context) ->
			context.client().execute(() -> nanotechbody.client.look.BridgeRide.received(context.client(), payload)));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.HandUseStop.TYPE, (payload, context) -> {
			if (payload.seq() < 0) {
				NanoInput.tridentOut(payload.seq() == -1 ? -1 : -2 - payload.seq()); // (where the thrown trident is: see HandUseServer)
			} else {
				NanoInput.handUseStopped(context.client(), payload.seq());
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Soak.TYPE, (payload, context) ->
			nanotechbody.client.look.SoakLook.start(payload.playerId(), payload.mainHand()));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Grab.TYPE, (payload, context) ->
			nanotechbody.client.look.GrabLook.start(payload.playerId(), new net.minecraft.world.phys.Vec3(payload.x(), payload.y(), payload.z()),
				payload.items()));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.DecoyBack.TYPE, (payload, context) -> {
			nanotechbody.client.cloud.CloudRegistry.decoyBack(payload.ownerId(), payload.x(), payload.y(), payload.z(), payload.torn());
			nanotechbody.client.look.DecoyStream.start(payload.ownerId(), payload.x(), payload.y(), payload.z(), payload.torn());
		});
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.Slam.TYPE, (payload, context) -> {
			CloudRegistry.slam(payload.entityId(), payload.power(), payload.radius());
			if (context.player() != null && context.player().getId() == payload.entityId()) {
				NanoInput.label(Txt.s("label.landing", "Superhero landing"));
				nanotechbody.client.look.FirstSteps.done(nanotechbody.client.look.FirstSteps.LANDING);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.TakeIn.TYPE, (payload, context) ->
			nanotechbody.client.look.BigMoment.start(payload.first()));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.SoftLanding.TYPE, (payload, context) ->
			CloudRegistry.softLanding(payload.entityId(), payload.power()));
		ClientPlayNetworking.registerGlobalReceiver(NanoPayloads.ArrowThrough.TYPE, (payload, context) ->
			CloudRegistry.part(payload.entityId(), payload.arrowId(), payload.x(), payload.y(), payload.z(), payload.dirX(), payload.dirY(), payload.dirZ()));
		// (your own game sees an arrow reach someone the moment it does: the hole opens right then, not when the world says so)
		nanotechbody.form.ArrowRules.clientParted = (player, arrow, at) -> {
			final net.minecraft.world.phys.Vec3 way = arrow.getDeltaMovement();
			CloudRegistry.part(player.getId(), arrow.getId(), at.x, at.y, at.z, (float) way.x, (float) way.y, (float) way.z);
		};
		ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
			nanotechbody.client.look.OnTop.tick();
			nanotechbody.client.look.MobLook.live(minecraft);
			nanotechbody.client.base.DomeSky.tick(minecraft);
			nanotechbody.client.look.FirstSteps.tick(minecraft);
			nanotechbody.client.look.BigMoment.tick(minecraft);
			nanotechbody.client.look.NaniteMobTells.tick(minecraft);
			nanotechbody.client.look.SheepWool.tick(minecraft);
			HandbookScreen.tick(minecraft);
			FormClock.tick(minecraft);
			NanoInput.tick(minecraft);
			nanotechbody.client.look.FlowLook.tick(minecraft);
			nanotechbody.client.look.ChillLook.tick(minecraft);
			nanotechbody.client.world.FlowEvents.tick(minecraft);
			nanotechbody.client.seed.SeedClient.tick(minecraft);
			nanotechbody.client.seed.SeedLook.tick(minecraft);
			LoopSounds.tick(minecraft);
			nanotechbody.client.look.ScanPulse.tick(minecraft);
			nanotechbody.client.look.SkyView.tick(minecraft);
			nanotechbody.client.look.VisorZoom.tick(minecraft);
			nanotechbody.client.look.FootstepLook.tick(minecraft);
			nanotechbody.client.look.VeinLook.tick(minecraft);
			nanotechbody.client.look.LavaSense.tick(minecraft);
			nanotechbody.client.look.ListenLook.tick(minecraft);
			nanotechbody.client.look.MarkerLook.tick(minecraft);
			nanotechbody.client.look.CocoonLook.tick(minecraft);
			nanotechbody.client.look.LavaShellLook.tick(minecraft);
			nanotechbody.client.look.OverchargeLook.tick(minecraft);
			nanotechbody.client.look.BallTrail.tick(minecraft);
			nanotechbody.client.look.Notices.tick(minecraft);
			nanotechbody.client.look.AimMark.tick(minecraft);
			nanotechbody.client.look.GrabLook.tick(minecraft);
			nanotechbody.client.look.SwarmShotLook.tick(minecraft);
			nanotechbody.client.look.FireworkLook.tick(minecraft);
			nanotechbody.client.look.TakeLook.tick(minecraft);
			nanotechbody.client.look.UpgradeLook.tick(minecraft);
		});
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(NanoInput.WALL_KEY);
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(NanoInput.WATER_KEY);
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(NanoInput.EMOTE_KEY);
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(NanoInput.SCAN_KEY);
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(NanoInput.SUIT_KEY);
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(NanoInput.DECOY_KEY);
		KeyMappingHelper.registerKeyMapping(NanoInput.STEP_BACK_KEY);
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(NanoInput.SIZE_KEY);
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(NanoInput.MENU_KEY);
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(NanoInput.WHEEL_KEY);
		net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(NanoInput.ZOOM_KEY);
		for (net.minecraft.client.KeyMapping key : NanoInput.GESTURE_KEYS) {
			net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.registerKeyMapping(key);
		}
		// on joining, tell the world which gestures are on (it checks the bridge's and the wall climber's itself) and the suit's colors
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register(
			(handler, sender, client) -> client.execute(() -> {
				NanoInput.sendGestures();
				NanoInput.sendSuitColors();
				NanoInput.sendLooks();
				ControlsMove.join(client); // 1.16.0: older settings move over to the new keys, once
				KeyClash.check(client); // keys shared with another mod: said once, the first world each time
			}));
		// a "Nanotech Body" button in the corner of the pause menu opens the powers screen too
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			PocketButton.add(client, screen); // (and in your inventory, with a shulker box inside you: the pocket's button)
			if (screen instanceof net.minecraft.client.gui.screens.PauseScreen
				&& !net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).isEmpty()) {
				net.fabricmc.fabric.api.client.screen.v1.Screens.getWidgets(screen).add(net.minecraft.client.gui.components.Button.builder(
						Txt.t("screen.title", "Nanotech Body"), button -> client.gui.setScreen(new NanoScreen(screen)))
					.bounds(6, 6, 98, 20)
					.tooltip(net.minecraft.client.gui.components.Tooltip.create(Txt.t("pause.button_tip", "Your powers: switch each one on or off, and"
						+ " see how to use it")))
					.build());
			}
		});
		nanotechbody.client.look.SuitHud.register();
		nanotechbody.client.look.ControlHints.register();
		nanotechbody.client.look.EnergyHud.register();
		nanotechbody.client.beacon.BeaconClient.hud();
		nanotechbody.client.look.BigMoment.register();
		nanotechbody.client.look.LavaSense.register();
		nanotechbody.client.look.LavaShellLook.register();
		nanotechbody.client.look.HorizonMarks.register();
		nanotechbody.client.look.NaniteMobTells.register();
		nanotechbody.gadget.HandbookItem.openHook = player -> HandbookScreen.open();
		nanotechbody.client.look.WallView.register();
		// what the nanites item is for, on its tooltip
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, tooltipContext, flag, lines) -> {
			if (stack.is(nanotechbody.item.NanoItems.NANITES)) {
				lines.add(Txt.t("tooltip.nanites.absorb", "Right-click to absorb them:").withStyle(ChatFormatting.GRAY));
				lines.add(Txt.t("tooltip.nanites.becomes", "your body becomes nanite cubes").withStyle(ChatFormatting.GRAY));
				// what's enchanted onto them, by the suit pieces it works on, each once (the game's own list is hidden)
				final net.minecraft.world.item.enchantment.ItemEnchantments enchantments = nanotechbody.form.SuitEnchants.of(stack);
				if (!enchantments.isEmpty()) {
					lines.add(Component.empty());
					lines.add(Txt.t("tooltip.nanites.enchantments", "Suit enchantments:").withStyle(ChatFormatting.DARK_PURPLE));
					lines.addAll(nanotechbody.form.SuitEnchants.describe(enchantments, nanotechbody.form.SuitEnchants.offOn(stack)));
				}
				// what they carry (taken out with "Keep items with nanites" on, or with no room): back inside you when absorbed
				final java.util.List<net.minecraft.world.item.ItemStack> carried = nanotechbody.server.InsideServer.carried(stack);
				if (!carried.isEmpty()) {
					lines.add(Component.empty());
					lines.add(Txt.t("tooltip.nanites.carrying", "Carrying (back inside you when absorbed):").withStyle(ChatFormatting.DARK_AQUA));
					for (net.minecraft.world.item.ItemStack one : carried) {
						final net.minecraft.network.chat.MutableComponent line = Component.literal(" ").append(one.getHoverName()).withStyle(ChatFormatting.GRAY);
						if (one.isDamageableItem()) {
							line.append(Component.literal(" (" + (one.getMaxDamage() - one.getDamageValue()) + "/" + one.getMaxDamage() + ")")
								.withStyle(ChatFormatting.DARK_GRAY));
						}
						lines.add(line);
					}
				}
				// 1.14.0: the upgrades fed to them
				final Integer upgrades = stack.get(nanotechbody.item.NanoItems.UPGRADES);
				if (upgrades != null && upgrades != 0) {
					lines.add(Component.empty());
					lines.add(Txt.t("tooltip.nanites.upgrades", "Upgrades:").withStyle(ChatFormatting.GOLD));
					for (nanotechbody.form.Upgrades.Track track : nanotechbody.form.Upgrades.Track.values()) {
						final int level = nanotechbody.form.Upgrades.level(upgrades, track);
						if (level > 0) {
							lines.add(Component.literal(" ").append(nanotechbody.server.UpgradeServer.name(track)).append(" "
								+ nanotechbody.server.UpgradeServer.roman(level)).withStyle(ChatFormatting.GRAY));
						}
					}
				}
				final Integer charge = stack.get(nanotechbody.item.NanoItems.KINETIC_CHARGE);
				if (charge != null && charge > 0) {
					lines.add(Txt.t("tooltip.nanites.charge", "Holding a kinetic charge").withStyle(ChatFormatting.LIGHT_PURPLE));
				}
				final nanotechbody.item.NaniteChill.Chill chill = stack.get(nanotechbody.item.NanoItems.CHILL);
				final net.minecraft.client.multiplayer.ClientLevel world = net.minecraft.client.Minecraft.getInstance().level;
				if (chill != null && world != null) {
					// (counted as if it's been in your inventory since the world last counted it: near enough to show)
					final long left = Math.max(0L, chill.left() - Math.round(Math.max(0L, world.getGameTime() - chill.at())
						* (double) nanotechbody.item.NaniteChill.INVENTORY));
					final int inventory = Math.max(1, Math.round(nanotechbody.item.NaniteChill.ticksAt((int) left, nanotechbody.item.NaniteChill.INVENTORY) / 1200.0F));
					final int hand = Math.max(1, Math.round(nanotechbody.item.NaniteChill.ticksAt((int) left, nanotechbody.item.NaniteChill.HAND) / 1200.0F));
					lines.add(Txt.t("tooltip.nanites.chilled", "Chilled: about %s min to thaw in your inventory, %s in your hand", inventory, hand)
						.withStyle(ChatFormatting.AQUA));
				}
			}
		});
		// the thrusters' jets, drawn on every player (and mannequin) the game draws
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((entityType, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
				helper.register(new nanotechbody.client.look.ThrustJets(jetParent(avatar)));
				helper.register(nanotechbody.client.look.NaniteArmor.layer(jetParent(avatar), context));
				helper.register(new nanotechbody.client.look.GrappleStrand(jetParent(avatar)));
				helper.register(new nanotechbody.client.look.GrabStrand(jetParent(avatar)));
				helper.register(new nanotechbody.client.look.InsideOnBody(jetParent(avatar)));
				helper.register(new nanotechbody.client.look.NaniteCape(jetParent(avatar)));
				helper.register(new nanotechbody.client.look.NaniteCompanion(jetParent(avatar)));
			} else if (renderer instanceof net.minecraft.client.renderer.entity.LivingEntityRenderer<?, ?, ?> living) {
				// nanite mobs' loose cubes, on every other kind of creature
				helper.register(naniteLayer(living));
				if (renderer instanceof net.minecraft.client.renderer.entity.SlimeRenderer slime) {
					// what a nanite slime has swallowed, in its jelly
					helper.register(swallowedLayer(slime));
				}
			}
		});
		// the grapple arm's strand in first person (your arm is out of sight, so it's drawn out in the world)
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.GrappleStrand::firstPerson);
		// what the grapple arm would take hold of
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.GrabMark::draw);
		// the nano tool's other hand: drops popping out of dug blocks, and in first person your grabbing arm
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.GrabStrand::draw);
		// a decoy's cubes flying back, out in the world (they show from anywhere, first person too)
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.DecoyStream::draw);
		// (1.30.0) sharing energy: the stream of cubes between the two
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.ShareStream::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.SwarmShotLook::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.FireworkLook::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.TakeLook::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.UpgradeLook::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.FootstepLook::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.StrandLook::draw);
		nanotechbody.client.look.ReachLook.init();
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.PullLook::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.CompassLook::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.seed.SeedLook::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.base.DomeLook::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.seed.MassSwarms::draw);
		net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.COLLECT_SUBMITS.register(nanotechbody.client.look.Dust::draw);
		nanotechbody.client.seed.SeedClient.init();
		nanotechbody.client.gadget.GadgetClient.init();

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(
			ClientCommands.literal("nano")
				.executes(NanotechBodyClient::status)
				.then(toggle("on", on -> NanoSettings.enabled = true))
				.then(toggle("off", off -> NanoSettings.enabled = false))
				.then(onOff("shimmer", value -> NanoSettings.shimmer = value))
				.then(onOff("glow", value -> NanoSettings.glow = value))
				.then(onOff("climbview", value -> NanoSettings.climbView = value))
				.then(onOff("waveview", value -> NanoSettings.waveView = value))
				.then(onOff("trail", value -> NanoSettings.trail = value))
				.then(onOff("labels", value -> NanoSettings.labels = value))
				.then(hints())
				.then(onOff("skyview", value -> NanoSettings.skyView = value))
				.then(onOff("threats", value -> NanoSettings.threats = value))
				.then(onOff("threatping", value -> NanoSettings.threatPing = value))
				.then(onOff("visorclock", value -> NanoSettings.visorClock = value))
				.then(ClientCommands.literal("help").executes(helped -> help(helped, false))
					.then(ClientCommands.literal("all").executes(helped -> help(helped, true))))
				.then(ClientCommands.literal("keys").executes(ctx -> {
					// (after the chat closes, or it would close this too)
					final Minecraft minecraft = Minecraft.getInstance();
					minecraft.execute(() -> minecraft.gui.setScreen(new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(
						null, minecraft.options)));
					return 1;
				})
					// (1.33.3) the keys other mods use too: theirs alone from now on
					.then(ClientCommands.literal("free").executes(ctx -> {
						final Minecraft minecraft = Minecraft.getInstance();
						minecraft.execute(() -> KeyClash.free(minecraft));
						return 1;
					})))
				.then(ClientCommands.literal("menu").executes(ctx -> {
					// (after the chat closes, or it would close this too)
					final Minecraft minecraft = Minecraft.getInstance();
					minecraft.execute(() -> minecraft.gui.setScreen(new NanoScreen(null)));
					return 1;
				}))
				.then(onOff("detail", value -> {
					NanoSettings.detail = value;
					TileTextures.clear();
				}))
				.then(onOff("hands", value -> NanoSettings.cubeHands = value))
				.then(onOff("armor", value -> NanoSettings.cubeArmor = value))
				.then(onOff("mannequins", value -> NanoSettings.cubeMannequins = value))
				// (1.20.0) for operators: the maxed-out Nanites, from the server's /nanoworld max
				.then(ClientCommands.literal("max").executes(ctx -> maxNanites(""))
					.then(ClientCommands.argument("players", StringArgumentType.greedyString())
						.executes(ctx -> maxNanites(StringArgumentType.getString(ctx, "players")))))
				.then(ClientCommands.literal("expel").executes(NanotechBodyClient::expel)
					// (the answers to the question in chat when what's inside them won't all fit, see TakeOutWarning.ask)
					.then(ClientCommands.literal("drop").executes(ctx -> expelAnswer(ctx, NanoPayloads.Action.EXPEL_DROP)))
					.then(ClientCommands.literal("keep").executes(ctx -> expelAnswer(ctx, NanoPayloads.Action.EXPEL_KEEP)))
					.then(ClientCommands.literal("no").executes(ctx -> {
						ctx.getSource().sendFeedback(Txt.t("command.expel_no", "Your nanites stay in you."));
						return 1;
					})))
				.then(ClientCommands.literal("quality")
					.then(ClientCommands.literal("high").executes(ctx -> quality(ctx, VoxelLevels.HIGH)))
					.then(ClientCommands.literal("normal").executes(ctx -> quality(ctx, VoxelLevels.NORMAL)))
					.then(ClientCommands.literal("low").executes(ctx -> quality(ctx, VoxelLevels.LOW)))
					.then(ClientCommands.literal("lowest").executes(ctx -> quality(ctx, VoxelLevels.LOWEST))))
				.then(ClientCommands.literal("fill")
					.then(ClientCommands.argument("amount", FloatArgumentType.floatArg(0.5F, 1.0F))
						.executes(ctx -> {
							NanoSettings.cubeFill = FloatArgumentType.getFloat(ctx, "amount");
							return status(ctx);
						})))
				.then(ClientCommands.literal("say")
					.then(ClientCommands.argument("text", StringArgumentType.greedyString())
						.executes(ctx -> say(ctx, StringArgumentType.getString(ctx, "text")))))
				.then(ClientCommands.literal("emote")
					.then(ClientCommands.argument("picture", StringArgumentType.word())
						.suggests((ctx, builder) -> {
							BodyText.PICTURES.forEach(builder::suggest);
							return builder.buildFuture();
						})
						.executes(ctx -> {
							final String name = StringArgumentType.getString(ctx, "picture").toLowerCase(java.util.Locale.ROOT);
							if (!BodyText.PICTURES.contains(name)) {
								ctx.getSource().sendError(Txt.t("command.no_picture", "No picture called \"%s\". Try: %s", name, String.join(", ", BodyText.PICTURES)));
								return 0;
							}
							return say(ctx, "*" + name);
						})))
				.then(ClientCommands.literal("powers").executes(NanotechBodyClient::powers))
				.then(ClientCommands.literal("power")
					.then(ClientCommands.argument("name", StringArgumentType.word())
						.suggests((ctx, builder) -> {
							builder.suggest("all");
							NanoFeatures.NAMES.forEach(builder::suggest);
							return builder.buildFuture();
						})
						.then(ClientCommands.literal("on").executes(ctx -> power(ctx, true)))
						.then(ClientCommands.literal("off").executes(ctx -> power(ctx, false)))))
		));
	}

	private static int power(final CommandContext<FabricClientCommandSource> ctx, final boolean on) {
		final String name = StringArgumentType.getString(ctx, "name");
		final long bit = NanoFeatures.byName(name);
		if (bit == 0) {
			ctx.getSource().sendError(Txt.t("command.no_power", "No power called \"%s\". Try: all, %s", name, String.join(", ", NanoFeatures.NAMES)));
			return 0;
		}
		if (!NanoInput.worldHasMod()) {
			ctx.getSource().sendError(Txt.t("command.no_mod", "This world doesn't have Nanotech Body, so powers can't be used here (the cube look still works)."));
			return 0;
		}
		NanoInput.send(new NanoPayloads.Toggle(bit, on));
		ctx.getSource().sendFeedback((name.equals("all") ? (on ? Txt.t("command.all_on", "All powers switched on") : Txt.t("command.all_off", "All powers switched off"))
			: (on ? Txt.t("command.power_on", "Power \"%s\" switched on", name) : Txt.t("command.power_off", "Power \"%s\" switched off", name))));
		return 1;
	}

	/** Body text: sends it to the world (which checks it again), and remembers it for the emote key. */
	private static int say(final CommandContext<FabricClientCommandSource> ctx, final String raw) {
		if (!NanoInput.worldHasMod()) {
			ctx.getSource().sendError(Txt.t("command.no_mod", "This world doesn't have Nanotech Body, so powers can't be used here (the cube look still works)."));
			return 0;
		}
		final String text = BodyText.clean(raw);
		if (text.isEmpty()) {
			ctx.getSource().sendError(Txt.t("command.nothing_to_say", "Nothing to spell out: use letters, numbers and a few marks (<3 makes a heart)."));
			return 0;
		}
		NanoInput.say(text);
		return 1;
	}

	private static int expel(final CommandContext<FabricClientCommandSource> ctx) {
		if (!NanoInput.worldHasMod()) {
			ctx.getSource().sendError(Txt.t("command.no_mod_expel", "This world doesn't have Nanotech Body, so there are no nanites to take out."));
			return 0;
		}
		if (TakeOutWarning.ask(Minecraft.getInstance())) {
			return 1; // (what's inside them won't all fit: asked in chat first)
		}
		NanoInput.send(new NanoPayloads.Action(NanoPayloads.Action.EXPEL));
		return 1;
	}

	private static int expelAnswer(final CommandContext<FabricClientCommandSource> ctx, final int action) {
		if (!NanoInput.worldHasMod()) {
			ctx.getSource().sendError(Txt.t("command.no_mod_expel", "This world doesn't have Nanotech Body, so there are no nanites to take out."));
			return 0;
		}
		NanoInput.send(new NanoPayloads.Action(action));
		return 1;
	}

	private static int powers(final CommandContext<FabricClientCommandSource> ctx) {
		final var player = Minecraft.getInstance().player;
		if (player == null) {
			return 0;
		}
		final NanoState state = NanoAttachments.get(player);
		final StringBuilder text = new StringBuilder(Txt.s("command.powers_all", "Powers: all %s", word((state.features() & NanoFeatures.MASTER) != 0)));
		for (String name : NanoFeatures.NAMES) {
			text.append(" | ").append(name).append(' ').append(word((state.features() & NanoFeatures.byName(name)) != 0));
		}
		text.append(Txt.s("command.right_now", " | right now: %s", state.absorbed() ? state.form().name().toLowerCase()
			: Txt.s("command.none_absorbed", "no nanites absorbed")));
		if (!NanoInput.worldHasMod()) {
			text.append(Txt.s("command.world_without_mod", " (this world doesn't have the mod, so powers are off here)"));
		}
		ctx.getSource().sendFeedback(Component.literal(text.toString()));
		return 1;
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> toggle(final String word, final Consumer<Boolean> action) {
		return ClientCommands.literal(word).executes(ctx -> {
			action.accept(true);
			return status(ctx);
		});
	}

	@SuppressWarnings("unchecked")
	private static net.minecraft.client.renderer.entity.RenderLayerParent<net.minecraft.client.renderer.entity.state.AvatarRenderState,
		net.minecraft.client.model.player.PlayerModel> jetParent(final net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
		return (net.minecraft.client.renderer.entity.RenderLayerParent<net.minecraft.client.renderer.entity.state.AvatarRenderState,
			net.minecraft.client.model.player.PlayerModel>) (Object) avatar;
	}

	/**
	 * Every power and how to start it, short enough to fit in chat (two short ones share a line); point at one (chat
	 * open) for more. The same words as the powers screen ({@link PowerGuide}).
	 */
	/**
	 * What each power is, in chat. 1.9.0: the short version is the wheel, eight powers and where the rest is (it used to be
	 * about 30 lines, covering half the screen); /nano help all is the whole list.
	 */
	private static int help(final CommandContext<FabricClientCommandSource> context, final boolean all) {
		final String menuKey = NanoInput.keyName(NanoInput.MENU_KEY);
		if (!all) {
			return shortHelp(context, menuKey);
		}
		context.getSource().sendFeedback(Txt.t("help.title", "Nanotech Body powers (point at one for more, or press %s for the powers screen):", menuKey).withStyle(ChatFormatting.AQUA));
		if (!NanoInput.WHEEL_KEY.isUnbound()) {
			context.getSource().sendFeedback(Txt.t("help.wheel", "Hold %s for the power wheel: everything you can do right now, around your crosshair.",
				NanoInput.keyName(NanoInput.WHEEL_KEY)).withStyle(ChatFormatting.WHITE));
		}
		final net.minecraft.client.player.LocalPlayer me = net.minecraft.client.Minecraft.getInstance().player;
		if (me != null && nanotechbody.form.EnergyRules.fair(me)) {
			context.getSource().sendFeedback(Txt.t("help.energy", "Energy: powers cost some (point at one to see how much).")
				.withStyle(ChatFormatting.WHITE)
				.withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(Component.literal(PowerGuide.energy())))));
		}
		if (!nanotechbody.form.WorldPowers.noChill) {
			context.getSource().sendFeedback(Txt.t("help.cold", "Cold: snowballs and powder snow chill your nanites a moment (point here for more).")
				.withStyle(ChatFormatting.WHITE)
				.withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(Component.literal(PowerGuide.cold())))));
		}
		net.minecraft.network.chat.MutableComponent line = null;
		String lineText = "";
		// two share a line only if they fit across the chat (in letters, and in width: Chinese characters are wider)
		final net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
		for (PowerGuide.Power power : PowerGuide.powers()) {
			final String text = power.name() + ": " + power.how();
			final net.minecraft.network.chat.MutableComponent part = Component.literal(power.name() + ": ").withStyle(ChatFormatting.WHITE)
				.append(Component.literal(power.how()).withStyle(ChatFormatting.GRAY))
				.withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(Component.literal(power.more()))));
			if (line != null && lineText.length() + text.length() <= 56 && font.width(lineText + "   " + text) <= 310) {
				line.append(Component.literal("   ")).append(part);
				context.getSource().sendFeedback(line);
				line = null;
				lineText = "";
			} else {
				if (line != null) {
					context.getSource().sendFeedback(line);
				}
				line = Component.empty().append(part);
				lineText = text;
			}
		}
		if (line != null) {
			context.getSource().sendFeedback(line);
		}
		context.getSource().sendFeedback(Txt.t("help.take_out", "Taking your nanites out: the power wheel, the powers screen or /nano expel (the Nanites item comes back with your suit's enchantments).")
			.withStyle(ChatFormatting.GRAY));
		context.getSource().sendFeedback(takeInHelp());
		return 1;
	}

	/** Taking things in, in one line (either hand: the one you're using first). */
	public static Component takeInHelp() {
		return Txt.t("help.take_in2", "Taking things in: hold %s and press %s with a tool, a weapon, a shield, a shulker box, an"
			+ " elytra or a lightning rod in either hand (a second of a kind swaps). With both hands empty, the same shows what's inside you. What you wear counts as taken in.",
			Component.keybind("key.sneak"), Component.keybind("key.nanotechbody.suit")).withStyle(ChatFormatting.GRAY);
	}

	/** The short help: the wheel, the first eight powers (two to a line), taking things in, and where the rest is. */
	private static int shortHelp(final CommandContext<FabricClientCommandSource> context, final String menuKey) {
		context.getSource().sendFeedback(Txt.t("help.title_short", "Nanotech Body (point at a power for more):").withStyle(ChatFormatting.AQUA));
		if (!NanoInput.WHEEL_KEY.isUnbound()) {
			context.getSource().sendFeedback(Txt.t("help.wheel", "Hold %s for the power wheel: everything you can do right now, around your crosshair.",
				NanoInput.keyName(NanoInput.WHEEL_KEY)).withStyle(ChatFormatting.WHITE));
		}
		final java.util.List<PowerGuide.Power> powers = PowerGuide.powers();
		for (int i = 0; i + 1 < Math.min(8, powers.size()); i += 2) {
			final net.minecraft.network.chat.MutableComponent line = Component.empty();
			for (PowerGuide.Power power : java.util.List.of(powers.get(i), powers.get(i + 1))) {
				if (!line.getSiblings().isEmpty()) {
					line.append(Component.literal("   "));
				}
				line.append(Component.literal(power.name() + ": ").withStyle(ChatFormatting.WHITE)
					.append(Component.literal(power.how()).withStyle(ChatFormatting.GRAY))
					.withStyle(style -> style.withHoverEvent(new HoverEvent.ShowText(Component.literal(power.more())))));
			}
			context.getSource().sendFeedback(line);
		}
		context.getSource().sendFeedback(takeInHelp());
		context.getSource().sendFeedback(Txt.t("help.the_rest", "The rest: press %s for every power, its switch and its keys (or /nano help all, here).", menuKey)
			.withStyle(ChatFormatting.AQUA));
		return 1;
	}

	/** (1.33.3) /nano hints on (they find their corner), left, right, off. */
	private static LiteralArgumentBuilder<FabricClientCommandSource> hints() {
		final LiteralArgumentBuilder<FabricClientCommandSource> hints = ClientCommands.literal("hints");
		final String[] words = {"on", "left", "right", "off"};
		for (int word = 0; word < words.length; word++) {
			final int side = word;
			hints.then(ClientCommands.literal(words[word]).executes(ctx -> {
				NanoSettings.hints = side != 3;
				NanoSettings.hintSide = side == 3 ? 0 : side;
				return status(ctx);
			}));
		}
		return hints;
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> onOff(final String name, final Consumer<Boolean> setter) {
		return ClientCommands.literal(name)
			.then(ClientCommands.literal("on").executes(ctx -> {
				setter.accept(true);
				return status(ctx);
			}))
			.then(ClientCommands.literal("off").executes(ctx -> {
				setter.accept(false);
				return status(ctx);
			}));
	}

	private static int quality(final CommandContext<FabricClientCommandSource> ctx, final int level) {
		NanoSettings.quality = level;
		return status(ctx);
	}


	/** Home on screen after a scan (1.12.0): a bed, your base (1.19.0, with no bed), the spawn, the portal back, or the End's way out. */
	private static void showHome(final NanoPayloads.Home home) {
		final net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
		if (minecraft.level == null) {
			return;
		}
		final net.minecraft.world.item.ItemStack icon;
		final String name;
		switch (home.kind()) {
			case nanotechbody.server.HomeServer.BED -> {
				icon = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BED.red());
				name = nanotechbody.Txt.s("marks.home", "Home");
			}
			case nanotechbody.server.HomeServer.PORTAL -> {
				icon = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.OBSIDIAN);
				name = nanotechbody.Txt.s("marks.portal", "Portal back");
			}
			case nanotechbody.server.HomeServer.COCOON -> {
				icon = new net.minecraft.world.item.ItemStack(nanotechbody.item.NanoItems.NANITES);
				name = nanotechbody.Txt.s("marks.cocoon", "Your cocoon");
			}
			case nanotechbody.server.HomeServer.HUB -> {
				icon = new net.minecraft.world.item.ItemStack(nanotechbody.gadget.Gadgets.RECALL_VIAL);
				name = nanotechbody.Txt.s("marks.hub", "Recall hub");
			}
			case nanotechbody.server.HomeServer.WAY_OUT -> {
				icon = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_EYE);
				name = nanotechbody.Txt.s("marks.way_out", "Way out");
			}
			case nanotechbody.server.HomeServer.BASE -> {
				icon = new net.minecraft.world.item.ItemStack(nanotechbody.base.BaseItems.ITEM);
				name = nanotechbody.Txt.s("marks.base", "Your base");
			}
			default -> {
				icon = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COMPASS);
				name = nanotechbody.Txt.s("marks.spawn", "Spawn");
			}
		}
		nanotechbody.client.look.HorizonMarks.show("home", java.util.List.of(new nanotechbody.client.look.HorizonMarks.Mark(icon, name,
			net.minecraft.world.phys.Vec3.atCenterOf(home.pos()), minecraft.level.dimension(), 0xFFFFE6B0)), 9.0F);
	}

	/** /nano max [players]: asks the server for the maxed-out Nanites (/nanoworld max: operators only). */
	private static int maxNanites(final String players) {
		final net.minecraft.client.multiplayer.ClientPacketListener connection = Minecraft.getInstance().getConnection();
		if (connection != null) {
			connection.sendCommand(players.isBlank() ? "nanoworld max" : "nanoworld max " + players.strip());
		}
		return 1;
	}

	private static int status(final CommandContext<FabricClientCommandSource> ctx) {
		NanoSettings.save();
		ctx.getSource().sendFeedback(Component.literal(
			Txt.s("status.title", "Nanotech body: %s", word(NanoSettings.enabled))
				+ " | shimmer " + word(NanoSettings.shimmer)
				+ " | glow " + word(NanoSettings.glow)
				+ " | climb view " + word(NanoSettings.climbView)
				+ " | labels " + word(NanoSettings.labels)
				+ " | hints " + (NanoSettings.hints && NanoSettings.hintSide != 0 ? NanoSettings.hintSide == 1 ? "left" : "right" : word(NanoSettings.hints))
				+ " | detail " + word(NanoSettings.detail)
				+ " | hands " + word(NanoSettings.cubeHands)
				+ " | armor " + word(NanoSettings.cubeArmor)
				+ " | fill " + String.format("%.2f", NanoSettings.cubeFill)
				+ " | quality " + VoxelLevels.NAMES[NanoSettings.quality]
				+ Txt.s("status.where", "   (everything in one place: press %s or /nano menu; controls: /nano help)",
					NanoInput.keyName(NanoInput.MENU_KEY))
		));
		return 1;
	}

	private static String word(final boolean value) {
		return value ? Txt.s("word.on", "on") : Txt.s("word.off", "off");
	}
}
