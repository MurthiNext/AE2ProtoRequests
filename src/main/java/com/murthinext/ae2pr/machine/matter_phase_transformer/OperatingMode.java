package com.murthinext.ae2pr.machine.matter_phase_transformer;

import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMode;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.SimpleMultiblockRecipe;
import net.minecraft.world.item.crafting.RecipeType;

enum OperatingMode implements MultiblockMode {
    MELTING(RecipeSpec.simple(200, phaseTransformerConstraints(1, 1))),
    MIXING(RecipeSpec.simple(200, phaseTransformerConstraints(2, -1)));

    private final RecipeSpec<SimpleMultiblockRecipe> recipe;

    OperatingMode(RecipeSpec<SimpleMultiblockRecipe> recipe) {
        this.recipe = recipe;
    }

    @Override
    public String machineId() {
        return "matter_phase_transformer";
    }

    @Override
    public RecipeSpec<SimpleMultiblockRecipe> recipe() {
        return recipe;
    }

    @Override
    public RecipeType<?> recipeType() {
        return MatterPhaseTransformer.registered().recipeType(this);
    }

    private static RecipeConstraints phaseTransformerConstraints(int minItemInputs, int maxItemInputs) {
        return RecipeConstraints.builder()
                .itemInputs(minItemInputs, maxItemInputs)
                .fluidInputs(0, 0)
                .itemOutputs(0, 0)
                .fluidOutputs(1, 1)
                .requireEnergy()
                .build();
    }
}
