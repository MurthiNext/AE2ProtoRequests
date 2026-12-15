package com.murthinext.ae2pr.api.machine.multiblock.recipe;

import com.murthinext.ae2pr.api.multiblock.module.ModuleRequirement;
import com.murthinext.ae2pr.api.recipe.FluidInput;
import com.murthinext.ae2pr.api.recipe.FluidOutput;
import com.murthinext.ae2pr.api.recipe.ItemInput;
import com.murthinext.ae2pr.api.recipe.ItemOutput;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

public record RecipeDraft(
        List<ItemInput> itemInputs,
        List<FluidInput> fluidInputs,
        List<ItemOutput> itemOutputs,
        List<FluidOutput> fluidOutputs,
        int duration,
        @Nullable Double energy,
        List<ModuleRequirement> moduleRequirements,
        Map<String, Integer> extraRequirements) {

    public RecipeDraft {
        itemInputs = List.copyOf(itemInputs);
        fluidInputs = List.copyOf(fluidInputs);
        itemOutputs = List.copyOf(itemOutputs);
        fluidOutputs = List.copyOf(fluidOutputs);
        moduleRequirements = List.copyOf(moduleRequirements);
        extraRequirements = Map.copyOf(extraRequirements);
    }
}
