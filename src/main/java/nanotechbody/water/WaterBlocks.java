package nanotechbody.water;

import nanotechbody.NanotechBody;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Solid water (see SolidWaterBlock): only ever set by your nanites, never picked up or crafted. */
public final class WaterBlocks {
	private WaterBlocks() {
	}

	public static final ResourceKey<Block> SOLID_WATER_KEY = ResourceKey.create(Registries.BLOCK,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "solid_water"));
	public static final Block SOLID_WATER = Registry.register(
		BuiltInRegistries.BLOCK, SOLID_WATER_KEY,
		new SolidWaterBlock(BlockBehaviour.Properties.of()
			.setId(SOLID_WATER_KEY)
			.strength(0.1F)
			.mapColor(MapColor.WATER)
			.noLootTable()
			.noOcclusion()
			.isValidSpawn((state, level, pos, type) -> false)
			.isRedstoneConductor((state, level, pos) -> false)
			.isSuffocating((state, level, pos) -> false)
			.isViewBlocking((state, level, pos, box) -> false)
			.sound(BlockSoundSets.SLIME_BLOCK)
			.pushReaction(PushReaction.POPPED))
	);

	public static void init() {
		HeldWater.init();
		WaterServer.init();
	}
}
