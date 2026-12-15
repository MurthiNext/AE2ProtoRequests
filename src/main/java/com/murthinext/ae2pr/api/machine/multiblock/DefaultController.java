package com.murthinext.ae2pr.api.machine.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

final class DefaultController extends AbstractMultiblockControllerBlockEntity {

    DefaultController(MultiblockMachineDefinition<?> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }
}
