package com.murthinext.ae2pr.machine.applied_energy_battery_station;

import com.murthinext.ae2pr.api.machine.multiblock.AbstractMultiblockControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.MultiblockRecipe;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

final class Controller extends AbstractMultiblockControllerBlockEntity {

    Controller(MultiblockMachineDefinition<Controller> definition, BlockPos pos, BlockState state) {
        super(definition, pos, state);
    }

    @Override
    protected List<MultiblockRecipe> recipes() {
        return List.of();
    }

    @Override
    protected boolean usesRecipeEnergy() {
        return false;
    }
}
