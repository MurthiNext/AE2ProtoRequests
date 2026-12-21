package com.murthinext.ae2pr.machine.matter_refining_pool;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import java.util.Objects;
import net.minecraft.world.level.material.MapColor;

public final class MatterRefiningPool {

    private static MultiblockMachineDefinition<Controller> definition;

    private MatterRefiningPool() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("matter_refining_pool", Controller.class)
                .controller(Controller::new)
                .properties(() -> BlockProperties.metal(MapColor.COLOR_LIGHT_BLUE))
                .structure(() -> Structure.INSTANCE)
                .parallel(() -> ExtraConfig.MATTER_REFINING_POOL_BASE_PARALLEL)
                .recipe(RecipeSpec.simple(200, RecipeConstraints.ENERGY_ONLY))
                .coreLight(EnergyCoreBlock.CORE_LIGHT)
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return registered();
    }

    static MultiblockMachineDefinition<Controller> registered() {
        return Objects.requireNonNull(definition, "Matter refining pool not registered");
    }
}
