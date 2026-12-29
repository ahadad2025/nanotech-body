package nanotechbody.gadget;

import java.util.function.Consumer;
import nanotechbody.NanoSounds;
import nanotechbody.Txt;
import nanotechbody.bloom.TameSentry;
import nanotechbody.hive.HiveContent;
import nanotechbody.lost.Lost;
import nanotechbody.net.NanoPayloads;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The Swarm Compass (1.33.1): a few wild nanites behind glass, and they always pull towards their own. Its needle points
 * to the nearest Hive, where The Unbound lives, and in the End to the nearest Lost Signal, where the Echo rises.
 * Right-click it: a pinch of nanites flies off that way, up or down too, and it says how far it is. Crouch and right-click:
 * it passes over that one and looks for another. (What it feels, and how: SwarmSense.)
 */
public class SwarmCompassItem extends Item {
	/** Right above or below it (blocks across), and level with it (blocks up or down). */
	private static final int OVER = 20;
	private static final int LEVEL = 8;
	private static final int REST = 30;

	public SwarmCompassItem(final Properties properties) {
		super(properties);
	}

	@Override
	public void inventoryTick(final ItemStack stack, final ServerLevel level, final Entity owner, final @Nullable EquipmentSlot slot) {
		if (owner instanceof ServerPlayer player) {
			final BlockPos at = SwarmSense.feel(player, level);
			if (at != null || SwarmSense.known(player, level)) {
				SwarmSense.point(stack, level, at);
			}
		}
	}

	@Override
	public InteractionResult use(final Level level, final Player player, final InteractionHand hand) {
		if (level instanceof ServerLevel server && player instanceof ServerPlayer asking) {
			final BlockPos at = SwarmSense.feel(asking, server);
			if (SwarmSense.kind(server) == null) {
				asking.sendOverlayMessage(Txt.t("swarm_compass.nothing", "It doesn't feel anything in this world."));
			} else if (!SwarmSense.known(asking, server)) {
				SwarmSense.tell(asking, server);
				asking.sendOverlayMessage(Txt.t("swarm_compass.looking", "It's feeling around..."));
			} else if (player.isShiftKeyDown() && at != null) {
				// another one, then
				SwarmSense.pass(asking, server, at);
				SwarmSense.tell(asking, server);
				asking.sendOverlayMessage(Txt.t("swarm_compass.another", "It's looking for another one..."));
			} else {
				tell(asking, server, at);
			}
		}
		player.awardStat(Stats.ITEM_USED.get(this));
		player.getCooldowns().addCooldown(player.getItemInHand(hand), REST);
		return InteractionResult.SUCCESS;
	}

	/** Says what it feels, and sends a pinch of nanites off that way. */
	static void tell(final ServerPlayer player, final ServerLevel level, final @Nullable BlockPos at) {
		if (at == null) {
			if (SwarmSense.passes(player, level)) {
				// (every other one near is beaten or passed over: the nearest counts again)
				SwarmSense.forget(player, level);
				player.sendOverlayMessage(Txt.t("swarm_compass.no_other", "There's no other one near. It points to the nearest one again."));
			} else {
				player.sendOverlayMessage(Txt.t("swarm_compass.none", "It doesn't feel any near here."));
			}
			return;
		}
		final Component what = (SwarmSense.kind(level) == SwarmSense.Kind.SIGNAL ? Lost.ECHO : HiveContent.HIVE_SWARM).getDescription();
		final int x = at.getX() - player.getBlockX();
		final int z = at.getZ() - player.getBlockZ();
		final int up = at.getY() - player.getBlockY();
		final int far = Mth.floor(Math.sqrt((double) x * x + (double) z * z));
		final Component text;
		if (far <= OVER) {
			text = Math.abs(up) <= LEVEL ? Txt.t("swarm_compass.here", "%s: right here", what)
				: up < 0 ? Txt.t("swarm_compass.below", "%s: right below you, %s blocks down", what, -up)
				: Txt.t("swarm_compass.above", "%s: right above you, %s blocks up", what, up);
		} else {
			final Component way = TameSentry.way(player.position(), Vec3.atCenterOf(at));
			text = Math.abs(up) <= LEVEL ? Txt.t("swarm_compass.far", "%s: %s blocks %s", what, far, way)
				: up < 0 ? Txt.t("swarm_compass.far_down", "%s: %s blocks %s, and %s down", what, far, way, -up)
				: Txt.t("swarm_compass.far_up", "%s: %s blocks %s, and %s up", what, far, way, up);
		}
		player.sendOverlayMessage(text);
		final Vec3 to = Vec3.atCenterOf(at).subtract(player.getEyePosition());
		final Vec3 flying = to.lengthSqr() < 1.0 ? new Vec3(0.0, 1.0, 0.0) : to.normalize();
		final NanoPayloads.CompassFx fx = new NanoPayloads.CompassFx(player.getId(), (float) flying.x, (float) flying.y, (float) flying.z);
		for (ServerPlayer watcher : PlayerLookup.tracking(player)) {
			if (ServerPlayNetworking.canSend(watcher, NanoPayloads.CompassFx.TYPE)) {
				ServerPlayNetworking.send(watcher, fx);
			}
		}
		if (ServerPlayNetworking.canSend(player, NanoPayloads.CompassFx.TYPE)) {
			ServerPlayNetworking.send(player, fx);
		}
		level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), NanoSounds.SCATTER, SoundSource.PLAYERS, 0.35F, 1.5F);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder,
		final TooltipFlag flag) {
		builder.accept(Txt.t("swarm_compass.tooltip.1", "Points to the nearest Hive (The Unbound),").withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("swarm_compass.tooltip.2", "and in the End to the nearest Echo.").withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("swarm_compass.tooltip.3", "Right-click: which way, and how far.").withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("swarm_compass.tooltip.4", "Crouch and right-click: look for another one.").withStyle(ChatFormatting.GRAY));
	}
}
