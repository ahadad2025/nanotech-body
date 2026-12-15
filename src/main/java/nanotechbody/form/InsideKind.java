package nanotechbody.form;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
	/** 1.14.0: a lightning rod (any of its copper looks): in a storm it draws lightning to you, and grounds it. */
	LIGHTNING_ROD("lightning_rod", "Lightning rod");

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
		if (stack.is(Items.SHEARS) || stack.getItem() instanceof net.minecraft.world.item.ShearsItem) {
			return SHEARS;
		}
		if (stack.is(ItemTags.SWORDS)) {
			return SWORD;
		}
		if (stack.is(Items.MACE) || stack.getItem() instanceof net.minecraft.world.item.MaceItem) {
			return MACE;
		}
		if (stack.is(ItemTags.SPEARS)) {
			return SPEAR;
		}
		if (stack.is(Items.TRIDENT) || stack.getItem() instanceof net.minecraft.world.item.TridentItem) {
			return TRIDENT;
		}
		if (stack.is(Items.BOW) || stack.getItem() instanceof net.minecraft.world.item.BowItem) {
			return BOW;
		}
		if (stack.is(Items.CROSSBOW) || stack.getItem() instanceof net.minecraft.world.item.CrossbowItem) {
			return CROSSBOW;
		}
		if (stack.is(Items.SHIELD) || stack.getItem() instanceof net.minecraft.world.item.ShieldItem) {
			return SHIELD;
		}
		if (stack.is(ItemTags.SHULKER_BOXES)
			|| net.minecraft.world.level.block.Block.byItem(stack.getItem()) instanceof net.minecraft.world.level.block.ShulkerBoxBlock) {
			return SHULKER_BOX;
		}
		if (stack.is(Items.ELYTRA) || stack.has(net.minecraft.core.component.DataComponents.GLIDER)) {
			return ELYTRA;
		}
		if (net.minecraft.world.level.block.Block.byItem(stack.getItem()).defaultBlockState().is(net.minecraft.tags.BlockTags.LIGHTNING_RODS)) {
			return LIGHTNING_ROD;
		}
		return null;
	}

	/** Is this the kind of thing that digs (the hand's tools)? */
	public boolean digs() {
		return this == PICKAXE || this == AXE || this == SHOVEL || this == HOE || this == SHEARS;
	}
}
