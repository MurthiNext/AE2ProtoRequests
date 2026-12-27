package com.murthinext.ae2pr.machine.matter_refining_pool;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import java.util.Objects;
import net.minecraft.world.level.material.MapColor;

public final class MatterRefiningPool {

    private static MultiblockMachineDefinition<?> definition;

    private MatterRefiningPool() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("matter_refining_pool")
                .properties(() -> BlockProperties.metal(MapColor.COLOR_LIGHT_BLUE))
                .structure(() -> Structure.INSTANCE)
                .recipe(RecipeSpec.simple(200, RecipeConstraints.ENERGY_ONLY))
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return Objects.requireNonNull(definition, "Matter refining pool not registered");
    }
}
