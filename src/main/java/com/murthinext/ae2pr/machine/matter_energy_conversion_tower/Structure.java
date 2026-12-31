package com.murthinext.ae2pr.machine.matter_energy_conversion_tower;

import static com.murthinext.ae2pr.api.multiblock.StructurePredicate.CasingPart.*;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.block.feature.EnergyCoreBlock;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import com.murthinext.ae2pr.core.registry.ModModules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

final class Structure extends AbstractStructureFacade {

    static final int RADIUS = 3;
    static final int CORE_Y_OFFSET = 5;
    private static final int MIN_CASING_COUNT = 40;

    static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.UP, RelativeDirection.BACK, RelativeDirection.RIGHT)
            .sliceOrigin(1)
            .origin(0, 3)
            .slice(".CPPPC.", "CCPPPCC", "PPPPPPP", "PPPPPPP", "PPPPPPP", "CCPPPCC", ".CPPPC.")
            .slice("..PKP..", ".CPPPC.", "PPRRRPP", "PPRuRPP", "PPRRRPP", ".CPPPC.", "..PPP..")
            .slice(".......", ".CGGGC.", ".G...G.", ".G...G.", ".G...G.", ".CGGGC.", ".......")
            .slice(".......", ".CGGGC.", ".G...G.", ".G...G.", ".G...G.", ".CGGGC.", ".......")
            .slice(".......", ".CGGGC.", ".G...G.", ".G...G.", ".G...G.", ".CGGGC.", ".......")
            .slice(".......", ".CGGGC.", ".G...G.", ".G.H.G.", ".G...G.", ".CGGGC.", ".......")
            .slice(".......", ".CGbGC.", ".G...G.", ".r.H.l.", ".G...G.", ".CGfGC.", ".......")
            .slice(".......", ".CGGGC.", ".G...G.", ".G.H.G.", ".G...G.", ".CGGGC.", ".......")
            .slice(".......", ".CGGGC.", ".G...G.", ".G...G.", ".G...G.", ".CGGGC.", ".......")
            .slice(".......", ".CGGGC.", ".G...G.", ".G...G.", ".G...G.", ".CGGGC.", ".......")
            .slice(".......", ".CGGGC.", ".G...G.", ".G...G.", ".G...G.", ".CGGGC.", ".......")
            .slice(".......", ".CPPPC.", ".PRRRP.", ".PRdRP.", ".PRRRP.", ".CPPPC.", ".......")
            .slice(".......", ".......", "..CCC..", "..CCC..", "..CCC..", ".......", ".......")
            .where('.', StructurePredicate.any())
            .where(
                    'K',
                    StructurePredicate.blocks(
                            MatterEnergyConversionTower.definition().block()))
            .where('P', StructurePredicate.casingWith(ModBlocks.POTENTIAL_STORAGE_BLOCK.get(), MIN_CASING_COUNT, ALL))
            .where('C', StructurePredicate.blocks(ModBlocks.CRYSTAL_ENERGY_AGGREGATION_CASING.get()))
            .where('R', StructurePredicate.blocks(ModBlocks.MATTER_ENERGY_RESONANCE_COIL.get()))
            .where('G', StructurePredicate.blocks(ModBlocks.REINFORCED_GLASS.get()))
            .where('u', focusingUnit(RelativeDirection.UP))
            .where('d', focusingUnit(RelativeDirection.DOWN))
            .where('b', focusingUnit(RelativeDirection.BACK))
            .where('f', focusingUnit(RelativeDirection.FRONT))
            .where('r', focusingUnit(RelativeDirection.RIGHT))
            .where('l', focusingUnit(RelativeDirection.LEFT))
            .where('H', StructurePredicate.moduleSlot(ModModules.ENERGY_CORE))
            .build();

    private static StructurePredicate focusingUnit(RelativeDirection facing) {
        return StructurePredicate.blocks(ModBlocks.FOCUSING_UNIT.get()).facing(facing);
    }

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.POTENTIAL_STORAGE);
    }

    static BlockPos coreCenter(BlockPos controllerPos, Direction facing, boolean mirrorFront) {
        Direction back = RelativeDirection.BACK.getFacing(facing, Direction.UP, false, mirrorFront);
        return controllerPos.relative(back, RADIUS).above(CORE_Y_OFFSET);
    }

    @Override
    protected void onPartCell(Level level, BlockPos pos, boolean formed, boolean active) {
        EnergyCoreBlock.setHidden(level, pos, formed);
    }
}
