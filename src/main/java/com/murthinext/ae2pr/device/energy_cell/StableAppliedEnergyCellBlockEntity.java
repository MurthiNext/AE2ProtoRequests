package com.murthinext.ae2pr.device.energy_cell;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IAEPowerStorage;
import appeng.api.networking.events.GridPowerStorageStateChanged;
import appeng.api.networking.events.GridPowerStorageStateChanged.PowerEventType;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.orientation.BlockOrientation;
import appeng.api.util.AECableType;
import appeng.blockentity.grid.AENetworkBlockEntity;
import appeng.blockentity.networking.EnergyCellBlockEntity;
import appeng.util.Platform;
import appeng.util.SettingsFrom;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

// 稳态应能元件方块实体：支持蓄电站 64× 托管、过载禁连普通电网与亚稳态快速流失
public class StableAppliedEnergyCellBlockEntity extends AENetworkBlockEntity implements IAEPowerStorage, IGridTickable {

    static final String TAG_POWER = "internalCurrentPower";
    static final String TAG_MAX_POWER = "internalMaxPower";
    private static final String TAG_PENDING = "neighborChangePending";
    private static final String TAG_STATION_MANAGED = "stationManaged";
    private static final String TAG_METASTABLE = "metastable";
    private static final String TAG_METASTABLE_INITIAL = "metastableInitialPower";

    private static final double EPS = 0.001;
    private static final double METASTABLE_LOSS_RATE = 0.001;
    private static final int METASTABLE_SYNC_INTERVAL = 4;

    private double storedPower;
    private boolean stationManaged;
    private boolean metastable;
    private double metastableInitialPower;
    private byte currentDisplayLevel;
    private boolean neighborChangePending;
    private int metastableSyncTicks;

    public StableAppliedEnergyCellBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STABLE_APPLIED_ENERGY_CELL.get(), pos, state);
        getMainNode()
                .setIdlePowerUsage(0)
                .addService(IAEPowerStorage.class, this)
                .addService(IGridTickable.class, this);
    }

    public static void serverTick(
            Level level, BlockPos pos, BlockState state, StableAppliedEnergyCellBlockEntity cell) {
        if (!cell.metastable || level.isClientSide) {
            return;
        }
        double base = cell.metastableInitialPower > EPS ? cell.metastableInitialPower : cell.storedPower;
        double loss = Math.max(EPS, base * METASTABLE_LOSS_RATE);
        cell.storedPower = Math.max(0.0, cell.storedPower - loss);
        cell.setChangedNoTicketUpdate();
        if (cell.storedPower <= EPS) {
            cell.storedPower = 0.0;
            cell.metastable = false;
            cell.metastableInitialPower = 0.0;
            cell.metastableSyncTicks = 0;
            cell.syncConnectivityAndVisuals();
            cell.updateStateForPowerLevel();
            return;
        }
        if (++cell.metastableSyncTicks >= METASTABLE_SYNC_INTERVAL) {
            cell.metastableSyncTicks = 0;
            cell.markForUpdate();
        }
    }

    public boolean isOverloaded() {
        return storedPower > StableAppliedEnergyCellBlock.STANDARD_CAPACITY + EPS;
    }

    public boolean isStationManaged() {
        return stationManaged;
    }

    public boolean isMetastable() {
        return metastable;
    }

    public boolean isFluidState() {
        return stationManaged || metastable;
    }

    public boolean isModelHidden() {
        return isFluidState();
    }

    public double getFluidFillRatio() {
        return Math.min(1.0, Math.max(0.0, storedPower / StableAppliedEnergyCellBlock.STATION_CAPACITY));
    }

    public void bindToStation() {
        boolean changed = !stationManaged || metastable;
        stationManaged = true;
        metastable = false;
        metastableInitialPower = 0.0;
        metastableSyncTicks = 0;
        if (changed) {
            syncConnectivityAndVisuals();
        }
    }

    public void releaseSafely() {
        boolean changed = stationManaged || metastable;
        stationManaged = false;
        metastable = false;
        metastableInitialPower = 0.0;
        metastableSyncTicks = 0;
        if (changed) {
            syncConnectivityAndVisuals();
            updateStateForPowerLevel();
        }
    }

    public void enterMetastable() {
        boolean nextMetastable = storedPower > EPS;
        boolean changed = stationManaged || metastable != nextMetastable;
        stationManaged = false;
        metastable = nextMetastable;
        metastableInitialPower = nextMetastable ? storedPower : 0.0;
        metastableSyncTicks = 0;
        if (changed) {
            syncConnectivityAndVisuals();
            if (!nextMetastable) {
                updateStateForPowerLevel();
            }
        }
    }

    public void detonate(boolean restoreBlockState) {
        storedPower = 0.0;
        stationManaged = false;
        metastable = false;
        metastableInitialPower = 0.0;
        metastableSyncTicks = 0;
        if (restoreBlockState) {
            syncConnectivityAndVisuals();
            updateStateForPowerLevel();
        } else {
            setChanged();
        }
    }

    public double stationCapacity() {
        return StableAppliedEnergyCellBlock.STATION_CAPACITY;
    }

    public double stationInject(double amount, boolean simulate) {
        if (amount <= 0.0) {
            return 0.0;
        }
        double capacity = StableAppliedEnergyCellBlock.STATION_CAPACITY;
        double available = Math.max(0.0, capacity - storedPower);
        double inserted = Math.min(amount, available);
        if (!simulate && inserted > 0.0) {
            storedPower = Math.min(capacity, storedPower + inserted);
            setChangedNoTicketUpdate();
        }
        return inserted;
    }

    public double stationExtract(double amount, boolean simulate) {
        if (amount <= 0.0 || storedPower <= 0.0) {
            return 0.0;
        }
        double extracted = Math.min(amount, storedPower);
        if (!simulate && extracted > 0.0) {
            storedPower = Math.max(0.0, storedPower - extracted);
            if (storedPower <= EPS) {
                storedPower = 0.0;
            }
            setChangedNoTicketUpdate();
        }
        return extracted;
    }

    private boolean canJoinStandaloneGrid() {
        return !stationManaged && !metastable && !isOverloaded();
    }

    private void syncConnectivityAndVisuals() {
        syncHiddenBlockState();
        onGridConnectableSidesChanged();
        setChanged();
        markForUpdate();
    }

    private void syncHiddenBlockState() {
        if (isRemoved() || level == null || level.isClientSide) {
            return;
        }
        BlockState state = level.getBlockState(worldPosition);
        boolean hidden = isModelHidden();
        if (state.hasProperty(StableAppliedEnergyCellBlock.HIDDEN)
                && state.getValue(StableAppliedEnergyCellBlock.HIDDEN) != hidden) {
            level.setBlock(
                    worldPosition, state.setValue(StableAppliedEnergyCellBlock.HIDDEN, hidden), Block.UPDATE_ALL);
        }
    }

    @Override
    public Set<Direction> getGridConnectableSides(BlockOrientation orientation) {
        return canJoinStandaloneGrid() ? EnumSet.allOf(Direction.class) : EnumSet.noneOf(Direction.class);
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return canJoinStandaloneGrid() ? AECableType.COVERED : AECableType.NONE;
    }

    @Override
    public InteractionResult disassembleWithWrench(
            Player player, Level level, BlockHitResult hitResult, ItemStack wrench) {
        if (isFluidState()) {
            return InteractionResult.FAIL;
        }
        return super.disassembleWithWrench(player, level, hitResult, wrench);
    }

    @Override
    public void onReady() {
        super.onReady();
        if (level != null) {
            int value = level.getBlockState(worldPosition).getValue(StableAppliedEnergyCellBlock.ENERGY_STORAGE);
            currentDisplayLevel = (byte) value;
            syncHiddenBlockState();
            onGridConnectableSidesChanged();
            updateStateForPowerLevel();
        }
    }

    private void updateStateForPowerLevel() {
        if (isRemoved() || level == null || level.isClientSide) {
            return;
        }
        double denom = StableAppliedEnergyCellBlock.STANDARD_CAPACITY;
        int storageLevel = EnergyCellBlockEntity.getStorageLevelFromFillFactor(storedPower / denom);
        if (currentDisplayLevel != storageLevel) {
            currentDisplayLevel = (byte) storageLevel;
            BlockState state = level.getBlockState(worldPosition);
            if (state.hasProperty(StableAppliedEnergyCellBlock.ENERGY_STORAGE)) {
                level.setBlockAndUpdate(
                        worldPosition, state.setValue(StableAppliedEnergyCellBlock.ENERGY_STORAGE, storageLevel));
            }
        }
    }

    private void setChangedNoTicketUpdate() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos pos = getBlockPos();
        ChunkAccess chunk = serverLevel.getChunkSource()
                .getChunk(
                        SectionPos.blockToSectionCoord(pos.getX()),
                        SectionPos.blockToSectionCoord(pos.getZ()),
                        ChunkStatus.FULL,
                        false);
        if (chunk != null) {
            chunk.setUnsaved(true);
        }
    }

    private void onStandaloneAmountChanged() {
        setChangedNoTicketUpdate();
        if (!neighborChangePending) {
            neighborChangePending = true;
            getMainNode().ifPresent((grid, node) -> grid.getTickManager().alertDevice(node));
        }
    }

    @Override
    public double injectAEPower(double amt, Actionable mode) {
        if (!canJoinStandaloneGrid() || amt <= 0.0) {
            return amt;
        }
        double max = StableAppliedEnergyCellBlock.STANDARD_CAPACITY;
        double space = Math.max(0.0, max - storedPower);
        double inserted = Math.min(amt, space);
        if (mode == Actionable.MODULATE && inserted > 0.0) {
            boolean wasEmpty = storedPower <= EPS;
            storedPower = Math.min(max, storedPower + inserted);
            if (wasEmpty) {
                emitPowerEvent(PowerEventType.PROVIDE_POWER);
            }
            onStandaloneAmountChanged();
        }
        return amt - inserted;
    }

    @Override
    public double extractAEPower(double amt, Actionable mode, PowerMultiplier pm) {
        return pm.divide(extractStandalone(pm.multiply(amt), mode));
    }

    private double extractStandalone(double amt, Actionable mode) {
        if (!canJoinStandaloneGrid() || amt <= 0.0 || storedPower <= 0.0) {
            return 0.0;
        }
        double extracted = Math.min(amt, storedPower);
        if (mode == Actionable.MODULATE && extracted > 0.0) {
            boolean wasFull = storedPower >= StableAppliedEnergyCellBlock.STANDARD_CAPACITY - EPS;
            storedPower = Math.max(0.0, storedPower - extracted);
            if (storedPower <= EPS) {
                storedPower = 0.0;
            }
            if (wasFull) {
                emitPowerEvent(PowerEventType.RECEIVE_POWER);
            }
            onStandaloneAmountChanged();
        }
        return extracted;
    }

    @Override
    public double getAEMaxPower() {
        return stationManaged || metastable
                ? StableAppliedEnergyCellBlock.STATION_CAPACITY
                : StableAppliedEnergyCellBlock.STANDARD_CAPACITY;
    }

    @Override
    public double getAECurrentPower() {
        return storedPower;
    }

    @Override
    public boolean isAEPublicPowerStorage() {
        return canJoinStandaloneGrid();
    }

    @Override
    public AccessRestriction getPowerFlow() {
        return canJoinStandaloneGrid() ? AccessRestriction.READ_WRITE : AccessRestriction.NO_ACCESS;
    }

    @Override
    public int getPriority() {
        return StableAppliedEnergyCellBlock.PRIORITY;
    }

    private void emitPowerEvent(PowerEventType type) {
        getMainNode().ifPresent(grid -> grid.postEvent(new GridPowerStorageStateChanged(this, type)));
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(1, 20, !neighborChangePending, true);
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        if (Platform.areBlockEntitiesTicking(getLevel(), getBlockPos())) {
            if (neighborChangePending) {
                neighborChangePending = false;
                setChanged();
                updateStateForPowerLevel();
            }
            return TickRateModulation.SLEEP;
        }
        return TickRateModulation.IDLE;
    }

    @Override
    public void saveAdditional(CompoundTag data) {
        super.saveAdditional(data);
        data.putDouble(TAG_POWER, storedPower);
        data.putBoolean(TAG_PENDING, neighborChangePending);
        if (stationManaged) {
            data.putBoolean(TAG_STATION_MANAGED, true);
        }
        if (metastable) {
            data.putBoolean(TAG_METASTABLE, true);
            data.putDouble(TAG_METASTABLE_INITIAL, metastableInitialPower);
        }
    }

    @Override
    public void loadTag(CompoundTag data) {
        super.loadTag(data);
        storedPower = Math.max(0.0, Math.min(StableAppliedEnergyCellBlock.STATION_CAPACITY, data.getDouble(TAG_POWER)));
        neighborChangePending = data.getBoolean(TAG_PENDING);
        stationManaged = data.getBoolean(TAG_STATION_MANAGED);
        metastable = data.getBoolean(TAG_METASTABLE);
        metastableInitialPower = metastable
                ? Math.max(data.getDouble(TAG_METASTABLE_INITIAL), storedPower)
                : 0.0;
    }

    @Override
    public void importSettings(SettingsFrom mode, CompoundTag input, @Nullable Player player) {
        super.importSettings(mode, input, player);
        if (mode == SettingsFrom.DISMANTLE_ITEM) {
            storedPower = Math.max(
                    0.0, Math.min(StableAppliedEnergyCellBlock.STATION_CAPACITY, input.getDouble(TAG_POWER)));
            onGridConnectableSidesChanged();
            updateStateForPowerLevel();
        }
    }

    @Override
    public void exportSettings(SettingsFrom from, CompoundTag data, @Nullable Player player) {
        super.exportSettings(from, data, player);
        if (from == SettingsFrom.DISMANTLE_ITEM && !isFluidState() && storedPower > EPS) {
            data.putDouble(TAG_POWER, storedPower);
            data.putDouble(TAG_MAX_POWER, StableAppliedEnergyCellBlock.STANDARD_CAPACITY);
        }
    }

    @Override
    protected void writeToStream(FriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeBoolean(stationManaged);
        data.writeBoolean(metastable);
        data.writeDouble(storedPower);
    }

    @Override
    protected boolean readFromStream(FriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        boolean prevHidden = isModelHidden();
        stationManaged = data.readBoolean();
        metastable = data.readBoolean();
        storedPower = data.readDouble();
        if (prevHidden != isModelHidden() && level != null && level.isClientSide) {
            requestModelDataUpdate();
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_ALL);
            return true;
        }
        return changed;
    }
}
