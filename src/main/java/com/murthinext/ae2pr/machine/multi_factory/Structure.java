package com.murthinext.ae2pr.machine.multi_factory;

import com.murthinext.ae2pr.api.multiblock.AbstractStructureFacade;
import com.murthinext.ae2pr.api.multiblock.MultiblockPattern;
import com.murthinext.ae2pr.api.multiblock.RelativeDirection;
import com.murthinext.ae2pr.api.multiblock.StructurePredicate;
import com.murthinext.ae2pr.core.registry.MachinePartFacade;
import com.murthinext.ae2pr.core.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class Structure extends AbstractStructureFacade {

    private static final MultiblockPattern PATTERN = MultiblockPattern.builder(
                    RelativeDirection.BACK, RelativeDirection.UP, RelativeDirection.RIGHT)
            .origin(1, 1)
            .slice("###", "#K#", "###")
            .slice("###", "#G#", "###")
            .slice("###", "###", "###")
            .where('K', StructurePredicate.blocks(MultiFactory.definition().block()))
            .where('#', StructurePredicate.casingWithParts(ModBlocks.CRYSTAL_ENERGY_AGGREGATION_CASING.get()))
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
