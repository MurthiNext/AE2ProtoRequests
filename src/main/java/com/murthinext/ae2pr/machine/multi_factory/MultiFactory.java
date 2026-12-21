package com.murthinext.ae2pr.machine.multi_factory;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.Objects;
import net.minecraft.world.level.material.MapColor;

public final class MultiFactory {

    private static MultiblockMachineDefinition<Controller> definition;

    private MultiFactory() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("multi_factory", Controller.class)
                .controller(Controller::new)
                .properties(() -> BlockProperties.metal(MapColor.COLOR_LIGHT_BLUE))
                .structure(() -> Structure.INSTANCE)
                .parallel(() -> ExtraConfig.MULTI_FACTORY_BASE_PARALLEL)
                .modes(OperatingMode.class)
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return registered();
    }

    static MultiblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Multi factory not registered");
    }
}
