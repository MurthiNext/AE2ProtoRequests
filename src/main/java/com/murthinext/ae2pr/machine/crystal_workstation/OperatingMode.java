package com.murthinext.ae2pr.machine.crystal_workstation;

import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMode;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.SimpleMultiblockRecipe;

enum OperatingMode implements MultiblockMode {
    ETCHING(RecipeSpec.simple(200, workstationConstraints())),
    CUTTING(RecipeSpec.simple(200, workstationConstraints()));

    private final RecipeSpec<SimpleMultiblockRecipe> recipe;

    OperatingMode(RecipeSpec<SimpleMultiblockRecipe> recipe) {
        this.recipe = recipe;
    }

    @Override
    public String machineId() {
        return "crystal_workstation";
    }

    @Override
    public RecipeSpec<SimpleMultiblockRecipe> recipe() {
        return recipe;
    }

    private static RecipeConstraints workstationConstraints() {
        return RecipeConstraints.builder()
                .itemInputs(0, 6)
                .fluidInputs(0, 3)
                .itemOutputs(0, 6)
                .fluidOutputs(0, 3)
                .requireEnergy()
                .build();
    }
}
