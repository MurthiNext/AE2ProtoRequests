package com.murthinext.ae2pr.machine.crystal_workstation;

import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMode;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.SimpleMultiblockRecipe;
import net.minecraft.world.item.crafting.RecipeType;

enum OperatingMode implements MultiblockMode {
    ETCHING,
    CUTTING;

    private static final RecipeSpec<SimpleMultiblockRecipe> RECIPE =
            RecipeSpec.simple(200, workstationConstraints());

    @Override
    public String machineId() {
        return "crystal_workstation";
    }

    @Override
    public RecipeSpec<SimpleMultiblockRecipe> recipe() {
        return RECIPE;
    }

    @Override
    public RecipeType<?> recipeType() {
        return CrystalWorkstation.registered().recipeType(this);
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
