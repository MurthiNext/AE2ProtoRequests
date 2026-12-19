package com.murthinext.ae2pr.machine.crystal_reaction_chamber;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

final class Controller extends AbstractMultiblockControllerBlockEntity {

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    BlockPos getBuddingQuartzPos() {
        return Structure.buddingQuartzPos(worldPosition, getFacing(), mirror.side(), mirror.front());
    }

    @Override
    public BlockPos getCorePos() {
        return getBuddingQuartzPos().above(2);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(getBuddingQuartzPos()).inflate(2.0);
    }
}
