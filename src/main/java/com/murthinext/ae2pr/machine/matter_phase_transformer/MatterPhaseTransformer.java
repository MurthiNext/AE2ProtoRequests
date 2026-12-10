package com.murthinext.ae2pr.machine.matter_phase_transformer;

import com.murthinext.ae2pr.api.BlockProperties;
import com.murthinext.ae2pr.api.machine.Mode;
import com.murthinext.ae2pr.api.machine.MultiblockMachineDefinition;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.machine.crystal_reactor.CrystalReactor;
import java.util.Objects;

public final class MatterPhaseTransformer {

    public static final Mode MELTING = OperatingMode.MELTING;
    public static final Mode MIXING = OperatingMode.MIXING;

    private static MultiblockMachineDefinition<Controller> definition;

    private MatterPhaseTransformer() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("matter_phase_transformer", Controller.class)
                .controller(Controller::new)
                .properties(BlockProperties::stone)
                .structure(() -> Structure.INSTANCE)
                .parallel(() -> ExtraConfig.MATTER_PHASE_TRANSFORMER_BASE_PARALLEL)
                .modes(OperatingMode.class)
                .coreLight(CrystalReactor.CORE_LIGHT)
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return registered();
    }

    static MultiblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Matter phase transformer not registered");
    }
}
