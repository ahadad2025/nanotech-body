package nanotechbody.base;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import nanotechbody.form.NanoAttachments;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Defending a village counts (design 31): at night, each hostile mob you kill within 48 blocks of a village's bell is a
 * defence of that village (not mobs from a spawner). Five in one night, or winning a raid there, and at dawn the bell
 * rings once on its own and the village remembers: for three days its villagers' trades are 10% cheaper for you (on top
 * of anything else), they turn to look at you as you pass, and the villager nearest the bell walks over with a gift
 * (once a week for each village).
 */
public final class VillageDefence {
	private VillageDefence() {
	}

	public static final int NEEDED = 5;
	public static final int REACH = 48;
	/** How long the game's Hero of the Village lasts when a raid is won (see Raid). */
	private static final int RAID_HERO_TICKS = 48000;
	private static final long DAY = 24000L;
	private static final long HERO_FOR = 3 * DAY;
	private static final long GIFT_EVERY = 7 * DAY;
	/** How long a thank-you waits for the villagers to be up and you to be near the village (dawn to noon). */
	private static final long GIFT_WAIT = 6800L;
	/** How long a villager walks over with it before throwing it your way anyway. */
	private static final long GIFT_WALK = 600L;
	/** When dawn comes (the sky starts to lighten), in ticks of the day. */
	private static final long DAWN = 23200L;

