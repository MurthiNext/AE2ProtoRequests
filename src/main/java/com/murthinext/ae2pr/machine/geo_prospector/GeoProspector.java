package com.murthinext.ae2pr.machine.geo_prospector;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.singleblock.SingleblockMachineDefinition;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.Objects;

public final class GeoProspector {

    private static SingleblockMachineDefinition<Controller> definition;

    private GeoProspector() {}

    public static SingleblockMachineDefinition<?> register() {
        definition = SingleblockMachineDefinition.create(
                "geo_prospector",
                Controller.class,
                () -> BlockProperties.metal().noOcclusion(),
                Controller::new,
                () -> Menu.TYPE,
                Menu::new,
                4,
                Controller.SLOT_COUNT,
                () -> ExtraConfig.GEO_PROSPECTOR_MAX_POWER);
        return definition;
    }

    public static SingleblockMachineDefinition<?> definition() {
        return registered();
    }

    static SingleblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Geo prospector not registered");
    }
}
