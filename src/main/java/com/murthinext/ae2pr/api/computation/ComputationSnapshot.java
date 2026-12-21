package com.murthinext.ae2pr.api.computation;

public record ComputationSnapshot(
        ComputationControllerState state,
        boolean online,
        int controllerCount,
        int sizeX,
        int sizeY,
        int sizeZ,
        int allocatedMeChannels,
        int requiredMeChannels,
        int totalDataEndpoints,
        int usedDataEndpoints,
        int activeSenders,
        int activeReceivers,
        long totalCapacity,
        long usedComputation) {

    public static final ComputationSnapshot EMPTY = new ComputationSnapshot(
            ComputationControllerState.NO_CONTROLLER, false, 0, 0, 0, 0, 0, 8, 0, 0, 0, 0, 0L, 0L);

    public int availableDataEndpoints() {
        return Math.max(0, totalDataEndpoints - usedDataEndpoints);
    }

    public long availableComputation() {
        return Math.max(0L, totalCapacity - usedComputation);
    }
}
