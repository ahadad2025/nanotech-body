package nanotechbody.form;

import nanotechbody.burnt.Burnt;
import nanotechbody.lost.Lost;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import org.jspecify.annotations.Nullable;

/**
 * The kinds of thing your nanites can take in (see Inside): one of each. A second of a kind swaps with the one inside.
 * Worn armor isn't here: it counts as taken in while you wear it, and stays where it is.
 */
public enum InsideKind {
	PICKAXE("pickaxe", "Pickaxe"),
	AXE("axe", "Axe"),
	SHOVEL("shovel", "Shovel"),
	HOE("hoe", "Hoe"),
	SHEARS("shears", "Shears"),
	SWORD("sword", "Sword"),
	MACE("mace", "Mace"),
	SPEAR("spear", "Spear"),
	TRIDENT("trident", "Trident"),
	BOW("bow", "Bow"),
	CROSSBOW("crossbow", "Crossbow"),
	SHIELD("shield", "Shield"),
	SHULKER_BOX("shulker_box", "Shulker box"),
	ELYTRA("elytra", "Elytra"),
	LIGHTNING_ROD("lightning_rod", "Lightning rod"),
	HEAT("heat", "Heat Coil"),
	ECHO("echo", "Stray Memory");

	public static final int COUNT = values().length;

	/** Its name when saved (and in the language files: inside.kind.<id>). */
	public final String id;
	/** Its name in English (the language files have the rest). */
	public final String english;

	InsideKind(final String id, final String english) {
		this.id = id;
		this.english = english;
	}

	public static @Nullable InsideKind byId(final String id) {
		for (InsideKind kind : values()) {
			if (kind.id.equals(id)) {
				return kind;
			}
		}
		return null;
	}

	public static InsideKind byOrdinal(final int ordinal) {
		final InsideKind[] all = values();
		return all[Math.floorMod(ordinal, all.length)];
	}

	/**
	 * Which kind this is (null: the nanites can't take it in). The first that fits wins, so a modded tool that's two
	 * kinds at once (a pickaxe that's also an axe, say) goes in as the first.
	 */
	public static @Nullable InsideKind of(final ItemStack stack) {
		if (stack.isEmpty()) {
			return null;
		}

		if (stack.is(ItemTags.PICKAXES)) {
			return PICKAXE;
		}

		if (stack.is(ItemTags.AXES)) {
			return AXE;
		}

		if (stack.is(ItemTags.SHOVELS)) {
			return SHOVEL;
		}

		if (stack.is(ItemTags.HOES)) {
			return HOE;
		}

		if (stack.is(Items.SHEARS) || stack.getItem() instanceof ShearsItem) {
			return SHEARS;
		}

		if (stack.is(ItemTags.SWORDS)) {
			return SWORD;
		}

		if (stack.is(Items.MACE) || stack.getItem() instanceof MaceItem) {
			return MACE;
		}

		if (stack.is(ItemTags.SPEARS)) {
			return SPEAR;
		}

		if (stack.is(Items.TRIDENT) || stack.getItem() instanceof TridentItem) {
			return TRIDENT;
		}

		if (stack.is(Items.BOW) || stack.getItem() instanceof BowItem) {
			return BOW;
		}

		if (stack.is(Items.CROSSBOW) || stack.getItem() instanceof CrossbowItem) {
			return CROSSBOW;
		}

		if (stack.is(Items.SHIELD) || stack.getItem() instanceof ShieldItem) {
			return SHIELD;
		}

		if (stack.is(ItemTags.SHULKER_BOXES) || Block.byItem(stack.getItem()) instanceof ShulkerBoxBlock) {
			return SHULKER_BOX;
		}

		if (!stack.is(Items.ELYTRA) && !stack.has(DataComponents.GLIDER)) {
			if (Block.byItem(stack.getItem()).defaultBlockState().is(BlockTags.LIGHTNING_RODS)) {
				return LIGHTNING_ROD;
			} else if (stack.is(Burnt.HEAT_COIL)) {
				return HEAT;
			} else {
				return stack.is(Lost.STRAY_MEMORY) ? ECHO : null;
			}
		} else {
			return ELYTRA;
		}
	}

	/** Is this the kind of thing that digs (the hand's tools)? */
	public boolean digs() {
		return this == PICKAXE || this == AXE || this == SHOVEL || this == HOE || this == SHEARS;
	}
}
