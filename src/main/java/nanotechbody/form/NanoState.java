package nanotechbody.form;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import java.util.Optional;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What a player's nanites are doing right now. Saved with the player and sent to
 * every client, so everyone sees the same form and the hitbox matches on both sides.
 *
 * @param form         current shape
 * @param block        the copied block while in BLOCK form (air otherwise)
 * @param snapped      BLOCK form locked onto the block grid
 * @param hidden       BLOCK form that mobs haven't noticed
 * @param features     on/off switches, see {@link NanoFeatures}
 * @param absorbed     the player has taken in nanites (the cube body and every power need this)
 * @param starterGiven the free starter nanites were already handed out
 * @param text         what the body spells out in SAY form (see {@link BodyText}), "" otherwise
 * @param suited       suited up: the body's cubes locked into armor plating, with a helmet and its heads-up display
 * @param mimic        whose skin the cubes have copied (a player's or a mannequin's), or empty for your own
 * @param grapple      where the grapple arm has hold while in GRAPPLE form (empty otherwise; never saved, a grapple doesn't outlast a session)
 * @param mob          the mob the body is copying while in MOB form (empty otherwise)
 * @param blending     the chameleon: crouched and still, the cubes showing whatever is behind them (never saved)
 * @param chillEnds    chilled by cold until this game tick (0: not chilled): the big reshaping powers are stopped (see
 *                     ChillRules; never saved, a chill doesn't outlast a session)
 */
public record NanoState(
	NanoForm form, BlockState block, boolean snapped, boolean hidden, long features, boolean absorbed, boolean starterGiven, String text,
	boolean suited, Optional<ResolvableProfile> mimic, Optional<GrappleHold> grapple, Optional<MobCopy> mob, boolean blending, long chillEnds
) {
	public static final NanoState DEFAULT = new NanoState(NanoForm.HUMAN, Blocks.AIR.defaultBlockState(), false, false, NanoFeatures.ALL, false, false, "", false,
		Optional.empty(), Optional.empty(), Optional.empty(), false, 0L);

	private static final Codec<NanoForm> FORM_CODEC = Codec.INT.xmap(NanoForm::byId, NanoForm::ordinal);

	public static final Codec<NanoState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
		FORM_CODEC.optionalFieldOf("form", NanoForm.HUMAN).forGetter(NanoState::form),
		BlockState.CODEC.optionalFieldOf("block", Blocks.AIR.defaultBlockState()).forGetter(NanoState::block),
		Codec.BOOL.optionalFieldOf("snapped", false).forGetter(NanoState::snapped),
		Codec.BOOL.optionalFieldOf("hidden", false).forGetter(NanoState::hidden),
		// (the switches: the low half as before 1.12.0, the high half beside it; without it, an older save: see upgrade)
		Codec.INT.optionalFieldOf("features", (int) NanoFeatures.ALL).forGetter(state -> (int) state.features()),
		Codec.INT.optionalFieldOf("features2").forGetter(state -> Optional.of((int) (state.features() >>> 32))),
		// (which switches the saving version knew: a newer one turns on the ones added since, see NanoFeatures.load)
		Codec.LONG.optionalFieldOf("features_seen").forGetter(state -> Optional.of(NanoFeatures.KNOWN)),
		Codec.BOOL.optionalFieldOf("absorbed", false).forGetter(NanoState::absorbed),
		Codec.BOOL.optionalFieldOf("starter_given", false).forGetter(NanoState::starterGiven),
		Codec.STRING.optionalFieldOf("text", "").forGetter(NanoState::text),
		Codec.BOOL.optionalFieldOf("suited", false).forGetter(NanoState::suited),
		ResolvableProfile.CODEC.optionalFieldOf("mimic").forGetter(NanoState::mimic),
		MobCopy.CODEC.optionalFieldOf("mob").forGetter(NanoState::mob)
	).apply(instance, (form, block, snapped, hidden, low, high, seen, absorbed, starterGiven, text, suited, mimic, mob) -> {
		final long features = NanoFeatures.load(low, high, seen);
		// a grapple in progress isn't saved: you come back standing (GRAPPLE without a hold turns back into the normal body);
		// the same for a mob copy whose mob can't be read any more
		final NanoForm loaded = form == NanoForm.GRAPPLE || form == NanoForm.MOB && mob.isEmpty() ? NanoForm.HUMAN : form;
		return new NanoState(loaded, block, snapped, hidden, features, absorbed, starterGiven, text, suited, mimic, Optional.empty(),
			loaded == NanoForm.MOB ? mob : Optional.empty(), false, 0L);
	}));

	private static final StreamCodec<ByteBuf, NanoForm> FORM_STREAM = ByteBufCodecs.VAR_INT.map(NanoForm::byId, NanoForm::ordinal);
	private static final StreamCodec<ByteBuf, BlockState> BLOCK_STREAM = ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY::byIdOrThrow, Block.BLOCK_STATE_REGISTRY::getIdOrThrow);
	private static final StreamCodec<ByteBuf, String> TEXT_STREAM = ByteBufCodecs.stringUtf8(64);
	private static final StreamCodec<ByteBuf, Optional<ResolvableProfile>> MIMIC_STREAM = ResolvableProfile.STREAM_CODEC.apply(ByteBufCodecs::optional);
	private static final StreamCodec<ByteBuf, Optional<GrappleHold>> GRAPPLE_STREAM = GrappleHold.STREAM_CODEC.apply(ByteBufCodecs::optional);
	private static final StreamCodec<RegistryFriendlyByteBuf, Optional<MobCopy>> MOB_STREAM = MobCopy.STREAM_CODEC.apply(ByteBufCodecs::optional);

	/** Written out field by field (the game's ready-made combiner stops at twelve fields, and this keeps growing). */
	public static final StreamCodec<RegistryFriendlyByteBuf, NanoState> STREAM_CODEC = StreamCodec.of(
		(buf, state) -> {
			FORM_STREAM.encode(buf, state.form);
			BLOCK_STREAM.encode(buf, state.block);
			buf.writeBoolean(state.snapped);
			buf.writeBoolean(state.hidden);
			buf.writeVarLong(state.features);
			buf.writeBoolean(state.absorbed);
			buf.writeBoolean(state.starterGiven);
			TEXT_STREAM.encode(buf, state.text);
			buf.writeBoolean(state.suited);
			MIMIC_STREAM.encode(buf, state.mimic);
			GRAPPLE_STREAM.encode(buf, state.grapple);
			MOB_STREAM.encode(buf, state.mob);
			buf.writeBoolean(state.blending);
			buf.writeVarLong(state.chillEnds);
		},
		buf -> new NanoState(
			FORM_STREAM.decode(buf),
			BLOCK_STREAM.decode(buf),
			buf.readBoolean(),
			buf.readBoolean(),
			buf.readVarLong(),
			buf.readBoolean(),
			buf.readBoolean(),
			TEXT_STREAM.decode(buf),
			buf.readBoolean(),
			MIMIC_STREAM.decode(buf),
			GRAPPLE_STREAM.decode(buf),
			MOB_STREAM.decode(buf),
			buf.readBoolean(),
			buf.readVarLong()
		)
	);

	public NanoState withForm(final NanoForm newForm) {
		final boolean blockForm = newForm == NanoForm.BLOCK;
		return new NanoState(
			newForm,
			blockForm ? this.block : Blocks.AIR.defaultBlockState(),
			blockForm && this.snapped,
			blockForm && this.hidden,
			this.features,
			this.absorbed,
			this.starterGiven,
			newForm == NanoForm.SAY ? this.text : "",
			this.suited,
			this.mimic,
			newForm == NanoForm.GRAPPLE ? this.grapple : Optional.empty(),
			newForm == NanoForm.MOB ? this.mob : Optional.empty(),
			newForm == NanoForm.HUMAN && this.blending,
			this.chillEnds
		);
	}

	/** The grapple arm has hold of {@code hold} (a new hold replaces any old one). */
	public NanoState asGrapple(final GrappleHold hold) {
		return new NanoState(NanoForm.GRAPPLE, Blocks.AIR.defaultBlockState(), false, false, this.features, this.absorbed, this.starterGiven, "", this.suited,
			this.mimic, Optional.of(hold), Optional.empty(), false, this.chillEnds);
	}

	/** Spelling something out (already cleaned, see {@link BodyText}). */
	public NanoState asSay(final String newText) {
		return new NanoState(NanoForm.SAY, Blocks.AIR.defaultBlockState(), false, false, this.features, this.absorbed, this.starterGiven, newText, this.suited,
			this.mimic, Optional.empty(), Optional.empty(), false, this.chillEnds);
	}

	public NanoState asBlock(final BlockState copied, final boolean unnoticed) {
		return new NanoState(NanoForm.BLOCK, copied, false, unnoticed, this.features, this.absorbed, this.starterGiven, "", this.suited, this.mimic,
			Optional.empty(), Optional.empty(), false, this.chillEnds);
	}

	/** Copying a mob (a new copy replaces any old one). */
	public NanoState asMob(final MobCopy copy) {
		return new NanoState(NanoForm.MOB, Blocks.AIR.defaultBlockState(), false, false, this.features, this.absorbed, this.starterGiven, "", this.suited,
			this.mimic, Optional.empty(), Optional.of(copy), false, this.chillEnds);
	}

	public NanoState withSnapped(final boolean value) {
		return new NanoState(this.form, this.block, value, this.hidden, this.features, this.absorbed, this.starterGiven, this.text, this.suited, this.mimic,
			this.grapple, this.mob, this.blending, this.chillEnds);
	}

	public NanoState withHidden(final boolean value) {
		return new NanoState(this.form, this.block, this.snapped, value, this.features, this.absorbed, this.starterGiven, this.text, this.suited, this.mimic,
			this.grapple, this.mob, this.blending, this.chillEnds);
	}

	public NanoState withFeatures(final long value) {
		return new NanoState(this.form, this.block, this.snapped, this.hidden, value, this.absorbed, this.starterGiven, this.text, this.suited, this.mimic,
			this.grapple, this.mob, this.blending, this.chillEnds);
	}

	/** Taking nanites in (or out). Out always means back to the normal body. */
	public NanoState withAbsorbed(final boolean value) {
		final NanoState base = value ? this : this.withForm(NanoForm.HUMAN);
		return new NanoState(base.form, base.block, base.snapped, base.hidden, base.features, value, base.starterGiven, base.text, value && base.suited,
			value ? base.mimic : Optional.empty(), base.grapple, base.mob, value && base.blending, value ? base.chillEnds : 0L);
	}

	/** Suiting up (or taking the suit off). */
	public NanoState withSuited(final boolean value) {
		return new NanoState(this.form, this.block, this.snapped, this.hidden, this.features, this.absorbed, this.starterGiven, this.text, value, this.mimic,
			this.grapple, this.mob, this.blending, this.chillEnds);
	}

	/** Copying someone's skin (or going back to your own: empty). */
	public NanoState withMimic(final Optional<ResolvableProfile> value) {
		return new NanoState(this.form, this.block, this.snapped, this.hidden, this.features, this.absorbed, this.starterGiven, this.text, this.suited, value,
			this.grapple, this.mob, this.blending, this.chillEnds);
	}

	/** Blending in (the chameleon) or not. */
	public NanoState withBlending(final boolean value) {
		return new NanoState(this.form, this.block, this.snapped, this.hidden, this.features, this.absorbed, this.starterGiven, this.text, this.suited, this.mimic,
			this.grapple, this.mob, value, this.chillEnds);
	}

	public NanoState withStarterGiven() {
		return new NanoState(this.form, this.block, this.snapped, this.hidden, this.features, this.absorbed, true, this.text, this.suited, this.mimic,
			this.grapple, this.mob, this.blending, this.chillEnds);
	}

	/** Chilled by cold until {@code ends} (game tick; 0: warm again). */
	public NanoState withChill(final long ends) {
		return new NanoState(this.form, this.block, this.snapped, this.hidden, this.features, this.absorbed, this.starterGiven, this.text, this.suited, this.mimic,
			this.grapple, this.mob, this.blending, ends);
	}

	/**
	 * Chilled right now (the big reshaping powers stopped, see ChillRules)? Only nanites in you: taken out while chilled,
	 * the chill goes with them onto the Nanites item, and comes back with them (see NaniteChill).
	 */
	public boolean chilled() {
		return this.absorbed && this.chillEnds != 0L;
	}

	/**
	 * A power is usable only with nanites absorbed, the master switch on, and that power's switch on (and not one that
	 * cold stops, while the body is chilled).
	 */
	public boolean feature(final long bit) {
		return this.absorbed && NanoFeatures.has(this.features, bit) && WorldPowers.allows(bit)
			&& (this.chillEnds == 0L || (bit & NanoFeatures.CHILL_STOPS) == 0);
	}

	/** The power's own switch (on/off as the player set it), whatever the cold is doing: for the menus. */
	public boolean switchedOn(final long bit) {
		return this.absorbed && NanoFeatures.has(this.features, bit) && WorldPowers.allows(bit);
	}
}
