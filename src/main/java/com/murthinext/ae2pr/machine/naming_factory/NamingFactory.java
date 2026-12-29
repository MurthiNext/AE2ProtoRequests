package com.murthinext.ae2pr.machine.naming_factory;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.singleblock.SingleblockMachineDefinition;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.Objects;

public final class NamingFactory {

    private static SingleblockMachineDefinition<Controller> definition;

    private NamingFactory() {}

    public static SingleblockMachineDefinition<?> register() {
        definition = SingleblockMachineDefinition.create(
                "naming_factory",
                Controller.class,
                () -> BlockProperties.metal().noOcclusion(),
                Controller::new,
                () -> Menu.TYPE,
                Menu::new,
                4,
                Controller.SLOT_COUNT,
                () -> ExtraConfig.NAMING_FACTORY_MAX_POWER);
        return definition;
    }

    public static SingleblockMachineDefinition<?> definition() {
        return registered();
    }

    static SingleblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Naming factory not registered");
    }
}
