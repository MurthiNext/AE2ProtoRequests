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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class AECellBlockEntity extends AENetworkBlockEntity implements IAEPowerStorage, IGridTickable {

    private enum State {
        STANDALONE,
        STATION_MANAGED,
        METASTABLE;

        boolean isFluidState() {
            return this != STANDALONE;
        }

        static State byName(String name) {
            for (State value : values()) {
                if (value.name().equals(name)) {
                    return value;
                }
            }
            return STANDALONE;
        }
    }

    static final String TAG_POWER = "internalCurrentPower";
    static final String TAG_MAX_POWER = "internalMaxPower";
    private static final String TAG_PENDING = "neighborChangePending";
    private static final String TAG_STATE = "cellState";
    private static final String TAG_METASTABLE_INITIAL = "metastableInitialPower";
    private static final String TAG_METASTABLE_ORDER = "metastableOrder";

    private static final double EPS = 0.001;
    private static final double METASTABLE_LOSS_RATE = 0.001;
    private static final int METASTABLE_SYNC_INTERVAL = 4;

    private State state = State.STANDALONE;
    private double storedPower;
    private double metastableInitialPower;
    private int metastableOrder;
    private byte currentDisplayLevel;
    private boolean neighborChangePending;
    private boolean metastableSyncDirty;
    private long lastClusterTickTime = Long.MIN_VALUE;

    public AECellBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        getMainNode()
                .setIdlePowerUsage(0)
                .addService(IAEPowerStorage.class, this)
                .addService(IGridTickable.class, this);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AECellBlockEntity cell) {
        if (cell.state != State.METASTABLE || level.isClientSide) {
            return;
        }
        long gameTime = level.getGameTime();
        if (cell.lastClusterTickTime == gameTime) {
            return;
        }
        tickMetastableCluster(level, pos, gameTime);
    }

    static List<AECellBlockEntity> collectCluster(
            Level level, BlockPos origin, Predicate<AECellBlockEntity> predicate, int maxCells) {
        if (!(level.getBlockEntity(origin) instanceof AECellBlockEntity startCell) || !predicate.test(startCell)) {
            return List.of();
        }
        List<AECellBlockEntity> result = new ArrayList<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        BlockPos start = origin.immutable();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty() && result.size() < maxCells) {
            BlockPos current = queue.poll();
            if (!(level.getBlockEntity(current) instanceof AECellBlockEntity cell) || !predicate.test(cell)) {
                continue;
            }
            result.add(cell);
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (!visited.contains(next)
                        && level.isLoaded(next)
                        && level.getBlockEntity(next) instanceof AECellBlockEntity neighbor
                        && predicate.test(neighbor)) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }
        return result;
    }

    // 整簇每 tick 仅结算一次：按原结构逆序扣减电量，维持先进后出并在全簇耗尽时统一退出
    private static void tickMetastableCluster(Level level, BlockPos origin, long gameTime) {
        List<AECellBlockEntity> cluster =
                collectCluster(level, origin, AECellBlockEntity::isMetastable, AECellBlock.MAX_CLUSTER_CELLS);
        if (cluster.isEmpty()) {
            return;
        }
        double totalBefore = 0.0;
        double clusterInitial = 0.0;
        for (AECellBlockEntity member : cluster) {
            member.lastClusterTickTime = gameTime;
            totalBefore += member.storedPower;
            clusterInitial = Math.max(clusterInitial, member.metastableInitialPower);
        }
        if (totalBefore <= EPS) {
            releaseCluster(cluster);
            return;
        }
        cluster.sort(Comparator.comparingInt((AECellBlockEntity member) -> member.metastableOrder)
                .thenComparing(AECellBlockEntity::getBlockPos));
        double base = clusterInitial > EPS ? clusterInitial : totalBefore;
        double remaining = Math.max(EPS, base * METASTABLE_LOSS_RATE);
        List<AECellBlockEntity> emptied = new ArrayList<>();
        for (int i = cluster.size() - 1; i >= 0 && remaining > 0.0; i--) {
            AECellBlockEntity member = cluster.get(i);
            if (member.storedPower <= 0.0) {
                continue;
            }
            double take = Math.min(remaining, member.storedPower);
            member.storedPower = Math.max(0.0, member.storedPower - take);
            remaining -= take;
            if (member.storedPower <= EPS) {
                member.storedPower = 0.0;
                emptied.add(member);
            } else {
                member.metastableSyncDirty = true;
            }
            member.setChangedNoTicketUpdate();
        }
        double totalAfter = 0.0;
        for (AECellBlockEntity member : cluster) {
            totalAfter += member.storedPower;
        }
        if (totalAfter <= EPS) {
            releaseCluster(cluster);
            return;
        }
        for (AECellBlockEntity member : emptied) {
            member.metastableSyncDirty = false;
            member.markForUpdate();
        }
        if (gameTime % METASTABLE_SYNC_INTERVAL == 0) {
            for (AECellBlockEntity member : cluster) {
                if (member.metastableSyncDirty) {
                    member.metastableSyncDirty = false;
                    member.markForUpdate();
                }
            }
        }
    }

    private static void releaseCluster(List<AECellBlockEntity> cluster) {
        for (AECellBlockEntity member : cluster) {
            member.storedPower = 0.0;
            member.releaseSafely();
        }
    }

    public AECellTier tier() {
        return getBlockState().getBlock() instanceof AECellBlock block ? block.tier() : AECellTier.STABLE;
    }

    public boolean isOverloaded() {
        return storedPower > tier().standardCapacity() + EPS;
    }

    public boolean isStationManaged() {
        return state == State.STATION_MANAGED;
    }

    public boolean isMetastable() {
        return state == State.METASTABLE;
    }

    public boolean isFluidState() {
        return state.isFluidState();
    }

    public boolean isModelHidden() {
        return state.isFluidState();
    }

    public double getFluidFillRatio() {
        return Math.min(1.0, Math.max(0.0, storedPower / tier().stationCapacity()));
    }

    private void clearMetastableState() {
        metastableInitialPower = 0.0;
        metastableOrder = 0;
        metastableSyncDirty = false;
        lastClusterTickTime = Long.MIN_VALUE;
    }

    private boolean transitionTo(State next, boolean updatePowerDisplay) {
        boolean changed = state != next;
        state = next;
        if (next != State.METASTABLE) {
            clearMetastableState();
        }
        if (changed) {
            syncConnectivityAndVisuals();
            if (updatePowerDisplay) {
                updateStateForPowerLevel();
            }
        }
        return changed;
    }

    public void bindToStation() {
        transitionTo(State.STATION_MANAGED, false);
    }

    public void releaseSafely() {
        transitionTo(State.STANDALONE, true);
    }

    public void enterMetastable(int order, double clusterInitialPower) {
        double nextInitial = Math.max(0.0, clusterInitialPower);
        boolean stateChanged = state != State.METASTABLE;
        boolean metaChanged =
                metastableOrder != order || Math.abs(metastableInitialPower - nextInitial) > 1.0e-9;
        state = State.METASTABLE;
        metastableOrder = order;
        metastableInitialPower = nextInitial;
        metastableSyncDirty = false;
        lastClusterTickTime = (level != null && !level.isClientSide) ? level.getGameTime() : Long.MIN_VALUE;
        if (stateChanged) {
            syncConnectivityAndVisuals();
        } else if (metaChanged) {
            setChanged();
        }
    }

    public void detonate(boolean restoreBlockState) {
        storedPower = 0.0;
        if (!restoreBlockState) {
            state = State.STANDALONE;
            clearMetastableState();
            setChanged();
            return;
        }
        if (!transitionTo(State.STANDALONE, true)) {
            setChanged();
            updateStateForPowerLevel();
        }
    }

    public double stationCapacity() {
        return tier().stationCapacity();
    }

    public double stationInject(double amount, boolean simulate) {
        if (state != State.STATION_MANAGED || amount <= 0.0) {
            return 0.0;
        }
        double capacity = tier().stationCapacity();
        double available = Math.max(0.0, capacity - storedPower);
        double inserted = Math.min(amount, available);
        if (!simulate && inserted > 0.0) {
            storedPower = Math.min(capacity, storedPower + inserted);
            setChangedNoTicketUpdate();
        }
        return inserted;
    }

    public double stationExtract(double amount, boolean simulate) {
        if (state != State.STATION_MANAGED || amount <= 0.0 || storedPower <= 0.0) {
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
        return state == State.STANDALONE && !isOverloaded();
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
        if (state.hasProperty(AECellBlock.HIDDEN) && state.getValue(AECellBlock.HIDDEN) != hidden) {
            level.setBlock(worldPosition, state.setValue(AECellBlock.HIDDEN, hidden), Block.UPDATE_ALL);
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
            int value = level.getBlockState(worldPosition).getValue(AECellBlock.ENERGY_STORAGE);
            currentDisplayLevel = (byte) value;
            syncHiddenBlockState();
            onGridConnectableSidesChanged();
            if (state == State.STANDALONE) {
                updateStateForPowerLevel();
            }
        }
    }

    private void updateStateForPowerLevel() {
        if (isRemoved() || level == null || level.isClientSide) {
            return;
        }
        double denom = tier().standardCapacity();
        int storageLevel = EnergyCellBlockEntity.getStorageLevelFromFillFactor(storedPower / denom);
        if (currentDisplayLevel != storageLevel) {
            currentDisplayLevel = (byte) storageLevel;
            BlockState state = level.getBlockState(worldPosition);
            if (state.hasProperty(AECellBlock.ENERGY_STORAGE)) {
                level.setBlockAndUpdate(worldPosition, state.setValue(AECellBlock.ENERGY_STORAGE, storageLevel));
            }
        }
    }

    private void setChangedNoTicketUpdate() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        BlockPos pos = getBlockPos();
        ChunkAccess chunk = serverLevel
                .getChunkSource()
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
        double max = tier().standardCapacity();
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
            boolean wasFull = storedPower >= tier().standardCapacity() - EPS;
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
        return state.isFluidState() ? tier().stationCapacity() : tier().standardCapacity();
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
        return tier().priority();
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
        if (state != State.STANDALONE) {
            data.putString(TAG_STATE, state.name());
        }
        if (state == State.METASTABLE) {
            data.putDouble(TAG_METASTABLE_INITIAL, metastableInitialPower);
            data.putInt(TAG_METASTABLE_ORDER, metastableOrder);
        }
    }

    @Override
    public void loadTag(CompoundTag data) {
        super.loadTag(data);
        storedPower = Math.max(0.0, Math.min(tier().stationCapacity(), data.getDouble(TAG_POWER)));
        neighborChangePending = data.getBoolean(TAG_PENDING);
        state = data.contains(TAG_STATE, Tag.TAG_STRING)
                ? State.byName(data.getString(TAG_STATE))
                : State.STANDALONE;
        if (state == State.METASTABLE) {
            metastableInitialPower = Math.max(data.getDouble(TAG_METASTABLE_INITIAL), storedPower);
            metastableOrder = data.getInt(TAG_METASTABLE_ORDER);
        } else {
            clearMetastableState();
        }
    }

    @Override
    public void importSettings(SettingsFrom mode, CompoundTag input, @Nullable Player player) {
        super.importSettings(mode, input, player);
        if (mode == SettingsFrom.DISMANTLE_ITEM) {
            state = State.STANDALONE;
            clearMetastableState();
            storedPower = Math.max(0.0, Math.min(tier().stationCapacity(), input.getDouble(TAG_POWER)));
            onGridConnectableSidesChanged();
            updateStateForPowerLevel();
        }
    }

    @Override
    public void exportSettings(SettingsFrom from, CompoundTag data, @Nullable Player player) {
        super.exportSettings(from, data, player);
        if (from == SettingsFrom.DISMANTLE_ITEM && state == State.STANDALONE && storedPower > EPS) {
            data.putDouble(TAG_POWER, storedPower);
            data.putDouble(TAG_MAX_POWER, tier().standardCapacity());
        }
    }

    @Override
    protected void writeToStream(FriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeEnum(state);
        data.writeDouble(storedPower);
    }

    @Override
    protected boolean readFromStream(FriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        boolean prevHidden = isModelHidden();
        state = data.readEnum(State.class);
        storedPower = data.readDouble();
        if (prevHidden != isModelHidden() && level != null && level.isClientSide) {
            requestModelDataUpdate();
            BlockState blockState = getBlockState();
            level.sendBlockUpdated(worldPosition, blockState, blockState, Block.UPDATE_ALL);
            return true;
        }
        return changed;
    }
}
