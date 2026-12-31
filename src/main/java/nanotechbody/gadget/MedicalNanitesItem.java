package nanotechbody.gadget;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import nanotechbody.NanoSounds;
import nanotechbody.Txt;
import nanotechbody.seed.SeedPayloads;
import nanotechbody.seed.SeedServer;
import nanotechbody.server.ChillServer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * Medical Nanites: capsules of nanites that fix you from the inside. Swallow one (any time, hungry or not): it clears
 * every harmful effect (poison, wither, hunger, slowness, weakness, nausea, blindness and the rest), heals two hearts at
 * once and two more over the next ten seconds.
 */
public class MedicalNanitesItem extends Item {
	public MedicalNanitesItem(final Properties properties) {
		super(properties);
	}

	/** (1.33.3) Nothing wrong with you: it isn't used up for nothing. */
	@Override
	public net.minecraft.world.InteractionResult use(final Level level, final net.minecraft.world.entity.player.Player player, final net.minecraft.world.InteractionHand hand) {
		if (player.getHealth() >= player.getMaxHealth() && !nanotechbody.form.NanoAttachments.get(player).chilled()
			&& player.getActiveEffects().stream().noneMatch(effect -> effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)) {
			if (!level.isClientSide()) {
				player.sendOverlayMessage(Txt.t("medical_nanites.nothing", "Nothing to heal: you're in perfect shape"));
			}

			return net.minecraft.world.InteractionResult.FAIL;
		}

		return super.use(level, player, hand);
	}

	@Override
	public ItemStack finishUsingItem(final ItemStack stack, final Level level, final LivingEntity entity) {
		if (level instanceof ServerLevel server) {
			final List<Holder<MobEffect>> harmful = new ArrayList<>();
			for (MobEffectInstance effect : entity.getActiveEffects()) {
				if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
					harmful.add(effect.getEffect());
				}
			}
			harmful.forEach(entity::removeEffect);
			entity.heal(4.0F);
			entity.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0));
			server.playSound(null, entity.getX(), entity.getY() + 1.0, entity.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.8F);
			server.playSound(
				null,
				entity.getX(),
				entity.getY() + 1.0,
				entity.getZ(),
				NanoSounds.ABSORB_SMALL,
				SoundSource.PLAYERS,
				0.4F,
				0.9F + server.getRandom().nextFloat() * 0.2F
			);
			SeedServer.effect(server, entity.blockPosition(), SeedPayloads.Effect.HEALED, entity.getId());
			if (entity instanceof net.minecraft.server.level.ServerPlayer player) {
				nanotechbody.server.ChillServer.warm(player, "Medical Nanites"); // and a chilled body warms up
			}
		}
		return super.finishUsingItem(stack, level, entity);
	}

	@Override
	public void appendHoverText(final ItemStack stack, final Item.TooltipContext context, final TooltipDisplay display, final Consumer<Component> builder,
		final TooltipFlag flag) {
		builder.accept(Txt.t("medical_nanites_item.swallow_one_it_clears_poison", "Swallow one: it clears poison, wither and").withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("medical_nanites_item.every_other_harmful_effect_and", "every other harmful effect, and heals you").withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("medical_nanites_item.2_hearts_at_once_2", "(2 hearts at once, 2 more over 10 seconds).").withStyle(ChatFormatting.GRAY));
		builder.accept(Txt.t("medical_nanites_item.warms", "Warms up chilled nanites, too.").withStyle(ChatFormatting.GRAY));
	}
}
