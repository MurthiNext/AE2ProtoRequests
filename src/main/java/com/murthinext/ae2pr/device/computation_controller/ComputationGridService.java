package com.murthinext.ae2pr.device.computation_controller;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridServiceProvider;
import com.murthinext.ae2pr.api.computation.ComputationControllerState;
import com.murthinext.ae2pr.api.computation.ComputationSnapshot;
import com.murthinext.ae2pr.api.computation.DataEndpointLease;
import com.murthinext.ae2pr.api.computation.DataEndpointRole;
import com.murthinext.ae2pr.api.computation.GridComputationControllerChange;
import com.murthinext.ae2pr.api.computation.IComputationProvider;
import com.murthinext.ae2pr.api.computation.IComputationService;
import com.murthinext.ae2pr.api.util.MathUtils;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

public final class ComputationGridService implements IComputationService, IGridServiceProvider {

    private final IGrid grid;
    private final Set<ComputationControllerBlockEntity> controllers = new HashSet<>();
    private final Set<IComputationProvider> providers = new HashSet<>();
    private final List<EndpointLease> activeLeases = new ArrayList<>();

    private ComputationControllerState state = ComputationControllerState.NO_CONTROLLER;

    @Nullable
    private ComputationControllerBlockEntity channelAnchor;

    private int lastCount;
    private int sizeX;
    private int sizeY;
    private int sizeZ;
    private int allocatedMeChannels;
    private int totalDataEndpoints;
    private boolean lastOnline;
    private boolean lastPowered;
    private boolean topologyDirty = true;
    private boolean endpointsDirty = true;
    private boolean stateDirty = true;

    public ComputationGridService(IGrid grid) {
        this.grid = grid;
    }

    @Override
    public void onServerEndTick() {
        boolean poweredNow = grid.getEnergyService().isNetworkPowered();
        int allocatedNow = channelAnchor != null ? channelAnchor.getAllocatedMeChannels() : 0;
        if (topologyDirty
                || endpointsDirty
                || stateDirty
                || poweredNow != lastPowered
                || allocatedNow != allocatedMeChannels) {
            refresh(poweredNow);
        }
    }

    @Override
    public void addNode(IGridNode gridNode, @Nullable CompoundTag savedData) {
        if (gridNode.getOwner() instanceof ComputationControllerBlockEntity controller) {
            controllers.add(controller);
            topologyDirty = true;
            endpointsDirty = true;
        }
        IComputationProvider provider = gridNode.getService(IComputationProvider.class);
        if (provider != null) {
            providers.add(provider);
        }
    }

    @Override
    public void removeNode(IGridNode gridNode) {
        if (gridNode.getOwner() instanceof ComputationControllerBlockEntity controller) {
            controllers.remove(controller);
            if (channelAnchor == controller) {
                channelAnchor = null;
            }
            topologyDirty = true;
            endpointsDirty = true;
        }
        IComputationProvider provider = gridNode.getService(IComputationProvider.class);
        if (provider != null) {
            providers.remove(provider);
        }
    }

    void markEndpointsDirty() {
        endpointsDirty = true;
    }

    void markStateDirty() {
        stateDirty = true;
    }

    private void refresh(boolean poweredNow) {
        ComputationControllerState oldState = state;
        boolean oldOnline = lastOnline;
        int oldCount = lastCount;
        int oldX = sizeX;
        int oldY = sizeY;
        int oldZ = sizeZ;
        int oldAllocated = allocatedMeChannels;
        int oldEndpoints = totalDataEndpoints;

        if (topologyDirty) {
            topologyDirty = false;
            ComputationControllerValidator.ValidationResult result =
                    ComputationControllerValidator.validate(controllers);
            state = result.state();
            lastCount = controllers.size();
            sizeX = result.sizeX();
            sizeY = result.sizeY();
            sizeZ = result.sizeZ();

            channelAnchor = state == ComputationControllerState.ONLINE ? pickAnchor() : null;
            for (ComputationControllerBlockEntity controller : controllers) {
                controller.setChannelHost(controller == channelAnchor);
            }
            endpointsDirty = true;
        }

        stateDirty = false;
        lastPowered = poweredNow;
        allocatedMeChannels = channelAnchor != null ? channelAnchor.getAllocatedMeChannels() : 0;
        boolean onlineNow = state == ComputationControllerState.ONLINE
                && poweredNow
                && allocatedMeChannels >= getRequiredMeChannels();
        lastOnline = onlineNow;

        if (endpointsDirty || onlineNow != oldOnline) {
            endpointsDirty = false;
            totalDataEndpoints = onlineNow ? countTotalAirFacingSides() : 0;
        }

        rebalanceLeases(onlineNow ? totalDataEndpoints : 0);

        if (oldState != state
                || oldOnline != lastOnline
                || oldCount != lastCount
                || oldX != sizeX
                || oldY != sizeY
                || oldZ != sizeZ
                || oldAllocated != allocatedMeChannels
                || oldEndpoints != totalDataEndpoints) {
            grid.postEvent(new GridComputationControllerChange());
        }
    }

