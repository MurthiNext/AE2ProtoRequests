package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.IGrid;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.energy.IAEPowerStorage;
import appeng.api.networking.events.GridPowerStorageStateChanged;
import appeng.api.networking.events.GridPowerStorageStateChanged.PowerEventType;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.port.ChannelRequest;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import com.murthinext.ae2pr.api.multiblock.StructureResult;
import com.murthinext.ae2pr.device.energy_cell.AECellBlockEntity;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

final class Controller extends AbstractMultiblockControllerBlockEntity implements IAEPowerStorage {

    static final int HISTORY_SECONDS = 60;
    static final int VANISH_DURATION_TICKS = 20;

    private static final double EPS = 0.001;
    private static final double MIN_POWER_OP = 1.0e-6;
    private static final int PRIORITY = 32_000;
    private static final int RECALC_INTERVAL = 20;
    private static final int VISUAL_SYNC_INTERVAL = 4;
    private static final double VISUAL_SYNC_DELTA = 0.002;

    private static final String TAG_MANAGED_CELLS = "managedCells";
    private static final String TAG_MANAGED_ACTIVE = "managedActive";
    private static final String TAG_STORED_POWER = "stationStoredPower";
    private static final String TAG_MAX_POWER = "stationMaxPower";
    private static final String TAG_CELL_COUNT = "stationCellCount";
    private static final String TAG_REPEAT_SLICES = "stationRepeatSlices";
    private static final String TAG_VANISH_EPOCH = "vanishEpoch";

    private final List<BlockPos> currentCells = new ArrayList<>();
    private List<BlockPos> managedCells = List.of();
    private boolean managedActive;

    private double cachedStoredPower;
    private double cachedMaxPower;
    private int cachedCellCount;
    private int syncedRepeatSlices;
    private int vanishEpoch;

    // 近 60 秒 I/O 波峰（单位 AE/t）
    private final double[] inputPeaks = new double[HISTORY_SECONDS];
    private final double[] outputPeaks = new double[HISTORY_SECONDS];
    private int historyHead;
    private double currentSecPeakIn;
    private double currentSecPeakOut;
    private double tickIn;
    private double tickOut;
    private int secondTickCounter;

    private int recalcCounter;
    private int visualSyncCooldown;
    private double lastSyncedFillRatio = -1.0;

    private enum GridRole {
        PROVIDER,
        REQUESTER
    }

    private final EnumSet<GridRole> evictedRoles = EnumSet.noneOf(GridRole.class);
    private final EnumSet<GridRole> availableRoles = EnumSet.noneOf(GridRole.class);

    // 仅客户端渲染状态
    private boolean clientSyncedOnce;
    private int lastClientVanishEpoch;
    private long vanishStartGameTime = Long.MIN_VALUE;
    private float renderedFillRatio = -1.0F;

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    protected ChannelRequest createChannelRequest() {
        return new ChannelRequest(this, 1, new ChannelRequest.Services() {
            @Override
            public void register(IManagedGridNode node) {
                node.addService(IAEPowerStorage.class, Controller.this);
            }

            @Override
            public void refresh(IManagedGridNode node) {
                notifyGridPowerState(node);
            }
        });
    }

    @Override
    protected List<MultiblockRecipe> recipes() {
        return List.of();
    }

    @Override
    protected boolean usesRecipeEnergy() {
        return false;
    }

    @Override
    protected boolean shouldShowRunning(boolean formed) {
        return formed && !isWorkPaused() && isNetworkConnected() && cachedStoredPower > EPS;
    }

    @Override
    protected boolean shouldShowPaused(boolean formed) {
        return formed && (isWorkPaused() || !isNetworkConnected());
    }

    @Override
    protected void onPartsCleared() {
        currentCells.clear();
    }

    @Override
    protected void collectExtraPart(BlockPos pos, @Nullable BlockEntity blockEntity) {
        if (blockEntity instanceof AECellBlockEntity) {
            currentCells.add(pos.immutable());
        }
    }

