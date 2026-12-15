package com.murthinext.ae2pr.machine.jig;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

final class Controller extends AbstractMultiblockControllerBlockEntity {

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    Direction getFlowDirection() {
        return Structure.flowDirection(getFacing(), mirrorFront);
    }

    Direction getSideDirection() {
        return Structure.sideDirection(getFacing(), mirrorSide);
    }

    List<BlockPos> getWaterCells() {
        return Structure.waterCells(worldPosition, getFacing(), mirrorSide, mirrorFront);
    }

    @Override
    public AABB getRenderBoundingBox() {
        List<BlockPos> cells = getWaterCells();
        return new AABB(cells.get(0))
                .minmax(new AABB(cells.get(cells.size() - 1)))
                .minmax(new AABB(worldPosition));
    }
}
