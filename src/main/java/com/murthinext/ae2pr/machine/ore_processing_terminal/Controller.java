package com.murthinext.ae2pr.machine.ore_processing_terminal;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockControllerBlock;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.port.ChannelRequest;
import com.murthinext.ae2pr.api.machine.multiblock.port.ControllerHost;
import com.murthinext.ae2pr.api.machine.multiblock.port.MachinePart;
import com.murthinext.ae2pr.api.multiblock.StructureResult;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class Controller extends AbstractMultiblockControllerBlockEntity {

    private static final Comparator<ControllerHost> LINKED_ORDER = Comparator.comparing((ControllerHost host) -> {
                if (host instanceof BlockEntity entity && entity.getLevel() != null) {
                    return entity.getLevel().dimension().location().toString();
                }
                return "";
            })
            .thenComparing(ControllerHost::getControllerPos);

    private List<ControllerHost> linkedControllers = List.of();
    private boolean anyLinkedRunning;

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    public boolean isDataLinkHost() {
        return true;
    }

    @Override
    public List<ChannelRequest.Entry> extraChannelRequests() {
        if (!isFormed() || isWorkPaused() || linkedControllers.isEmpty()) {
            return List.of();
        }
        List<ChannelRequest.Entry> requests = new ArrayList<>();
        for (ControllerHost slave : linkedControllers) {
            if (slave.isControllerRemoved() || !slave.isFormed()) {
                continue;
            }
            requests.add(new ChannelRequest.Entry(slave, slave.channelRequest()));
            for (ChannelRequest partRequest : slave.partChannelRequests()) {
                requests.add(new ChannelRequest.Entry(slave, partRequest));
            }
        }
        return requests;
    }

    @Override
    protected boolean shouldShowRunning(boolean formed) {
        return formed && !isWorkPaused() && isNetworkConnected() && anyLinkedRunning;
    }

    @Override
    protected boolean shouldShowPaused(boolean formed) {
        return formed && (isWorkPaused() || !isNetworkConnected());
    }

    @Override
    protected void onWorkPausedChanged(boolean workPaused) {
        refreshNetworkAccess();
    }

    @Override
    protected void onPartsRefreshed(StructureResult result, boolean wasFormed) {
        if (!result.formed()) {
            linkedControllers = List.of();
            anyLinkedRunning = false;
        }
    }

    @Override
    protected void onControllerRemovedHook() {
        linkedControllers = List.of();
        anyLinkedRunning = false;
    }

    @Override
    protected void tickMachine() {
        if (level == null || level.isClientSide) {
            return;
        }
        boolean formed = isFormed();
        List<ControllerHost> discovered = formed ? scanLinkedControllers() : List.of();
        if (!discovered.equals(linkedControllers)) {
            linkedControllers = discovered;
            refreshNetworkAccess();
        }

        boolean runningNow = false;
        if (formed && !isWorkPaused() && isNetworkConnected()) {
            for (ControllerHost slave : linkedControllers) {
                if (slave.isFormed()
                        && !slave.isControllerRemoved()
                        && slave.isBusy()
                        && slave.channelRequest().isOnlineFor(slave)) {
                    runningNow = true;
                    break;
                }
            }
        }
        anyLinkedRunning = runningNow;

        BlockState state = getBlockState();
        boolean expectedRunning = shouldShowRunning(formed);
        boolean expectedPaused = shouldShowPaused(formed);
        if (state.getValue(MultiblockControllerBlock.RUNNING) != expectedRunning
                || state.getValue(MultiblockControllerBlock.PAUSED) != expectedPaused) {
            applyControllerState(formed);
        }
    }

    private List<ControllerHost> scanLinkedControllers() {
        if (dataLinkHatches.isEmpty()) {
            return List.of();
        }
        Set<ControllerHost> unique = new LinkedHashSet<>();
        for (MachinePart.DataLinkPart hatch : dataLinkHatches) {
            unique.addAll(hatch.discoverLinkedControllers(this));
        }
        if (unique.isEmpty()) {
            return List.of();
        }
        List<ControllerHost> sorted = new ArrayList<>(unique);
        sorted.sort(LINKED_ORDER);
        return List.copyOf(sorted);
    }
}
