package com.murthinext.ae2pr.machine.ore_processing_terminal;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import java.util.Objects;
import net.minecraft.world.level.material.MapColor;

public final class OreProcessingTerminal {

    private static MultiblockMachineDefinition<Controller> definition;

    private OreProcessingTerminal() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("ore_processing_terminal", Controller.class)
                .controller(Controller::new)
                .properties(() -> BlockProperties.metal(MapColor.COLOR_PURPLE))
                .structure(() -> Structure.INSTANCE)
                .disableUpgradesTab()
                .disableData()
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return registered();
    }

    static MultiblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Ore processing terminal not registered");
    }
}
