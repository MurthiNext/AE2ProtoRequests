package com.murthinext.ae2pr.api.computation;

import appeng.api.networking.IGridService;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

/**
 * 构建于 ME 网络之上的 CE（Computation Energy）子网络服务。
 */
public interface IComputationService extends IGridService {

    ComputationControllerState getControllerState();

    boolean isOnline();

    int getControllerCount();

    int getSizeX();

    int getSizeY();

    int getSizeZ();

    int getRequiredMeChannels();

    int getAllocatedMeChannels();

    default boolean hasRequiredMeChannels() {
        return getAllocatedMeChannels() >= getRequiredMeChannels();
    }

    int getTotalDataEndpoints();

    int getUsedDataEndpoints();

    default int getAvailableDataEndpoints() {
        return Math.max(0, getTotalDataEndpoints() - getUsedDataEndpoints());
    }

    int getActiveSenderEndpoints();

    int getActiveReceiverEndpoints();

    default boolean canAcquireEndpoint() {
        return isOnline() && getUsedDataEndpoints() < getTotalDataEndpoints();
    }

    default Optional<DataEndpointLease> acquireEndpoint(DataEndpointRole role) {
        return acquireEndpoint(role, null);
    }

    Optional<DataEndpointLease> acquireEndpoint(DataEndpointRole role, @Nullable Runnable onRevoked);

    long getTotalCapacity();

    long getUsedComputation();

    default long getAvailableComputation() {
        return Math.max(0L, getTotalCapacity() - getUsedComputation());
    }

    ComputationSnapshot snapshot();
}
