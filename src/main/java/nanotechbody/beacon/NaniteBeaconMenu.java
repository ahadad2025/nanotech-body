package nanotechbody.beacon;

import java.util.ArrayList;
import java.util.List;
import nanotechbody.base.NaniteBeacons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A Nanite Beacon's screen (1.19.5), a container like a beacon's: a payment slot (an iron, gold, emerald, diamond or
 * netherite ingot) and a potion slot, the six powers and the custom effect to pick, and who it's for. Picking a power
 * (or Custom) and confirming spends the ingot there (and, for Custom, the potion), on the server (clickMenuButton).
 * The beacon's state comes to the game as numbers (DATA), read live from the world's data.
 */
public class NaniteBeaconMenu extends AbstractContainerMenu {
	public static final int PAY_SLOT = 0;
	public static final int POTION_SLOT = 1;
	private static final int INV_START = 2;
	private static final int INV_END = 29;
	private static final int USE_START = 29;
	private static final int USE_END = 38;
	/** The numbers sent: pyramid, powers paid for, who it's for, may you change it, 3 custom effects (id + 1, level). */
	public static final int DATA = 10;
	/** Buttons: 0-5 pay for that power, 6 set the custom effect, 10-12 who it's for. */
	public static final int BUTTON_CUSTOM = 6;
	public static final int BUTTON_AUDIENCE = 10;
	/** Where the slots are on the screen (the payment slot where a beacon's is). */
	public static final int PAY_X = 136;
	public static final int PAY_Y = 110;
	public static final int POTION_X = 171;
	public static final int POTION_Y = 77;

	private final Container beacon = new SimpleContainer(2) {
		@Override
		public boolean canPlaceItem(final int slot, final ItemStack stack) {
			return slot == PAY_SLOT ? stack.is(ItemTags.BEACON_PAYMENT_ITEMS) : BeaconPowers.isPotion(stack);
		}

		@Override
		public int getMaxStackSize() {
			return 1;
		}
	};
	private final ContainerData data;
	private final ContainerLevelAccess access;
	private final @Nullable BlockPos pos;

	/** On the game: what the server sends fills it in. */
	public NaniteBeaconMenu(final int id, final Inventory inventory) {
		this(id, inventory, new SimpleContainerData(DATA), ContainerLevelAccess.NULL, null);
	}