    @Nullable
    private ComputationControllerBlockEntity pickAnchor() {
        return controllers.stream()
                .min(Comparator.comparing(ComputationControllerBlockEntity::getBlockPos))
                .orElse(null);
    }

    private int countTotalAirFacingSides() {
        int total = 0;
        for (ComputationControllerBlockEntity controller : controllers) {
            total += controller.countAirFacingSides();
        }
        return total;
    }

    private void rebalanceLeases(int capacity) {
        if (activeLeases.size() <= capacity) {
            return;
        }
        List<EndpointLease> revoked = new ArrayList<>(activeLeases.size() - capacity);
        while (activeLeases.size() > capacity) {
            revoked.add(activeLeases.remove(activeLeases.size() - 1));
        }
        for (EndpointLease lease : revoked) {
            lease.revoke();
        }
    }

    @Override
    public ComputationControllerState getControllerState() {
        return state;
    }

    @Override
    public boolean isOnline() {
        return state == ComputationControllerState.ONLINE
                && grid.getEnergyService().isNetworkPowered()
                && getAllocatedMeChannels() >= getRequiredMeChannels();
    }

    @Override
    public int getControllerCount() {
        return controllers.size();
    }

    @Override
    public int getSizeX() {
        return sizeX;
    }

    @Override
    public int getSizeY() {
        return sizeY;
    }

    @Override
    public int getSizeZ() {
        return sizeZ;
    }

    @Override
    public int getRequiredMeChannels() {
        return ExtraConfig.COMPUTATION_CONTROLLER_REQUIRED_ME_CHANNELS;
    }

    @Override
    public int getAllocatedMeChannels() {
        return channelAnchor != null ? channelAnchor.getAllocatedMeChannels() : 0;
    }

    @Override
    public int getTotalDataEndpoints() {
        return isOnline() ? totalDataEndpoints : 0;
    }

    @Override
    public int getUsedDataEndpoints() {
        return activeLeases.size();
    }

    @Override
    public int getActiveSenderEndpoints() {
        int senders = 0;
        for (EndpointLease lease : activeLeases) {
            if (lease.role == DataEndpointRole.SENDER) {
                senders++;
            }
        }
        return senders;
    }

    @Override
    public int getActiveReceiverEndpoints() {
        int receivers = 0;
        for (EndpointLease lease : activeLeases) {
            if (lease.role == DataEndpointRole.RECEIVER) {
                receivers++;
            }
        }
        return receivers;
    }

    @Override
    public Optional<DataEndpointLease> acquireEndpoint(DataEndpointRole role, @Nullable Runnable onRevoked) {
        Objects.requireNonNull(role, "role");
        if (!isOnline() || activeLeases.size() >= totalDataEndpoints) {
            return Optional.empty();
        }
        EndpointLease lease = new EndpointLease(role, onRevoked);
        activeLeases.add(lease);
        return Optional.of(lease);
    }

    @Override
    public long getTotalCapacity() {
        if (!isOnline()) {
            return 0L;
        }
        long total = 0L;
        for (IComputationProvider provider : providers) {
            long cap = provider.getComputationCapacity();
            if (cap > 0L) {
                total = MathUtils.satAdd(total, cap);
            }
        }
        return total;
    }

    @Override
    public long getUsedComputation() {
        return 0L;
    }

    @Override
    public ComputationSnapshot snapshot() {
        if (state == ComputationControllerState.NO_CONTROLLER) {
            return ComputationSnapshot.EMPTY;
        }
        boolean online = isOnline();
        int allocated = getAllocatedMeChannels();
        return new ComputationSnapshot(
                state,
                online,
                controllers.size(),
                sizeX,
                sizeY,
                sizeZ,
                allocated,
                getRequiredMeChannels(),
                online ? totalDataEndpoints : 0,
                activeLeases.size(),
                getActiveSenderEndpoints(),
                getActiveReceiverEndpoints(),
                getTotalCapacity(),
                getUsedComputation());
    }

    private final class EndpointLease implements DataEndpointLease {

        private final DataEndpointRole role;

        @Nullable
        private final Runnable onRevoked;

        private boolean active = true;

        private EndpointLease(DataEndpointRole role, @Nullable Runnable onRevoked) {
            this.role = role;
            this.onRevoked = onRevoked;
        }

        @Override
        public DataEndpointRole role() {
            return role;
        }

        @Override
        public boolean isActive() {
            return active;
        }

        @Override
        public void release() {
            if (!active) {
                return;
            }
            active = false;
            activeLeases.remove(this);
        }

        private void revoke() {
            if (!active) {
                return;
            }
            active = false;
            if (onRevoked != null) {
                onRevoked.run();
            }
        }
    }
}
