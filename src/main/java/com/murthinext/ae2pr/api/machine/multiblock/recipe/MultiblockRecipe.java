package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import com.murthinext.ae2pr.api.multiblock.module.ModuleRequirement;
import com.murthinext.ae2pr.api.recipe.FluidInput;
import com.murthinext.ae2pr.api.recipe.FluidOutput;
import com.murthinext.ae2pr.api.recipe.ItemInput;
import com.murthinext.ae2pr.api.recipe.ItemOutput;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public interface MultiblockRecipe {

    ResourceLocation getRecipeId();

    List<ItemInput> getItemInputs();

    List<FluidInput> getFluidInputs();

    List<ItemOutput> getItemOutputs();

    List<FluidOutput> getFluidOutputs();

    int getDuration();

    double getEnergyPerParallel();

    default List<ModuleRequirement> getModuleRequirements() {
        return List.of();
    }

    default int getExtraRequirement(ExtraRequirement requirement) {
        return requirement.defaultValue();
    }
}
