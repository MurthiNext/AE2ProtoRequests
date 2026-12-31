package com.murthinext.ae2pr.machine.multi_factory;

import static com.murthinext.ae2pr.api.multiblock.StructurePredicate.CasingPart.*;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class Structure extends AbstractStructureFacade {

    private static final int MIN_CASING_COUNT = 13;

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.BACK, RelativeDirection.UP, RelativeDirection.RIGHT)
            .origin(1, 1)
            .slice("###", "#K#", "###")
            .slice("###", "#G#", "###")
            .slice("###", "###", "###")
            .where('K', StructurePredicate.blocks(MultiFactory.definition().block()))
            .where(
                    '#',
                    StructurePredicate.casingWith(
                            ModBlocks.CRYSTAL_ENERGY_AGGREGATION_CASING.get(), MIN_CASING_COUNT, ALL))
            .where('G', StructurePredicate.blocks(ModBlocks.MOLECULAR_ASSEMBLY_CORE.get()))
            .build();

    static final Structure INSTANCE = new Structure();

    private Structure() {
        super(PATTERN, MachinePartFacade.CRYSTAL_ENERGY);
    }

    static BlockPos corePos(BlockPos controllerPos, Direction facing, boolean mirrorFront) {
        return controllerPos.relative(RelativeDirection.BACK.getFacing(facing, Direction.UP, false, mirrorFront), 1);
    }
}
