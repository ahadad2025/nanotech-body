package nanotechbody.bloom;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import nanotechbody.NanoSounds;
import nanotechbody.Txt;
import nanotechbody.base.Bases;
import nanotechbody.gadget.Gadgets;
import nanotechbody.gadget.Trackers;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.jspecify.annotations.Nullable;

public class TameSentry extends PathfinderMob implements Searchlight {
	private static final double ROUND_SPEED = 0.13;
	private static final double FOLLOW_SPEED = 0.55;
	private static final double OVER = 2.3;
	private static final double APART = 1.0;
	public static final int MOST = 256;
	private static final double CLOSED = 3.0;
	private static final int REST = 40;
	private static final int MARKED = 200;
	private static final int SAYS = 50;
	public static final AttachmentType<UUID> OWNER = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath("nanotechbody", "sentry_owner"),
		builder -> builder.persistent(UUIDUtil.STRING_CODEC).syncWith(UUIDUtil.STREAM_CODEC, AttachmentSyncPredicate.all())
	);
	public static final AttachmentType<TameSentry.Post> POST = AttachmentRegistry.create(
		Identifier.fromNamespaceAndPath("nanotechbody", "sentry_post"), builder -> builder.persistent(TameSentry.Post.CODEC)
	);
	private static final EntityDataAccessor<Integer> SEES = SynchedEntityData.defineId(TameSentry.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> LEARNS = SynchedEntityData.defineId(TameSentry.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> LOOKED = SynchedEntityData.defineId(TameSentry.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Float> LOOK_YAW = SynchedEntityData.defineId(TameSentry.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> LOOK_PITCH = SynchedEntityData.defineId(TameSentry.class, EntityDataSerializers.FLOAT);
	private final List<Vec3> learned = new ArrayList<>();
	/** (1.33.3) When it began to learn: the same click, held a little long, mustn't end it. */
	private int pressedAt = -10;
	private @Nullable BlockPos began;
	private int at;
	private int step = 1;
	private int rest;
	private int looked;
	private boolean lent;
	private long said = -1000L;
	private final Map<UUID, Long> told = new HashMap<>();
	private Vec3 lens = new Vec3(0.0, -0.5, 0.86);
	private Vec3 lensBefore = this.lens;
	public static Function<TameSentry, float @Nullable []> here = sentry -> null;
	private static final String[] WAYS = new String[]{"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};

	public TameSentry(final EntityType<? extends TameSentry> type, final Level level) {
		super(type, level);
		this.setNoGravity(true);
		this.noPhysics = true;
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(TameSentry.Look.TYPE, TameSentry.Look.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TameSentry.Look.TYPE, (payload, context) -> {
			if (context.player().level().getEntity(payload.sentry()) instanceof TameSentry sentry && sentry.isOwner(context.player())) {
				sentry.look(payload, context.player());
			}
		});
	}

	public static Builder createAttributes() {
		return createMobAttributes().add(Attributes.MAX_HEALTH, 30.0).add(Attributes.ARMOR, 8.0).add(Attributes.MOVEMENT_SPEED, 0.2);
	}

	@Override
	protected void defineSynchedData(final net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(SEES, 0);
		builder.define(LEARNS, false);
		builder.define(LOOKED, false);
		builder.define(LOOK_YAW, 0.0F);
		builder.define(LOOK_PITCH, 0.0F);
	}

	public @Nullable UUID owner() {
		return (UUID)this.getAttached(OWNER);
	}

	public boolean isOwner(final Player player) {
		return player.getUUID().equals(this.owner());
	}

	void belongsTo(final Player who, final BlockPos home, final float yaw) {
		this.setAttached(OWNER, who.getUUID());
		this.setAttached(POST, new TameSentry.Post(List.of(this.position().add(0.0, 1.7, 0.0)), false, yaw, Optional.of(home)));
		this.setPersistenceRequired();
	}

	public TameSentry.Post post() {
		TameSentry.Post post = (TameSentry.Post)this.getAttached(POST);
		return post == null ? new TameSentry.Post(List.of(this.position()), false, this.getYRot(), Optional.empty()) : post;
	}

	public boolean learning() {
		return this.entityData.get(LEARNS);
	}

	public int sees() {
		return this.entityData.get(SEES);
	}

	@Override
	public int alarmed() {
		return 0;
	}

	@Override
	public boolean storm() {
		return false;
	}

	@Override
	public boolean tame() {
		return true;
	}

	public Vec3 lensAt(final float partial) {
		return this.getPosition(partial).add(0.0, this.getBbHeight() * 0.5, 0.0);
	}

	@Override
	public Vec3 lensWay(final float partial) {
		return this.lensBefore.lerp(this.lens, partial).normalize();
	}

	private Vec3 lensTo() {
		if (this.entityData.get(LOOKED)) {
			return Vec3.directionFromRotation(this.entityData.get(LOOK_PITCH), this.entityData.get(LOOK_YAW));
		}

		Entity one = this.sees() == 0 ? null : this.level().getEntity(this.sees());
		if (one != null) {
			Vec3 to = one.getBoundingBox().getCenter().subtract(this.lensAt(1.0F));
			if (to.lengthSqr() > 0.04) {
				return to.normalize();
			}
		}

		return Sentry.lens(this.getYRot(), this.level().getGameTime(), this.getId(), 0.0F);
	}

	@Override
	public float getViewYRot(final float partial) {
		float[] way = this.level().isClientSide() ? here.apply(this) : null;
		return way != null ? way[0] : super.getViewYRot(partial);
	}

	@Override
	public float getViewXRot(final float partial) {
		float[] way = this.level().isClientSide() ? here.apply(this) : null;
		return way != null ? way[1] : super.getViewXRot(partial);
	}

	private void look(final TameSentry.Look look, final ServerPlayer owner) {
		this.entityData.set(LOOKED, look.on());
		MobEffectInstance sight = owner.getEffect(MobEffects.NIGHT_VISION);
		if (!look.on() || sight != null && (!this.lent || sight.getDuration() >= 230)) {
			if (!look.on() && this.lent) {
				owner.removeEffect(MobEffects.NIGHT_VISION);
				this.lent = false;
			}
		} else {
			owner.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, false, false, false));
			this.lent = true;
		}

		if (look.on()) {
			this.entityData.set(LOOK_YAW, Mth.wrapDegrees(look.yaw()));
			this.entityData.set(LOOK_PITCH, Math.clamp(look.pitch(), -90.0F, 90.0F));
			this.looked = 40;
		}
	}

	@Override
	public void tick() {
		this.noPhysics = true;
		super.tick();
		this.lensBefore = this.lens;
		Vec3 to = this.lensTo();
		this.lens = this.lens.lerp(to, this.entityData.get(LOOKED) ? 0.6 : 0.3);
		this.lens = this.lens.lengthSqr() < 1.0E-4 ? to : this.lens.normalize();
		if (this.level() instanceof ServerLevel level) {
			if (this.looked > 0 && --this.looked == 0) {
				this.entityData.set(LOOKED, false);
			}

			if (this.owner() == null) {
				if (this.tickCount % 20 == 5 && level.getNearestPlayer(this, 12.0) instanceof ServerPlayer near && !near.isSpectator()) {
					this.belongsTo(near, this.blockPosition().below(), this.getYRot());
				}
			} else {
				if (this.tickCount % 100 == 0 && this.getHealth() < this.getMaxHealth()) {
					this.heal(1.0F);
				}

				if (this.learning()) {
					this.learn(level);
				} else {
					this.fly();
				}

				if (this.tickCount % 4 == 0) {
					this.watch(level);
				}
			}
		}
	}

	@Override
	public void travel(final Vec3 input) {
		if (!this.level().isClientSide()) {
			this.move(MoverType.SELF, this.getDeltaMovement());
		}
	}

	private void go(final Vec3 to, final double speed) {
		Vec3 way = to.subtract(this.position());
		double far = way.length();
		Vec3 want = far < 0.001 ? Vec3.ZERO : way.scale(Math.min(speed, far * 0.25) / far);
		this.setDeltaMovement(this.getDeltaMovement().scale(0.8).add(want.scale(0.2)));
	}

	private void face(final float yaw, final float most) {
		float to = Mth.wrapDegrees(Mth.approachDegrees(this.getYRot(), yaw, most));
		this.setYRot(to);
		this.setYHeadRot(to);
		this.setYBodyRot(to);
	}

	private void fly() {
		TameSentry.Post post = this.post();
		List<Vec3> way = post.way();
		if (way.size() < 2) {
			this.go(way.isEmpty() ? this.position() : way.getFirst(), 0.3);
			this.face(post.yaw(), 4.0F);
		} else {
			this.at = Math.clamp(this.at, 0, way.size() - 1);
			Vec3 to = way.get(this.at);
			if (this.rest > 0) {
				this.rest--;
				this.go(way.get(Math.clamp(this.at - this.step, 0, way.size() - 1)), 0.05);
			} else {
				this.go(to, this.position().distanceToSqr(to) > 36.0 ? 0.55 : 0.13);
				if (this.position().distanceToSqr(to) < 0.5) {
					this.at = this.at + this.step;
					if (this.at < 0 || this.at >= way.size()) {
						if (post.round()) {
							this.at = Math.floorMod(this.at, way.size());
						} else {
							this.step = -this.step;
							this.at = this.at + this.step * 2;
							this.rest = 40;
						}
					}
				}
			}

			Vec3 ahead = way.get(Math.clamp(this.at, 0, way.size() - 1)).subtract(this.position());
			if (ahead.horizontalDistanceSqr() > 0.04) {
				this.face((float)(Mth.atan2(ahead.z, ahead.x) * (180.0 / Math.PI)) - 90.0F, 5.0F);
			}
		}
	}

	private Vec3 over(final Vec3 feet) {
		Vec3 from = feet.add(0.0, 0.6, 0.0);
		HitResult hit = this.level().clip(new ClipContext(from, feet.add(0.0, 3.5999999999999996, 0.0), Block.COLLIDER, Fluid.NONE, this));
		double top = hit.getType() == Type.MISS ? 2.3 : Math.max(0.3, hit.getLocation().y - feet.y - 1.25);
		return feet.add(0.0, Math.min(2.3, top), 0.0);
	}

	private void learn(final ServerLevel level) {
		Player owner = level.getPlayerByUUID(this.owner());
		if (owner != null && owner.isAlive() && !owner.isSpectator() && !(owner.distanceToSqr(this) > 4096.0)) {
			Vec3 last = this.learned.isEmpty() ? null : this.learned.getLast();
			Vec3 here = this.over(owner.position());
			if (last == null || here.distanceTo(last) >= 1.0) {
				this.learned.add(here);
				if (this.learned.size() > 256) {
					this.learned.removeFirst();
				}
			}

			Vec3 look = Vec3.directionFromRotation(0.0F, owner.getYRot());
			this.go(owner.position().add(-look.x * 1.7, 2.5999999999999996, -look.z * 1.7), 0.55);
			this.face(owner.getYRot(), 12.0F);
			if (this.tickCount % 16 == 0) {
				for (int i = Math.max(0, this.learned.size() - 48); i < this.learned.size(); i++) {
					Vec3 p = this.learned.get(i);
					level.sendParticles(ParticleTypes.END_ROD, p.x, p.y - 0.4, p.z, 1, 0.02, 0.02, 0.02, 0.0);
				}
			}
		} else {
			this.entityData.set(LEARNS, false);
			this.learned.clear();
		}
	}

	@Override
	protected InteractionResult mobInteract(final Player player, final InteractionHand hand) {
		if (this.isOwner(player) && !player.getItemInHand(hand).is(Items.NAME_TAG) && !player.getItemInHand(hand).is(Gadgets.NANITE_TAG)) {
			if (hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer owner) {
				this.used(owner);
			}

			return InteractionResult.SUCCESS;
		} else {
			return super.mobInteract(player, hand);
		}
	}

	public void used(final ServerPlayer owner) {
		// (the button held a little long sends the same click again every four ticks: it counts once)
		boolean same = this.tickCount - this.pressedAt < 7;
		this.pressedAt = this.tickCount;
		if (same) {
			return;
		}

		if (this.learning()) {
			this.learnt(owner);
		} else {
			this.begin(owner);
		}
	}

	private void begin(final ServerPlayer owner) {
		this.learned.clear();
		this.entityData.set(LEARNS, true);
		BlockPos under = BlockPos.containing(owner.getX(), owner.getY() - 0.2, owner.getZ());
		this.began = this.level().getBlockState(under).getBlock() instanceof LatticeBlock ? under.immutable() : null;
		this.playSound(NanoSounds.SENTRY_EYE_ON, 0.9F, 1.2F);
		owner.sendOverlayMessage(Txt.t("tame_sentry.learns", "It learns your way: walk it, then right-click the Sentry again", new Object[0]));
	}

	private void learnt(final ServerPlayer owner) {
		this.entityData.set(LEARNS, false);
		Vec3 end = this.over(owner.position());
		if (this.learned.isEmpty() || end.distanceTo(this.learned.getLast()) > 0.3) {
			this.learned.add(end);
		}

		double long1 = 0.0;
		double far = 0.0;

		for (int i = 1; i < this.learned.size(); i++) {
			long1 += this.learned.get(i).distanceTo(this.learned.get(i - 1));
			far = Math.max(far, this.learned.get(i).distanceTo(this.learned.getFirst()));
		}

		boolean stays = far < 1.6;
		boolean round = !stays && long1 > 8.0 && end.distanceTo(this.learned.getFirst()) < 3.0;
		Optional<BlockPos> home = this.began != null ? Optional.of(this.began) : this.post().home();
		this.setAttached(POST, new TameSentry.Post(stays ? List.of(end) : List.copyOf(this.learned), round, owner.getYRot(), home));
		this.learned.clear();
		this.at = 0;
		this.step = 1;
		this.rest = 0;
		this.playSound(NanoSounds.SENTRY_EYE_OFF, 0.9F, 1.3F);
		MutableComponent said = stays
			? Txt.t("tame_sentry.stays", "It stays here and keeps watch", new Object[0])
			: (
				round
					? Txt.t("tame_sentry.round", "It goes round this way from now on", new Object[0])
					: Txt.t("tame_sentry.to_and_fro", "It goes to and fro this way from now on", new Object[0])
			);
		owner.sendOverlayMessage(
			this.began == null
				? said
				: said.append(Component.literal(". ")).append(Txt.t("tame_sentry.home", "The Lattice you began on is its home", new Object[0]))
		);
		this.began = null;
	}

	private void watch(final ServerLevel level) {
		Vec3 from = this.lensAt(1.0F);
		Vec3 dir = this.lensWay(1.0F);
		long now = level.getGameTime();
		LivingEntity nearest = null;
		double best = Double.MAX_VALUE;
		List<LivingEntity> fresh = new ArrayList<>();

		for (LivingEntity one : level.getEntitiesOfClass(
			LivingEntity.class, this.getBoundingBox().inflate(16.0), e -> e != this && e.isAlive() && this.minds(level, e)
		)) {
			Vec3 to = one.getBoundingBox().getCenter().subtract(from);
			double distance = to.length();
			if (!(distance > 16.0)
				&& (!(distance > 0.8) || one.getId() == this.sees() || !(to.scale(1.0 / distance).dot(dir) < Math.cos(Math.toRadians(17.0))))
				&& level.clip(new ClipContext(from, one.getEyePosition(), Block.VISUAL, Fluid.NONE, this)).getType() == Type.MISS) {
				if (distance < best) {
					best = distance;
					nearest = one;
				}

				if (this.told.getOrDefault(one.getUUID(), -10000L) + 200L <= now) {
					fresh.add(one);
				}
			}
		}

		this.entityData.set(SEES, nearest == null ? 0 : nearest.getId());
		if (nearest != null) {
			this.post().home().ifPresent(home -> LatticeLines.hold(level, home, 8));
			if (!fresh.isEmpty() && now - this.said >= 50L) {
				this.said = now;
				this.told.values().removeIf(when -> when + 200L < now);
				this.playSound(NanoSounds.SENTRY_EYE_ON, 1.2F, 1.5F);
				ServerPlayer owner = level.getServer().getPlayerList().getPlayer(this.owner());

				for (LivingEntity one : fresh) {
					this.told.put(one.getUUID(), now);
					if (owner != null) {
						Trackers.tag(level, one, owner, 200L);
					}
				}

				if (owner != null) {
					this.tell(level, owner, fresh);
				}
			}
		}
	}

	private boolean minds(final ServerLevel level, final LivingEntity one) {
		return !(one instanceof Player player)
			? one instanceof Enemy
			: !player.isSpectator()
				&& !player.isCreative()
				&& !this.isOwner(player)
				&& !Sentry.hidden(player)
				&& !Bases.isFriend(level.getServer(), this.owner(), player.getUUID());
	}

	public static Component way(final Vec3 from, final Vec3 to) {
		float yaw = (float)(Mth.atan2(to.z - from.z, to.x - from.x) * (180.0 / Math.PI)) - 90.0F;
		int k = Math.floorMod(Math.round(yaw / 45.0F), 8);
		return Txt.t("way." + WAYS[k].replace('-', '_'), WAYS[k], new Object[0]);
	}

	private void tell(final ServerLevel level, final ServerPlayer owner, final List<LivingEntity> fresh) {
		LivingEntity one = fresh.getFirst();
		Component more = fresh.size() > 1 ? Component.literal(" (+" + (fresh.size() - 1) + ")") : Component.empty();
		if (owner.level() != level) {
			owner.sendOverlayMessage(
				Txt.t("tame_sentry.sees_far", "%s: %s, in another world", new Object[]{this.getDisplayName(), one.getDisplayName()}).append(more)
			);
		} else {
			owner.sendOverlayMessage(
				Txt.t(
						"tame_sentry.sees",
						"%s: %s, %s blocks %s",
						new Object[]{this.getDisplayName(), one.getDisplayName(), Math.round(owner.distanceTo(one)), way(owner.position(), one.position())}
					)
					.append(more)
			);
		}

		if (owner.level() != level || owner.distanceToSqr(this) > 144.0) {
			owner.level().playSound(null, owner.getX(), owner.getY(), owner.getZ(), NanoSounds.SENTRY_EYE_ON, SoundSource.PLAYERS, 0.5F, 1.5F);
		}
	}

	@Override
	public boolean hurtServer(final ServerLevel level, final DamageSource source, final float damage) {
		return source.getEntity() instanceof Player player && this.isOwner(player) && !player.isShiftKeyDown() ? false : super.hurtServer(level, source, damage);
	}

	@Override
	public void thunderHit(final ServerLevel level, final LightningBolt bolt) {
		this.setHealth(this.getMaxHealth());
		this.playSound(NanoSounds.LATTICE_CHARGE, 1.2F, 1.4F);
	}

	@Override
	public boolean requiresCustomPersistence() {
		return true;
	}

	@Override
	public boolean removeWhenFarAway(final double distance) {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(final Entity entity) {
	}

	@Override
	public void setTarget(@Nullable final LivingEntity target) {
	}

	@Override
	protected void checkFallDamage(final double y, final boolean onGround, final BlockState onState, final BlockPos pos) {
	}

	@Override
	protected @Nullable SoundEvent getAmbientSound() {
		return NanoSounds.SENTRY_HUM;
	}

	@Override
	protected SoundEvent getHurtSound(final DamageSource source) {
		return NanoSounds.SENTRY_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return NanoSounds.SENTRY_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 1.25F;
	}

	@Override
	protected float getSoundVolume() {
		return 0.6F;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 400;
	}

	public record Look(int sentry, float yaw, float pitch, boolean on) implements CustomPacketPayload {
		public static final net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<TameSentry.Look> TYPE = new net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<>(
			Identifier.fromNamespaceAndPath("nanotechbody", "sentry_look")
		);
		static final StreamCodec<RegistryFriendlyByteBuf, TameSentry.Look> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT,
			TameSentry.Look::sentry,
			ByteBufCodecs.FLOAT,
			TameSentry.Look::yaw,
			ByteBufCodecs.FLOAT,
			TameSentry.Look::pitch,
			ByteBufCodecs.BOOL,
			TameSentry.Look::on,
			TameSentry.Look::new
		);

		@Override
		public net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<TameSentry.Look> type() {
			return TYPE;
		}
	}

	public record Post(List<Vec3> way, boolean round, float yaw, Optional<BlockPos> home) {
		static final Codec<TameSentry.Post> CODEC = RecordCodecBuilder.create(
			i -> i.group(
					Vec3.CODEC.listOf().fieldOf("way").forGetter(TameSentry.Post::way),
					Codec.BOOL.fieldOf("round").forGetter(TameSentry.Post::round),
					Codec.FLOAT.fieldOf("yaw").forGetter(TameSentry.Post::yaw),
					BlockPos.CODEC.optionalFieldOf("home").forGetter(TameSentry.Post::home)
				)
				.apply(i, TameSentry.Post::new)
		);
	}
}
