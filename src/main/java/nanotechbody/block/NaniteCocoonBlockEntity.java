package nanotechbody.block;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** What a Nanite Cocoon holds: whose it is, and their things (see server CocoonServer). */
public class NaniteCocoonBlockEntity extends BlockEntity {
	private @Nullable UUID owner;
	private String ownerName = "";
	private final List<ItemStack> items = new ArrayList<>();

	public NaniteCocoonBlockEntity(final BlockPos pos, final BlockState state) {
		super(NanoBlocks.NANITE_COCOON_ENTITY, pos, state);
	}

	public void fill(final UUID who, final String name, final List<ItemStack> things) {
		this.owner = who;
		this.ownerName = name;
		this.items.clear();
		for (ItemStack stack : things) {
			if (!stack.isEmpty()) {
				this.items.add(stack.copy());
			}
		}
		this.setChanged();
	}

	public @Nullable UUID owner() {
		return this.owner;
	}

	public String ownerName() {
		return this.ownerName;
	}

	/** Its things, taken out (it's empty after). */
	public List<ItemStack> takeAll() {
		final List<ItemStack> out = new ArrayList<>(this.items);
		this.items.clear();
		this.setChanged();
		return out;
	}

	/**
	 * Gone some other way than being opened (broken in creative, replaced by a command): what's in it drops where it was,
	 * and it's off its owner's list (their energy comes back).
	 */
	@Override
	public void preRemoveSideEffects(final BlockPos pos, final BlockState state) {
		if (this.level instanceof net.minecraft.server.level.ServerLevel server) {
			for (ItemStack stack : this.takeAll()) {
				net.minecraft.world.Containers.dropItemStack(server, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
			}
			nanotechbody.server.CocoonServer.forget(server, pos, this.owner);
		}
	}

	/** How many stacks it holds (for tests). */
	public int stacks() {
		return this.items.size();
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		if (this.owner != null) {
			output.store("owner", UUIDUtil.CODEC, this.owner);
		}
		output.putString("owner_name", this.ownerName);
		output.store("items", ItemStack.OPTIONAL_CODEC.listOf(), List.copyOf(this.items));
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
		this.ownerName = input.getStringOr("owner_name", "");
		this.items.clear();
		input.read("items", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(list -> list.stream().filter(stack -> !stack.isEmpty()).forEach(this.items::add));
	}
}
