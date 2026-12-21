package nanotechbody.hive;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import nanotechbody.NanotechBody;
import nanotechbody.Txt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.Vec3;

/**
 * The Hive Vault's memory (1.29.0): who has earned it (beaten the Hive's swarm here: see HiveSwarm) and who has opened it.
 * It opens once for each player who has earned it, giving them their own share (the loot table vaults/hive).
 */
public class HiveVaultBlockEntity extends BlockEntity {
	public static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE,
		Identifier.fromNamespaceAndPath(NanotechBody.MOD_ID, "vaults/hive"));

	private final Set<UUID> earned = new HashSet<>();
	private final Set<UUID> opened = new HashSet<>();

	public HiveVaultBlockEntity(final BlockPos pos, final BlockState state) {
		super(HiveContent.HIVE_VAULT_ENTITY, pos, state);
	}

	/** This player beat the swarm here: the vault will open for them (once). */
	public void earn(final UUID player) {
		if (this.earned.add(player)) {
			this.setChanged();
		}
	}

	public boolean earned(final UUID player) {
		return this.earned.contains(player);
	}

	public boolean opened(final UUID player) {
		return this.opened.contains(player);
	}

	/** Someone uses it: it opens for them if they've earned it and haven't had theirs yet (otherwise it says why not). */
	public void use(final ServerLevel level, final ServerPlayer player) {
		final UUID id = player.getUUID();
		if (this.opened.contains(id)) {
			player.sendOverlayMessage(Txt.t("hive_vault.opened", "The Hive Vault has already opened for you"));
			level.playSound(null, this.worldPosition, SoundEvents.VAULT_INSERT_ITEM_FAIL, SoundSource.BLOCKS, 1.0F, 0.8F);
			return;
		}
		if (!this.earned.contains(id)) {
			player.sendOverlayMessage(Txt.t("hive_vault.locked", "The Hive Vault opens for those who beat The Unbound"));
			level.playSound(null, this.worldPosition, SoundEvents.VAULT_INSERT_ITEM_FAIL, SoundSource.BLOCKS, 1.0F, 1.0F);
			return;
		}
		this.opened.add(id);
		this.setChanged();
		final LootTable table = level.getServer().reloadableRegistries().getLootTable(LOOT);
		final Vec3 front = Vec3.atCenterOf(this.worldPosition).relative(
			this.getBlockState().getValue(HiveVaultBlock.FACING), 0.7);
		for (ItemStack stack : table.getRandomItems(new LootParams.Builder(level).create(LootContextParamSets.EMPTY))) {
			final ItemEntity item = new ItemEntity(level, front.x, front.y, front.z, stack);
			item.setDeltaMovement((player.getX() - front.x) * 0.06, 0.18, (player.getZ() - front.z) * 0.06);
			item.setPickUpDelay(10);
			level.addFreshEntity(item);
		}
		level.playSound(null, this.worldPosition, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1.0F, 0.9F);
		level.playSound(null, this.worldPosition, SoundEvents.VAULT_EJECT_ITEM, SoundSource.BLOCKS, 1.0F, 1.0F);
		level.sendParticles(net.minecraft.core.particles.ParticleTypes.GLOW, front.x, front.y, front.z, 16, 0.3, 0.3, 0.3, 0.02);
		HiveRules.vaultOpened(player);
	}

	@Override
	protected void saveAdditional(final ValueOutput output) {
		super.saveAdditional(output);
		output.store("Earned", UUIDUtil.CODEC_SET, this.earned);
		output.store("Opened", UUIDUtil.CODEC_SET, this.opened);
	}

	@Override
	protected void loadAdditional(final ValueInput input) {
		super.loadAdditional(input);
		this.earned.clear();
		this.opened.clear();
		input.read("Earned", UUIDUtil.CODEC_SET).ifPresent(this.earned::addAll);
		input.read("Opened", UUIDUtil.CODEC_SET).ifPresent(this.opened::addAll);
	}
}
