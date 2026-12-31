package com.murthinext.ae2pr.machine.crystal_assembly_line;

import static com.murthinext.ae2pr.api.multiblock.StructurePredicate.CasingPart.*;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModModules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class Structure extends AbstractStructureFacade {

    private static final int MIN_CASING_COUNT = 6;

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.RIGHT, RelativeDirection.UP, RelativeDirection.BACK)
            .origin(2, 0)
            .slice("FIF", "RTR", "SAG", "#Y#")
            .sliceRepeatable(
                    CrystalAssemblyLine.MIN_REPEAT_SLICES,
                    CrystalAssemblyLine.MAX_REPEAT_SLICES,
                    "FIF",
                    "RTR",
                    "DAG",
                    "#Y#")
            .slice("FOF", "RTR", "DAG", "#Y#")
            .where(
                    'S',
                    StructurePredicate.blocks(CrystalAssemblyLine.definition().block()))
            .where(
                    'F',
                    StructurePredicate.casingWith(
                                    ModBlocks.CRYSTAL_REINFORCED_COMPOSITE_MACHINE_CASING.get(),
                                    MIN_CASING_COUNT,
                                    PATTERN_BUFFER,
                                    NETWORK_ACCESS)
                            .or(StructurePredicate.blocks(
                                    ModBlocks.QUARTZ_PARTS.inputHatch().get())))
            .where('Y', StructurePredicate.blocks(ModBlocks.CRYSTAL_REINFORCED_COMPOSITE_MACHINE_CASING.get()))
            .where(
                    'I',
                    StructurePredicate.blocks(ModBlocks.QUARTZ_PARTS.inputBus().get()))
            .where(
                    'O',
                    StructurePredicate.blocks(ModBlocks.QUARTZ_PARTS.outputBus().get()))
            .where('A', StructurePredicate.blocks(ModBlocks.CRYSTAL_ASSEMBLY_LINE_CASING.get()))
            .where('G', StructurePredicate.blocks(ModBlocks.CRYSTAL_ASSEMBLY_LINE_GRATING.get()))
            .where('D', StructurePredicate.blocks(ModBlocks.CRYSTAL_ASSEMBLY_LINE_GRATING.get()))
            .where('R', StructurePredicate.blocks(ModBlocks.CRYSTAL_GLASS.get()))
            .where(
                    'T',
                    StructurePredicate.moduleSlot(
                            ModBlocks.CRYSTAL_ASSEMBLY_LINE_UNIT.get(),
                            ModModules.CHARGING,
                            ModModules.PARALLEL,
                            ModModules.SPEED))
            .where('#', StructurePredicate.any())
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.CRYSTAL);
    }

    @Override
    public int maxRepeatSlices() {
        return CrystalAssemblyLine.MAX_REPEAT_SLICES;
    }

    @Override
    protected void onPartCell(Level level, BlockPos pos, boolean formed, boolean active) {
        updateUnitActive(level, pos, formed && active);
    }

    // 控制外壳与替换模块的工作外观
    private static void updateUnitActive(Level level, BlockPos pos, boolean active) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof UnitBlock && state.getValue(UnitBlock.ACTIVE) != active) {
            level.setBlock(pos, state.setValue(UnitBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
    }
}
