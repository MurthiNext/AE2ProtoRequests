package com.murthinext.ae2pr.machine.filter_press;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockBonus;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.Objects;

public final class FilterPress {

    private static MultiblockMachineDefinition<?> definition;

    private FilterPress() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("filter_press")
                .properties(BlockProperties::metal)
                .structure(() -> Structure.INSTANCE)
                .bonus(MultiblockBonus.repeatSliceParallel(() -> ExtraConfig.FILTER_PRESS_PARALLEL_PER_REPEAT_SLICE))
                .recipe(RecipeSpec.simple(200, RecipeConstraints.ENERGY_ONLY))
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return Objects.requireNonNull(definition, "Filter press not registered");
    }
}
