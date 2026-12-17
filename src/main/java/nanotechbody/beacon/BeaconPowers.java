package nanotechbody.beacon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import org.jspecify.annotations.Nullable;

/**
 * What a Nanite Beacon gives (1.19.5): the powers paid for (one bit each, in the order of POWERS) and its custom
 * effect, set from a potion (one or more effects, each at its level up to II). Kept with the beacon in the world's data,
 * and on the Nanite Beacon item when it's broken, so moving it keeps what was paid for.
 */
public record BeaconPowers(int powers, List<Custom> custom) {
	/** The six powers, in the order of the bits, and the pyramid each needs (Regeneration: a full one). */
	public static final List<Holder<MobEffect>> POWERS = List.of(MobEffects.SPEED, MobEffects.HASTE, MobEffects.RESISTANCE,
		MobEffects.JUMP_BOOST, MobEffects.STRENGTH, MobEffects.REGENERATION);
	public static final int[] NEEDS = {1, 1, 2, 2, 3, 4};
	/** A custom effect needs a full pyramid, and goes up to level II (amplifier 1) whatever the potion's level. */
	public static final int CUSTOM_NEEDS = 4;
	public static final int CUSTOM_MOST = 1;
	/** At most this many effects from one potion. */
	public static final int CUSTOM_EFFECTS = 3;

	public static final BeaconPowers NONE = new BeaconPowers(0, List.of());

	/** One custom effect, at its level (amplifier: 0 is I). */
	public record Custom(Holder<MobEffect> effect, int amplifier) {
		public static final Codec<Custom> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			MobEffect.CODEC.fieldOf("effect").forGetter(Custom::effect),
			Codec.INT.optionalFieldOf("amplifier", 0).forGetter(Custom::amplifier)
		).apply(instance, Custom::new));
		public static final StreamCodec<RegistryFriendlyByteBuf, Custom> STREAM_CODEC = StreamCodec.composite(
			MobEffect.STREAM_CODEC, Custom::effect,
			ByteBufCodecs.VAR_INT, Custom::amplifier,
			Custom::new);
	}

	public static final Codec<BeaconPowers> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		Codec.INT.optionalFieldOf("powers", 0).forGetter(BeaconPowers::powers),
		Custom.CODEC.listOf().optionalFieldOf("custom", List.of()).forGetter(BeaconPowers::custom)
	).apply(instance, BeaconPowers::new));
	public static final StreamCodec<RegistryFriendlyByteBuf, BeaconPowers> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, BeaconPowers::powers,
		Custom.STREAM_CODEC.apply(ByteBufCodecs.list()), BeaconPowers::custom,
		BeaconPowers::new);

	public boolean paid(final int power) {
		return (this.powers & 1 << power) != 0;
	}

	public BeaconPowers withPower(final int power) {
		return new BeaconPowers(this.powers | 1 << power, this.custom);
	}

	public BeaconPowers withCustom(final List<Custom> now) {
		return new BeaconPowers(this.powers, List.copyOf(now));
	}

	public boolean isEmpty() {
		return this.powers == 0 && this.custom.isEmpty();
	}

	/** Why this potion can't be a custom effect (null: it can). */
	public static @Nullable String refusal(final ItemStack potion) {
		if (!isPotion(potion)) {
			return "not_potion";
		}
		final PotionContents contents = potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
		int count = 0;
		for (MobEffectInstance effect : contents.getAllEffects()) {
			if (effect.getEffect().value().isInstantaneous()) {
				return "instant";
			}
			if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
				return "harmful";
			}
			count++;
		}
		return count == 0 ? "no_effect" : null;
	}

	/** The custom effects this potion makes (each at its level, up to II; the same effect once, at its best). */
	public static List<Custom> fromPotion(final ItemStack potion) {
		final List<Custom> out = new ArrayList<>();
		final PotionContents contents = potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
		for (MobEffectInstance effect : contents.getAllEffects()) {
			final int amplifier = Math.min(CUSTOM_MOST, Math.max(0, effect.getAmplifier()));
			boolean merged = false;
			for (int i = 0; i < out.size(); i++) {
				if (out.get(i).effect().equals(effect.getEffect())) {
					out.set(i, new Custom(effect.getEffect(), Math.max(out.get(i).amplifier(), amplifier)));
					merged = true;
				}
			}
			if (!merged && out.size() < CUSTOM_EFFECTS) {
				out.add(new Custom(effect.getEffect(), amplifier));
			}
		}
		return out;
	}

	public static boolean isPotion(final ItemStack stack) {
		return stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION);
	}
}
