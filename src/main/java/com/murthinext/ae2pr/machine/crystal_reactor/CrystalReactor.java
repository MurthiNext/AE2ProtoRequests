package com.murthinext.ae2pr.machine.crystal_reactor;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.MachineDefinition;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import java.util.Objects;

public final class CrystalReactor {

    private static MachineDefinition<Core> definition;

    private CrystalReactor() {}

    public static MachineDefinition<?> register() {
        definition = MachineDefinition.custom(
                ModBlocks.HIGH_ENERGY_CORE, "crystal_reactor_core", Core.class, Core::new, null, 0);
        return definition;
    }

    public static EnergyCoreBlock createCoreBlock() {
        return new CoreBlock(BlockProperties.metal());
    }

    public static MachineDefinition<?> definition() {
        return registered();
    }

    public static MultiblockPattern pattern() {
        return Structure.PATTERN;
    }

    static MachineDefinition<Core> registered() {
        return Objects.requireNonNull(definition, "Crystal reactor not registered");
    }
}
