package com.murthinext.ae2pr.api.machine.multiblock.port;

import java.util.List;
import net.minecraft.core.BlockPos;

public interface ControllerHost {

    boolean isFormed();

    boolean isControllerRemoved();

    ChannelRequest channelRequest();

    List<ChannelRequest> partChannelRequests();

    BlockPos getControllerPos();

    default boolean isPaused() {
        return false;
    }

    default boolean isWorkPaused() {
        return false;
    }
}
