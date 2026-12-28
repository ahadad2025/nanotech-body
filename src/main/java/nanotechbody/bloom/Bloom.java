package nanotechbody.bloom;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import nanotechbody.NanotechBody;
import nanotechbody.bloom.GlimmerJarBlock.Color;
import nanotechbody.hive.Hive;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.FoodOnAStickItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SolidBucketItem;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockBehaviour.OffsetType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * The Nanite Bloom (1.19.5): a rare biome where nanites that got loose long ago rebuild the land in cubes. Its blocks
 * (Bloom Moss, Lattice, Glimleaf, the Lattice Seedling, the Cube Bloom, the Glimmer Jar, the Bloom Core), the shapes it
 * grows (lattice trees, floating cube clusters, lattice spires, the moss over its ground), and where it goes in the
 * world (see the mixin BloomBiomeMixin). Its life is in BloomMobs; its ruin, the Bloom Heart, in BloomHeartStructure.
 */
public final class Bloom {
	private Bloom() {
	}

	public static final ResourceKey<Biome> BIOME = BloomKeys.BIOME;
	/** The nanites' colors, for the leaves' falling motes. */
	public static final int CYAN = 0x5CF2E8;

	/** (Blocks.leavesProperties, which 26.3 keeps to itself.) */
	private static BlockBehaviour.Properties leaves(final SoundType sound) {
		return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).strength(0.2F).randomTicks().sound(sound).noOcclusion()
			.isValidSpawn((state, level, pos, type) -> type == net.minecraft.world.entity.EntityTypes.OCELOT || type == net.minecraft.world.entity.EntityTypes.PARROT)
			.isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos, box) -> false).ignitedByLava().pushReaction(PushReaction.POPPED)
			.isRedstoneConductor((state, level, pos) -> false);
	}

	/** (Blocks.flowerPotProperties, which 26.3 keeps to itself.) */
	private static BlockBehaviour.Properties pot() {
		return BlockBehaviour.Properties.of().instabreak().noOcclusion().pushReaction(PushReaction.POPPED);
	}

	private static Identifier id(final String name) {
		return Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, name);
	}

	private static Block block(final String name, final Function<BlockBehaviour.Properties, Block> make, final BlockBehaviour.Properties properties) {
		final ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, make.apply(properties.setId(key)));
	}

	/** (1.26.0) Shard Glass's (and its pane's) properties: the game's glass, violet and glowing softly. */
	private static BlockBehaviour.Properties glass() {
		return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).instrument(net.minecraft.world.level.block.state.properties.NoteBlockInstrument.HAT)
			.strength(0.3F).sound(SoundType.GLASS).lightLevel(state -> 6).noOcclusion().isValidSpawn((state, level, pos, type) -> false)
			.isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos, box) -> false);
	}

	private static Item poolBucket() {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("nanite_pool_bucket"));
		return Registry.register(BuiltInRegistries.ITEM, key, new net.minecraft.world.item.SolidBucketItem(NANITE_POOL,
			net.minecraft.sounds.SoundEvents.BUCKET_EMPTY_POWDER_SNOW, new Item.Properties().setId(key).stacksTo(1)));
	}

	private static Item musicDisc(final ResourceKey<net.minecraft.world.item.JukeboxSong> song) {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("music_disc_" + song.identifier().getPath()));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1).rarity(Rarity.UNCOMMON)
			.jukeboxPlayable(song)));
	}

	private static Item cubeCacheItem() {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(CUBE_CACHE));
		return Registry.register(BuiltInRegistries.ITEM, key, new CubeCacheItem(CUBE_CACHE, new Item.Properties().setId(key).useBlockDescriptionPrefix()));
	}

	private static Item cubeBloomOnAStick() {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("cube_bloom_on_a_stick"));
		return Registry.register(BuiltInRegistries.ITEM, key, new net.minecraft.world.item.FoodOnAStickItem<>(BloomMobs.BLOOMBACK, 7,
			new Item.Properties().setId(key).durability(25)));
	}

	private static Item shardArrowItem() {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("shard_arrow"));
		return Registry.register(BuiltInRegistries.ITEM, key, new ShardArrowItem(new Item.Properties().setId(key).rarity(Rarity.UNCOMMON)));
	}

	private static net.minecraft.world.entity.EntityType<ShardArrow> shardArrowEntity() {
		final ResourceKey<net.minecraft.world.entity.EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, id("shard_arrow"));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, net.minecraft.world.entity.EntityType.Builder.<ShardArrow>of(ShardArrow::new,
			net.minecraft.world.entity.MobCategory.MISC).sized(0.5F, 0.5F).eyeHeight(0.13F).clientTrackingRange(4).updateInterval(20).build(key));
	}

	/** (1.25.0) An item that isn't a block. */
	private static Item swarmHeart() {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id("swarm_heart"));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).rarity(Rarity.EPIC).fireResistant()));
	}

	private static Item plainItem(final String name, final Rarity rarity) {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).rarity(rarity)));
	}

	private static Item item(final Block block, final Rarity rarity) {
		final ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(block));
		return Registry.register(BuiltInRegistries.ITEM, key, new BlockItem(block, new Item.Properties().setId(key).useBlockDescriptionPrefix().rarity(rarity)));
	}

	private static Item tipItem(final Block block, final Rarity rarity, final String tip, final String... english) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, BuiltInRegistries.BLOCK.getKey(block));
		return Registry.register(
			BuiltInRegistries.ITEM,
			key,
			new TipItem(block, new net.minecraft.world.item.Item.Properties().setId(key).useBlockDescriptionPrefix().rarity(rarity), tip, english)
		);
	}

	private static Block part(final String name, final Function<Properties, Block> made, final ToIntFunction<BlockState> light) {
		return block(
			name,
			made,
			Properties.of()
				.mapColor(MapColor.DIAMOND)
				.strength(0.8F)
				.sound(SoundType.GLASS)
				.lightLevel(light)
				.noOcclusion()
				.isValidSpawn((state, level, pos, type) -> false)
				.isRedstoneConductor((state, level, pos) -> false)
				.isSuffocating((state, level, pos) -> false)
				.isViewBlocking((state, level, pos, box) -> false)
		);
	}

	// ---------------------------------------------------------------- the shapes it grows

	public static final ResourceKey<Feature> LATTICE_TREE = ResourceKey.create(Registries.FEATURE, id("lattice_tree"));

	static {
		Registry.register(BuiltInRegistries.FEATURE_TYPE, id("lattice_tree"), LatticeTreeFeature.CODEC);
		Registry.register(BuiltInRegistries.FEATURE_TYPE, id("floating_cubes"), FloatingCubesFeature.CODEC);
		Registry.register(BuiltInRegistries.FEATURE_TYPE, id("lattice_spire"), LatticeSpireFeature.CODEC);
		Registry.register(BuiltInRegistries.FEATURE_TYPE, id("bloom_surface"), BloomSurfaceFeature.CODEC);
	}

	// ---------------------------------------------------------------- blocks

	/** Its ground: moss of tiny cubes, a few of them lit (dirt under it, as grass). */
	public static final Block BLOOM_MOSS = block("bloom_moss", Block::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.COLOR_CYAN).strength(0.6F).sound(SoundType.MOSS));

	/** A frame of cubes round a pane of glass, glowing softly: what its trees are made of. */
	public static final Block LATTICE = block("lattice", LatticeBlock::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.DIAMOND).strength(0.8F).sound(SoundType.GLASS).lightLevel(state -> state.getValue(LatticeBlock.CHARGED) ? 12 : 6)
		.noOcclusion()
		.isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos, box) -> false));
	public static final Block LATTICE_REPEATER = part("lattice_repeater", LatticePart.Repeater::new, state -> 6);
	public static final Block LATTICE_COMPARATOR = part("lattice_comparator", LatticePart.Comparator::new, state -> 6);
	public static final Block LATTICE_TORCH = part("lattice_torch", LatticePart.Torch::new, state -> state.getValue(LatticePart.Torch.LIT) ? 7 : 6);
	public static final Block LATTICE_OBSERVER = part("lattice_observer", LatticePart.Observer::new, state -> 6);
	public static final Block LATTICE_BULB = part("lattice_bulb", LatticePart.Bulb::new, LatticePart.Bulb::light);

	/** Its leaves: clusters of little glowing cubes, a mote now and then drifting down from them. */
	public static final Block GLIMLEAF = block("glimleaf", GlimleafBlock::new,
		leaves(SoundType.AZALEA_LEAVES).mapColor(MapColor.COLOR_CYAN).lightLevel(state -> 7));

	/** Grows into a lattice tree (see LatticeTreeFeature). */
	public static final Block LATTICE_SEEDLING = block("lattice_seedling",
		p -> new SaplingBlock(new TreeGrower("nanotechbody_lattice", WeightedList.<ResourceKey<Feature>>of(java.util.List.of(new Weighted<>(LATTICE_TREE, 1))),
			WeightedList.<ResourceKey<Feature>>of(), WeightedList.<ResourceKey<Feature>>of(), LATTICE_TREE), p),
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).noCollision().randomTicks().instabreak().sound(SoundType.GRASS)
			.lightLevel(state -> 3).pushReaction(PushReaction.POPPED));

	public static final Block POTTED_LATTICE_SEEDLING = block("potted_lattice_seedling", p -> new FlowerPotBlock(LATTICE_SEEDLING, p),
		pot().lightLevel(state -> 3));

	/** Its flower: a little cluster of cubes on a stem (in a stew: night vision). */
	public static final Block CUBE_BLOOM = block("cube_bloom", CubeBloomBlock::new,
		BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).noCollision().instabreak().sound(SoundType.GRASS)
			.lightLevel(state -> 4).offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.POPPED));

	public static final Block POTTED_CUBE_BLOOM = block("potted_cube_bloom", p -> new FlowerPotBlock(CUBE_BLOOM, p),
		pot().lightLevel(state -> 4));

	/** A glimmer in a jar: hangs or stands like a lantern; open it (an empty hand) to let it go. */
	public static final Block GLIMMER_JAR = block("glimmer_jar", GlimmerJarBlock::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.COLOR_CYAN).forceSolidOn().strength(0.6F).sound(SoundType.GLASS).lightLevel(state -> 12).noOcclusion()
		.pushReaction(PushReaction.POPPED));

	/** The heart of a bloom: makes the ground round it bloom (see BloomCoreBlock). */
	public static final Block BLOOM_CORE = block("bloom_core", BloomCoreBlock::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.DIAMOND).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(state -> 15)
		.randomTicks().noOcclusion());

	/** (1.25.0) Looks just like Bloom Moss, until something steps on it (see MossTrapBlock). */
	public static final Block MOSS_TRAP = block("moss_trap", MossTrapBlock::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.COLOR_CYAN).strength(0.6F).sound(SoundType.MOSS));
	public static final Block BURNT_SENTRY = block(
		"burnt_sentry",
		BurntSentryBlock::new,
		Properties.of()
			.mapColor(MapColor.COLOR_BLACK)
			.strength(1.0F, 6.0F)
			.sound(SoundType.LANTERN)
			.lightLevel(BurntSentryBlock::light)
			.noOcclusion()
			.isValidSpawn((state, level, pos, type) -> false)
			.isRedstoneConductor((state, level, pos) -> false)
			.isSuffocating((state, level, pos) -> false)
			.isViewBlocking((state, level, pos, box) -> false)
	);

	/** (1.25.0) Watches the way its lens faces; a redstone signal while it sees something (see SentryEyeBlock). */
	public static final Block SENTRY_EYE = block("sentry_eye", SentryEyeBlock::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.COLOR_GRAY).strength(3.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
		.lightLevel(state -> state.getValue(SentryEyeBlock.POWERED) ? 4 : 0));

	/** (1.26.0) A crate of nanite steel that tamed Tumblers call home (see CubeCacheBlock). */
	public static final Block CUBE_CACHE = block("cube_cache", CubeCacheBlock::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.COLOR_GRAY).strength(2.5F, 6.0F).sound(SoundType.METAL));
	public static final net.minecraft.world.level.block.entity.BlockEntityType<CubeCacheBlockEntity> CUBE_CACHE_ENTITY = Registry.register(
		BuiltInRegistries.BLOCK_ENTITY_TYPE, id("cube_cache"), new net.minecraft.world.level.block.entity.BlockEntityType<>(CubeCacheBlockEntity::new,
			java.util.Set.of(CUBE_CACHE)));

	/** (1.26.0) Violet glass made with a Shardling Crystal, glowing softly (see ShardGlassBlock), and its pane. */
	public static final Block SHARD_GLASS = block("shard_glass", ShardGlassBlock::new, glass());
	public static final Block SHARD_GLASS_PANE = block("shard_glass_pane", ShardGlassPaneBlock::new, glass());

	public static final Item BLOOM_MOSS_ITEM = item(BLOOM_MOSS, Rarity.COMMON);
	public static final Item MOSS_TRAP_ITEM = tipItem(
		MOSS_TRAP, Rarity.UNCOMMON, "moss_trap", "Looks like moss and bites what steps on it.", "Crouch to cross it; a redstone signal", "puts it to sleep."
	);
	/** (1.25.0) What a Lurker leaves: its jaw, teeth and all (a Moss Trap's makings). */
	public static final Item LURKER_JAW = plainItem("lurker_jaw", Rarity.COMMON);
	public static final Item SENTRY_EYE_ITEM = tipItem(
		SENTRY_EYE,
		Rarity.UNCOMMON,
		"sentry_eye",
		"A redstone signal while it sees something:",
		"the nearer, the stronger (8 blocks).",
		"Right-click it for what it looks for."
	);
	public static final Item BURNT_SENTRY_ITEM = tipItem(
		BURNT_SENTRY,
		Rarity.UNCOMMON,
		"burnt_sentry",
		"On Lattice with a redstone signal on it,",
		"it warms up and wakes after a while.",
		"It belongs to the first one it sees:",
		"right-click it, walk its round, right-click",
		"it again. It tells you who comes into its",
		"light, and meanwhile its Lattice has a signal."
	);
	/** (1.26.0) What a Shardling leaves now and then: a crystal of its shards (Shard Glass and Shard Arrows). */
	public static final Item SHARDLING_CRYSTAL = plainItem("shardling_crystal", Rarity.COMMON);
	public static final Item CUBE_CACHE_ITEM = cubeCacheItem();

	// ---------------------------------------------------------------- (1.28.0) the Deep Bloom

	/** Stone of the Deep Bloom: grey stone shot through with tiny glowing cubes (light 3). */
	public static final Block BLOOMSTONE = block("bloomstone", BloomstoneBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN)
		.instrument(net.minecraft.world.level.block.state.properties.NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(1.5F, 6.0F)
		.sound(SoundType.STONE).lightLevel(state -> 3));
	public static final Item BLOOMSTONE_ITEM = item(BLOOMSTONE, Rarity.COMMON);
	/** Glowing roots hanging from the Deep Bloom's ceilings (light 10). */
	public static final Block GLIMROOT = block("glimroot", GlimrootBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).replaceable()
		.noCollision().instabreak().sound(SoundType.HANGING_ROOTS).offsetType(BlockBehaviour.OffsetType.XZ).ignitedByLava()
		.pushReaction(PushReaction.POPPED).lightLevel(state -> 10));
	public static final Item GLIMROOT_ITEM = item(GLIMROOT, Rarity.COMMON);
	/** A Nanite Pool: loose glowing nanites in the floor, waded through (no item of its own: a Bucket of Nanites). */
	public static final Block NANITE_POOL = block("nanite_pool", NanitePoolBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN)
		.strength(0.25F).sound(SoundType.HONEY_BLOCK).noCollision().noOcclusion().lightLevel(state -> 8).pushReaction(PushReaction.POPPED)
		.speedFactor(NanitePoolBlock.WADE).jumpFactor(NanitePoolBlock.WADE_JUMP)
		.isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false)
		.isViewBlocking((state, level, pos, box) -> false));
	public static final Item NANITE_POOL_BUCKET = poolBucket();
	/** (1.28.0) Nightbloom, the Bloom's music disc: an original track, in one Bloom Heart chest in four. */
	public static final ResourceKey<net.minecraft.world.item.JukeboxSong> NIGHTBLOOM = ResourceKey.create(Registries.JUKEBOX_SONG, id("nightbloom"));
	public static final Item MUSIC_DISC_NIGHTBLOOM = musicDisc(NIGHTBLOOM);
	/** (1.32.1) Bloomback, an original track: a brush finds it now and then in a Bloomback's garden (see Bloomback). */
	public static final ResourceKey<net.minecraft.world.item.JukeboxSong> BLOOMBACK = ResourceKey.create(Registries.JUKEBOX_SONG, id("bloomback"));
	public static final Item MUSIC_DISC_BLOOMBACK = musicDisc(BLOOMBACK);
	/** (1.32.1) Daybloom, Nightbloom's daytime twin: in one Bloom Heart chest in five, as Nightbloom is. */
	public static final ResourceKey<net.minecraft.world.item.JukeboxSong> DAYBLOOM = ResourceKey.create(Registries.JUKEBOX_SONG, id("daybloom"));
	public static final Item MUSIC_DISC_DAYBLOOM = musicDisc(DAYBLOOM);
	/** (1.32.1) Deep Bloom, the song of the caves: in one of the Hive's chests in five. */
	public static final ResourceKey<net.minecraft.world.item.JukeboxSong> DEEP_BLOOM_SONG = ResourceKey.create(Registries.JUKEBOX_SONG, id("deep_bloom"));
	public static final Item MUSIC_DISC_DEEP_BLOOM = musicDisc(DEEP_BLOOM_SONG);
	/** (1.32.1) Overcharge, an original track, in the Hive's vault. */
	public static final ResourceKey<net.minecraft.world.item.JukeboxSong> OVERCHARGE = ResourceKey.create(Registries.JUKEBOX_SONG, id("overcharge"));
	public static final Item MUSIC_DISC_OVERCHARGE = musicDisc(OVERCHARGE);
	/** (1.26.0) Steers a saddled Bloomback, as a carrot on a stick steers a pig; right-click for a trot. */
	public static final Item CUBE_BLOOM_ON_A_STICK = cubeBloomOnAStick();
	public static final Item SHARD_GLASS_ITEM = item(SHARD_GLASS, Rarity.COMMON);
	public static final Item SHARD_GLASS_PANE_ITEM = item(SHARD_GLASS_PANE, Rarity.COMMON);
	/** (1.26.0) Shard Arrows: they burst into five shards on whatever they hit (see ShardArrow). */
	public static final Item SHARD_ARROW = shardArrowItem();
	public static final net.minecraft.world.entity.EntityType<ShardArrow> SHARD_ARROW_ENTITY = shardArrowEntity();
	/** (1.25.0) What a Sentry leaves now and then: its lens (a Sentry Eye's makings). */
	public static final Item SENTRY_LENS = plainItem("sentry_lens", Rarity.COMMON);
	/**
	 * (1.29.0) The Swarm Heart: what the Hive's boss leaves every time it's beaten. Fed to your nanites (on the Upgrades
	 * page, or crouch + N holding it) it takes one upgrade from III to IV. Fire and lava don't burn it.
	 */
	public static final Item SWARM_HEART = swarmHeart();
	public static final Item LATTICE_ITEM = tipItem(
		LATTICE,
		Rarity.COMMON,
		"lattice",
		"Pieces that touch are one line: a redstone",
		"signal loses nothing on it, up and down too.",
		"Dye it, and it only joins its own color.",
		"A repeater, comparator, torch, observer or",
		"copper bulb goes inside it.",
		"With a signal on it, it opens blocks with",
		"Seed Nanites in them that it touches.",
		"With a signal on it, it also stands in for",
		"missing obsidian in a Nether portal."
	);
	public static final Item GLIMLEAF_ITEM = item(GLIMLEAF, Rarity.COMMON);
	public static final Item LATTICE_SEEDLING_ITEM = item(LATTICE_SEEDLING, Rarity.COMMON);
	public static final Item CUBE_BLOOM_ITEM = item(CUBE_BLOOM, Rarity.COMMON);
	public static final Item GLIMMER_JAR_ITEM = item(GLIMMER_JAR, Rarity.UNCOMMON);
	public static final Item BLOOM_CORE_ITEM = item(BLOOM_CORE, Rarity.RARE);

	public static void init() {
		// (the fields above register themselves when this class loads)
		// (26.3: a dispenser shoots Shard Arrows the way it shoots arrows)
		net.minecraft.world.level.block.DispenserBlock.registerProjectileBehavior(SHARD_ARROW);
		Storms.init();
		LatticeStrand.init();
		LatticeLines.init();
		TameSentry.init();
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(output -> {
			output.accept(LURKER_JAW);
			output.accept(SENTRY_LENS);
			output.accept(SHARDLING_CRYSTAL);
			output.accept(SWARM_HEART);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COLORED_BLOCKS).register(output -> {
			output.accept(SHARD_GLASS_ITEM);
			output.accept(SHARD_GLASS_PANE_ITEM);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.COMBAT).register(output -> output.accept(SHARD_ARROW));
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(output -> {
			output.accept(CUBE_BLOOM_ON_A_STICK);
			output.accept(NANITE_POOL_BUCKET);
			output.accept(MUSIC_DISC_NIGHTBLOOM);
			output.accept(MUSIC_DISC_DAYBLOOM);
			output.accept(MUSIC_DISC_BLOOMBACK);
			output.accept(MUSIC_DISC_DEEP_BLOOM);
			output.accept(MUSIC_DISC_OVERCHARGE);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.REDSTONE_BLOCKS).register(output -> {
			output.accept(SENTRY_EYE_ITEM);
			output.accept(BURNT_SENTRY_ITEM);
			output.accept(MOSS_TRAP_ITEM);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(output -> {
			output.accept(BLOOM_MOSS_ITEM);
			output.accept(LATTICE_ITEM);
			output.accept(GLIMLEAF_ITEM);
			output.accept(LATTICE_SEEDLING_ITEM);
			output.accept(CUBE_BLOOM_ITEM);
			output.accept(BLOOM_CORE_ITEM);
			output.accept(BLOOMSTONE_ITEM);
			output.accept(GLIMROOT_ITEM);
		});
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(output -> {
			output.accept(CUBE_CACHE_ITEM);
			output.accept(MOSS_TRAP_ITEM);
			output.accept(GLIMMER_JAR_ITEM);
			output.accept(GlimmerJarBlock.jar(GlimmerJarBlock.Color.GOLD));
			output.accept(GlimmerJarBlock.jar(GlimmerJarBlock.Color.ROSE));
		});
		BloomMobs.init();
		BloomHeart.init();
		nanotechbody.hive.Hive.init(); // (1.29.0)
	}

	/** (For the features: codecs for features without settings.) */
	static <F extends Feature> MapCodec<F> unit(final java.util.function.Supplier<F> make) {
		return MapCodec.unit(make);
	}
}
