package com.murthinext.ae2pr.machine.multi_factory;

import appeng.recipes.handlers.ChargerRecipe;
import appeng.recipes.handlers.InscriberRecipe;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMode;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import org.jetbrains.annotations.Nullable;

enum OperatingMode implements MultiblockMode {
    INSCRIBING(
            InscriberRecipe.TYPE,
            () -> ExtraConfig.MULTI_FACTORY_INSCRIBING_DURATION,
            () -> ExtraConfig.MULTI_FACTORY_INSCRIBING_ENERGY_PER_PARALLEL),
    CHARGING(
            ChargerRecipe.TYPE,
            () -> ExtraConfig.MULTI_FACTORY_CHARGING_DURATION,
            () -> ExtraConfig.MULTI_FACTORY_CHARGING_ENERGY_PER_PARALLEL);

    private final RecipeType<?> recipeType;
    private final IntSupplier durationTicks;
    private final DoubleSupplier energyPerParallel;

    OperatingMode(RecipeType<?> recipeType, IntSupplier durationTicks, DoubleSupplier energyPerParallel) {
        this.recipeType = recipeType;
        this.durationTicks = durationTicks;
        this.energyPerParallel = energyPerParallel;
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
        return durationTicks.getAsInt();
    }

    double energyPerParallel() {
        return energyPerParallel.getAsDouble();
    }

    @Nullable
    RecipeAdapter adapt(@Nullable Recipe<?> recipe) {
        return switch (this) {
            case INSCRIBING -> recipe instanceof InscriberRecipe inscriber
                    ? RecipeAdapter.inscribing(this, inscriber)
                    : null;
            case CHARGING -> recipe instanceof ChargerRecipe charger
                    ? RecipeAdapter.charging(this, charger)
                    : null;
        };
    }
}
