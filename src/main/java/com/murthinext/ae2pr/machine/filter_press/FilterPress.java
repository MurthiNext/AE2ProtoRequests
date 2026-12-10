package com.murthinext.ae2pr.machine.filter_press;

import com.murthinext.ae2pr.api.BlockProperties;
import com.murthinext.ae2pr.api.machine.MachineControllerBlockEntity;
import com.murthinext.ae2pr.api.machine.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.RecipeSpec;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.Objects;

public final class FilterPress {

    private static MultiblockMachineDefinition<MachineControllerBlockEntity> definition;

    private FilterPress() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("filter_press", MachineControllerBlockEntity.class)
                .controller(MachineControllerBlockEntity::new)
                .properties(BlockProperties::metal)
                .structure(() -> Structure.INSTANCE)
                .parallel(() -> ExtraConfig.FILTER_PRESS_BASE_PARALLEL)
                .parallelPerRepeatSlice(() -> ExtraConfig.FILTER_PRESS_PARALLEL_PER_REPEAT_SLICE)
                .recipe(RecipeSpec.simple(200, RecipeConstraints.ENERGY_ONLY))
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return Objects.requireNonNull(definition, "Filter press not registered");
    }
}