    @Override
    protected void onPartsRefreshed(StructureResult result, boolean wasFormed) {
        if (level == null || level.isClientSide) {
            return;
        }
        if (result.formed()) {
            Set<BlockPos> nextSet = new HashSet<>(currentCells);
            if (managedActive) {
                List<BlockPos> removed = new ArrayList<>();
                for (BlockPos pos : managedCells) {
                    if (!nextSet.contains(pos)) {
                        removed.add(pos);
                    }
                }
                if (!removed.isEmpty()) {
                    releaseCells(removed);
                }
            }
            managedCells = List.copyOf(currentCells);
            managedActive = true;
            boolean recoveredFromMetastable = false;
            for (BlockPos pos : managedCells) {
                AECellBlockEntity cell = getCell(pos);
                if (cell != null) {
                    if (cell.isMetastable()) {
                        recoveredFromMetastable = true;
                    }
                    cell.bindToStation();
                }
            }
            syncedRepeatSlices = Math.max(AppliedEnergyBatteryStation.MIN_REPEAT_SLICES, repeatSlices());
            if (!wasFormed && !recoveredFromMetastable) {
                vanishEpoch++;
            }
            recalculateTotals();
            lastSyncedFillRatio = getFillRatio();
            refreshPowerService();
            markStateChanged();
            return;
        }
        if (managedActive) {
            releaseCells(managedCells);
            managedActive = false;
            managedCells = List.of();
        }
        cachedStoredPower = 0.0;
        cachedMaxPower = 0.0;
        cachedCellCount = 0;
        syncedRepeatSlices = 0;
        lastSyncedFillRatio = 0.0;
        refreshPowerService();
        markStateChanged();
    }

    @Override
    protected void onControllerRemovedHook() {
        if (level == null || level.isClientSide) {
            return;
        }
        if (managedActive) {
            releaseCells(managedCells);
            managedActive = false;
            managedCells = List.of();
        }
    }

    @Override
    protected void onWorkPausedChanged(boolean workPaused) {
        refreshPowerService();
    }

    @Override
    protected void tickMachine() {
        if (level == null || level.isClientSide) {
            return;
        }
        currentSecPeakIn = Math.max(currentSecPeakIn, tickIn);
        currentSecPeakOut = Math.max(currentSecPeakOut, tickOut);
        tickIn = 0.0;
        tickOut = 0.0;
        if (++secondTickCounter >= 20) {
            secondTickCounter = 0;
            inputPeaks[historyHead] = currentSecPeakIn;
            outputPeaks[historyHead] = currentSecPeakOut;
            historyHead = (historyHead + 1) % HISTORY_SECONDS;
            currentSecPeakIn = 0.0;
            currentSecPeakOut = 0.0;
        }

        boolean formed = isFormed();
        if (formed && managedActive) {
            if (hasDetonatedManagedCell()) {
                validateStructure();
                formed = isFormed();
            } else if (++recalcCounter >= RECALC_INTERVAL) {
                recalcCounter = 0;
                recalculateTotals();
            }
        }

        BlockState state = getBlockState();
        boolean expectedRunning = shouldShowRunning(formed);
        boolean expectedPaused = shouldShowPaused(formed);
        if (state.getValue(MultiblockControllerBlock.RUNNING) != expectedRunning
                || state.getValue(MultiblockControllerBlock.PAUSED) != expectedPaused) {
            applyControllerState(formed);
        }

        syncGridPowerRegistrations();

        if (visualSyncCooldown > 0) {
            visualSyncCooldown--;
        }
        double ratio = getFillRatio();
        boolean boundaryChanged =
                (ratio <= 0.0) != (lastSyncedFillRatio <= 0.0) || (ratio >= 1.0) != (lastSyncedFillRatio >= 1.0);
        if (visualSyncCooldown == 0
                && (boundaryChanged || Math.abs(ratio - lastSyncedFillRatio) >= VISUAL_SYNC_DELTA)) {
            lastSyncedFillRatio = ratio;
            visualSyncCooldown = VISUAL_SYNC_INTERVAL;
            markStateChanged();
        }
    }