	public NaniteBeaconMenu(final int id, final Inventory inventory, final ContainerData data, final ContainerLevelAccess access, final @Nullable BlockPos pos) {
		super(NanoBeacon.MENU, id);
		checkContainerDataCount(data, DATA);
		this.data = data;
		this.access = access;
		this.pos = pos;
		this.addSlot(new Slot(this.beacon, PAY_SLOT, PAY_X, PAY_Y, Slot.Section.INPUT) {
			@Override
			public boolean mayPlace(final ItemStack stack) {
				return stack.is(ItemTags.BEACON_PAYMENT_ITEMS);
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		this.addSlot(new Slot(this.beacon, POTION_SLOT, POTION_X, POTION_Y, Slot.Section.INPUT) {
			@Override
			public boolean mayPlace(final ItemStack stack) {
				return BeaconPowers.isPotion(stack);
			}

			@Override
			public int getMaxStackSize() {
				return 1;
			}
		});
		this.addDataSlots(data);
		this.addStandardInventorySlots(inventory, 36, 137);
	}

	public @Nullable BlockPos pos() {
		return this.pos;
	}

	public int levels() {
		return this.data.get(0);
	}

	public int powers() {
		return this.data.get(1);
	}

	public boolean paid(final int power) {
		return (this.powers() & 1 << power) != 0;
	}

	public int audience() {
		return this.data.get(2);
	}

	public boolean mayChange() {
		return this.data.get(3) != 0;
	}

	/** The custom effect now on (each at its level), as sent. */
	public List<BeaconPowers.Custom> custom() {
		final List<BeaconPowers.Custom> out = new ArrayList<>();
		for (int i = 0; i < BeaconPowers.CUSTOM_EFFECTS; i++) {
			final int id = this.data.get(4 + i * 2);
			if (id > 0) {
				final Holder<MobEffect> effect = BuiltInRegistries.MOB_EFFECT.asHolderIdMap().byId(id - 1);
				if (effect != null) {
					out.add(new BeaconPowers.Custom(effect, this.data.get(5 + i * 2)));
				}
			}
		}
		return out;
	}

	public boolean hasPayment() {
		return !this.beacon.getItem(PAY_SLOT).isEmpty();
	}

	public ItemStack payment() {
		return this.beacon.getItem(PAY_SLOT);
	}

	public ItemStack potion() {
		return this.beacon.getItem(POTION_SLOT);
	}

	/** Spends the ingot in the payment slot. */
	public void spendPayment() {
		this.beacon.removeItem(PAY_SLOT, 1);
	}

	/** Takes the potion (a drinkable one leaves its bottle behind in the slot). */
	public void spendPotion() {
		final ItemStack potion = this.beacon.getItem(POTION_SLOT);
		this.beacon.setItem(POTION_SLOT, potion.is(net.minecraft.world.item.Items.POTION) ? new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE)
			: ItemStack.EMPTY);
	}

	public static int encode(final Holder<MobEffect> effect) {
		return BuiltInRegistries.MOB_EFFECT.asHolderIdMap().getId(effect) + 1;
	}

	@Override
	public boolean clickMenuButton(final Player player, final int button) {
		return player instanceof ServerPlayer server && NaniteBeacons.menuButton(this, server, button);
	}

	@Override
	public void removed(final Player player) {
		super.removed(player);
		if (!player.level().isClientSide()) {
			this.clearContainer(player, this.beacon);
		}
	}

	@Override
	public boolean stillValid(final Player player) {
		return stillValid(this.access, player, NanoBeacon.BLOCK);
	}

	@Override
	public void setData(final int id, final int value) {
		super.setData(id, value);
		this.broadcastChanges();
	}

	@Override
	public ItemStack quickMoveStack(final Player player, final int index) {
		ItemStack clicked = ItemStack.EMPTY;
		final Slot slot = this.slots.get(index);
		if (slot != null && slot.hasItem()) {
			final ItemStack stack = slot.getItem();
			clicked = stack.copy();
			final Slot pay = this.slots.get(PAY_SLOT);
			final Slot potion = this.slots.get(POTION_SLOT);
			if (index == PAY_SLOT || index == POTION_SLOT) {
				if (!this.moveItemStackTo(stack, INV_START, USE_END, true)) {
					return ItemStack.EMPTY;
				}
				slot.onQuickCraft(stack, clicked);
			} else if (!pay.hasItem() && pay.mayPlace(stack) && stack.getCount() == 1) {
				if (!this.moveItemStackTo(stack, PAY_SLOT, PAY_SLOT + 1, false)) {
					return ItemStack.EMPTY;
				}
			} else if (!potion.hasItem() && potion.mayPlace(stack) && stack.getCount() == 1) {
				if (!this.moveItemStackTo(stack, POTION_SLOT, POTION_SLOT + 1, false)) {
					return ItemStack.EMPTY;
				}
			} else if (index >= INV_START && index < INV_END) {
				if (!this.moveItemStackTo(stack, USE_START, USE_END, false)) {
					return ItemStack.EMPTY;
				}
			} else if (index >= USE_START && index < USE_END) {
				if (!this.moveItemStackTo(stack, INV_START, INV_END, false)) {
					return ItemStack.EMPTY;
				}
			} else if (!this.moveItemStackTo(stack, INV_START, USE_END, false)) {
				return ItemStack.EMPTY;
			}
			if (stack.isEmpty()) {
				slot.setByPlayer(ItemStack.EMPTY);
			} else {
				slot.setChanged();
			}
			if (stack.getCount() == clicked.getCount()) {
				return ItemStack.EMPTY;
			}
			slot.onTake(player, stack);
		}
		return clicked;
	}
}
