package com.murthinext.ae2pr.machine.multi_factory;

import appeng.recipes.handlers.ChargerRecipe;
import appeng.recipes.handlers.InscriberRecipe;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMode;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import net.minecraft.world.item.crafting.RecipeType;
import org.jetbrains.annotations.Nullable;

enum OperatingMode implements MultiblockMode {
    INSCRIBING(InscriberRecipe.TYPE),
    CHARGING(ChargerRecipe.TYPE);

    private final RecipeType<?> recipeType;

    OperatingMode(RecipeType<?> recipeType) {
        this.recipeType = recipeType;
    }

    @Override
    public String machineId() {
        return "multi_factory";
    }

    @Override
    @Nullable
    public RecipeSpec<?> recipe() {
        return null;
    }

    @Override
    public RecipeType<?> recipeType() {
        return recipeType;
    }

    int durationTicks() {
        return this == INSCRIBING
                ? ExtraConfig.MULTI_FACTORY_INSCRIBING_DURATION
                : ExtraConfig.MULTI_FACTORY_CHARGING_DURATION;
    }

    double energyPerParallel() {
        return this == INSCRIBING
                ? ExtraConfig.MULTI_FACTORY_INSCRIBING_ENERGY_PER_PARALLEL
                : ExtraConfig.MULTI_FACTORY_CHARGING_ENERGY_PER_PARALLEL;
    }
}