    private void releaseCells(List<BlockPos> cells) {
        List<AECellBlockEntity> loaded = new ArrayList<>(cells.size());
        List<Integer> orders = new ArrayList<>(cells.size());
        double totalStored = 0.0;
        for (int i = 0; i < cells.size(); i++) {
            AECellBlockEntity cell = getCell(cells.get(i));
            if (cell == null) {
                continue;
            }
            loaded.add(cell);
            orders.add(i);
            totalStored += cell.getAECurrentPower();
        }
        if (loaded.isEmpty()) {
            return;
        }
        if (isWorkPaused() || totalStored <= EPS) {
            for (AECellBlockEntity cell : loaded) {
                cell.releaseSafely();
            }
            return;
        }
        // 保留各元件原有电量与先进后出顺序，整簇同步进入亚稳态
        for (int i = 0; i < loaded.size(); i++) {
            loaded.get(i).enterMetastable(orders.get(i), totalStored);
        }
    }

    private boolean hasDetonatedManagedCell() {
        if (level == null) {
            return false;
        }
        for (BlockPos pos : managedCells) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            if (!(level.getBlockEntity(pos) instanceof AECellBlockEntity cell) || !cell.isStationManaged()) {
                return true;
            }
        }
        return false;
    }

    private void recalculateTotals() {
        double stored = 0.0;
        double max = 0.0;
        int count = 0;
        for (BlockPos pos : managedCells) {
            AECellBlockEntity cell = getCell(pos);
            if (cell != null) {
                stored += cell.getAECurrentPower();
                max += cell.stationCapacity();
                count++;
            }
        }
        cachedStoredPower = stored;
        cachedMaxPower = max;
        cachedCellCount = count;
    }

    private List<AECellBlockEntity> activeCells() {
        if (!managedActive || managedCells.isEmpty() || level == null) {
            return List.of();
        }
        List<AECellBlockEntity> cells = new ArrayList<>(managedCells.size());
        for (BlockPos pos : managedCells) {
            AECellBlockEntity cell = getCell(pos);
            if (cell != null) {
                cells.add(cell);
            }
        }
        return cells;
    }

    @Nullable
    private AECellBlockEntity getCell(BlockPos pos) {
        if (level == null || !level.isLoaded(pos)) {
            return null;
        }
        return level.getBlockEntity(pos) instanceof AECellBlockEntity cell ? cell : null;
    }

    private boolean canExtractPower() {
        return isFormed() && managedActive && !isWorkPaused();
    }

    private boolean canInjectPower() {
        return isFormed() && managedActive && !isWorkPaused();
    }

    private boolean isEvicted(GridRole role) {
        return evictedRoles.contains(role);
    }

    private void markEvicted(GridRole role) {
        evictedRoles.add(role);
    }

    private void clearEvicted(GridRole role) {
        evictedRoles.remove(role);
    }

    private boolean wasAvailable(GridRole role) {
        return availableRoles.contains(role);
    }

    private void setAvailable(GridRole role, boolean available) {
        if (available) {
            availableRoles.add(role);
        } else {
            availableRoles.remove(role);
        }
    }

    private void syncGridPowerRegistrations() {
        boolean canExtract = canExtractPower();
        boolean canInject = canInjectPower();
        boolean extractRestored =
                canExtract && (!wasAvailable(GridRole.PROVIDER) || isEvicted(GridRole.PROVIDER));
        boolean injectRestored =
                canInject && (!wasAvailable(GridRole.REQUESTER) || isEvicted(GridRole.REQUESTER));
        setAvailable(GridRole.PROVIDER, canExtract);
        setAvailable(GridRole.REQUESTER, canInject);
        if (!extractRestored && !injectRestored) {
            return;
        }
        IManagedGridNode node = channelRequest().serviceNode();
        if (node == null) {
            return;
        }
        IGrid grid = node.getGrid();
        if (grid == null) {
            return;
        }
        if (extractRestored && cachedStoredPower > EPS) {
            clearEvicted(GridRole.PROVIDER);
            grid.postEvent(new GridPowerStorageStateChanged(this, PowerEventType.PROVIDE_POWER));
        }
        if (injectRestored && cachedMaxPower - cachedStoredPower > EPS) {
            clearEvicted(GridRole.REQUESTER);
            grid.postEvent(new GridPowerStorageStateChanged(this, PowerEventType.RECEIVE_POWER));
        }
    }

    private void refreshPowerService() {
        channelRequest().refreshServices();
        IManagedGridNode node = channelRequest().serviceNode();
        if (node != null) {
            notifyGridPowerState(node);
        }
    }

    private void notifyGridPowerState(IManagedGridNode node) {
        IGrid grid = node.getGrid();
        if (grid == null) {
            return;
        }
        if (canExtractPower() && cachedStoredPower > EPS) {
            clearEvicted(GridRole.PROVIDER);
            grid.postEvent(new GridPowerStorageStateChanged(this, PowerEventType.PROVIDE_POWER));
        }
        if (canInjectPower() && cachedMaxPower - cachedStoredPower > EPS) {
            clearEvicted(GridRole.REQUESTER);
            grid.postEvent(new GridPowerStorageStateChanged(this, PowerEventType.RECEIVE_POWER));
        }
    }

    private void postPowerEvent(PowerEventType type) {
        IManagedGridNode node = channelRequest().serviceNode();
        if (node == null) {
            return;
        }
        IGrid grid = node.getGrid();
        if (grid != null) {
            grid.postEvent(new GridPowerStorageStateChanged(this, type));
        }
    }

    // IAEPowerStorage：充能按顺序逐个充满，放电按逆序逐个抽空

    @Override
    public double injectAEPower(double amt, Actionable mode) {
        if (!canInjectPower() || amt < MIN_POWER_OP) {
            if (mode == Actionable.MODULATE && amt >= MIN_POWER_OP) {
                markEvicted(GridRole.REQUESTER);
            }
            return amt;
        }
        List<AECellBlockEntity> cells = activeCells();
        if (cells.isEmpty()) {
            if (mode == Actionable.MODULATE) {
                markEvicted(GridRole.REQUESTER);
            }
            return amt;
        }
        double totalSpace = 0.0;
        for (AECellBlockEntity cell : cells) {
            totalSpace += Math.max(0.0, cell.stationCapacity() - cell.getAECurrentPower());
        }
        if (totalSpace < MIN_POWER_OP) {
            if (mode == Actionable.MODULATE) {
                markEvicted(GridRole.REQUESTER);
            }
            return amt;
        }
        boolean absorbsAll = totalSpace >= amt;
        double target = absorbsAll ? amt : totalSpace;
        if (mode == Actionable.SIMULATE) {
            return absorbsAll ? 0.0 : amt - target;
        }
        boolean wasEmpty = cachedStoredPower <= EPS;
        distributeInject(cells, target);
        tickIn += target;
        cachedStoredPower = Math.min(cachedMaxPower, cachedStoredPower + target);
        if (wasEmpty || isEvicted(GridRole.PROVIDER)) {
            clearEvicted(GridRole.PROVIDER);
            postPowerEvent(PowerEventType.PROVIDE_POWER);
        }
        if (!absorbsAll) {
            markEvicted(GridRole.REQUESTER);
            return amt - target;
        }
        // 完整吸收时精确返回 0.0，避免浮点残渣触发 AE2 误将蓄电站移出 requesters
        return 0.0;
    }

    private static void distributeInject(List<AECellBlockEntity> cells, double amount) {
        double remaining = amount;
        for (AECellBlockEntity cell : cells) {
            if (remaining <= 0.0) {
                break;
            }
            double inserted = cell.stationInject(remaining, false);
            remaining -= inserted;
        }
    }

    @Override
    public double extractAEPower(double amt, Actionable mode, PowerMultiplier pm) {
        return pm.divide(extractInternal(pm.multiply(amt), mode));
    }

    private double extractInternal(double amt, Actionable mode) {
        if (!canExtractPower() || amt < MIN_POWER_OP) {
            if (mode == Actionable.MODULATE && amt >= MIN_POWER_OP) {
                markEvicted(GridRole.PROVIDER);
            }
            return 0.0;
        }
        List<AECellBlockEntity> cells = activeCells();
        if (cells.isEmpty()) {
            if (mode == Actionable.MODULATE) {
                markEvicted(GridRole.PROVIDER);
            }
            return 0.0;
        }
        double totalAvailable = 0.0;
        for (AECellBlockEntity cell : cells) {
            totalAvailable += cell.getAECurrentPower();
        }
        if (totalAvailable < MIN_POWER_OP) {
            if (mode == Actionable.MODULATE) {
                markEvicted(GridRole.PROVIDER);
            }
            return 0.0;
        }
        boolean satisfiesAll = totalAvailable >= amt || amt - totalAvailable < 1.0e-5;
        double target = Math.min(amt, totalAvailable);
        if (mode == Actionable.SIMULATE) {
            return satisfiesAll ? amt : target;
        }
        boolean wasFull = cachedStoredPower >= cachedMaxPower - EPS;
        distributeExtract(cells, target);
        tickOut += target;
        cachedStoredPower = Math.max(0.0, cachedStoredPower - target);
        if (cachedStoredPower <= EPS) {
            cachedStoredPower = 0.0;
        }
        if ((wasFull || isEvicted(GridRole.REQUESTER)) && canInjectPower()) {
            clearEvicted(GridRole.REQUESTER);
            postPowerEvent(PowerEventType.RECEIVE_POWER);
        }
        if (totalAvailable < amt) {
            markEvicted(GridRole.PROVIDER);
        }
        if (!satisfiesAll) {
            return target;
        }
        // 足额或仅差 <1e-5 尾差时精确返回 amt，避免 <1e-6 的浮点残渣连带将 ME 控制器与网格缓存移出 providers
        return amt;
    }

    private static void distributeExtract(List<AECellBlockEntity> cells, double amount) {
        double remaining = amount;
        for (int i = cells.size() - 1; i >= 0 && remaining > 0.0; i--) {
            double extracted = cells.get(i).stationExtract(remaining, false);
            remaining -= extracted;
        }
    }

    @Override
    public double getAEMaxPower() {
        return cachedMaxPower;
    }

    @Override
    public double getAECurrentPower() {
        return cachedStoredPower;
    }

    @Override
    public boolean isAEPublicPowerStorage() {
        return true;
    }

    @Override
    public AccessRestriction getPowerFlow() {
        return AccessRestriction.READ_WRITE;
    }

    @Override
    public int getPriority() {
        return PRIORITY;
    }

    // 状态查询与界面/渲染同步

    double getStationStoredPower() {
        return cachedStoredPower;
    }

    double getStationMaxPower() {
        return cachedMaxPower;
    }

    int getCellCount() {
        return cachedCellCount;
    }

    int getLayers() {
        return syncedRepeatSlices;
    }

    double getFillRatio() {
        if (cachedMaxPower <= EPS) {
            return 0.0;
        }
        return Math.min(1.0, Math.max(0.0, cachedStoredPower / cachedMaxPower));
    }

    double[] orderedInputPeaks() {
        double[] ordered = new double[HISTORY_SECONDS];
        for (int i = 0; i < HISTORY_SECONDS - 1; i++) {
            ordered[i] = inputPeaks[(historyHead + 1 + i) % HISTORY_SECONDS];
        }
        ordered[HISTORY_SECONDS - 1] = Math.max(currentSecPeakIn, tickIn);
        return ordered;
    }

    double[] orderedOutputPeaks() {
        double[] ordered = new double[HISTORY_SECONDS];
        for (int i = 0; i < HISTORY_SECONDS - 1; i++) {
            ordered[i] = outputPeaks[(historyHead + 1 + i) % HISTORY_SECONDS];
        }
        ordered[HISTORY_SECONDS - 1] = Math.max(currentSecPeakOut, tickOut);
        return ordered;
    }

    // 客户端消失动画进度（0..1，>=1 表示已结束）
    float vanishProgress(float partialTick) {
        if (level == null || vanishStartGameTime == Long.MIN_VALUE) {
            return 1.0F;
        }
        float elapsed = (level.getGameTime() - vanishStartGameTime) + partialTick;
        if (elapsed < 0.0F) {
            return 0.0F;
        }
        return Math.min(1.0F, elapsed / VANISH_DURATION_TICKS);
    }

    float smoothFillRatio(float target) {
        if (renderedFillRatio < 0.0F) {
            renderedFillRatio = target;
            return target;
        }
        renderedFillRatio += (target - renderedFillRatio) * 0.15F;
        if (Math.abs(target - renderedFillRatio) < 0.0005F) {
            renderedFillRatio = target;
        }
        return renderedFillRatio;
    }

    @Override
    public AABB getRenderBoundingBox() {
        int layers = Math.max(1, syncedRepeatSlices);
        return Structure.renderBoundingBox(worldPosition, getFacing(), mirror.side(), mirror.front(), layers);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) {
            lastClientVanishEpoch = vanishEpoch;
            clientSyncedOnce = true;
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = super.getUpdateTag();
        tag.remove(TAG_MANAGED_CELLS);
        tag.remove(TAG_MANAGED_ACTIVE);
        return tag;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean(TAG_MANAGED_ACTIVE, managedActive);
        if (!managedCells.isEmpty()) {
            tag.putLongArray(
                    TAG_MANAGED_CELLS,
                    managedCells.stream().mapToLong(BlockPos::asLong).toArray());
        }
        tag.putDouble(TAG_STORED_POWER, cachedStoredPower);
        tag.putDouble(TAG_MAX_POWER, cachedMaxPower);
        tag.putInt(TAG_CELL_COUNT, cachedCellCount);
        tag.putInt(TAG_REPEAT_SLICES, syncedRepeatSlices);
        tag.putInt(TAG_VANISH_EPOCH, vanishEpoch);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        managedActive = tag.getBoolean(TAG_MANAGED_ACTIVE);
        long[] packed = tag.getLongArray(TAG_MANAGED_CELLS);
        if (packed.length == 0) {
            managedCells = List.of();
        } else {
            List<BlockPos> loaded = new ArrayList<>(packed.length);
            for (long pos : packed) {
                loaded.add(BlockPos.of(pos));
            }
            managedCells = List.copyOf(loaded);
        }
        int prevSlices = syncedRepeatSlices;
        cachedStoredPower = Math.max(0.0, tag.getDouble(TAG_STORED_POWER));
        cachedMaxPower = Math.max(0.0, tag.getDouble(TAG_MAX_POWER));
        cachedCellCount = Math.max(0, tag.getInt(TAG_CELL_COUNT));
        syncedRepeatSlices = Math.max(0, tag.getInt(TAG_REPEAT_SLICES));
        int loadedEpoch = tag.getInt(TAG_VANISH_EPOCH);
        if (level != null && level.isClientSide) {
            if (clientSyncedOnce && loadedEpoch != lastClientVanishEpoch) {
                vanishStartGameTime = level.getGameTime();
                renderedFillRatio = 0.0F;
            } else if (prevSlices == 0 && syncedRepeatSlices > 0) {
                // 从亚稳态直接恢复稳态时，液面直接衔接当前电量高度，避免从 0 重新上涨
                renderedFillRatio = -1.0F;
            }
            lastClientVanishEpoch = loadedEpoch;
            clientSyncedOnce = true;
        } else if (level == null) {
            lastClientVanishEpoch = loadedEpoch;
        }
        vanishEpoch = loadedEpoch;
    }
}
