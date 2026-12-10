package com.murthinext.ae2pr.machine.crystal_workstation;

import com.murthinext.ae2pr.api.BlockProperties;
import com.murthinext.ae2pr.api.machine.Mode;
import com.murthinext.ae2pr.api.machine.MultiblockMachineDefinition;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.machine.crystal_reactor.CrystalReactor;
import java.util.Objects;
import net.minecraft.world.level.material.MapColor;

public final class CrystalWorkstation {

    public static final Mode ETCHING = OperatingMode.ETCHING;
    public static final Mode CUTTING = OperatingMode.CUTTING;

    private static MultiblockMachineDefinition<Controller> definition;

    private CrystalWorkstation() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("crystal_workstation", Controller.class)
                .controller(Controller::new)
                .properties(() -> BlockProperties.metal(MapColor.COLOR_LIGHT_BLUE))
                .structure(() -> Structure.INSTANCE)
                .parallel(() -> ExtraConfig.CRYSTAL_WORKSTATION_BASE_PARALLEL)
                .modes(OperatingMode.class)
                .coreLight(CrystalReactor.CORE_LIGHT)
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return registered();
    }

    static MultiblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Crystal workstation not registered");
    }
}
