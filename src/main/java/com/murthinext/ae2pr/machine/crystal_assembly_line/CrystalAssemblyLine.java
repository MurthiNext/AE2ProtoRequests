package com.murthinext.ae2pr.machine.crystal_assembly_line;

import com.murthinext.ae2pr.api.def.BlockProperties;
import com.murthinext.ae2pr.api.machine.DataStat;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockBonus;
import com.murthinext.ae2pr.api.machine.multiblock.MultiblockMachineDefinition;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeConstraints;
import com.murthinext.ae2pr.api.machine.multiblock.recipe.RecipeSpec;
import com.murthinext.ae2pr.api.multiblock.module.ModuleDefinition;
import com.murthinext.ae2pr.core.config.ExtraConfig;
import com.murthinext.ae2pr.core.registry.ModModules;
import java.util.Objects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class CrystalAssemblyLine {

    public static final int MIN_REPEAT_SLICES = 3;
    public static final int MAX_REPEAT_SLICES = ExtraConfig.CRYSTAL_ASSEMBLY_LINE_MAX_REPEAT_SLICES;
    public static final BooleanProperty UNIT_ACTIVE = UnitBlock.ACTIVE;

    private static MultiblockMachineDefinition<Controller> definition;

    private CrystalAssemblyLine() {}

    public static MultiblockMachineDefinition<?> register() {
        definition = MultiblockMachineDefinition.builder("crystal_assembly_line", Controller.class)
                .controller(Controller::new)
                .properties(BlockProperties::metal)
                .structure(() -> Structure.INSTANCE)
                .bonus(
                        MultiblockBonus.repeatSliceParallel(
                                () -> ExtraConfig.CRYSTAL_ASSEMBLY_LINE_PARALLEL_PER_REPEAT_SLICE),
                        MultiblockBonus.moduleCount(
                                DataStat.PARALLEL,
                                ModModules.PARALLEL,
                                () -> ExtraConfig.CRYSTAL_ASSEMBLY_LINE_MODULE_PARALLEL_PER_UNIT),
                        MultiblockBonus.moduleCount(
                                DataStat.SPEED,
                                ModModules.SPEED,
                                () -> ExtraConfig.CRYSTAL_ASSEMBLY_LINE_MODULE_SPEED_PER_UNIT))
                .recipe(RecipeSpec.simple(
                        100,
                        RecipeConstraints.builder()
                                .itemOutputs(1, -1)
                                .fluidOutputs(0, 0)
                                .requireEnergy()
                                .build()))
                .register();
        return definition;
    }

    public static MultiblockMachineDefinition<?> definition() {
        return Objects.requireNonNull(definition, "Crystal assembly line not registered");
    }

    public static Block createUnit() {
        return new UnitBlock();
    }

    public static Block createModule(ModuleDefinition module) {
        return new ModuleBlock(module);
    }

    public static boolean isUnit(Block block) {
        return block instanceof UnitBlock;
    }
}
