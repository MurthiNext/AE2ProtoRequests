package com.murthinext.ae2pr.machine.matter_energy_conversion_tower;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.DataStat;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockBonus;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.api.upgrade.UpgradeKind;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.registry.ModModules;
import java.util.Objects;
import net.minecraft.world.level.material.MapColor;

public final class MatterEnergyConversionTower {

    private static MultiblockMachineDefinition<Controller> definition;

    private MatterEnergyConversionTower() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("matter_energy_conversion_tower", Controller.class)
                .controller(Controller::new)
                .properties(() -> BlockProperties.metal(MapColor.COLOR_PURPLE))
                .structure(() -> Structure.INSTANCE)
                .bonus(MultiblockBonus.moduleLevel(DataStat.PARALLEL, ModModules.ENERGY_CORE, level -> {
                    if (level >= 3) {
                        return ExtraConfig.MATTER_ENERGY_CONVERSION_TOWER_STELLAR_CORE_PARALLEL;
                    }
                    return level == 2 ? ExtraConfig.MATTER_ENERGY_CONVERSION_TOWER_HYPER_CORE_PARALLEL : 0;
                }))
                .disableUpgrades(UpgradeKind.ENERGY)
                .disableData(DataStat.ENERGY, "gui.ae2pr.multiblock.data.energy.conserved")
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
        return Objects.requireNonNull(definition, "Matter energy conversion tower not registered");
    }
}
