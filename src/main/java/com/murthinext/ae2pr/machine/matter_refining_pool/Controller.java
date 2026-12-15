package com.murthinext.ae2pr.machine.matter_refining_pool;

import com.murthinext.ae2pr.api.machine.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

final class Controller extends AbstractMultiblockControllerBlockEntity {

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    public BlockPos getCorePos() {
        return Structure.corePos(worldPosition, getFacing(), mirrorSide, mirrorFront);
    }
}
