package com.murthinext.ae2pr.machine.mass_energy_conversion_tower;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import java.util.Objects;
import net.minecraft.world.level.material.MapColor;

public final class MassEnergyConversionTower {

    private static MultiblockMachineDefinition<Controller> definition;

    private MassEnergyConversionTower() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("mass_energy_conversion_tower", Controller.class)
                .controller(Controller::new)
                .properties(() -> BlockProperties.metal(MapColor.COLOR_PURPLE))
                .structure(() -> Structure.INSTANCE)
                .disableEnergyUpgrades()
                .recipe(RecipeSpec.simple(
                        20,
                        RecipeConstraints.builder()
                                .itemInputs(1, 1)
                                .fluidInputs(0, 0)
                                .itemOutputs(0, 0)
                                .fluidOutputs(1, 1)
                                .requireEnergy()
                                .build()))
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return registered();
    }

    static MultiblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Mass-energy conversion tower not registered");
    }
}
