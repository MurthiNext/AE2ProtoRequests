package com.murthinext.ae2pr.api.recipe;

import com.murthinext.ae2pr.api.multiblock.module.ModuleRequirement;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

public interface MultiblockRecipe {

    ResourceLocation getId();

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
