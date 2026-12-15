package com.murthinext.ae2pr.core.registry;

import com.murthinext.ae2pr.api.multiblock.module.ModuleType;

public final class ModModules {

    private ModModules() {}

    public static final ModuleType CHARGING = ModuleType.of("charging", 1);

    public static final ModuleType PARALLEL = ModuleType.of("parallel", -1);

    public static final ModuleType SPEED = ModuleType.of("speed", -1);

    public static final ModuleType ENERGY_CORE = ModuleType.uniform("energy_core");

    public static void register() {}
}