	/** A village that remembers you, until this game time. */
	public record Hero(GlobalPos bell, long until) {
		public static final Codec<Hero> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			GlobalPos.CODEC.fieldOf("bell").forGetter(Hero::bell),
			Codec.LONG.fieldOf("until").forGetter(Hero::until)
		).apply(instance, Hero::new));
	}

	/** When a village last gave a gift. */
	public record Gift(GlobalPos bell, long at) {
		public static final Codec<Gift> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			GlobalPos.CODEC.fieldOf("bell").forGetter(Gift::bell),
			Codec.LONG.fieldOf("at").forGetter(Gift::at)
		).apply(instance, Gift::new));
	}

	/** Kept with the overworld: who's remembered where, and when each village last gave a gift. */
	public record Memory(Map<UUID, List<Hero>> heroes, List<Gift> gifts) {
		public static final Memory EMPTY = new Memory(Map.of(), List.of());
		public static final Codec<Memory> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.unboundedMap(UUIDUtil.STRING_CODEC, Hero.CODEC.listOf()).optionalFieldOf("heroes", Map.of()).forGetter(Memory::heroes),
			Gift.CODEC.listOf().optionalFieldOf("gifts", List.of()).forGetter(Memory::gifts)
		).apply(instance, Memory::new));
	}

	/** Tonight's defences: player -> bell -> how many. */
	private static final Map<UUID, Map<GlobalPos, Integer>> TONIGHT = new HashMap<>();
	private static final Map<UUID, List<Hero>> HEROES = new HashMap<>();
	private static final Map<GlobalPos, Long> GIFTS = new HashMap<>();
	private static final List<Walk> WALKS = new ArrayList<>();
	/** How many dawns the overworld's clock has passed (sleeping through the night still passes one). */
	private static long lastDawn = Long.MIN_VALUE;
	private static boolean loaded;

	/** A villager on its way over with a gift. */
	/**
	 * A thank-you on its way: until a villager is chosen (villager null: the first awake grown-up nearest the bell, once
	 * you're near the village), then that villager walking over to you with it. Gone at its deadline.
	 */
	private record Walk(@org.jspecify.annotations.Nullable UUID villager, UUID player, GlobalPos bell, ItemStack gift, long until) {
	}

	static void init() {
		ServerLivingEntityEvents.AFTER_DEATH.register(VillageDefence::killed);
		ServerTickEvents.END_SERVER_TICK.register(VillageDefence::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			TONIGHT.clear();
			HEROES.clear();
			GIFTS.clear();
			WALKS.clear();
			lastDawn = Long.MIN_VALUE;
			loaded = false;
		});
	}

	private static void load(final MinecraftServer server) {
		if (loaded) {
			return;
		}
		loaded = true;
		final Memory memory = server.overworld().getAttached(NanoAttachments.VILLAGE_MEMORY);
		if (memory != null) {
			memory.heroes().forEach((player, list) -> HEROES.put(player, new ArrayList<>(list)));
			for (Gift gift : memory.gifts()) {
				GIFTS.put(gift.bell(), gift.at());
			}
		}
	}

	private static void save(final MinecraftServer server) {
		final Map<UUID, List<Hero>> heroes = new HashMap<>();
		HEROES.forEach((player, list) -> {
			if (!list.isEmpty()) {
				heroes.put(player, List.copyOf(list));
			}
		});
		final List<Gift> gifts = new ArrayList<>();
		GIFTS.forEach((bell, at) -> gifts.add(new Gift(bell, at)));
		server.overworld().setAttached(NanoAttachments.VILLAGE_MEMORY, new Memory(heroes, gifts));
	}

	/** The village bell within reach of this spot, if any. */
	static Optional<BlockPos> bellNear(final ServerLevel level, final BlockPos pos) {
		return level.getPoiManager().findClosest(type -> type.is(PoiTypes.MEETING), pos, REACH, PoiManager.Occupancy.ANY);
	}

	private static void killed(final LivingEntity dead, final DamageSource source) {
		if (!(source.getEntity() instanceof ServerPlayer player) || !(dead instanceof Enemy) || !(dead.level() instanceof ServerLevel level)
			|| dead.entityTags().contains(DomeGuard.FROM_SPAWNER) || !level.isDarkOutside()) {
			return;
		}
		bellNear(level, dead.blockPosition()).ifPresent(bell -> {
			final GlobalPos at = GlobalPos.of(level.dimension(), bell);
			final int now = TONIGHT.computeIfAbsent(player.getUUID(), k -> new HashMap<>()).merge(at, 1, Integer::sum);
			if (now == NEEDED) {
				player.sendOverlayMessage(Txt.t("village.defended", "You've kept this village safe tonight: it'll remember at dawn")
					.withStyle(ChatFormatting.GOLD));
			} else if (now < NEEDED) {
				// (how it teaches itself: the first kill near a bell at night already says what it's for)
				player.sendOverlayMessage(Txt.t("village.counting", "Defending this village tonight: %s of %s", now, NEEDED)
					.withStyle(ChatFormatting.YELLOW));
			}
		});
	}

	private static void tick(final MinecraftServer server) {
		load(server);
		final long dawns = Math.floorDiv(server.overworld().getDefaultClockTime() - DAWN, DAY);
		if (lastDawn != Long.MIN_VALUE && dawns > lastDawn) {
			dawn(server); // (a clock set back to earlier isn't a dawn)
		}
		lastDawn = dawns;
		if (server.getTickCount() % 20 == 0) {
			raidHeroes(server);
		}
		walks(server);
		if (server.getTickCount() % 4 == 0) {
			look(server);
		}
	}

	/**
	 * A raid won counts as a night's defence of that village: its heroes get the game's Hero of the Village right there,
	 * so whoever has just been given it (in the last 10 seconds) is credited to the bell nearest them.
	 */
	private static void raidHeroes(final MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			final net.minecraft.world.effect.MobEffectInstance hero = player.getEffect(MobEffects.HERO_OF_THE_VILLAGE);
			if (hero != null && !hero.isInfiniteDuration() && hero.getDuration() > RAID_HERO_TICKS - 200) {
				bellNear(player.level(), player.blockPosition()).ifPresent(bell ->
					TONIGHT.computeIfAbsent(player.getUUID(), k -> new HashMap<>()).merge(GlobalPos.of(player.level().dimension(), bell), NEEDED, Math::max));
			}
		}
	}

	/** Dawn: each village defended enough last night (or where a raid was won) remembers who did it. */
	private static void dawn(final MinecraftServer server) {
		final long now = server.overworld().getGameTime();
		boolean changed = false;
		for (Map.Entry<UUID, Map<GlobalPos, Integer>> night : TONIGHT.entrySet()) {
			for (Map.Entry<GlobalPos, Integer> village : night.getValue().entrySet()) {
				if (village.getValue() >= NEEDED) {
					remember(server, night.getKey(), village.getKey(), now);
					changed = true;
				}
			}
		}
		TONIGHT.clear();
		// forget the ones whose three days are up
		for (List<Hero> list : HEROES.values()) {
			changed |= list.removeIf(hero -> hero.until() < now);
		}
		if (changed) {
			save(server);
		}
	}

	private static void remember(final MinecraftServer server, final UUID who, final GlobalPos bell, final long now) {
		final List<Hero> list = HEROES.computeIfAbsent(who, k -> new ArrayList<>());
		list.removeIf(hero -> hero.bell().equals(bell));
		list.add(new Hero(bell, now + HERO_FOR));
		final ServerLevel level = server.getLevel(bell.dimension());
		final ServerPlayer player = server.getPlayerList().getPlayer(who);
		if (level == null) {
			return;
		}
		if (level.isLoaded(bell.pos()) && level.getBlockState(bell.pos()).getBlock() instanceof BellBlock ring) {
			ring.attemptToRing(null, level, bell.pos(), null);
		}
		if (player != null) {
			player.sendSystemMessage(Txt.t("village.remembers", "The village remembers: its trades are 10%% cheaper for you for 3 days")
				.withStyle(ChatFormatting.GOLD));
			nanotechbody.server.Advance.challenge(player, "night_watch");
		}
		NanotechBody.LOG.info("[nanotech] a village at {} remembers {}", bell.pos().toShortString(), player == null ? who : player.getName().getString());
		// a gift, once a week for each village: brought over once the villagers are up and you're near (until noon)
		final Long last = GIFTS.get(bell);
		if ((last == null || now - last >= GIFT_EVERY) && WALKS.stream().noneMatch(walk -> walk.bell().equals(bell))) {
			GIFTS.put(bell, now);
			WALKS.add(new Walk(null, who, bell, ItemStack.EMPTY, now + GIFT_WAIT));
		}
	}

	/** Bread, a few emeralds, or one of the things it trades. */
	private static ItemStack gift(final ServerLevel level, final Villager villager) {
		final int pick = level.getRandom().nextInt(3);
		if (pick == 2 && !villager.getOffers().isEmpty()) {
			final MerchantOffer offer = villager.getOffers().get(level.getRandom().nextInt(villager.getOffers().size()));
			return offer.getResult().copy();
		}
		return pick == 1 ? new ItemStack(Items.EMERALD, 2 + level.getRandom().nextInt(3)) : new ItemStack(Items.BREAD, 3);
	}

	private static void walks(final MinecraftServer server) {
		if (WALKS.isEmpty()) {
			return;
		}
		final long now = server.overworld().getGameTime();
		for (int i = WALKS.size() - 1; i >= 0; i--) {
			final Walk walk = WALKS.get(i);
			final ServerPlayer player = server.getPlayerList().getPlayer(walk.player());
			final ServerLevel level = server.getLevel(walk.bell().dimension());
			if (now > walk.until() || level == null) {
				WALKS.remove(i);
				if (walk.villager() == null) {
					GIFTS.remove(walk.bell()); // (never brought: the next time can)
				}
				continue;
			}
			if (player == null || player.level() != level) {
				continue;
			}
			if (walk.villager() == null) {
				// waiting: you near the village, and a villager up and about (not a child, not asleep)
				if (now % 20 != 0 || player.distanceToSqr(Vec3.atCenterOf(walk.bell().pos())) > REACH * REACH) {
					continue;
				}
				final BlockPos bell = walk.bell().pos();
				final Villager giver = level.getEntitiesOfClass(Villager.class, new AABB(bell).inflate(32.0), v -> !v.isBaby() && !v.isSleeping()
					&& v.getTradingPlayer() == null).stream()
					.min(java.util.Comparator.comparingDouble(v -> v.distanceToSqr(bell.getX() + 0.5, bell.getY(), bell.getZ() + 0.5)))
					.orElse(null);
				if (giver != null) {
					WALKS.set(i, new Walk(giver.getUUID(), walk.player(), walk.bell(), gift(level, giver), now + GIFT_WALK));
				}
				continue;
			}
			final net.minecraft.world.entity.Entity found = level.getEntity(walk.villager());
			if (!(found instanceof Villager villager) || !villager.isAlive()) {
				WALKS.set(i, new Walk(null, walk.player(), walk.bell(), ItemStack.EMPTY, now + GIFT_WAIT)); // another one brings it
				continue;
			}
			if (villager.distanceTo(player) < 2.8F || now >= walk.until() - 1) {
				net.minecraft.world.entity.ai.behavior.BehaviorUtils.throwItem(villager, walk.gift(), player.position().add(0.0, 1.0, 0.0));
				villager.playSound(SoundEvents.VILLAGER_YES, 1.0F, 1.0F);
				WALKS.remove(i);
			} else if (now % 10 == 0) {
				// (through its own brain: told to walk over, it keeps at it instead of wandering off to its work)
				net.minecraft.world.entity.ai.behavior.BehaviorUtils.setWalkAndLookTargetMemories(villager, player, 0.55F, 2);
			}
		}
	}

	/** The villages that remember you: their villagers look at you as you pass. */
	private static void look(final MinecraftServer server) {
		if (HEROES.isEmpty()) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			final List<Hero> list = HEROES.get(player.getUUID());
			if (list == null || list.isEmpty()) {
				continue;
			}
			for (Villager villager : player.level().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(8.0))) {
				if (!villager.isSleeping() && villager.getTradingPlayer() == null && remembers(villager, player)) {
					villager.getLookControl().setLookAt(player, 30.0F, 30.0F);
				}
			}
		}
	}

	/** Does this villager's village remember this player (a bell within reach that they defended, three days)? */
	public static boolean remembers(final Villager villager, final net.minecraft.world.entity.player.Player player) {
		final List<Hero> list = HEROES.get(player.getUUID());
		if (list == null || list.isEmpty() || !(villager.level() instanceof ServerLevel level)) {
			return false;
		}
		final long now = level.getGameTime();
		for (Hero hero : list) {
			if (hero.until() >= now && hero.bell().dimension() == level.dimension()
				&& hero.bell().pos().closerToCenterThan(villager.position(), REACH)) {
				return true;
			}
		}
		return false;
	}

	/** Trades 10% cheaper (at least 1) for a player the village remembers (see mixin.VillageDiscountMixin). */
	public static void discount(final Villager villager, final net.minecraft.world.entity.player.Player player) {
		if (!remembers(villager, player)) {
			return;
		}
		for (MerchantOffer offer : villager.getOffers()) {
			offer.addToSpecialPriceDiff(-Math.max(1, Mth.floor(offer.getBaseCostA().getCount() * 0.1)));
		}
	}

	/** For tests: count a night's defences straight away. */
	public static void defendedForTest(final ServerPlayer player, final BlockPos bell, final int count) {
		TONIGHT.computeIfAbsent(player.getUUID(), k -> new HashMap<>()).merge(GlobalPos.of(player.level().dimension(), bell), count, Integer::sum);
	}

	public static void dawnForTest(final MinecraftServer server) {
		load(server);
		dawn(server);
	}
}
