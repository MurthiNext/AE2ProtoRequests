package com.murthinext.ae2pr.machine.high_reactivity_lava_smelter;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.DataStat;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.ExtraRequirement;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.api.upgrade.UpgradeKind;
import java.util.Objects;
import java.util.OptionalInt;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class HighReactivityLavaSmelter {

    public static final ExtraRequirement DURABILITY_COST = new ExtraRequirement("durability_cost", 1);

    private static MultiblockMachineDefinition<Controller> definition;

    private HighReactivityLavaSmelter() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("high_reactivity_lava_smelter", Controller.class)
                .controller(Controller::new)
                .properties(BlockProperties::stone)
                .structure(() -> Structure.INSTANCE)
                .disableUpgrades(UpgradeKind.ENERGY)
                .disableData(DataStat.ENERGY, "gui.ae2pr.multiblock.data.energy.passive")
                .recipe(RecipeSpec.simple(
                        100,
                        RecipeConstraints.builder()
                                .itemInputs(0, 4)
                                .fluidInputs(0, 2)
                                .itemOutputs(1, 2)
                                .fluidOutputs(0, 0)
                                .build(),
                        DURABILITY_COST))
                .menu(() -> Menu.TYPE, Menu::new)
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return registered();
    }

    public static OptionalInt durability(BlockEntity entity) {
        Controller controller = registered().controller(entity);
        return controller == null ? OptionalInt.empty() : OptionalInt.of(controller.getDurability());
    }

    static MultiblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "High reactivity lava smelter not registered");
    }
}
