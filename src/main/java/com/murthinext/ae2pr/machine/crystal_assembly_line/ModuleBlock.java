package com.murthinext.ae2pr.machine.crystal_assembly_line;

import com.murthinext.ae2pr.api.multiblock.module.ModuleDefinition;
import com.murthinext.ae2pr.api.multiblock.module.ModuleProvider;

final class ModuleBlock extends UnitBlock implements ModuleProvider {

    private final ModuleDefinition definition;

    ModuleBlock(ModuleDefinition definition) {
        this.definition = definition;
    }

    @Override
    public ModuleDefinition moduleDefinition() {
        return definition;
    }
}
