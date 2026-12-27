package com.murthinext.ae2pr.machine.mass_energy_conversion_tower;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.block.feature.FormedActiveBlock;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModModules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

final class Structure extends AbstractStructureFacade {

    static final int RADIUS = 3;
    static final int CORE_Y_OFFSET = 5;
    private static final int MIN_CASING_COUNT = 40;

    static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.UP, RelativeDirection.BACK, RelativeDirection.RIGHT)
            .sliceOrigin(1)
            .origin(0, 3)
            .slice(".FPPPF.", "FFPPPFF", "PPPPPPP", "PPPPPPP", "PPPPPPP", "FFPPPFF", ".FPPPF.")
            .slice("..PKP..", ".FPPPF.", "PPFRFPP", "PPRERPP", "PPFRFPP", ".FPPPF.", "..PPP..")
            .slice(".......", ".FGGGF.", ".G...G.", ".G...G.", ".G...G.", ".FGGGF.", ".......")
            .slice(".......", ".FGGGF.", ".G...G.", ".G...G.", ".G...G.", ".FGGGF.", ".......")
            .slice(".......", ".FRRRF.", ".R...R.", ".R...R.", ".R...R.", ".FRRRF.", ".......")
            .slice(".......", ".FGGGF.", ".G...G.", ".G.H.G.", ".G...G.", ".FGGGF.", ".......")
            .slice(".......", ".FGEGF.", ".G...G.", ".E.H.E.", ".G...G.", ".FGEGF.", ".......")
            .slice(".......", ".FGGGF.", ".G...G.", ".G.H.G.", ".G...G.", ".FGGGF.", ".......")
            .slice(".......", ".FRRRF.", ".R...R.", ".R...R.", ".R...R.", ".FRRRF.", ".......")
            .slice(".......", ".FGGGF.", ".G...G.", ".G...G.", ".G...G.", ".FGGGF.", ".......")
            .slice(".......", ".FGGGF.", ".G...G.", ".G...G.", ".G...G.", ".FGGGF.", ".......")
            .slice(".......", ".FPPPF.", ".PFRFP.", ".PRERP.", ".PFRFP.", ".FPPPF.", ".......")
            .slice(".......", ".......", "..FRF..", "..RPR..", "..FRF..", ".......", ".......")
            .where('.', StructurePredicate.any())
            .where(
                    'K',
                    StructurePredicate.blocks(
                            MassEnergyConversionTower.definition().block()))
            .where('P', StructurePredicate.casingWithParts(ModBlocks.POTENTIAL_STORAGE_BLOCK.get(), MIN_CASING_COUNT))
            .where('F', StructurePredicate.blocks(ModBlocks.DENSE_MATTER_FRAME.get()))
            .where('R', StructurePredicate.blocks(ModBlocks.MASS_ENERGY_RESONANCE_COIL.get()))
            .where('G', StructurePredicate.blocks(ModBlocks.QUANTUM_CONTAINMENT_GLASS.get()))
            .where('E', StructurePredicate.blocks(ModBlocks.FOCUSING_UNIT.get()))
            .where('H', StructurePredicate.moduleSlot(ModModules.ENERGY_CORE))
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.POTENTIAL_STORAGE);
    }

    static BlockPos coreCenter(BlockPos controllerPos, Direction facing, boolean mirrorFront) {
        Direction back = RelativeDirection.BACK.getFacing(facing, Direction.UP, false, mirrorFront);
        return controllerPos.relative(back, RADIUS).above(CORE_Y_OFFSET);
    }

    static boolean isStateBlock(BlockState state) {
        return FormedActiveBlock.isFormedActive(state);
    }

    static void updateBlockState(Level level, BlockPos pos, boolean formed, boolean active) {
        FormedActiveBlock.applyState(level, pos, formed, active);
    }

    @Override
    protected void onPartCell(Level level, BlockPos pos, boolean formed, boolean active) {
        EnergyCoreBlock.setHidden(level, pos, formed);
        updateBlockState(level, pos, formed, active);
    }
}
