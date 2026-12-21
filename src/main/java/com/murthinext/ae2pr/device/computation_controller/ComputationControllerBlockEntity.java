package com.murthinext.ae2pr.device.computation_controller;

import appeng.api.config.Actionable;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.events.GridPowerStorageStateChanged;
import appeng.api.networking.events.GridPowerStorageStateChanged.PowerEventType;
import appeng.api.util.AECableType;
import appeng.block.networking.ControllerBlock;
import appeng.block.networking.ControllerBlock.ControllerBlockState;
import appeng.blockentity.grid.AENetworkPowerBlockEntity;
import appeng.util.Platform;
import com.murthinext.ae2pr.api.computation.ComputationControllerState;
import com.murthinext.ae2pr.api.computation.ComputationSnapshot;
import com.murthinext.ae2pr.api.computation.GridComputationControllerChange;
import com.murthinext.ae2pr.api.computation.IComputationService;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.registry.ModBlockEntities;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class ComputationControllerBlockEntity extends AENetworkPowerBlockEntity {

    // 内部频道节点使用独立宿主，避免被算力结构校验重复计入控制器本体
    private record ChannelNodeOwner(ComputationControllerBlockEntity controller) {}

    private static final IGridNodeListener<ChannelNodeOwner> CHANNEL_LISTENER =
            new IGridNodeListener<>() {
                @Override
                public void onSaveChanges(ChannelNodeOwner nodeOwner, IGridNode node) {
                    nodeOwner.controller.setChanged();
                }

                @Override
                public void onStateChanged(ChannelNodeOwner nodeOwner, IGridNode node, State state) {
                    nodeOwner.controller.notifyServiceDirty();
                }
            };

    static {
        GridHelper.addNodeOwnerEventHandler(
                GridComputationControllerChange.class,
                ComputationControllerBlockEntity.class,
                ComputationControllerBlockEntity::updateState);
    }

    private final List<IManagedGridNode> channelNodes = new ArrayList<>();

    public ComputationControllerBlockEntity(BlockPos pos, BlockState blockState) {
        this(ModBlockEntities.COMPUTATION_CONTROLLER.get(), pos, blockState);
    }

    protected ComputationControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        setInternalMaxPower(ExtraConfig.COMPUTATION_CONTROLLER_INTERNAL_MAX_POWER);
        setInternalPublicPowerStorage(true);
        getMainNode().setIdlePowerUsage(ExtraConfig.COMPUTATION_CONTROLLER_IDLE_POWER_USAGE);
        getMainNode().setFlags(GridFlags.DENSE_CAPACITY);
    }

    @Override
    protected IManagedGridNode createMainNode() {
        return super.createMainNode()
                .setTagName("computation_controller")
                .setVisualRepresentation(ModBlocks.COMPUTATION_CONTROLLER.get());
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.DENSE_SMART;
    }

    @Override
    protected Item getItemFromBlockEntity() {
        return ModBlocks.COMPUTATION_CONTROLLER.item();
    }

    @Override
    public void onReady() {
        super.onReady();
        notifyServiceDirty();
        updateState();
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        notifyServiceDirty();
        updateState();
    }

    @Override
    public void onChunkUnloaded() {
        clearChannelNodes();
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        clearChannelNodes();
        super.setRemoved();
    }

    void setChannelHost(boolean host) {
        if (!host || isRemoved() || level == null || level.isClientSide) {
            clearChannelNodes();
            return;
        }
        IGridNode mainNode = getMainNode().getNode();
        if (mainNode == null) {
            clearChannelNodes();
            return;
        }
        int required = ExtraConfig.COMPUTATION_CONTROLLER_REQUIRED_ME_CHANNELS;
        while (channelNodes.size() > required) {
            channelNodes.remove(channelNodes.size() - 1).destroy();
        }
        while (channelNodes.size() < required) {
            IManagedGridNode node = GridHelper.createManagedNode(new ChannelNodeOwner(this), CHANNEL_LISTENER)
                    .setInWorldNode(false)
                    .setIdlePowerUsage(0)
                    .setFlags(GridFlags.REQUIRE_CHANNEL);
            node.setOwningPlayerId(mainNode.getOwningPlayerId());
            channelNodes.add(node);
            node.create(level, worldPosition);
            IGridNode created = node.getNode();
            if (created != null) {
                GridHelper.createConnection(mainNode, created);
            }
        }
    }

    private void clearChannelNodes() {
        for (IManagedGridNode node : channelNodes) {
            node.destroy();
        }
        channelNodes.clear();
    }

    int getAllocatedMeChannels() {
        IGridNode mainNode = getMainNode().getNode();
        if (mainNode == null || !mainNode.hasGridBooted()) {
            return 0;
        }
        int allocated = 0;
        for (IManagedGridNode node : channelNodes) {
            IGridNode gridNode = node.getNode();
            if (gridNode != null && gridNode.hasGridBooted() && gridNode.meetsChannelRequirements()) {
                allocated++;
            }
        }
        return allocated;
    }

    int countAirFacingSides() {
        if (level == null || isRemoved()) {
            return 0;
        }
        int count = 0;
        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = worldPosition.relative(direction);
            if (level.isLoaded(neighborPos) && level.getBlockState(neighborPos).isAir()) {
                count++;
            }
        }
        return count;
    }

    void notifyNeighborsChanged() {
        IGrid grid = getMainNode().getGrid();
        if (grid != null && grid.getService(IComputationService.class) instanceof ComputationGridService service) {
            service.markEndpointsDirty();
        }
    }

    private void notifyServiceDirty() {
        IGrid grid = getMainNode().getGrid();
        if (grid != null && grid.getService(IComputationService.class) instanceof ComputationGridService service) {
            service.markStateDirty();
        }
    }

    public void updateState() {
        if (!getMainNode().isReady()) {
            return;
        }

        ControllerBlockState nextState = resolveBlockState();
        if (level != null
                && !level.isClientSide
                && Platform.areBlockEntitiesTicking(level, worldPosition)) {
            BlockState current = level.getBlockState(worldPosition);
            if (current.getBlock() instanceof ComputationControllerBlock
                    && current.getValue(ControllerBlock.CONTROLLER_STATE) != nextState) {
                level.setBlock(
                        worldPosition,
                        current.setValue(ControllerBlock.CONTROLLER_STATE, nextState),
                        Block.UPDATE_CLIENTS);
            }
        }
    }

    private ControllerBlockState resolveBlockState() {
        IGrid grid = getMainNode().getGrid();
        if (grid == null || !grid.getEnergyService().isNetworkPowered()) {
            return ControllerBlockState.offline;
        }
        IComputationService service = grid.getService(IComputationService.class);
        if (service == null) {
            return ControllerBlockState.offline;
        }
        if (service.getControllerState() == ComputationControllerState.CONFLICTED) {
            return ControllerBlockState.conflicted;
        }
        return service.isOnline() ? ControllerBlockState.online : ControllerBlockState.offline;
    }

    public ComputationSnapshot getComputationSnapshot() {
        IGrid grid = getMainNode().getGrid();
        if (grid == null) {
            return ComputationSnapshot.EMPTY;
        }
        IComputationService service = grid.getService(IComputationService.class);
        return service != null ? service.snapshot() : ComputationSnapshot.EMPTY;
    }

    public boolean isNetworkPowered() {
        IGrid grid = getMainNode().getGrid();
        return grid != null && grid.getEnergyService().isNetworkPowered();
    }

    @Override
    protected double getFunnelPowerDemand(double maxReceived) {
        IGrid grid = getMainNode().getGrid();
        if (grid != null) {
            return grid.getEnergyService().getEnergyDemand(maxReceived);
        }
        return super.getFunnelPowerDemand(maxReceived);
    }

    @Override
    protected double funnelPowerIntoStorage(double power, Actionable mode) {
        IGrid grid = getMainNode().getGrid();
        if (grid != null) {
            return grid.getEnergyService().injectPower(power, mode);
        }
        return super.funnelPowerIntoStorage(power, mode);
    }

    @Override
    protected void emitPowerStateEvent(PowerEventType type) {
        getMainNode().ifPresent(grid -> grid.postEvent(new GridPowerStorageStateChanged(this, type)));
    }

    @Override
    public InternalInventory getInternalInventory() {
        return InternalInventory.empty();
    }

    @Override
    public void onChangeInventory(InternalInventory inv, int slot) {}
}
