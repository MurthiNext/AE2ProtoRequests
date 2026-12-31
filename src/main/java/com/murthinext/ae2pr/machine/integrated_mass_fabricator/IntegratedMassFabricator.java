package com.murthinext.ae2pr.machine.integrated_mass_fabricator;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.Objects;

public final class IntegratedMassFabricator {

    private static MultiblockMachineDefinition<Controller> definition;

    private IntegratedMassFabricator() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("integrated_mass_fabricator", Controller.class)
                .controller(Controller::new)
                .properties(BlockProperties::metal)
                .structure(() -> Structure.INSTANCE)
                .bonus(EnergyCoreBlock.parallelTierBonus(ExtraConfig.ENERGY_CORE_PARALLEL_MULTIPLIER_PER_TIER))
                .recipe(RecipeSpec.simple(
                        200,
                        RecipeConstraints.builder()
                                .itemInputs(0, 4)
                                .fluidInputs(0, 1)
                                .itemOutputs(1, 2)
                                .fluidOutputs(0, 0)
                                .requireEnergy()
                                .build()))
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return registered();
    }

    static MultiblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Integrated mass fabricator not registered");
    }
}
